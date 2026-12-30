package ohiro.nest.onarea.scheduler;

/**
 * Folia 用の WrappedTask 実装。
 *
 * io.papermc.paper.threadedregions.scheduler.ScheduledTask を
 * Object 型で保持し、リフレクション経由で cancel()/isCancelled() を呼ぶ。
 */
public class FoliaWrappedTask implements WrappedTask {

    // io.papermc.paper.threadedregions.scheduler.ScheduledTask
    private final Object scheduledTask;

    public FoliaWrappedTask(Object scheduledTask) {
        this.scheduledTask = scheduledTask;
    }

    @Override
    public void cancel() {
        try {
            scheduledTask.getClass()
                    .getMethod("cancel")
                    .invoke(scheduledTask);
        } catch (Exception e) {
            // キャンセル失敗は致命的ではないため無視
        }
    }

    @Override
    public boolean isCancelled() {
        try {
            // ScheduledTask#getExecutionState() → ExecutionState.CANCELLED
            Object state = scheduledTask.getClass()
                    .getMethod("getExecutionState")
                    .invoke(scheduledTask);
            return state.toString().equals("CANCELLED");
        } catch (Exception e) {
            return false;
        }
    }
}
