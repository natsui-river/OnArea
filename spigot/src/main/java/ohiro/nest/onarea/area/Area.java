package ohiro.nest.onarea.area;

import ohiro.nest.onarea.core.AreaData;
import org.bukkit.Location;

import java.util.List;

/** 登録エリア。不変オブジェクトなので、変更時は作り直して差し替える。 */
public class Area extends AreaData {

    public Area(String id, String displayName, String worldName, int minX, int minY, int minZ,
                int maxX, int maxY, int maxZ, List<String> pointIds) {
        this(id, displayName, worldName, minX, minY, minZ, maxX, maxY, maxZ, pointIds, true);
    }

    public Area(String id, String displayName, String worldName, int minX, int minY, int minZ,
                int maxX, int maxY, int maxZ, List<String> pointIds, boolean actionBarEnabled) {
        super(id, displayName, worldName, minX, minY, minZ, maxX, maxY, maxZ, pointIds, actionBarEnabled);
    }

    public Area withDisplayName(String newName) {
        return new Area(getId(), newName, getWorldName(), getMinX(), getMinY(), getMinZ(),
                getMaxX(), getMaxY(), getMaxZ(), getPointIds(), isActionBarEnabled());
    }

    public Area withPointIds(List<String> newPointIds) {
        return new Area(getId(), getDisplayName(), getWorldName(), getMinX(), getMinY(), getMinZ(),
                getMaxX(), getMaxY(), getMaxZ(), newPointIds, isActionBarEnabled());
    }

    public Area withActionBar(boolean enabled) {
        return new Area(getId(), getDisplayName(), getWorldName(), getMinX(), getMinY(), getMinZ(),
                getMaxX(), getMaxY(), getMaxZ(), getPointIds(), enabled);
    }

    public boolean contains(Location loc) {
        return loc.getWorld() != null && contains(loc.getWorld().getName(),
                loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
    }
}
