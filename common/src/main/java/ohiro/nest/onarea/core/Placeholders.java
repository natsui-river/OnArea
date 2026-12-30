package ohiro.nest.onarea.core;

import java.util.Locale;
import java.util.UUID;
import java.util.function.UnaryOperator;

/**
 * %onarea_...% の提供。
 *
 * in / id / name / point / name_&lt;エリアID&gt; / players_&lt;エリアID&gt;
 * 該当がない場合は空文字を返す。
 */
public class Placeholders<A extends AreaData, P extends PointData> {

    private final AreaService<A, P> service;
    private final AreaTracker<A> tracker;
    private final UnaryOperator<String> colorize;

    public Placeholders(AreaService<A, P> service, AreaTracker<A> tracker, UnaryOperator<String> colorize) {
        this.service = service;
        this.tracker = tracker;
        this.colorize = colorize;
    }

    public String resolve(UUID player, String params, UnaryOperator<String> nameResolver) {
        String key = params.toLowerCase(Locale.ROOT);

        if (key.startsWith("name_")) {
            return name(service.areas().get(params.substring(5)), nameResolver);
        }
        if (key.startsWith("players_")) {
            return String.valueOf(tracker.countPlayers(params.substring(8)));
        }

        A current = player == null ? null : tracker.getCurrent(player);
        // ポイントの紐づけ変更も反映されるように、最新のエリア情報を引き直す
        A area = current == null ? null : service.areas().get(current.getId());

        switch (key) {
            case "in":
                return area == null ? "no" : "yes";
            case "id":
                return area == null ? "" : area.getId();
            case "name":
                return name(area, nameResolver);
            case "point":
                if (area == null || area.getPointIds().isEmpty()) return "";
                P point = service.points().get(area.getPointIds().get(0));
                return point == null ? "" : colorize.apply(point.getDisplayName());
            default:
                return null; // 未知のプレースホルダーは置き換えない
        }
    }

    private String name(A area, UnaryOperator<String> nameResolver) {
        return area == null ? "" : colorize.apply(nameResolver.apply(area.getDisplayName()));
    }
}
