package ohiro.nest.onarea.actionbar;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerCommon;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.util.adventure.AdventureSerializer;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerActionBar;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSystemChatMessage;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTitle;
import net.kyori.adventure.text.Component;
import org.bukkit.plugin.Plugin;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;

/**
 * PacketEvents (2.x) 版のインターセプター。
 *
 * 【監視するパケット】
 *   ACTION_BAR          … 1.17+ の専用パケット
 *   SYSTEM_CHAT_MESSAGE … 1.19+（overlay=true がアクションバー）
 *   TITLE               … 1.16 以前（SET_ACTION_BAR）
 *
 * 1.18 以前の CHAT(GAME_INFO) 経由の送信は扱わない（その範囲は ProtocolLib 版が対応）。
 *
 * このクラスは PacketEvents の型を直接参照する。PacketEvents が有効でない環境では
 * ロードしないこと（ActionBarManager が有効確認してから生成する）。
 */
public final class PacketEventsInterceptor implements ActionBarInterceptor {

    private final Plugin plugin;
    private final ActionBarMerger merger;
    private final AtomicBoolean warned = new AtomicBoolean(false);

    private PacketListenerCommon registered;

    public PacketEventsInterceptor(Plugin plugin, ActionBarMerger merger) {
        this.plugin = plugin;
        this.merger = merger;
    }

    @Override
    public String getName() {
        return "PacketEvents";
    }

    @Override
    public boolean register() {
        if (PacketEvents.getAPI() == null) {
            return false; // PacketEvents がまだ初期化されていない
        }
        registered = PacketEvents.getAPI().getEventManager()
                .registerListener(new Listener());
        return registered != null;
    }

    @Override
    public void unregister() {
        if (registered != null && PacketEvents.getAPI() != null) {
            PacketEvents.getAPI().getEventManager().unregisterListener(registered);
        }
        registered = null;
    }

    private final class Listener extends PacketListenerAbstract {

        Listener() {
            // HIGHEST: 他プラグインの変更が済んだ最終形を見て結合するため
            super(PacketListenerPriority.HIGHEST);
        }

        @Override
        public void onPacketSend(PacketSendEvent event) {
            PacketTypeCommon type = event.getPacketType();
            boolean actionBar = type == PacketType.Play.Server.ACTION_BAR;
            boolean system    = type == PacketType.Play.Server.SYSTEM_CHAT_MESSAGE;
            boolean title     = type == PacketType.Play.Server.TITLE;
            if (!actionBar && !system && !title) {
                return;
            }

            User user = event.getUser();
            UUID uuid = user == null ? null : user.getUUID();
            if (uuid == null || !merger.hasArea(uuid)) {
                return; // エリア外のプレイヤーはパケットを解析すらしない
            }

            try {
                if (actionBar) {
                    WrapperPlayServerActionBar w = new WrapperPlayServerActionBar(event);
                    Component text = w.getActionBarText();
                    if (text == null) {
                        return;
                    }
                    String merged = mergeJson(uuid, AdventureSerializer.toJson(text));
                    if (merged != null) {
                        w.setActionBarText(AdventureSerializer.parseComponent(merged));
                        event.markForReEncode(true);
                    }

                } else if (system) {
                    WrapperPlayServerSystemChatMessage w = new WrapperPlayServerSystemChatMessage(event);
                    if (!w.isOverlay()) {
                        return;
                    }
                    String merged = mergeJson(uuid, w.getMessageJson());
                    if (merged != null) {
                        w.setMessageJson(merged);
                        event.markForReEncode(true);
                    }

                } else {
                    WrapperPlayServerTitle w = new WrapperPlayServerTitle(event);
                    if (w.getAction() != WrapperPlayServerTitle.TitleAction.SET_ACTION_BAR) {
                        return;
                    }
                    String merged = mergeJson(uuid, w.getActionBarJson());
                    if (merged != null) {
                        w.setActionBarJson(merged);
                        event.markForReEncode(true);
                    }
                }
            } catch (Throwable t) {
                // 送信処理を壊さない。原因調査用に1回だけ記録する
                if (warned.compareAndSet(false, true)) {
                    plugin.getLogger().log(Level.WARNING,
                            "アクションバーの結合に失敗しました（以降の同種エラーは表示しません）。"
                                    + "この環境では他プラグインとの結合が効かない可能性があります。", t);
                }
            }
        }
    }

    /** 結合する（更新時刻の記録も merge の中で行われる） */
    private String mergeJson(UUID uuid, String json) {
        return merger.merge(uuid, json);
    }
}
