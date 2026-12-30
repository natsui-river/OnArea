package ohiro.nest.onarea.api.event;

import ohiro.nest.onarea.area.Area;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/** エリアから出たとき（別のエリアへの移動、ログアウトを含む）に呼ばれる。キャンセルはできない。 */
public class AreaLeaveEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final Area area;

    public AreaLeaveEvent(Player player, Area area) {
        this.player = player;
        this.area = area;
    }

    public Player getPlayer() {
        return player;
    }

    public Area getArea() {
        return area;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
