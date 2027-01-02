package ohiro.nest.onarea.actionbar;

import ohiro.nest.onarea.core.ConfigNode;
import ohiro.nest.onarea.platform.Platform;
import ohiro.nest.onarea.platform.PlayerActor;
import ohiro.nest.onarea.platform.Scheduler;
import ohiro.nest.onarea.platform.Task;

import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;

/**
 * エリア名のアクションバー表示を担当する。
 *
 * 【2つの動作モード】
 *
 * standalone（従来動作）
 *   約1秒ごとに無条件で再送する。
 *   他プラグインもアクションバーを送ると、お互いに上書きし合って点滅することがある。
 *
 * merge（ProtocolLib / PacketEvents が有効なときのみ）
 *   他プラグインが送るアクションバーのパケットを書き換え、
 *   「相手のメッセージ + 空白 + エリア名」にして送る。
 *   自前の再送は「最後の更新から 一定時間が経過」かつ
 *   「他プラグインのメッセージが しばらく届いていない」ときだけ行う。
 *   他プラグインが送っている間は、相手のパケットがエリア名を運ぶので送らない
 *   （合間にエリア名だけを割り込ませると、交互に表示されてチカチカするため）。
 */
public final class ActionBarManager {

    public interface Output {
        void send(PlayerActor player, String coloredText, boolean markOwn);

        ActionBarInterceptor createInterceptor(String provider, ActionBarMerger merger);
    }

    private final Platform platform;
    private final Scheduler scheduler;
    private final Output output;

    private volatile boolean enabled;
    private volatile boolean keepAlive;
    private volatile boolean forceClearOnExit;

    // Folia はイベントが並列処理されるため ConcurrentHashMap を使用
    private final ConcurrentHashMap<UUID, Task> activeTasks = new ConcurrentHashMap<>();

    /** merge モードのときだけ非 null */
    private volatile ActionBarMerger merger;
    private ActionBarInterceptor interceptor;

    /** 表示名のプレースホルダーを置き換える処理（PlaceholderAPI がなければそのまま返す） */
    private BiFunction<PlayerActor, String, String> textResolver = (player, text) -> text;

    public ActionBarManager(Platform platform, Scheduler scheduler, Output output, ConfigNode cfg) {
        this.platform  = platform;
        this.scheduler = scheduler;
        this.output    = output;

        configure(cfg);
    }

    public void reload(ConfigNode cfg) {
        activeTasks.values().forEach(Task::cancel);
        activeTasks.clear();
        shutdown();
        merger = null;
        configure(cfg);
    }

    private void configure(ConfigNode cfg) {
        this.enabled          = cfg.getBoolean("action-bar.enabled",             true);
        this.keepAlive        = cfg.getBoolean("action-bar.keep-alive",          true);
        this.forceClearOnExit = cfg.getBoolean("action-bar.force-clear-on-exit", false);

        if (enabled) {
            setupMerge(cfg);
        }
    }

    private void setupMerge(ConfigNode cfg) {
        String mode = string(cfg, "action-bar.mode", "auto").trim().toLowerCase(Locale.ROOT);
        if (mode.equals("standalone")) {
            return;
        }
        if (!mode.equals("auto") && !mode.equals("merge")) {
            platform.logger().warning("action-bar.mode の値が不正です: " + mode + "（auto として扱います）");
            mode = "auto";
        }

        String provider = string(cfg, "action-bar.merge.provider", "auto").trim().toLowerCase(Locale.ROOT);
        if (!provider.equals("auto") && !provider.equals("protocollib") && !provider.equals("packetevents")) {
            platform.logger().warning("action-bar.merge.provider の値が不正です: " + provider + "（auto として扱います）");
            provider = "auto";
        }

        ActionBarMerger.Position position =
                "prefix".equalsIgnoreCase(string(cfg, "action-bar.merge.position", "suffix"))
                        ? ActionBarMerger.Position.PREFIX
                        : ActionBarMerger.Position.SUFFIX;
        String separator = string(cfg, "action-bar.merge.separator", "  ");

        ActionBarMerger m = new ActionBarMerger(position, separator);

        // 同時に有効にするのは必ず1つだけ（両方で書き換えると二重に付加されるため）
        ActionBarInterceptor found = null;
        if (provider.equals("auto") || provider.equals("protocollib")) {
            found = tryCreate("protocollib", m);
        }
        if (found == null && (provider.equals("auto") || provider.equals("packetevents"))) {
            found = tryCreate("packetevents", m);
        }

        if (found == null) {
            String hint = provider.equals("auto")
                    ? "ProtocolLib または PacketEvents が見つかりません"
                    : "指定された " + provider + " を利用できません";
            if (mode.equals("merge")) {
                platform.logger().warning("[ActionBar] " + hint + "。従来の動作（standalone）で動作します。");
            } else {
                platform.logger().info("[ActionBar] " + hint + "。従来の動作（standalone）で動作します。"
                        + "他プラグインとのアクションバー競合を避けたい場合は、いずれかを導入してください。");
            }
            return;
        }

        this.merger = m;
        this.interceptor = found;
        platform.logger().info("[ActionBar] 結合モードで動作します（" + found.getName() + "）。");
    }

    private static String string(ConfigNode cfg, String key, String def) {
        String value = cfg.getString(key);
        return value == null ? def : value;
    }

    /**
     * 指定したライブラリ用のインターセプターを生成して登録する。
     * ライブラリが有効でなければ、その型を含むクラスはロードしない。
     */
    private ActionBarInterceptor tryCreate(String which, ActionBarMerger m) {
        try {
            ActionBarInterceptor i = output.createInterceptor(which, m);
            return i != null && i.register() ? i : null;
        } catch (Throwable t) { // NoClassDefFoundError 等も含めて握りつぶし、standalone に落とす
            platform.logger().warning("[ActionBar] " + which + " の初期化に失敗しました: " + t);
            return null;
        }
    }

    public void show(PlayerActor player, String displayName) {
        if (!enabled) return;
        String colored = render(player, displayName);

        // 先に状態を登録する（以降に他プラグインが送るパケットから結合が始まる）
        if (merger != null) {
            merger.setArea(player.uuid(), colored);
        }

        if (keepAlive) {
            startTask(player, displayName, colored);
        } else {
            sendRaw(player, colored);
        }
    }

    public void setTextResolver(BiFunction<PlayerActor, String, String> textResolver) {
        this.textResolver = textResolver;
    }

    private String render(PlayerActor player, String displayName) {
        return platform.colorize(textResolver.apply(player, displayName));
    }

    /**
     * エリア退出時に呼ぶ。
     *
     * forceClearOnExit が true の場合のみ空文字を即時送信してアクションバーを強制消去する。
     * false の場合はタスクを止めるだけで、クライアント側が約3秒で自然にフェードアウトする。
     *
     * keepAlive の値はここでは考慮しない。
     * 「タスクを止めたら3秒残る」のはクライアントの正常な動作であり、
     * それを制御するのはあくまで forceClearOnExit の責務である。
     */
    public void hide(PlayerActor player) {
        UUID uuid = player.uuid();
        cancelTask(uuid);
        if (merger != null) {
            merger.clear(uuid); // 強制消去の空文字を結合してしまわないよう、先に外す
        }
        if (enabled && forceClearOnExit && player.isOnline()) {
            scheduler.runFor(player, () -> sendRaw(player, ""));
        }
    }

    public void remove(UUID uuid) {
        cancelTask(uuid);
        if (merger != null) {
            merger.clear(uuid);
        }
    }

    public void shutdown() {
        if (interceptor != null) {
            try {
                interceptor.unregister();
            } catch (Throwable t) {
                platform.logger().warning("[ActionBar] リスナーの解除に失敗しました: " + t);
            }
            interceptor = null;
        }
        if (merger != null) {
            merger.clearAll();
        }
    }

    /**
     * 再送用の周期タスクを開始する。
     * Folia 環境では EntityScheduler を、Spigot 環境では BukkitScheduler を使用する。
     *
     * 【ゾンビタスク防止】
     * cancel → repeatFor → put の間にイベントが割り込んでも
     * 古いタスクが残らないよう、compute() でアトミックに置換する。
     */
    private void startTask(PlayerActor player, String displayName, String colored) {
        UUID uuid = player.uuid();

        ActionBarLoop loop = new ActionBarLoop(merger, uuid, displayName, colored,
                () -> render(player, displayName), text -> sendRaw(player, text));

        activeTasks.compute(uuid, (id, existing) -> {
            if (existing != null) {
                existing.cancel();
            }
            return scheduler.repeatFor(player, loop, 0L, loop.periodTicks());
        });
    }

    private void cancelTask(UUID uuid) {
        Task task = activeTasks.remove(uuid);
        if (task != null) {
            task.cancel();
        }
    }

    private void sendRaw(PlayerActor player, String coloredText) {
        boolean merging = merger != null;
        if (merging) {
            merger.touch(player.uuid());
        }
        output.send(player, coloredText, merging);
    }
}
