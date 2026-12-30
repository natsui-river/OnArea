package ohiro.nest.onarea.actionbar;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.events.ListenerPriority;
import com.comphenix.protocol.events.PacketAdapter;
import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.events.PacketEvent;
import com.comphenix.protocol.reflect.StructureModifier;
import com.comphenix.protocol.wrappers.EnumWrappers;
import com.comphenix.protocol.wrappers.WrappedChatComponent;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.chat.ComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;

/**
 * ProtocolLib 版のインターセプター。
 *
 * 【監視するパケット】（サーバーが対応していない種類は自動的に外れる）
 *   SET_ACTION_BAR_TEXT … 1.17+ の専用パケット
 *   SYSTEM_CHAT         … 1.19+（overlay=true がアクションバー）
 *   CHAT                … 1.18 以前（GAME_INFO がアクションバー）
 *   TITLE               … 1.16 以前（ACTIONBAR アクション）
 *
 * このクラスは ProtocolLib の型を直接参照する。ProtocolLib が有効でない環境では
 * ロードしないこと（ActionBarManager が有効確認してから生成する）。
 *
 * リスナーは Netty スレッドで動き得るため、Bukkit API は player.getUniqueId() 以外使わない。
 */
public final class ProtocolLibInterceptor implements ActionBarInterceptor {

    private final Plugin plugin;
    private final ActionBarMerger merger;
    private final AtomicBoolean warned = new AtomicBoolean(false);

    private PacketAdapter adapter;

    public ProtocolLibInterceptor(Plugin plugin, ActionBarMerger merger) {
        this.plugin = plugin;
        this.merger = merger;
    }

    @Override
    public String getName() {
        return "ProtocolLib";
    }

    @Override
    public boolean register() {
        List<PacketType> types = new ArrayList<>();
        addIfSupported(types, PacketType.Play.Server.SET_ACTION_BAR_TEXT);
        addIfSupported(types, PacketType.Play.Server.SYSTEM_CHAT);
        addIfSupported(types, PacketType.Play.Server.CHAT);
        addIfSupported(types, PacketType.Play.Server.TITLE);
        if (types.isEmpty()) {
            return false;
        }

        // HIGHEST: 他プラグインの変更が済んだ最終形を見て結合するため
        adapter = new PacketAdapter(plugin, ListenerPriority.HIGHEST, types) {
            @Override
            public void onPacketSending(PacketEvent event) {
                handle(event);
            }
        };
        ProtocolLibrary.getProtocolManager().addPacketListener(adapter);
        return true;
    }

    @Override
    public void unregister() {
        if (adapter != null) {
            ProtocolLibrary.getProtocolManager().removePacketListener(adapter);
            adapter = null;
        }
    }

    private static void addIfSupported(List<PacketType> list, PacketType type) {
        if (type != null && type.isSupported()) {
            list.add(type);
        }
    }

    private void handle(PacketEvent event) {
        if (event.isCancelled() || event.isPlayerTemporary()) {
            return;
        }
        Player player = event.getPlayer();
        if (player == null) {
            return;
        }
        UUID uuid = player.getUniqueId();
        if (!merger.hasArea(uuid)) {
            return; // エリア外のプレイヤーは何もしない（ここが大多数）
        }

        try {
            PacketType type = event.getPacketType();
            if (type == PacketType.Play.Server.SET_ACTION_BAR_TEXT) {
                mergeComponent(event, uuid);

            } else if (type == PacketType.Play.Server.SYSTEM_CHAT) {
                if (isOverlay(event.getPacket())) {
                    mergeSystemChat(event, uuid);
                }

            } else if (type == PacketType.Play.Server.CHAT) {
                if (event.getPacket().getChatTypes().readSafely(0) == EnumWrappers.ChatType.GAME_INFO) {
                    mergeLegacyChat(event, uuid);
                }

            } else if (type == PacketType.Play.Server.TITLE) {
                if (event.getPacket().getTitleActions().readSafely(0) == EnumWrappers.TitleAction.ACTIONBAR) {
                    mergeComponent(event, uuid);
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

    private static boolean isOverlay(PacketContainer packet) {
        StructureModifier<Boolean> bools = packet.getBooleans();
        if (bools.size() > 0) {
            Boolean b = bools.readSafely(0);
            return b != null && b;
        }
        // 1.19.0: boolean ではなく type(int) で表現される。2 が GAME_INFO（アクションバー）
        StructureModifier<Integer> ints = packet.getIntegers();
        if (ints.size() > 0) {
            Integer i = ints.readSafely(0);
            return i != null && i == 2;
        }
        return false;
    }

    private void mergeComponent(PacketEvent event, UUID uuid) {
        PacketContainer packet = event.getPacket();
        StructureModifier<WrappedChatComponent> mod = packet.getChatComponents();
        if (mod.size() == 0) {
            return;
        }
        WrappedChatComponent comp = mod.readSafely(0);
        if (comp == null) {
            return;
        }
        String merged = mergeJson(uuid, comp.getJson());
        if (merged != null) {
            // 同一パケットが複数人に送られる場合に備え、複製に書き込む
            PacketContainer copy = packet.shallowClone();
            copy.getChatComponents().write(0, WrappedChatComponent.fromJson(merged));
            event.setPacket(copy);
        }
    }

    /** SYSTEM_CHAT: 1.20.3+ は Component、1.19〜1.20.2 は JSON 文字列で内容を持つ */
    private void mergeSystemChat(PacketEvent event, UUID uuid) {
        PacketContainer packet = event.getPacket();

        StructureModifier<WrappedChatComponent> comps = packet.getChatComponents();
        if (comps.size() > 0 && comps.readSafely(0) != null) {
            mergeComponent(event, uuid);
            return;
        }

        StructureModifier<String> strings = packet.getStrings();
        if (strings.size() > 0) {
            String json = strings.readSafely(0);
            if (json == null) {
                return;
            }
            String merged = mergeJson(uuid, json);
            if (merged != null) {
                PacketContainer copy = packet.shallowClone();
                copy.getStrings().write(0, merged);
                event.setPacket(copy);
            }
        }
    }

    /**
     * 1.18 以前の CHAT(GAME_INFO)。
     * Spigot の sendMessage 経由だと内容が BaseComponent[] で入っていることがあるため、
     * 通常のコンポーネント → BaseComponent[] の順に読む。
     */
    private void mergeLegacyChat(PacketEvent event, UUID uuid) {
        PacketContainer packet = event.getPacket();

        StructureModifier<WrappedChatComponent> comps = packet.getChatComponents();
        WrappedChatComponent comp = comps.size() > 0 ? comps.readSafely(0) : null;
        if (comp != null) {
            mergeComponent(event, uuid);
            return;
        }

        StructureModifier<BaseComponent[]> bungee = packet.getSpecificModifier(BaseComponent[].class);
        BaseComponent[] arr = bungee.size() > 0 ? bungee.readSafely(0) : null;
        if (arr == null) {
            return;
        }
        String merged = mergeJson(uuid, ComponentSerializer.toString(arr));
        if (merged != null) {
            PacketContainer copy = packet.shallowClone();
            copy.getChatComponents().write(0, WrappedChatComponent.fromJson(merged));
            // BaseComponent[] が残っていると、そちらが優先されて書き換えが無効になる
            copy.getSpecificModifier(BaseComponent[].class).write(0, null);
            event.setPacket(copy);
        }
    }

    /** 結合する（更新時刻の記録も merge の中で行われる） */
    private String mergeJson(UUID uuid, String json) {
        return merger.merge(uuid, json);
    }
}
