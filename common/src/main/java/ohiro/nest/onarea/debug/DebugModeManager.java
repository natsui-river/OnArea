package ohiro.nest.onarea.debug;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * プレイヤーごとのデバッグモード（エリア枠線表示）のON/OFFを管理する。
 *
 * セッション限りのメモリ管理でよいため、永続化は行わない。
 * Folia の並列イベント処理を考慮して ConcurrentHashMap.newKeySet() を使用する。
 */
public class DebugModeManager {

    private final Set<UUID> players = ConcurrentHashMap.newKeySet();

    public boolean toggle(UUID uuid) {
        if (players.remove(uuid)) return false;
        players.add(uuid);
        return true;
    }

    public boolean isEnabled(UUID uuid) { return players.contains(uuid); }
    public void remove(UUID uuid) { players.remove(uuid); }
    public boolean isEmpty() { return players.isEmpty(); }
}
