package ohiro.nest.onarea.command;

import ohiro.nest.onarea.platform.BukkitActor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.List;

public class OnAreaCommand implements CommandExecutor, TabCompleter {

    private final OnAreaCommandHandler<?, ?> handler;

    public OnAreaCommand(OnAreaCommandHandler<?, ?> handler) {
        this.handler = handler;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        handler.execute(BukkitActor.of(sender), args);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return handler.complete(BukkitActor.of(sender), args);
    }
}
