package ohiro.nest.onarea.scheduler;

import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * スケジューリング操作を Spigot / Folia 双方で統一するインターフェース。
 */
public interface SchedulerWrapper {

    /**
     * プレイヤーのエンティティに紐づいた周期タスクを開始する。
     *
     * @param plugin       プラグインインスタンス
     * @param player       対象プレイヤー
     * @param task         実行するタスク（プレイヤーが無効なら cancel を呼ぶ責務はラッパー側が持つ）
     * @param delayTicks   初回実行までの遅延（tick）
     * @param periodTicks  繰り返し間隔（tick）
     * @return WrappedTask キャンセルに使用する
     */
    WrappedTask runTaskTimerForEntity(Plugin plugin, Player player,
                                      Runnable task,
                                      long delayTicks, long periodTicks);

    /**
     * プレイヤーのエンティティに紐づいたタスクを即時1回実行する。
     * （エリア退出時の強制クリアなど、1回限りの処理に使用）
     *
     * @param plugin  プラグインインスタンス
     * @param player  対象プレイヤー
     * @param task    実行するタスク
     */
    void runTaskForEntity(Plugin plugin, Player player, Runnable task);

    /**
     * グローバルな周期タスクを開始する。
     * エンティティに紐づかないサーバーワイドな処理（デバッグ描画など）に使用する。
     * Spigot では BukkitScheduler、Folia では GlobalRegionScheduler を使用する。
     *
     * @param plugin       プラグインインスタンス
     * @param task         実行するタスク
     * @param delayTicks   初回実行までの遅延（tick）
     * @param periodTicks  繰り返し間隔（tick）
     * @return WrappedTask キャンセルに使用する
     */
    WrappedTask runTaskTimerGlobal(Plugin plugin, Runnable task,
                                   long delayTicks, long periodTicks);
}
