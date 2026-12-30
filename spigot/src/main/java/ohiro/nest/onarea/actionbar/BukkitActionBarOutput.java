package ohiro.nest.onarea.actionbar;

import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import ohiro.nest.onarea.platform.BukkitActor;
import ohiro.nest.onarea.platform.PlayerActor;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;

public class BukkitActionBarOutput implements ActionBarManager.Output {

    private final Plugin plugin;

    public BukkitActionBarOutput(Plugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void send(PlayerActor player, String coloredText, boolean markOwn) {
        TextComponent component = new TextComponent(coloredText);
        if (markOwn) {
            // 自分の送信を、リスナー側が見分けるための目印（画面には出ない）
            component.setInsertion(ActionBarMerger.OWN_MARKER);
        }
        ((BukkitActor.BukkitPlayer) player).handle().spigot()
                .sendMessage(ChatMessageType.ACTION_BAR, component);
    }

    @Override
    public ActionBarInterceptor createInterceptor(String provider, ActionBarMerger merger) {
        PluginManager pm = plugin.getServer().getPluginManager();
        if (provider.equals("protocollib")) {
            return pm.isPluginEnabled("ProtocolLib") ? new ProtocolLibInterceptor(plugin, merger) : null;
        }
        if (provider.equals("packetevents")) {
            return pm.isPluginEnabled("packetevents") || pm.isPluginEnabled("PacketEvents")
                    ? new PacketEventsInterceptor(plugin, merger) : null;
        }
        return null;
    }
}
