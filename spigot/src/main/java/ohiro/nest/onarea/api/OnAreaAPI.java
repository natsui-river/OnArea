package ohiro.nest.onarea.api;

import ohiro.nest.onarea.area.Area;
import ohiro.nest.onarea.point.Point;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * 他プラグイン向けの公開 API。ServicesManager から取得する。
 * ID は大文字・小文字を区別しない。作成・変更・削除はファイルに保存される。
 */
public interface OnAreaAPI {

    Collection<Area> getAreas();

    /** 存在しなければ null */
    Area getArea(String areaId);

    /** 指定位置を含むエリア。狭い順 */
    List<Area> getAreasAt(Location location);

    /** プレイヤーが今いるエリア（重なる場合は最も狭いもの）。なければ null */
    Area getCurrentArea(Player player);

    /** @return ID が不正か使用中、または2点のワールドが違う場合 false */
    boolean createArea(String areaId, String displayName, Location corner1, Location corner2);

    boolean setAreaDisplayName(String areaId, String displayName);

    boolean deleteArea(String areaId);

    /** false にすると、そのエリア名をアクションバーに送らない */
    boolean setAreaActionBar(String areaId, boolean enabled);

    Collection<Point> getPoints();

    /** 存在しなければ null */
    Point getPoint(String pointId);

    /** 作成または上書き。向き（yaw / pitch）も保存する。@return ID が不正なら false */
    boolean setPoint(String pointId, String displayName, Location location);

    /** エリアとの紐づけも外れる */
    boolean deletePoint(String pointId);

    /** @param asDefault true なら既定（エリアのテレポート先）にする */
    boolean linkPoint(String areaId, String pointId, boolean asDefault);

    boolean unlinkPoint(String areaId, String pointId);

    /** エリアの既定ポイントへ移動する。ポイントがないなど移動できなければ false で完了する */
    CompletableFuture<Boolean> teleportToArea(Player player, String areaId);

    CompletableFuture<Boolean> teleportToPoint(Player player, String pointId);
}
