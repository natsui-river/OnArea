package ohiro.nest.onarea;

import ohiro.nest.onarea.api.OnAreaAPI;
import ohiro.nest.onarea.area.Area;
import ohiro.nest.onarea.core.AreaService;
import ohiro.nest.onarea.core.AreaTracker;
import ohiro.nest.onarea.core.Position;
import ohiro.nest.onarea.listener.Tracking;
import ohiro.nest.onarea.point.Point;
import ohiro.nest.onarea.scheduler.SchedulerWrapper;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** API の実装。 */
public class OnAreaService implements OnAreaAPI {

    private final Plugin plugin;
    private final AreaService<Area, Point> service;
    private final AreaTracker<Area> tracker;
    private final SchedulerWrapper scheduler;
    private final boolean folia;

    public OnAreaService(Plugin plugin, AreaService<Area, Point> service,
                         AreaTracker<Area> tracker, SchedulerWrapper scheduler, boolean folia) {
        this.plugin = plugin;
        this.service = service;
        this.tracker = tracker;
        this.scheduler = scheduler;
        this.folia = folia;
    }

    @Override
    public Collection<Area> getAreas() {
        return Collections.unmodifiableCollection(service.areas().all());
    }

    @Override
    public Area getArea(String areaId) {
        return service.areas().get(areaId);
    }

    @Override
    public List<Area> getAreasAt(Location location) {
        if (location.getWorld() == null) return new ArrayList<>();
        return service.areas().at(location.getWorld().getName(),
                location.getBlockX(), location.getBlockY(), location.getBlockZ());
    }

    @Override
    public Area getCurrentArea(Player player) {
        return tracker.getCurrent(player.getUniqueId());
    }

    @Override
    public boolean createArea(String areaId, String displayName, Location a, Location b) {
        if (a.getWorld() == null || !a.getWorld().equals(b.getWorld())) return false;
        return service.createArea(areaId, displayName, a.getWorld().getName(),
                a.getBlockX(), a.getBlockY(), a.getBlockZ(),
                b.getBlockX(), b.getBlockY(), b.getBlockZ());
    }

    @Override
    public boolean setAreaDisplayName(String areaId, String displayName) {
        return service.setDisplayName(areaId, displayName);
    }

    @Override
    public boolean setAreaActionBar(String areaId, boolean enabled) {
        return service.setActionBar(areaId, enabled);
    }

    @Override
    public boolean deleteArea(String areaId) {
        return service.deleteArea(areaId);
    }

    @Override
    public Collection<Point> getPoints() {
        return Collections.unmodifiableCollection(service.points().all());
    }

    @Override
    public Point getPoint(String pointId) {
        return service.points().get(pointId);
    }

    @Override
    public boolean setPoint(String pointId, String displayName, Location loc) {
        if (loc.getWorld() == null) return false;
        return service.setPoint(pointId, displayName, new Position(loc.getWorld().getName(),
                loc.getX(), loc.getY(), loc.getZ(), loc.getYaw(), loc.getPitch()));
    }

    @Override
    public boolean deletePoint(String pointId) {
        return service.deletePoint(pointId);
    }

    @Override
    public boolean linkPoint(String areaId, String pointId, boolean asDefault) {
        return service.linkPoint(areaId, pointId, asDefault);
    }

    @Override
    public boolean unlinkPoint(String areaId, String pointId) {
        return service.unlinkPoint(areaId, pointId);
    }

    @Override
    public CompletableFuture<Boolean> teleportToArea(Player player, String areaId) {
        Area area = service.areas().get(areaId);
        if (area == null || area.getPointIds().isEmpty()) {
            return CompletableFuture.completedFuture(false);
        }
        return teleportToPoint(player, area.getPointIds().get(0));
    }

    @Override
    public CompletableFuture<Boolean> teleportToPoint(Player player, String pointId) {
        Point point = service.points().get(pointId);
        World world = point == null ? null : plugin.getServer().getWorld(point.getWorldName());
        if (world == null || !player.isOnline()) {
            return CompletableFuture.completedFuture(false);
        }
        Location destination = point.toLocation(world);

        if (!folia) {
            // Spigot / Paper ではメインスレッドから呼ぶこと
            return CompletableFuture.completedFuture(player.teleport(destination));
        }

        CompletableFuture<Boolean> result = new CompletableFuture<>();
        scheduler.runTaskForEntity(plugin, player, () -> {
            try {
                Object future = player.getClass().getMethod("teleportAsync", Location.class)
                        .invoke(player, destination);
                ((CompletableFuture<?>) future).whenComplete((ok, error) -> {
                    boolean success = error == null && Boolean.TRUE.equals(ok);
                    if (success) {
                        // Folia ではテレポートイベントに頼れないので、ここでも判定する
                        scheduler.runTaskForEntity(plugin, player,
                                () -> Tracking.update(tracker, player, player.getLocation()));
                    }
                    result.complete(success);
                });
            } catch (Exception e) {
                plugin.getLogger().warning("teleportAsync の呼び出しに失敗しました: " + e);
                result.complete(false);
            }
        });
        return result;
    }
}
