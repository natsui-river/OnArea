package ohiro.nest.onarea.platform;

public interface Scheduler {
    void runFor(PlayerActor player, Runnable task);
    Task repeatFor(PlayerActor player, Runnable task, long delayTicks, long periodTicks);
    Task repeatGlobal(Runnable task, long delayTicks, long periodTicks);
}
