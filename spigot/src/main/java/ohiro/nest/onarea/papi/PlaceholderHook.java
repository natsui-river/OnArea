package ohiro.nest.onarea.papi;

import me.clip.placeholderapi.PlaceholderAPI;
import ohiro.nest.onarea.area.Area;
import ohiro.nest.onarea.core.Placeholders;
import ohiro.nest.onarea.platform.BukkitActor;
import ohiro.nest.onarea.platform.PlayerActor;
import ohiro.nest.onarea.point.Point;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.Plugin;

import java.util.function.BiFunction;

/** PlaceholderAPI との橋渡し。PlaceholderAPI が有効なときだけ使う。 */
public final class PlaceholderHook {

    /** 表示名の中に %onarea_name% がある場合の無限再帰を防ぐ */
    private static final ThreadLocal<Boolean> RESOLVING = new ThreadLocal<>();

    private PlaceholderHook() {
    }

    /** プレースホルダーを登録し、表示名の置き換え処理を返す */
    public static BiFunction<PlayerActor, String, String> register(
            Plugin plugin, Placeholders<Area, Point> placeholders) {
        if (new OnAreaExpansion(plugin, placeholders).register()) {
            plugin.getLogger().info("[PlaceholderAPI] 連携を有効にしました。");
        } else {
            plugin.getLogger().warning("[PlaceholderAPI] プレースホルダーの登録に失敗しました。");
        }
        return (player, text) -> resolve(((BukkitActor.BukkitPlayer) player).handle(), text);
    }

    static String resolve(OfflinePlayer player, String text) {
        if (text.indexOf('%') < 0 || RESOLVING.get() != null) return text;
        RESOLVING.set(Boolean.TRUE);
        try {
            return PlaceholderAPI.setPlaceholders(player, text);
        } finally {
            RESOLVING.remove();
        }
    }
}
