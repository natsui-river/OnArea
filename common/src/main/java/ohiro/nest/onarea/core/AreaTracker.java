package ohiro.nest.onarea.core;

import ohiro.nest.onarea.actionbar.ActionBarManager;
import ohiro.nest.onarea.platform.PlayerActor;

import java.util.List;
import java.util.UUID;

/** プレイヤーが今いるエリアを管理し、表示とイベントを行う。 */
public class AreaTracker<A extends AreaData> {

    public interface Events<A> {
        void entered(PlayerActor player, A area);
        void left(PlayerActor player, A area);
    }

    private final AreaRepository<A> areas;
    private final ActionBarManager actionBar;
    private final Events<A> events;
    private final PresenceTracker<A> presence = new PresenceTracker<>();

    public AreaTracker(AreaRepository<A> areas, ActionBarManager actionBar, Events<A> events) {
        this.areas = areas;
        this.actionBar = actionBar;
        this.events = events;
    }

    public void update(PlayerActor player, String world, int x, int y, int z) {
        UUID uuid = player.uuid();
        List<A> here = areas.at(world, x, y, z);

        // 表示名の %onarea_...% が移動前の状態を参照するため、表示を先に更新する
        A visible = presence.visibleOf(here);
        switch (presence.updateDisplay(uuid, visible)) {
            case SHOW:
                actionBar.show(player, visible.getDisplayName());
                break;
            case HIDE:
                actionBar.hide(player);
                break;
            default:
                break;
        }

        PresenceTracker.Move<A> move = presence.updateCurrent(uuid, here.isEmpty() ? null : here.get(0));
        if (move == null) return;

        if (move.left != null) events.left(player, move.left);
        if (move.entered != null) events.entered(player, move.entered);
    }

    public void invalidateDisplay(UUID uuid) {
        presence.invalidateDisplay(uuid);
    }

    public A getCurrent(UUID uuid) {
        return presence.getCurrent(uuid);
    }

    /** 今そのエリアにいる人数（重なる場合は最も狭いエリアだけに数える） */
    public int countPlayers(String areaId) {
        return presence.countPlayers(areaId);
    }

    public void quit(PlayerActor player) {
        actionBar.remove(player.uuid());
        A previous = presence.remove(player.uuid());
        if (previous != null) events.left(player, previous);
    }
}
