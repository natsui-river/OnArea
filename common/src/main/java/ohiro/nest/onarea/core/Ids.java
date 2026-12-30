package ohiro.nest.onarea.core;

import java.util.ArrayList;
import java.util.List;

/** エリアとポイントの ID の扱い */
public final class Ids {

    private Ids() {}

    /** "." は YAML の階層区切りになるため使えない */
    public static boolean isValid(String id) {
        return id != null && !id.isEmpty() && id.indexOf('.') < 0 && id.indexOf(' ') < 0;
    }

    /** ポイントを紐づけた後のリスト。asDefault なら先頭に置く */
    public static List<String> link(List<String> current, String pointId, boolean asDefault) {
        String id = pointId.toLowerCase();
        List<String> ids = new ArrayList<>(current);
        if (asDefault) {
            ids.remove(id);
            ids.add(0, id);
        } else if (!ids.contains(id)) {
            ids.add(id);
        }
        return ids;
    }
}
