package ohiro.nest.onarea.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class AreaService<A extends AreaData, P extends PointData> {

    private final AreaRepository<A> areas;
    private final PointRepository<P> points;
    private final AreaStore.Factory<A> areaFactory;
    private final PointStore.Factory<P> pointFactory;
    private final Runnable onAreasChanged;

    public AreaService(AreaRepository<A> areas, PointRepository<P> points,
                       AreaStore.Factory<A> areaFactory, PointStore.Factory<P> pointFactory,
                       Runnable onAreasChanged) {
        this.areas = areas;
        this.points = points;
        this.areaFactory = areaFactory;
        this.pointFactory = pointFactory;
        this.onAreasChanged = onAreasChanged;
    }

    public AreaRepository<A> areas() { return areas; }
    public PointRepository<P> points() { return points; }

    public synchronized boolean createArea(String areaId, String displayName, String world,
                                           int x1, int y1, int z1, int x2, int y2, int z2) {
        if (!Ids.isValid(areaId) || areas.get(areaId) != null || displayName == null) return false;
        areas.put(areaFactory.create(areaId, displayName, world,
                Math.min(x1, x2), Math.min(y1, y2), Math.min(z1, z2),
                Math.max(x1, x2), Math.max(y1, y2), Math.max(z1, z2),
                Collections.<String>emptyList(), true));
        onAreasChanged.run();
        return true;
    }

    public synchronized boolean setDisplayName(String areaId, String displayName) {
        A area = areas.get(areaId);
        if (area == null || displayName == null) return false;
        areas.put(copy(area, displayName, area.getPointIds(), area.isActionBarEnabled()));
        onAreasChanged.run();
        return true;
    }

    public synchronized boolean setActionBar(String areaId, boolean enabled) {
        A area = areas.get(areaId);
        if (area == null) return false;
        areas.put(copy(area, area.getDisplayName(), area.getPointIds(), enabled));
        onAreasChanged.run();
        return true;
    }

    public synchronized boolean deleteArea(String areaId) {
        if (areas.get(areaId) == null) return false;
        areas.remove(areaId);
        onAreasChanged.run();
        return true;
    }

    public synchronized boolean setPoint(String pointId, String displayName, Position pos) {
        if (!Ids.isValid(pointId) || pos.world == null) return false;
        points.put(pointFactory.create(pointId, displayName == null ? pointId : displayName,
                pos.world, pos.x, pos.y, pos.z, pos.yaw, pos.pitch));
        return true;
    }

    public synchronized boolean deletePoint(String pointId) {
        if (points.get(pointId) == null) return false;
        points.remove(pointId);
        for (A area : new ArrayList<>(areas.all())) {
            unlinkPoint(area.getId(), pointId);
        }
        return true;
    }

    public synchronized boolean linkPoint(String areaId, String pointId, boolean asDefault) {
        A area = areas.get(areaId);
        if (area == null || points.get(pointId) == null) return false;
        areas.put(copy(area, area.getDisplayName(),
                Ids.link(area.getPointIds(), pointId, asDefault), area.isActionBarEnabled()));
        return true;
    }

    public synchronized boolean unlinkPoint(String areaId, String pointId) {
        A area = areas.get(areaId);
        if (area == null) return false;
        List<String> ids = new ArrayList<>(area.getPointIds());
        if (!ids.remove(pointId.toLowerCase())) return false;
        areas.put(copy(area, area.getDisplayName(), ids, area.isActionBarEnabled()));
        return true;
    }

    private A copy(A a, String displayName, List<String> pointIds, boolean actionBar) {
        return areaFactory.create(a.getId(), displayName, a.getWorldName(),
                a.getMinX(), a.getMinY(), a.getMinZ(), a.getMaxX(), a.getMaxY(), a.getMaxZ(),
                pointIds, actionBar);
    }
}
