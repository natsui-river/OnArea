package ohiro.nest.onarea.listener;

import ohiro.nest.onarea.area.Area;
import ohiro.nest.onarea.core.AreaTracker;
import ohiro.nest.onarea.debug.DebugModeManager;
import ohiro.nest.onarea.platform.BukkitActor;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.vehicle.VehicleMoveEvent;

public class PlayerMoveListener implements Listener {

    private final AreaTracker<Area> tracker;
    private final DebugModeManager debugModes;

    public PlayerMoveListener(AreaTracker<Area> tracker, DebugModeManager debugModes) {
        this.tracker = tracker;
        this.debugModes = debugModes;
    }

    // 他プラグインがキャンセルした移動は判定しないよう、MONITOR で受ける
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerMove(PlayerMoveEvent event) {
        if (sameBlock(event.getFrom(), event.getTo())) return;
        Tracking.update(tracker, event.getPlayer(), event.getTo());
    }

    // PlayerTeleportEvent は PlayerMoveEvent のハンドラには届かないので別に受ける
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerTeleport(PlayerTeleportEvent event) {
        if (event.getTo() != null) {
            Tracking.update(tracker, event.getPlayer(), event.getTo());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        Tracking.update(tracker, event.getPlayer(), event.getPlayer().getLocation());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerRespawn(PlayerRespawnEvent event) {
        Tracking.update(tracker, event.getPlayer(), event.getRespawnLocation());
    }

    // 乗り物に乗っている間は PlayerMoveEvent が呼ばれない
    @EventHandler(priority = EventPriority.MONITOR)
    public void onVehicleMove(VehicleMoveEvent event) {
        if (sameBlock(event.getFrom(), event.getTo())) return;
        for (Entity passenger : event.getVehicle().getPassengers()) {
            if (passenger instanceof Player) {
                Tracking.update(tracker, (Player) passenger, event.getTo());
            }
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player quitting = event.getPlayer();
        tracker.quit(BukkitActor.of(quitting));
        debugModes.remove(quitting.getUniqueId());
    }

    private static boolean sameBlock(Location a, Location b) {
        return a.getBlockX() == b.getBlockX()
                && a.getBlockY() == b.getBlockY()
                && a.getBlockZ() == b.getBlockZ();
    }
}
