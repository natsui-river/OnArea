package ohiro.nest.onarea.papi;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import ohiro.nest.onarea.area.Area;
import ohiro.nest.onarea.core.Placeholders;
import ohiro.nest.onarea.point.Point;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.Plugin;

final class OnAreaExpansion extends PlaceholderExpansion {

    private final Plugin plugin;
    private final Placeholders<Area, Point> placeholders;

    OnAreaExpansion(Plugin plugin, Placeholders<Area, Point> placeholders) {
        this.plugin = plugin;
        this.placeholders = placeholders;
    }

    @Override
    public String getIdentifier() { return "onarea"; }

    @Override
    public String getAuthor() { return String.join(", ", plugin.getDescription().getAuthors()); }

    @Override
    public String getVersion() { return plugin.getDescription().getVersion(); }

    /** /papi reload で登録が外れないようにする */
    @Override
    public boolean persist() { return true; }

    @Override
    public String onRequest(OfflinePlayer player, String params) {
        return placeholders.resolve(player == null ? null : player.getUniqueId(), params,
                text -> PlaceholderHook.resolve(player, text));
    }
}
