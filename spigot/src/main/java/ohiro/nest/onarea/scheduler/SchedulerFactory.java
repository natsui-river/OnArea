package ohiro.nest.onarea.scheduler;

import org.bukkit.plugin.Plugin;

/**
 * 実行環境（Folia / Spigot）を検出し、適切な SchedulerWrapper を返すファクトリ。
 *
 * Folia の検出方法:
 *   io.papermc.paper.threadedregions.RegionizedServer クラスが
 *   クラスパス上に存在するかどうかで判定する。
 */
public class SchedulerFactory {

    private SchedulerFactory() {}

    public static SchedulerWrapper create(Plugin plugin) {
        if (isFolia()) {
            return createFoliaWrapper(plugin);
        } else {
            return new BukkitSchedulerWrapper();
        }
    }

    private static boolean isFolia() {
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    /**
     * FoliaSchedulerWrapper をリフレクションで動的にロード・インスタンス化する。
     * Spigot 環境ではこのメソッドは呼ばれないため、クラスロードも発生しない。
     */
    private static SchedulerWrapper createFoliaWrapper(Plugin plugin) {
        try {
            Class<?> clazz = Class.forName(
                    "ohiro.nest.onarea.scheduler.FoliaSchedulerWrapper");
            return (SchedulerWrapper) clazz.getDeclaredConstructor().newInstance();
        } catch (Exception e) {
            return new BukkitSchedulerWrapper();
        }
    }
}
