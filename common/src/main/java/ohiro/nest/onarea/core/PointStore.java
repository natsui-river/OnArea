package ohiro.nest.onarea.core;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** points.yml の形式 */
public final class PointStore {

    public interface Factory<P> {
        P create(String id, String displayName, String worldName,
                 double x, double y, double z, float yaw, float pitch);
    }

    private PointStore() {}

    public static <P> List<P> read(ConfigNode config, Factory<P> factory) {
        List<P> result = new ArrayList<>();
        for (String id : config.childKeys("points")) {
            String path = "points." + id + ".";
            result.add(factory.create(id,
                    config.getString(path + "displayName"),
                    config.getString(path + "worldName"),
                    config.getDouble(path + "x"),
                    config.getDouble(path + "y"),
                    config.getDouble(path + "z"),
                    (float) config.getDouble(path + "yaw"),
                    (float) config.getDouble(path + "pitch")));
        }
        return result;
    }

    public static void write(ConfigNode config, Collection<? extends PointData> points) {
        for (PointData point : points) {
            String path = "points." + point.getId() + ".";
            config.set(path + "displayName", point.getDisplayName());
            config.set(path + "worldName", point.getWorldName());
            config.set(path + "x", point.getX());
            config.set(path + "y", point.getY());
            config.set(path + "z", point.getZ());
            config.set(path + "yaw", point.getYaw());
            config.set(path + "pitch", point.getPitch());
        }
    }
}
