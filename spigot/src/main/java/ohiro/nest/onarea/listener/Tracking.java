package ohiro.nest.onarea.listener;

import ohiro.nest.onarea.area.Area;
import ohiro.nest.onarea.core.AreaTracker;
import ohiro.nest.onarea.platform.BukkitActor;
import org.bukkit.Location;
import org.bukkit.entity.Player;

public final class Tracking {

    private Tracking() {}

    public static void update(AreaTracker<Area> tracker, Player player, Location loc) {
        tracker.update(BukkitActor.of(player),
                loc.getWorld() == null ? null : loc.getWorld().getName(),
                loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
    }
}
