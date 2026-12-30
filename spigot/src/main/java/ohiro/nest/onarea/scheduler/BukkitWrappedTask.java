package ohiro.nest.onarea.scheduler;

import org.bukkit.scheduler.BukkitTask;

/** Spigot / Paper（非Folia）用の WrappedTask 実装。 */
public class BukkitWrappedTask implements WrappedTask {

    private final BukkitTask task;

    public BukkitWrappedTask(BukkitTask task) {
        this.task = task;
    }

    @Override
    public void cancel() {
        task.cancel();
    }

    @Override
    public boolean isCancelled() {
        return task.isCancelled();
    }
}
