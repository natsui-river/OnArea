package ohiro.nest.onarea.platform;

import ohiro.nest.onarea.scheduler.SchedulerWrapper;
import ohiro.nest.onarea.scheduler.WrappedTask;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

public class BukkitSchedulerAdapter implements Scheduler {

    private final Plugin plugin;
    private final SchedulerWrapper scheduler;

    public BukkitSchedulerAdapter(Plugin plugin, SchedulerWrapper scheduler) {
        this.plugin = plugin;
        this.scheduler = scheduler;
    }

    @Override
    public void runFor(PlayerActor player, Runnable task) {
        scheduler.runTaskForEntity(plugin, handle(player), task);
    }

    @Override
    public Task repeatFor(PlayerActor player, Runnable task, long delayTicks, long periodTicks) {
        return wrap(scheduler.runTaskTimerForEntity(plugin, handle(player), task, delayTicks, periodTicks));
    }

    // Spigot では BukkitScheduler、Folia では GlobalRegionScheduler を使用する。
    // Bukkit.getScheduler().runTaskTimer() は Folia で UnsupportedOperationException を投げるため
    // SchedulerWrapper 経由で呼び出す。
    @Override
    public Task repeatGlobal(Runnable task, long delayTicks, long periodTicks) {
        return wrap(scheduler.runTaskTimerGlobal(plugin, task, delayTicks, periodTicks));
    }

    private static Player handle(PlayerActor player) {
        return ((BukkitActor.BukkitPlayer) player).handle();
    }

    private static Task wrap(WrappedTask task) {
        return task::cancel;
    }
}
