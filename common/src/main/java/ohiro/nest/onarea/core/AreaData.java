package ohiro.nest.onarea.core;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** ローダーに依存しないエリアの情報。不変オブジェクト。 */
public abstract class AreaData {
    private final String id;
    private final String displayName;
    private final String worldName;
    private final int minX, minY, minZ;
    private final int maxX, maxY, maxZ;
    /** 紐づくポイントID（小文字）。先頭が既定 */
    private final List<String> pointIds;
    /** false ならエリア名をアクションバーに送らない */
    private final boolean actionBarEnabled;

    protected AreaData(String id, String displayName, String worldName, int minX, int minY, int minZ,
                       int maxX, int maxY, int maxZ, List<String> pointIds, boolean actionBarEnabled) {
        this.id = id;
        this.displayName = displayName;
        this.worldName = worldName;
        this.minX = minX;
        this.minY = minY;
        this.minZ = minZ;
        this.maxX = maxX;
        this.maxY = maxY;
        this.maxZ = maxZ;
        this.pointIds = Collections.unmodifiableList(new ArrayList<>(pointIds));
        this.actionBarEnabled = actionBarEnabled;
    }

    public boolean isActionBarEnabled() { return actionBarEnabled; }
    public String getId() { return id; }
    public String getDisplayName() { return displayName; }
    public String getWorldName() { return worldName; }
    public List<String> getPointIds() { return pointIds; }

    public int getMinX() { return minX; }
    public int getMinY() { return minY; }
    public int getMinZ() { return minZ; }
    public int getMaxX() { return maxX; }
    public int getMaxY() { return maxY; }
    public int getMaxZ() { return maxZ; }

    /** ブロック数 */
    public long getVolume() {
        return (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
    }

    public boolean contains(String world, int x, int y, int z) {
        return worldName != null && worldName.equals(world)
                && x >= minX && x <= maxX
                && y >= minY && y <= maxY
                && z >= minZ && z <= maxZ;
    }

    /** 指定位置を含むエリア。狭い順（同じ大きさならID順） */
    public static <A extends AreaData> List<A> at(Collection<A> areas, String world, int x, int y, int z) {
        List<A> result = new ArrayList<>();
        for (A area : areas) {
            if (area.contains(world, x, y, z)) result.add(area);
        }
        result.sort(Comparator.<A>comparingLong(a -> a.getVolume()).thenComparing(a -> a.getId()));
        return result;
    }
}
