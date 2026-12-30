package ohiro.nest.onarea.scheduler;

import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * Folia 用の SchedulerWrapper 実装。
 *
 * Folia 専用 API（EntityScheduler）をリフレクション経由で呼び出す。
 * このクラスは SchedulerFactory がリフレクションでインスタンス化するため、
 * Spigot 1.12 環境では絶対にロードされない。
 *
 * ---
 * 【重要：cancel() が効かないバグへの対処】
 *
 * Folia の runAtFixedRate() の戻り値は、スケジュール登録直後に null になることがある。
 * そのため戻り値を FoliaWrappedTask に渡しても cancel() が何もしないダミーになってしまう。
 *
 * 対策：
 *   1. AtomicReference<Object> で consumer 内の ScheduledTask を外部に取り出す。
 *   2. AtomicBoolean cancelled を共有し、cancel() 時に true にセット。
 *      consumer の先頭でこのフラグを見て、true なら自分自身を cancel() して即 return する。
 *   → これにより「戻り値が null でも」「consumer 受け取りの ScheduledTask でも」
 *      確実にタスクを止められる。
 */
public class FoliaSchedulerWrapper implements SchedulerWrapper {

    @Override
    public WrappedTask runTaskTimerForEntity(Plugin plugin, Player player,
                                              Runnable task,
                                              long delayTicks, long periodTicks) {
        try {
            Object entityScheduler = player.getClass()
                    .getMethod("getScheduler")
                    .invoke(player);

            Method runAtFixedRate = entityScheduler.getClass().getMethod(
                    "runAtFixedRate",
                    Plugin.class,
                    java.util.function.Consumer.class,
                    Runnable.class,
                    long.class,
                    long.class
            );

            // consumer 内で受け取った ScheduledTask を外部に持ち出すための参照
            AtomicReference<Object> taskRef = new AtomicReference<>(null);
            // cancel() 済みフラグ。consumer の先頭でチェックして自己キャンセルに使う
            AtomicBoolean cancelled = new AtomicBoolean(false);

            java.util.function.Consumer<Object> consumer = scheduledTask -> {
                // 初回実行時に ScheduledTask の実体を保存する
                taskRef.compareAndSet(null, scheduledTask);

                // キャンセル済みなら自分自身を止めて何もしない
                if (cancelled.get()) {
                    try {
                        scheduledTask.getClass().getMethod("cancel").invoke(scheduledTask);
                    } catch (Exception ignored) {}
                    return;
                }

                task.run();
            };

            // エンティティ消滅時のコールバック（プレイヤーのログアウト等）
            Runnable retired = () -> cancelled.set(true);

            Object scheduledTaskFromReturn = runAtFixedRate.invoke(
                    entityScheduler, plugin, consumer, retired,
                    Math.max(1L, delayTicks), periodTicks
            );

            // 戻り値が null でも cancelled フラグ + taskRef で制御できるため問題なし
            return new WrappedTask() {
                @Override
                public void cancel() {
                    cancelled.set(true);
                    // taskRef に実体が入っていれば直接 cancel() も呼ぶ（より確実）
                    Object st = taskRef.get();
                    if (st == null) st = scheduledTaskFromReturn;
                    if (st != null) {
                        try {
                            st.getClass().getMethod("cancel").invoke(st);
                        } catch (Exception ignored) {}
                    }
                }

                @Override
                public boolean isCancelled() {
                    return cancelled.get();
                }
            };

        } catch (Exception e) {
            plugin.getLogger().severe(
                    "[FoliaSchedulerWrapper] runAtFixedRate の呼び出しに失敗しました: " + e.getMessage());
            return new WrappedTask() {
                @Override public void cancel() {}
                @Override public boolean isCancelled() { return true; }
            };
        }
    }

    @Override
    public void runTaskForEntity(Plugin plugin, Player player, Runnable task) {
        try {
            Object entityScheduler = player.getClass()
                    .getMethod("getScheduler")
                    .invoke(player);

            Method run = entityScheduler.getClass().getMethod(
                    "run",
                    Plugin.class,
                    java.util.function.Consumer.class,
                    Runnable.class
            );

            java.util.function.Consumer<Object> consumer = st -> task.run();
            Runnable retired = () -> {};

            run.invoke(entityScheduler, plugin, consumer, retired);

        } catch (Exception e) {
            plugin.getLogger().warning(
                    "[FoliaSchedulerWrapper] run の呼び出しに失敗しました: " + e.getMessage());
        }
    }

    /**
     * Folia の GlobalRegionScheduler を使ったグローバル周期タスク。
     * BukkitScheduler は Folia で UnsupportedOperationException を投げるため使用不可。
     *
     * GlobalRegionScheduler.runAtFixedRate(plugin, consumer, initialDelayTicks, periodTicks)
     *   - consumer: Consumer<ScheduledTask>
     */
    @Override
    public WrappedTask runTaskTimerGlobal(Plugin plugin, Runnable task,
                                          long delayTicks, long periodTicks) {
        try {
            // io.papermc.paper.threadedregions.scheduler.GlobalRegionScheduler
            Object globalScheduler = plugin.getServer().getClass()
                    .getMethod("getGlobalRegionScheduler")
                    .invoke(plugin.getServer());

            Method runAtFixedRate = globalScheduler.getClass().getMethod(
                    "runAtFixedRate",
                    Plugin.class,
                    Consumer.class,
                    long.class,
                    long.class
            );

            AtomicReference<Object> taskRef  = new AtomicReference<>(null);
            AtomicBoolean cancelled = new AtomicBoolean(false);

            Consumer<Object> consumer = scheduledTask -> {
                taskRef.compareAndSet(null, scheduledTask);
                if (cancelled.get()) {
                    try {
                        scheduledTask.getClass().getMethod("cancel").invoke(scheduledTask);
                    } catch (Exception ignored) {}
                    return;
                }
                task.run();
            };

            Object scheduledTaskFromReturn = runAtFixedRate.invoke(
                    globalScheduler, plugin, consumer,
                    Math.max(1L, delayTicks), periodTicks
            );

            return new WrappedTask() {
                @Override
                public void cancel() {
                    cancelled.set(true);
                    Object st = taskRef.get();
                    if (st == null) st = scheduledTaskFromReturn;
                    if (st != null) {
                        try {
                            st.getClass().getMethod("cancel").invoke(st);
                        } catch (Exception ignored) {}
                    }
                }

                @Override
                public boolean isCancelled() {
                    return cancelled.get();
                }
            };

        } catch (Exception e) {
            plugin.getLogger().severe(
                    "[FoliaSchedulerWrapper] GlobalRegionScheduler の呼び出しに失敗しました: "
                            + e.getMessage());
            return new WrappedTask() {
                @Override public void cancel() {}
                @Override public boolean isCancelled() { return true; }
            };
        }
    }
}
