package ohiro.nest.onarea.platform;

import ohiro.nest.onarea.core.Position;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public class BukkitServerView implements ServerView {

    private final Server server;

    public BukkitServerView(Server server) {
        this.server = server;
    }

    @Override
    public List<PlayerActor> onlinePlayers() {
        List<PlayerActor> result = new ArrayList<>();
        for (Player player : server.getOnlinePlayers()) {
            result.add(BukkitActor.of(player));
        }
        return result;
    }

    /** プレイヤー名、または @p などのセレクタを解決する */
    @Override
    public List<PlayerActor> findPlayers(CommandActor sender, String input) {
        List<PlayerActor> result = new ArrayList<>();
        if (input.startsWith("@")) {
            CommandSender handle = ((BukkitActor) sender).sender();
            try {
                for (Entity entity : server.selectEntities(handle, input)) {
                    if (entity instanceof Player) result.add(BukkitActor.of((Player) entity));
                }
            } catch (IllegalArgumentException | NoSuchMethodError ignored) {
                // 不正なセレクタ、またはセレクタ未対応のサーバー
            }
        } else {
            Player player = server.getPlayerExact(input);
            if (player != null) result.add(BukkitActor.of(player));
        }
        return result;
    }

    @Override
    public Position position(PlayerActor player) {
        Location loc = ((BukkitActor.BukkitPlayer) player).handle().getLocation();
        return new Position(loc.getWorld() == null ? null : loc.getWorld().getName(),
                loc.getX(), loc.getY(), loc.getZ(), loc.getYaw(), loc.getPitch());
    }
}
