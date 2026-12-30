package ohiro.nest.onarea.point;

import ohiro.nest.onarea.core.PointData;
import org.bukkit.Location;
import org.bukkit.World;

/** 登録座標（不変） */
public class Point extends PointData {

    public Point(String id, String displayName, String worldName,
                 double x, double y, double z, float yaw, float pitch) {
        super(id, displayName, worldName, x, y, z, yaw, pitch);
    }

    /** ワールドが読み込まれていなければ world が null になるので、呼び出し側で解決して渡す */
    public Location toLocation(World world) {
        return new Location(world, getX(), getY(), getZ(), getYaw(), getPitch());
    }
}
