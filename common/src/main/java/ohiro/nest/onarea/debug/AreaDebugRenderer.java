package ohiro.nest.onarea.debug;

import ohiro.nest.onarea.core.AreaData;
import ohiro.nest.onarea.core.AreaOutline;
import ohiro.nest.onarea.core.AreaRepository;
import ohiro.nest.onarea.platform.PlayerActor;
import ohiro.nest.onarea.platform.Scheduler;
import ohiro.nest.onarea.platform.ServerView;
import ohiro.nest.onarea.platform.Task;

import java.util.Collection;

/** 定義済みエリアの枠線をパーティクルで描画するデバッグレンダラー。 */
public class AreaDebugRenderer {

    public interface Particles {
        void spawn(PlayerActor player, double x, double y, double z);
    }

    /** パーティクルを打つ間隔（ブロック単位）。小さいほど密になる */
    private static final double STEP = 0.25;

    /** 再描画の間隔（tick）。20tick = 1秒。パーティクルの寿命は約1秒なので1秒ごとに送信 */
    private static final long RENDER_INTERVAL_TICKS = 20L;

    private final AreaRepository<? extends AreaData> areas;
    private final DebugModeManager modes;
    private final ServerView server;
    private final Scheduler scheduler;
    private final Particles particles;

    private Task renderTask;

    public AreaDebugRenderer(AreaRepository<? extends AreaData> areas, DebugModeManager modes,
                             ServerView server, Scheduler scheduler, Particles particles) {
        this.areas = areas;
        this.modes = modes;
        this.server = server;
        this.scheduler = scheduler;
        this.particles = particles;
    }

    public void start() {
        if (renderTask != null) return;
        renderTask = scheduler.repeatGlobal(this::renderAll, 0L, RENDER_INTERVAL_TICKS);
    }

    public void stop() {
        if (renderTask != null) {
            renderTask.cancel();
            renderTask = null;
        }
    }

    /**
     * オンラインの全デバッグ対象プレイヤーに対してエリア枠線を描画する。
     * このメソッドはメインスレッドから呼ばれることを前提とする。
     */
    private void renderAll() {
        Collection<? extends AreaData> all = areas.all();
        if (all.isEmpty()) return;

        for (PlayerActor player : server.onlinePlayers()) {
            if (!modes.isEnabled(player.uuid())) continue;

            String world = server.position(player).world;
            for (AreaData area : all) {
                if (!world.equals(area.getWorldName())) continue;
                AreaOutline.forEach(area, STEP, (x, y, z) -> particles.spawn(player, x, y, z));
            }
        }
    }
}
