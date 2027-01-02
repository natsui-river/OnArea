package ohiro.nest.onarea.command;

import ohiro.nest.onarea.core.AreaData;
import ohiro.nest.onarea.core.AreaService;
import ohiro.nest.onarea.core.Ids;
import ohiro.nest.onarea.core.PointData;
import ohiro.nest.onarea.core.Position;
import ohiro.nest.onarea.debug.AreaDebugRenderer;
import ohiro.nest.onarea.debug.DebugModeManager;
import ohiro.nest.onarea.lang.MessageManager;
import ohiro.nest.onarea.lang.PlayerLocaleManager;
import ohiro.nest.onarea.platform.CommandActor;
import ohiro.nest.onarea.platform.Platform;
import ohiro.nest.onarea.platform.PlayerActor;
import ohiro.nest.onarea.platform.ServerView;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import java.util.stream.Collectors;

public class OnAreaCommandHandler<A extends AreaData, P extends PointData> {

    private static final String YELLOW = "\u00a7e";
    private static final String WHITE = "\u00a7f";
    private static final String GRAY = "\u00a77";
    private static final String DARK_GRAY = "\u00a78";

    private final Platform platform;
    private final ServerView server;
    private final AreaService<A, P> service;
    private final MessageManager msg;
    private final PlayerLocaleManager localeManager;
    private final DebugModeManager debugModes;
    private final AreaDebugRenderer debugRenderer;
    private final BiFunction<PlayerActor, String, CompletableFuture<Boolean>> teleporter;

    // プレイヤーごとの選択座標（[0] = pos0, [1] = pos1）
    private final Map<UUID, Position[]> selections = new ConcurrentHashMap<>();

    private final java.util.function.Supplier<String> reloader;

    public OnAreaCommandHandler(Platform platform, ServerView server, AreaService<A, P> service,
                                MessageManager msg, PlayerLocaleManager localeManager,
                                DebugModeManager debugModes, AreaDebugRenderer debugRenderer,
                                BiFunction<PlayerActor, String, CompletableFuture<Boolean>> teleporter,
                                java.util.function.Supplier<String> reloader) {
        this.reloader = reloader;
        this.platform = platform;
        this.server = server;
        this.service = service;
        this.msg = msg;
        this.localeManager = localeManager;
        this.debugModes = debugModes;
        this.debugRenderer = debugRenderer;
        this.teleporter = teleporter;
    }

    public void execute(CommandActor sender, String[] args) {
        String subCommand = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);

        boolean admin = sender.hasPermission("onarea.admin");
        boolean tp = subCommand.equals("tp") && sender.hasPermission("onarea.tp");
        if (!admin && !tp) {
            send(sender, "error.no_permission");
            return;
        }

        // コンソールやコマンドブロックからも実行できるもの
        switch (subCommand) {
            case "reload": handleReload(sender); return;
            case "edit": handleEdit(sender, args); return;
            case "delete": handleDelete(sender, args); return;
            case "actionbar": handleActionBar(sender, args); return;
            case "list": handleList(sender); return;
            case "link": handleLink(sender, args); return;
            case "unlink": handleUnlink(sender, args); return;
            case "tp": handleTeleport(sender, args, 1, false); return;
            case "point": handlePoint(sender, args); return;
            default: break;
        }

        if (!(sender instanceof PlayerActor)) {
            send(sender, "error.player_only");
            return;
        }

        PlayerActor player = (PlayerActor) sender;
        Position[] locs = selections.computeIfAbsent(player.uuid(), k -> new Position[2]);

        switch (subCommand) {
            case "pos0": handlePos(player, locs, 0, args); break;
            case "pos1": handlePos(player, locs, 1, args); break;
            case "create": handleCreate(player, locs, args); break;
            case "lang": handleLang(player, args); break;
            case "debug": handleDebug(player); break;
            default: sendHelp(player); break;
        }
    }

    private void send(CommandActor sender, String key, String... replacements) {
        sender.sendMessage(msg.get(localeManager.localeOf(sender), key, replacements));
    }

    private void handleReload(CommandActor sender) {
        String failed = reloader.get();
        if (failed == null) {
            send(sender, "reload.done");
        } else {
            send(sender, "reload.failed", "file", failed);
        }
    }

    private void handlePoint(CommandActor sender, String[] args) {
        String action = args.length >= 2 ? args[1].toLowerCase(Locale.ROOT) : "";

        if (action.equals("list")) {
            send(sender, "command.point_list_header");
            for (P p : service.points().all()) {
                sender.sendMessage(YELLOW + p.getId() + WHITE + " - "
                        + platform.colorize(p.getDisplayName())
                        + GRAY + " (" + p.getWorldName() + " "
                        + (int) Math.floor(p.getX()) + ", " + (int) Math.floor(p.getY()) + ", "
                        + (int) Math.floor(p.getZ()) + ")");
            }
        } else if (action.equals("set") && args.length >= 3) {
            if (!(sender instanceof PlayerActor)) {
                send(sender, "error.player_only");
                return;
            }
            String name = args.length >= 4
                    ? String.join(" ", Arrays.copyOfRange(args, 3, args.length)) : args[2];
            if (service.setPoint(args[2], name, server.position((PlayerActor) sender))) {
                send(sender, "command.point_set", "id", args[2]);
            } else {
                send(sender, "error.invalid_id");
            }
        } else if (action.equals("delete") && args.length >= 3) {
            if (service.deletePoint(args[2])) {
                send(sender, "command.point_deleted", "id", args[2]);
            } else {
                send(sender, "error.point_not_found", "id", args[2]);
            }
        } else if (action.equals("tp") && args.length >= 3) {
            handleTeleport(sender, args, 2, true);
        } else {
            send(sender, "command.point_usage");
        }
    }

    private void handleLink(CommandActor sender, String[] args) {
        if (args.length < 3) {
            send(sender, "command.link_usage");
            return;
        }
        if (service.areas().get(args[1]) == null) {
            send(sender, "error.area_not_found", "id", args[1]);
        } else if (service.points().get(args[2]) == null) {
            send(sender, "error.point_not_found", "id", args[2]);
        } else {
            boolean asDefault = args.length >= 4 && args[3].equalsIgnoreCase("default");
            service.linkPoint(args[1], args[2], asDefault);
            send(sender, "command.linked", "area", args[1], "point", args[2]);
        }
    }

    private void handleUnlink(CommandActor sender, String[] args) {
        if (args.length < 3) {
            send(sender, "command.link_usage");
        } else if (service.unlinkPoint(args[1], args[2])) {
            send(sender, "command.unlinked", "area", args[1], "point", args[2]);
        } else {
            send(sender, "error.not_linked", "area", args[1], "point", args[2]);
        }
    }

    private void handleTeleport(CommandActor sender, String[] args, int idIndex, boolean toPoint) {
        if (args.length <= idIndex) {
            send(sender, "command.tp_usage");
            return;
        }
        String id = args[idIndex];
        if (toPoint) {
            if (service.points().get(id) == null) {
                send(sender, "error.point_not_found", "id", id);
                return;
            }
        } else {
            A area = service.areas().get(id);
            if (area == null) {
                send(sender, "error.area_not_found", "id", id);
                return;
            }
            if (area.getPointIds().isEmpty()) {
                send(sender, "error.no_point", "id", id);
                return;
            }
        }

        List<PlayerActor> targets = new ArrayList<>();
        if (args.length > idIndex + 1) {
            targets.addAll(server.findPlayers(sender, args[idIndex + 1]));
            if (targets.isEmpty()) {
                send(sender, "error.player_not_found", "player", args[idIndex + 1]);
                return;
            }
        } else if (sender instanceof PlayerActor) {
            targets.add((PlayerActor) sender);
        } else {
            send(sender, "error.specify_player");
            return;
        }

        // 他のプレイヤーを移動させるには admin が必要
        for (PlayerActor target : targets) {
            if (!isSelf(sender, target) && !sender.hasPermission("onarea.admin")) {
                send(sender, "error.no_permission");
                return;
            }
        }

        String pointId = toPoint ? id : service.areas().get(id).getPointIds().get(0);
        for (PlayerActor target : targets) {
            teleporter.apply(target, pointId)
                    .thenAccept(ok -> send(sender,
                            ok ? "command.tp_success" : "error.tp_failed",
                            "player", target.name()));
        }
    }

    private static boolean isSelf(CommandActor sender, PlayerActor target) {
        return sender instanceof PlayerActor && ((PlayerActor) sender).uuid().equals(target.uuid());
    }

    private void handlePos(PlayerActor player, Position[] locs, int index, String[] args) {
        String manualKey = (index == 0) ? "command.pos0_set_manual" : "command.pos1_set_manual";
        String currentKey = (index == 0) ? "command.pos0_set_current" : "command.pos1_set_current";

        if (args.length >= 4) {
            try {
                int x = Integer.parseInt(args[1]);
                int y = Integer.parseInt(args[2]);
                int z = Integer.parseInt(args[3]);
                locs[index] = new Position(server.position(player).world, x, y, z, 0, 0);
                send(player, manualKey,
                        "coords", formatLoc(locs[index]));
            } catch (NumberFormatException e) {
                send(player, "error.invalid_coords");
            }
        } else {
            locs[index] = server.position(player);
            send(player, currentKey,
                    "coords", formatLoc(locs[index]));
        }
    }

    private void handleCreate(PlayerActor player, Position[] locs, String[] args) {
        if (args.length < 3) {
            send(player, "command.create_usage");
            return;
        }
        if (locs[0] == null || locs[1] == null) {
            send(player, "error.pos_not_set");
            return;
        }
        if (!locs[0].world.equals(locs[1].world)) {
            send(player, "error.different_world");
            return;
        }
        String id = args[1];
        if (!Ids.isValid(id)) {
            send(player, "error.invalid_id");
            return;
        }
        if (service.areas().get(id) != null) {
            send(player, "error.id_exists", "id", id);
            return;
        }

        String displayName = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
        service.createArea(id, displayName, locs[0].world,
                locs[0].blockX(), locs[0].blockY(), locs[0].blockZ(),
                locs[1].blockX(), locs[1].blockY(), locs[1].blockZ());
        send(player, "command.create_success", "id", id);
    }

    private void handleEdit(CommandActor sender, String[] args) {
        if (args.length < 3) {
            send(sender, "command.edit_usage");
            return;
        }
        String newName = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
        if (service.setDisplayName(args[1], newName)) {
            send(sender, "command.edit_success", "id", args[1]);
        } else {
            send(sender, "error.area_not_found", "id", args[1]);
        }
    }

    private void handleActionBar(CommandActor sender, String[] args) {
        boolean on = args.length >= 3 && args[2].equalsIgnoreCase("on");
        boolean off = args.length >= 3 && args[2].equalsIgnoreCase("off");
        if (!on && !off) {
            send(sender, "command.actionbar_usage");
        } else if (service.setActionBar(args[1], on)) {
            send(sender, on ? "command.actionbar_on" : "command.actionbar_off", "id", args[1]);
        } else {
            send(sender, "error.area_not_found", "id", args[1]);
        }
    }

    private void handleDelete(CommandActor sender, String[] args) {
        if (args.length < 2) {
            send(sender, "command.delete_usage");
        } else if (service.deleteArea(args[1])) {
            send(sender, "command.delete_success", "id", args[1]);
        } else {
            send(sender, "error.area_not_found", "id", args[1]);
        }
    }

    private void handleList(CommandActor sender) {
        send(sender, "command.list_header");
        for (A a : service.areas().all()) {
            String points = a.getPointIds().isEmpty()
                    ? "" : GRAY + " [" + String.join(", ", a.getPointIds()) + "]";
            if (!a.isActionBarEnabled()) {
                points += DARK_GRAY + " " + msg.get(localeManager.localeOf(sender), "command.list_hidden");
            }
            sender.sendMessage(YELLOW + a.getId()
                    + WHITE + " - "
                    + platform.colorize(a.getDisplayName())
                    + points);
        }
    }

    private void handleDebug(PlayerActor player) {
        boolean enabled = debugModes.toggle(player.uuid());
        if (enabled) {
            debugRenderer.start();
            send(player, "command.debug_enabled");
        } else {
            send(player, "command.debug_disabled");
            if (debugModes.isEmpty()) {
                debugRenderer.stop();
            }
        }
    }

    private void handleLang(PlayerActor player, String[] args) {
        if (args.length < 2) {
            String current = localeManager.resolveLocale(player);
            String source = msg.get(current,
                    localeManager.hasManualLocale(player) ? "lang.manual" : "lang.auto");
            send(player, "lang.current", "locale", current, "source", source);
            send(player, "lang.usage");
            sendLanguageList(player);
            return;
        }

        String arg = args[1].toLowerCase(Locale.ROOT);

        if (arg.equals("reset")) {
            localeManager.setLocale(player, null);
            send(player, "lang.reset");
            return;
        }

        if (!msg.isSupported(arg)) {
            send(player, "lang.invalid", "locale", arg);
            sendLanguageList(player);
            return;
        }

        localeManager.setLocale(player, arg);
        send(player, "lang.set", "locale", arg);
    }

    private void sendLanguageList(PlayerActor player) {
        send(player, "lang.list", "list", String.join(", ", msg.getAvailableLocales()));
    }

    public List<String> complete(CommandActor sender, String[] args) {
        List<String> completions = new ArrayList<>();

        String first = args[0].toLowerCase(Locale.ROOT);
        boolean admin = sender.hasPermission("onarea.admin");
        if (!admin && (args.length > 1 && !first.equals("tp"))) return completions;

        if (args.length == 1) {
            List<String> subCommands = admin ? Arrays.asList(
                    "pos0", "pos1", "create", "edit", "delete", "actionbar", "list", "lang", "debug",
                    "point", "link", "unlink", "tp", "reload")
                    : Collections.singletonList("tp");
            Completions.partial(args[0], subCommands, completions);

        } else if (args.length == 2) {
            switch (args[0].toLowerCase()) {
                case "edit":
                case "delete":
                case "actionbar":
                case "link":
                case "unlink":
                case "tp":
                    Completions.partial(args[1], areaIds(), completions);
                    break;
                case "point":
                    Completions.partial(args[1],
                            Arrays.asList("set", "delete", "list", "tp"), completions);
                    break;
                case "lang":
                    List<String> langs = new ArrayList<>(msg.getAvailableLocales());
                    langs.add("reset");
                    Completions.partial(args[1], langs, completions);
                    break;
            }
        } else if (args.length == 3 && first.equals("actionbar")) {
            Completions.partial(args[2], Arrays.asList("on", "off"), completions);
        } else if (args.length == 3 && (first.equals("link") || first.equals("unlink")
                || first.equals("point"))) {
            Completions.partial(args[2], pointIds(), completions);
        } else if (args.length == 4 && first.equals("link")) {
            Completions.partial(args[3], Collections.singletonList("default"), completions);
        } else if (admin && ((args.length == 3 && first.equals("tp"))
                || (args.length == 4 && first.equals("point") && args[1].equalsIgnoreCase("tp")))) {
            List<String> names = new ArrayList<>();
            for (PlayerActor online : server.onlinePlayers()) {
                names.add(online.name());
            }
            Completions.partial(args[args.length - 1], names, completions);
        }

        Collections.sort(completions);
        return completions;
    }

    private List<String> areaIds() {
        return service.areas().all().stream().map(AreaData::getId).collect(Collectors.toList());
    }

    private List<String> pointIds() {
        return service.points().all().stream().map(PointData::getId).collect(Collectors.toList());
    }

    private void sendHelp(PlayerActor player) {
        send(player, "help.header");
        send(player, "help.pos0");
        send(player, "help.pos1");
        send(player, "help.create");
        send(player, "help.edit");
        send(player, "help.delete");
        send(player, "help.actionbar");
        send(player, "help.list");
        send(player, "help.lang");
        send(player, "help.debug");
        send(player, "help.point");
        send(player, "help.link");
        send(player, "help.tp");
        send(player, "help.reload");
    }

    private String formatLoc(Position loc) {
        return loc.blockX() + ", " + loc.blockY() + ", " + loc.blockZ();
    }
}
