package ohiro.nest.onarea.core;

import ohiro.nest.onarea.platform.ConfigFile;
import ohiro.nest.onarea.platform.Platform;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class AreaRepository<A extends AreaData> {

    private final Platform platform;
    private final AreaStore.Factory<A> factory;
    private final Map<String, A> areas = new ConcurrentHashMap<>();
    private final File file;
    private ConfigFile config;

    public AreaRepository(Platform platform, AreaStore.Factory<A> factory) {
        this.platform = platform;
        this.factory = factory;
        this.file = new File(platform.dataFolder(), "areas.yml");
    }

    public synchronized void load() {
        areas.clear();
        if (!file.exists()) {
            platform.dataFolder().mkdirs();
            try {
                file.createNewFile();
            } catch (IOException e) {
                platform.logger().severe("areas.yml の作成に失敗しました。");
                return;
            }
        }

        config = platform.loadYaml(file);
        for (A area : AreaStore.read(config, factory)) {
            areas.put(area.getId().toLowerCase(), area);
        }
    }

    public synchronized void save() {
        if (config == null) config = platform.newYaml();
        AreaStore.write(config, areas.values());
        try {
            config.save(file);
        } catch (IOException e) {
            platform.logger().severe("areas.yml の保存に失敗しました。");
        }
    }

    public synchronized void reload() {
        ConfigFile latest = platform.loadYaml(file);
        Map<String, A> next = new java.util.HashMap<>();
        for (A value : AreaStore.read(latest, factory)) next.put(value.getId().toLowerCase(), value);
        this.config = latest;
        areas.keySet().retainAll(next.keySet());
        areas.putAll(next);
    }

    public void put(A area) {
        areas.put(area.getId().toLowerCase(), area);
        save();
    }

    public void remove(String id) {
        areas.remove(id.toLowerCase());
        save();
    }

    public A get(String id) {
        return areas.get(id.toLowerCase());
    }

    public Collection<A> all() {
        return areas.values();
    }

    /** 指定位置を含むエリア。狭い順（同じ大きさならID順） */
    public List<A> at(String world, int x, int y, int z) {
        return AreaData.at(areas.values(), world, x, y, z);
    }
}
