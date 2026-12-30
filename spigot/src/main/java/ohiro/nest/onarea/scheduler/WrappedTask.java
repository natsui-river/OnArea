package ohiro.nest.onarea.scheduler;

/**
 * Spigot の BukkitTask と Folia の ScheduledTask を統一するインターフェース。
 */
public interface WrappedTask {
    void cancel();
    boolean isCancelled();
}
