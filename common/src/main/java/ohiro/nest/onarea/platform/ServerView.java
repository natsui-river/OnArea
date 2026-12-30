package ohiro.nest.onarea.platform;

import ohiro.nest.onarea.core.Position;

import java.util.Collection;
import java.util.List;

public interface ServerView {
    Collection<? extends PlayerActor> onlinePlayers();

    List<? extends PlayerActor> findPlayers(CommandActor sender, String input);

    Position position(PlayerActor player);
}
