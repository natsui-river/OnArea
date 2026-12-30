package ohiro.nest.onarea.scheduler;

import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;

/**
 * Spigot 1.12 / 通常 Paper 用の SchedulerWrapper 実装。
 * BukkitScheduler を使用する。
 */
public class BukkitSchedulerWrapper implements SchedulerWrapper {

    @Override
    public WrappedTask runTaskTimerForEntity(Plugin plugin, Player player,
                                              Runnable task,
                                              long delayTicks, long periodTicks) {
        BukkitRunnable runnable = new BukkitRunnable() {
            @Override
            public void run() {
                if (!player.isOnline()) {
                    cancel();
                    return;
                }
                task.run();
            }
        };
        return new BukkitWrappedTask(runnable.runTaskTimer(plugin, delayTicks, periodTicks));
    }

    @Override
    public void runTaskForEntity(Plugin plugin, Player player, Runnable task) {
        new BukkitRunnable() {
            @Override
            public void run() {
                if (player.isOnline()) {
                    task.run();
                }
            }
        }.runTask(plugin);
    }

    @Override
    public WrappedTask runTaskTimerGlobal(Plugin plugin, Runnable task,
                                          long delayTicks, long periodTicks) {
        BukkitRunnable runnable = new BukkitRunnable() {
            @Override
            public void run() {
                task.run();
            }
        };
        return new BukkitWrappedTask(runnable.runTaskTimer(plugin, delayTicks, periodTicks));
    }
}
