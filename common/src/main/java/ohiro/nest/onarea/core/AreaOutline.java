package ohiro.nest.onarea.core;

/** エリアの枠線（直方体の12辺）上の点を列挙する。 */
public final class AreaOutline {

    public interface PointConsumer {
        void accept(double x, double y, double z);
    }

    private AreaOutline() {}

    public static void forEach(AreaData area, double step, PointConsumer out) {
        double x0 = area.getMinX();
        double y0 = area.getMinY();
        double z0 = area.getMinZ();
        double x1 = area.getMaxX() + 1.0; // ブロックの「外側」に枠を合わせる
        double y1 = area.getMaxY() + 1.0;
        double z1 = area.getMaxZ() + 1.0;

        for (double y : new double[]{y0, y1}) {
            edge(x0, y, z0, x1, y, z0, step, out);
            edge(x0, y, z1, x1, y, z1, step, out);
            edge(x0, y, z0, x0, y, z1, step, out);
            edge(x1, y, z0, x1, y, z1, step, out);
        }
        edge(x0, y0, z0, x0, y1, z0, step, out);
        edge(x1, y0, z0, x1, y1, z0, step, out);
        edge(x0, y0, z1, x0, y1, z1, step, out);
        edge(x1, y0, z1, x1, y1, z1, step, out);
    }

    private static void edge(double x0, double y0, double z0, double x1, double y1, double z1,
                             double step, PointConsumer out) {
        double dx = x1 - x0;
        double dy = y1 - y0;
        double dz = z1 - z0;
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length == 0) return;

        int steps = (int) Math.ceil(length / step);
        for (int i = 0; i <= steps; i++) {
            if (i == steps) {
                out.accept(x1, y1, z1);
            } else {
                out.accept(x0 + dx / length * step * i, y0 + dy / length * step * i, z0 + dz / length * step * i);
            }
        }
    }
}
