package io.github.nlhomme.coolifymc.plugin;

import io.github.nlhomme.coolifymc.core.CoolifyClient;
import io.github.nlhomme.coolifymc.core.CoolifyException;
import io.github.nlhomme.coolifymc.core.Deployment;
import io.github.nlhomme.coolifymc.core.Resource;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameRules;
import org.bukkit.World;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * CoolifyBridge: shows and controls Coolify resources from Minecraft.
 *
 * <p>The token comes from the {@code COOLIFY_TOKEN} environment variable and is never written to
 * a file. The URL comes from {@code COOLIFY_URL}, or from {@code coolify.url} in config.yml.
 */
public final class CoolifyBridgePlugin extends JavaPlugin {
    private Settings settings;
    private CoolifyClient client;
    private final StateCache cache = new StateCache();
    private BindingStore bindings;
    private Dashboard dashboard;
    private Actions actions;
    private Builder builder;
    private BukkitTask pollTask;
    private final AtomicBoolean polling = new AtomicBoolean(false);

    @Override
    public void onEnable() {
        saveDefaultConfig();
        settings = Settings.load(getConfig());

        String token = System.getenv("COOLIFY_TOKEN");
        if (token == null || token.isBlank()) {
            getLogger().severe("COOLIFY_TOKEN is not set. Set it as an environment variable of the server; "
                    + "it is never read from a file. The plugin is disabled.");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }
        String envUrl = System.getenv("COOLIFY_URL");
        String url = envUrl != null && !envUrl.isBlank() ? envUrl.trim() : settings.url();
        client = new CoolifyClient(url, token.trim());

        bindings = new BindingStore(new File(getDataFolder(), "bindings.yml"), getLogger());
        bindings.load();
        dashboard = new Dashboard(bindings, cache);
        actions = new Actions(this);
        builder = new Builder(this);

        PluginCommand command = getCommand("coolify");
        if (command != null) {
            CoolifyCommand handler = new CoolifyCommand(this);
            command.setExecutor(handler);
            command.setTabCompleter(handler);
        }
        Bukkit.getPluginManager().registerEvents(new BlockListener(this), this);

        if (settings.tuneWorlds()) {
            for (World world : Bukkit.getWorlds()) {
                try {
                    tune(world);
                } catch (RuntimeException e) {
                    getLogger().warning("Cannot tune world " + world.getName() + ": " + e);
                }
            }
        }

        getLogger().info("Using Coolify at " + url + " with " + bindings.all().size() + " bound blocks.");
        client.version().whenComplete((v, err) -> {
            if (err == null) {
                getLogger().info("Connected to Coolify " + v);
            } else {
                getLogger().warning("Cannot reach Coolify yet: " + describe(err));
            }
        });
        long period = Math.max(5, settings.pollSeconds()) * 20L;
        pollTask = Bukkit.getScheduler().runTaskTimer(this, this::poll, 20L, period);
    }

    @Override
    public void onDisable() {
        if (pollTask != null) {
            pollTask.cancel();
        }
    }

    /** Reloads config.yml and bindings.yml. The URL and token need a restart. */
    public void reload() {
        reloadConfig();
        settings = Settings.load(getConfig());
        bindings.load();
        dashboard.refreshAll();
    }

    /**
     * A calm world for a dashboard: no mob spawning, no weather, fixed time, no random ticks
     * (so no crop growth, leaf decay or fire spread). Set with {@code tune-worlds} in config.yml.
     */
    private void tune(World world) {
        world.setGameRule(GameRules.SPAWN_MOBS, false);
        world.setGameRule(GameRules.SPAWN_PHANTOMS, false);
        world.setGameRule(GameRules.SPAWN_PATROLS, false);
        world.setGameRule(GameRules.SPAWN_WANDERING_TRADERS, false);
        world.setGameRule(GameRules.ADVANCE_WEATHER, false);
        world.setGameRule(GameRules.ADVANCE_TIME, false);
        world.setGameRule(GameRules.RANDOM_TICK_SPEED, 0);
        world.setGameRule(GameRules.SHOW_ADVANCEMENT_MESSAGES, false);
        world.setStorm(false);
        world.setThundering(false);
        world.setTime(6000);
    }

    /** Runs on the main thread; the HTTP calls run off it. */
    private void poll() {
        if (!polling.compareAndSet(false, true)) {
            return;
        }
        CompletableFuture<List<Resource>> resources = client.resources();
        CompletableFuture<List<Deployment>> running = client.runningDeployments()
                .exceptionally(err -> List.of());
        resources.thenCombine(running, (r, d) -> new Object[]{r, d})
                .whenComplete((pair, err) -> Bukkit.getScheduler().runTask(this, () -> {
                    polling.set(false);
                    if (err != null) {
                        String message = describe(err);
                        if (!message.equals(cache.lastError())) {
                            getLogger().warning("Cannot refresh resources: " + message);
                        }
                        cache.error(message);
                        return;
                    }
                    @SuppressWarnings("unchecked") List<Resource> list = (List<Resource>) pair[0];
                    @SuppressWarnings("unchecked") List<Deployment> deps = (List<Deployment>) pair[1];
                    cache.update(list, deps);
                    if (settings.autoBuild()) {
                        builder.buildMissing();
                    }
                    dashboard.refreshAll();
                }));
        for (StateCache.Tracked t : cache.tracked()) {
            followDeployment(t);
        }
    }

    /** Tells the player who started a deployment how it ended. */
    private void followDeployment(StateCache.Tracked t) {
        client.deployment(t.deploymentUuid()).whenComplete((d, err) -> Bukkit.getScheduler().runTask(this, () -> {
            if (err != null) {
                Throwable cause = err instanceof CompletionException && err.getCause() != null ? err.getCause() : err;
                if (cause instanceof CoolifyException ce && ce.status() == 404) {
                    cache.untrack(t.deploymentUuid());
                }
                return;
            }
            if (!d.isDone()) {
                return;
            }
            cache.untrack(t.deploymentUuid());
            dashboard.refreshResource(t.resourceUuid());
            Player player = t.player() == null ? null : Bukkit.getPlayer(t.player());
            NamedTextColor color = "finished".equals(d.status()) ? NamedTextColor.GREEN : NamedTextColor.RED;
            Component msg = Actions.prefix()
                    .append(Component.text("Deployment of " + (d.applicationName() == null ? "?" : d.applicationName())
                            + ": " + d.status(), color))
                    .append(Component.space())
                    .append(Actions.button("log", "/coolify deploylog " + d.deploymentUuid(), "Open the deployment log as a book"));
            if (player != null) {
                player.sendMessage(msg);
            }
            getLogger().info("Deployment " + d.deploymentUuid() + " of " + d.applicationName() + ": " + d.status());
        }));
    }

    static String describe(Throwable err) {
        Throwable cause = err instanceof CompletionException && err.getCause() != null ? err.getCause() : err;
        return cause instanceof CoolifyException ce ? ce.describe() : String.valueOf(cause);
    }

    public Builder builder() {
        return builder;
    }

    public Settings settings() {
        return settings;
    }

    public CoolifyClient client() {
        return client;
    }

    public StateCache cache() {
        return cache;
    }

    public BindingStore bindings() {
        return bindings;
    }

    public Dashboard dashboard() {
        return dashboard;
    }

    public Actions actions() {
        return actions;
    }
}
