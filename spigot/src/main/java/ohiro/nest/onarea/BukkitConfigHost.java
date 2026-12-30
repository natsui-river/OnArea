package ohiro.nest.onarea;

import ohiro.nest.onarea.core.ConfigMigrator;
import ohiro.nest.onarea.core.ConfigNode;
import ohiro.nest.onarea.platform.BukkitConfig;
import org.bukkit.plugin.java.JavaPlugin;

final class BukkitConfigHost implements ConfigMigrator.Host {

    private final JavaPlugin plugin;

    BukkitConfigHost(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @Override public ConfigNode config() { return new BukkitConfig(plugin.getConfig()); }

    @Override
    public void resetToDefault() {
        plugin.saveResource("config.yml", true);
        plugin.reloadConfig();
    }

    @Override public void save() { plugin.saveConfig(); }
}
