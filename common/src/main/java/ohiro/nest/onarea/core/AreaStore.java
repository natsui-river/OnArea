package ohiro.nest.onarea.core;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** areas.yml の形式 */
public final class AreaStore {

    public interface Factory<A> {
        A create(String id, String displayName, String worldName, int minX, int minY, int minZ,
                 int maxX, int maxY, int maxZ, List<String> pointIds, boolean actionBarEnabled);
    }

    private AreaStore() {}

    public static <A> List<A> read(ConfigNode config, Factory<A> factory) {
        List<A> result = new ArrayList<>();
        for (String id : config.childKeys("areas")) {
            String path = "areas." + id + ".";
            result.add(factory.create(id,
                    config.getString(path + "displayName"),
                    config.getString(path + "worldName"),
                    config.getInt(path + "minX", 0),
                    config.getInt(path + "minY", 0),
                    config.getInt(path + "minZ", 0),
                    config.getInt(path + "maxX", 0),
                    config.getInt(path + "maxY", 0),
                    config.getInt(path + "maxZ", 0),
                    config.getStringList(path + "points"),
                    config.getBoolean(path + "actionBar", true)));
        }
        return result;
    }

    public static void write(ConfigNode config, Collection<? extends AreaData> areas) {
        config.set("areas", null);
        for (AreaData area : areas) {
            String path = "areas." + area.getId() + ".";
            config.set(path + "displayName", area.getDisplayName());
            config.set(path + "worldName", area.getWorldName());
            config.set(path + "minX", area.getMinX());
            config.set(path + "minY", area.getMinY());
            config.set(path + "minZ", area.getMinZ());
            config.set(path + "maxX", area.getMaxX());
            config.set(path + "maxY", area.getMaxY());
            config.set(path + "maxZ", area.getMaxZ());
            config.set(path + "points", area.getPointIds());
            if (!area.isActionBarEnabled()) {
                config.set(path + "actionBar", false);
            }
        }
    }
}
