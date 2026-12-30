package ohiro.nest.onarea.core;

/** ローダーに依存しないポイントの情報。不変オブジェクト。 */
public abstract class PointData {
    private final String id;
    private final String displayName;
    private final String worldName;
    private final double x, y, z;
    private final float yaw, pitch;

    protected PointData(String id, String displayName, String worldName,
                        double x, double y, double z, float yaw, float pitch) {
        this.id = id;
        this.displayName = displayName;
        this.worldName = worldName;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
    }

    public String getId() { return id; }
    public String getDisplayName() { return displayName; }
    public String getWorldName() { return worldName; }
    public double getX() { return x; }
    public double getY() { return y; }
    public double getZ() { return z; }
    public float getYaw() { return yaw; }
    public float getPitch() { return pitch; }
}
