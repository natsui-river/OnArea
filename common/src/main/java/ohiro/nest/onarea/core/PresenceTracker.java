package ohiro.nest.onarea.core;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** 誰がどのエリアにいて、何を表示中かを覚え、変化を返す。表示やイベントは呼び出し側が行う。 */
public class PresenceTracker<A extends AreaData> {

    public enum Display { UNCHANGED, SHOW, HIDE }

    /** 出たエリアと入ったエリア。どちらかは null のことがある */
    public static final class Move<A> {
        public final A left;
        public final A entered;

        private Move(A left, A entered) {
            this.left = left;
            this.entered = entered;
        }
    }

    private final Map<UUID, A> current = new ConcurrentHashMap<>();

    /** アクションバーに表示中のエリア（ID + 表示名） */
    private final Map<UUID, String> shown = new ConcurrentHashMap<>();

    /** 表示するエリア（非表示のエリアは飛ばす）。areas は狭い順 */
    public A visibleOf(List<A> areas) {
        for (A area : areas) {
            if (area.isActionBarEnabled()) return area;
        }
        return null;
    }

    public Display updateDisplay(UUID uuid, A visible) {
        if (visible == null) {
            return shown.remove(uuid) != null ? Display.HIDE : Display.UNCHANGED;
        }
        String key = visible.getId() + '\n' + visible.getDisplayName();
        return key.equals(shown.put(uuid, key)) ? Display.UNCHANGED : Display.SHOW;
    }

    public void invalidateDisplay(UUID uuid) {
        shown.computeIfPresent(uuid, (id, key) -> "");
    }

    /** @return エリアが変わらなければ null */
    public Move<A> updateCurrent(UUID uuid, A next) {
        A previous = next == null ? current.remove(uuid) : current.put(uuid, next);
        if (previous == null && next == null) return null;
        if (previous != null && next != null && previous.getId().equals(next.getId())) return null;
        return new Move<>(previous, next);
    }

    /** @return いたエリア。なければ null */
    public A remove(UUID uuid) {
        shown.remove(uuid);
        return current.remove(uuid);
    }

    public A getCurrent(UUID uuid) {
        return current.get(uuid);
    }

    /** 今そのエリアにいる人数（重なる場合は最も狭いエリアだけに数える） */
    public int countPlayers(String areaId) {
        int count = 0;
        for (A area : current.values()) {
            if (area.getId().equalsIgnoreCase(areaId)) count++;
        }
        return count;
    }
}
