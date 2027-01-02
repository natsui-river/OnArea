package ohiro.nest.onarea;

import java.io.IOException;
import java.io.File;
import ohiro.nest.onarea.actionbar.ActionBarManager;
import ohiro.nest.onarea.actionbar.BukkitActionBarOutput;
import ohiro.nest.onarea.api.OnAreaAPI;
import ohiro.nest.onarea.api.event.AreaEnterEvent;
import ohiro.nest.onarea.api.event.AreaLeaveEvent;
import ohiro.nest.onarea.area.Area;
import ohiro.nest.onarea.command.OnAreaCommand;
import ohiro.nest.onarea.command.OnAreaCommandHandler;
import ohiro.nest.onarea.core.AreaRepository;
import ohiro.nest.onarea.core.AreaService;
import ohiro.nest.onarea.core.AreaTracker;
import ohiro.nest.onarea.core.ConfigMigrator;
import ohiro.nest.onarea.core.Placeholders;
import ohiro.nest.onarea.core.PointRepository;
import ohiro.nest.onarea.debug.AreaDebugRenderer;
import ohiro.nest.onarea.debug.DebugModeManager;
import ohiro.nest.onarea.lang.MessageManager;
import ohiro.nest.onarea.lang.PlayerLocaleManager;
import ohiro.nest.onarea.listener.PlayerMoveListener;
import ohiro.nest.onarea.listener.Tracking;
import ohiro.nest.onarea.papi.PlaceholderHook;
import ohiro.nest.onarea.platform.BukkitActor;
import ohiro.nest.onarea.platform.BukkitConfig;
import ohiro.nest.onarea.platform.BukkitPlatform;
import ohiro.nest.onarea.platform.BukkitSchedulerAdapter;
import ohiro.nest.onarea.platform.BukkitServerView;
import ohiro.nest.onarea.platform.Platform;
import ohiro.nest.onarea.platform.PlayerActor;
import ohiro.nest.onarea.platform.Scheduler;
import ohiro.nest.onarea.platform.ServerView;
import ohiro.nest.onarea.point.Point;
import ohiro.nest.onarea.scheduler.SchedulerFactory;
import ohiro.nest.onarea.scheduler.SchedulerWrapper;
import org.bstats.bukkit.Metrics;
import org.bukkit.entity.Player;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

public final class OnAreaPlugin extends JavaPlugin {

    /** bStats のプラグインID（0 の間は送信しない） */
    private static final int BSTATS_PLUGIN_ID = 36361;

    private AreaRepository<Area> areas;
    private MessageManager messageManager;
    private AreaDebugRenderer areaDebugRenderer;
    private ActionBarManager actionBarManager;

    @Override
    public void onEnable() {
        // 旧名（onarea）からの移行。データフォルダに触れる処理より前に行う
        for (org.bukkit.plugin.Plugin other : getServer().getPluginManager().getPlugins()) {
            if (other != this && other.getName().equalsIgnoreCase(getName())) {
                getLogger().severe("旧版の " + other.getName() + " が読み込まれています。旧jarを削除して再起動してください。");
                getServer().getPluginManager().disablePlugin(this);
                return;
            }
        }
        if (!DataFolderMigrator.migrate(getDataFolder(), getLogger())) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        saveDefaultConfig();

        new ConfigMigrator(getLogger(), new BukkitConfigHost(this)).migrateIfNeeded();

        Platform platform = new BukkitPlatform(this);
        SchedulerWrapper schedulerWrapper = SchedulerFactory.create(this);
        Scheduler scheduler = new BukkitSchedulerAdapter(this, schedulerWrapper);
        ServerView server = new BukkitServerView(getServer());

        this.messageManager = new MessageManager(platform);
        this.messageManager.loadServer(getConfig().getString("language", "auto"));
        PlayerLocaleManager localeManager = new PlayerLocaleManager(platform, this.messageManager,
                () -> getConfig().getString("language", "auto"));

        this.areas = new AreaRepository<>(platform, Area::new);
        this.areas.load();

        DebugModeManager debugModes = new DebugModeManager();
        this.areaDebugRenderer = new AreaDebugRenderer(this.areas, debugModes, server, scheduler,
                (player, x, y, z) -> spawnOutlineParticle(player, x, y, z));

        this.actionBarManager = new ActionBarManager(platform, scheduler,
                new BukkitActionBarOutput(this), new BukkitConfig(getConfig()));

        PointRepository<Point> points = new PointRepository<>(platform, Point::new);
        points.load();

        AreaTracker<Area> tracker = new AreaTracker<>(this.areas, this.actionBarManager,
                new AreaTracker.Events<Area>() {
                    @Override
                    public void entered(PlayerActor player, Area area) {
                        getServer().getPluginManager().callEvent(new AreaEnterEvent(handle(player), area));
                    }

                    @Override
                    public void left(PlayerActor player, Area area) {
                        getServer().getPluginManager().callEvent(new AreaLeaveEvent(handle(player), area));
                    }
                });

        // エリアの変更を、滞在中のプレイヤーの表示に反映する
        Runnable refreshPlayers = () -> {
            for (Player player : getServer().getOnlinePlayers()) {
                schedulerWrapper.runTaskForEntity(this, player,
                        () -> Tracking.update(tracker, player, player.getLocation()));
            }
        };
        AreaService<Area, Point> areaService = new AreaService<>(
                this.areas, points, Area::new, Point::new, refreshPlayers);

        boolean folia = schedulerWrapper.getClass().getSimpleName().startsWith("Folia");
        OnAreaService service = new OnAreaService(this, areaService, tracker, schedulerWrapper, folia);
        getServer().getServicesManager().register(OnAreaAPI.class, service, this, ServicePriority.Normal);

        // PlaceholderAPI 連携（任意。導入されていなければ PlaceholderHook は読み込まない）
        if (getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            Placeholders<Area, Point> placeholders =
                    new Placeholders<>(areaService, tracker, platform::colorize);
            this.actionBarManager.setTextResolver(PlaceholderHook.register(this, placeholders));
        }

        OnAreaCommand onAreaCommand = new OnAreaCommand(new OnAreaCommandHandler<>(
                platform, server, areaService, this.messageManager, localeManager,
                debugModes, this.areaDebugRenderer,
                (player, pointId) -> service.teleportToPoint(handle(player), pointId),
                () -> {
                    String failed = findUnreadable(platform);
                    if (failed != null) return failed;
                    saveDefaultConfig();
                    reloadConfig();
                    new ConfigMigrator(getLogger(), new BukkitConfigHost(this)).migrateIfNeeded();
                    messageManager.reload(getConfig().getString("language", "auto"));
                    areas.reload();
                    points.reload();
                    actionBarManager.reload(new BukkitConfig(getConfig()));
                    for (Player online : getServer().getOnlinePlayers()) {
                        schedulerWrapper.runTaskForEntity(this, online, () -> {
                            tracker.invalidateDisplay(online.getUniqueId());
                            Tracking.update(tracker, online, online.getLocation());
                        });
                    }
                    return null;
                }));
        getCommand("onarea").setExecutor(onAreaCommand);
        getCommand("onarea").setTabCompleter(onAreaCommand);

        getServer().getPluginManager().registerEvents(new PlayerMoveListener(tracker, debugModes), this);

        getLogger().info(messageManager.get(messageManager.getServerLocale(), "plugin.enabled"));

        if (BSTATS_PLUGIN_ID > 0) {
            new Metrics(this, BSTATS_PLUGIN_ID);
        }
    }

    @Override
    public void onDisable() {
        if (this.actionBarManager != null) {
            this.actionBarManager.shutdown();
        }
        if (this.areaDebugRenderer != null) {
            this.areaDebugRenderer.stop();
        }
        if (this.areas != null) {
            this.areas.save();
        }
        if (this.messageManager != null) {
            String locale = messageManager.getServerLocale();
            getLogger().info(messageManager.get(locale, "plugin.disabled"));
        }
    }

    private static String findUnreadable(Platform platform) {
        File[] files = platform.dataFolder().listFiles((dir, name) -> name.equals("config.yml") || name.equals("areas.yml")
                || name.equals("points.yml") || name.startsWith("messages_") && name.endsWith(".yml"));
        if (files == null) return null;
        for (File file : files) {
            try {
                platform.loadYamlStrict(file);
            } catch (IOException e) {
                platform.logger().warning(file.getName() + ": " + e.getMessage());
                return file.getName();
            }
        }
        return null;
    }

    private static Player handle(PlayerActor player) {
        return ((BukkitActor.BukkitPlayer) player).handle();
    }

    private static void spawnOutlineParticle(PlayerActor player, double x, double y, double z) {
        try {
            Player target = handle(player);
            target.spawnParticle(org.bukkit.Particle.END_ROD,
                    new org.bukkit.Location(target.getWorld(), x, y, z), 1, 0, 0, 0, 0);
        } catch (NoSuchFieldError | Exception e) {
            // パーティクルを出せない環境では描画しない
        }
    }
}
