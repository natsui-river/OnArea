package ohiro.nest.onarea.core;

import ohiro.nest.onarea.platform.ConfigFile;
import ohiro.nest.onarea.platform.Platform;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class PointRepository<P extends PointData> {

    private final Platform platform;
    private final PointStore.Factory<P> factory;
    private final File file;
    private final Map<String, P> points = new ConcurrentHashMap<>();

    public PointRepository(Platform platform, PointStore.Factory<P> factory) {
        this.platform = platform;
        this.factory = factory;
        this.file = new File(platform.dataFolder(), "points.yml");
    }

    public synchronized void load() {
        points.clear();
        if (!file.exists()) return;
        for (P point : PointStore.read(platform.loadYaml(file), factory)) {
            points.put(point.getId().toLowerCase(), point);
        }
    }

    private synchronized void save() {
        ConfigFile config = platform.newYaml();
        PointStore.write(config, points.values());
        try {
            config.save(file);
        } catch (IOException e) {
            platform.logger().severe("points.yml の保存に失敗しました。");
        }
    }

    public synchronized void reload() {
        ConfigFile latest = platform.loadYaml(file);
        Map<String, P> next = new java.util.HashMap<>();
        for (P value : PointStore.read(latest, factory)) next.put(value.getId().toLowerCase(), value);
        points.keySet().retainAll(next.keySet());
        points.putAll(next);
    }

    public void put(P point) {
        points.put(point.getId().toLowerCase(), point);
        save();
    }

    public void remove(String id) {
        points.remove(id.toLowerCase());
        save();
    }

    public P get(String id) {
        return points.get(id.toLowerCase());
    }

    public Collection<P> all() {
        return points.values();
    }
}
