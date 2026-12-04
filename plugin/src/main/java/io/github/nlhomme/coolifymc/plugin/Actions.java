package io.github.nlhomme.coolifymc.plugin;

import io.github.nlhomme.coolifymc.core.CoolifyClient;
import io.github.nlhomme.coolifymc.core.CoolifyException;
import io.github.nlhomme.coolifymc.core.Deployment;
import io.github.nlhomme.coolifymc.core.LogFormatter;
import io.github.nlhomme.coolifymc.core.Resource;
import net.kyori.adventure.inventory.Book;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Consumer;

/** The things a player can ask for, shared by blocks and commands. */
public final class Actions {
    public static final String PERM_VIEW = "coolify.view";
    public static final String PERM_LOGS = "coolify.logs";
    public static final String PERM_DEPLOY = "coolify.deploy";
    public static final String PERM_POWER = "coolify.power";
    public static final String PERM_ADMIN = "coolify.admin";

    private final CoolifyBridgePlugin plugin;

    public Actions(CoolifyBridgePlugin plugin) {
        this.plugin = plugin;
    }

    private CoolifyClient client() {
        return plugin.client();
    }

    private StateCache cache() {
        return plugin.cache();
    }

    // ------------------------------------------------------------------ deploy

    public void deploy(CommandSender sender, Resource r, boolean force) {
        if (!check(sender, PERM_DEPLOY)) {
            return;
        }
        long wait = cache().tryCooldown("deploy:" + r.uuid(), plugin.settings().deployCooldownSeconds());
        if (wait > 0) {
            sender.sendMessage(prefix().append(Component.text(
                    "Wait " + wait + "s before redeploying " + r.name() + " again.", NamedTextColor.GRAY)));
            return;
        }
        sender.sendMessage(prefix().append(Component.text("Redeploying " + r.name() + "…", NamedTextColor.YELLOW)));
        plugin.getLogger().info(sender.getName() + " redeploys " + r.name() + " (" + r.uuid() + ")");
        whenDone(client().deploy(r.uuid(), force), result -> {
            sender.sendMessage(prefix().append(Component.text(
                    nonEmpty(result.message(), "Deployment queued."), NamedTextColor.GREEN)));
            if (result.deploymentUuid() != null) {
                cache().track(new StateCache.Tracked(result.deploymentUuid(), r.uuid(),
                        sender instanceof Player p ? p.getUniqueId() : null));
            }
            plugin.dashboard().refreshResource(r.uuid());
        }, sender);
    }

    // ------------------------------------------------------------------ start / stop / restart

    public void power(CommandSender sender, Resource r, CoolifyClient.Action action) {
        if (!check(sender, PERM_POWER)) {
            return;
        }
        long wait = cache().tryCooldown("power:" + r.uuid(), plugin.settings().powerCooldownSeconds());
        if (wait > 0) {
            sender.sendMessage(prefix().append(Component.text(
                    "Wait " + wait + "s before changing " + r.name() + " again.", NamedTextColor.GRAY)));
            return;
        }
        String verb = switch (action) {
            case START -> "Starting";
            case STOP -> "Stopping";
            case RESTART -> "Restarting";
        };
        sender.sendMessage(prefix().append(Component.text(verb + " " + r.name() + "…", NamedTextColor.YELLOW)));
        plugin.getLogger().info(sender.getName() + " " + action.path() + "s " + r.name() + " (" + r.uuid() + ")");
        if (action != CoolifyClient.Action.RESTART) {
            boolean running = action == CoolifyClient.Action.START;
            cache().setPending(r.uuid(), new StateCache.PendingPower(running,
                    System.currentTimeMillis() + plugin.settings().leverHoldSeconds() * 1000L));
            plugin.dashboard().refreshResource(r.uuid());
        }
        whenDone(client().action(r, action), result -> {
            sender.sendMessage(prefix().append(Component.text(
                    nonEmpty(result.message(), "Request sent."), NamedTextColor.GREEN)));
            if (result.deploymentUuid() != null) {
                cache().track(new StateCache.Tracked(result.deploymentUuid(), r.uuid(),
                        sender instanceof Player p ? p.getUniqueId() : null));
            }
        }, sender, () -> {
            cache().clearPending(r.uuid());
            plugin.dashboard().refreshResource(r.uuid());
        });
    }

    // ------------------------------------------------------------------ list

    public void list(CommandSender sender) {
        if (!check(sender, PERM_VIEW)) {
            return;
        }
        if (!cache().loaded()) {
            String err = cache().lastError();
            sender.sendMessage(prefix().append(Component.text(
                    err == null ? "Still loading resources from Coolify." : "Cannot load resources: " + err,
                    NamedTextColor.RED)));
            return;
        }
        sender.sendMessage(prefix().append(Component.text(cache().resources().size() + " resources", NamedTextColor.WHITE)));
        for (Resource r : cache().resources()) {
            Resource.State state = cache().shownState(r);
            Component line = Component.text(" ● ", Dashboard.chatColor(state))
                    .append(Component.text(r.name(), NamedTextColor.WHITE)
                            .hoverEvent(HoverEvent.showText(Component.text(r.uuid() + "\n" + r.status()))))
                    .append(Component.text(" " + StateCache.kindLabel(r) + " · " + StateCache.label(state), NamedTextColor.GRAY));
            line = line.append(Component.space()).append(button("logs", "/coolify logs " + r.uuid(), "Show runtime logs"));
            if (r.kind() == Resource.Kind.APPLICATION) {
                line = line.append(Component.space())
                        .append(button("deployments", "/coolify deployments " + r.uuid(), "Show the latest deployments"));
            }
            line = line.append(Component.space())
                    .append(suggest("deploy", "/coolify deploy " + r.uuid(), "Redeploy (press Enter to confirm)"));
            sender.sendMessage(line);
        }
    }

    // ------------------------------------------------------------------ deployments

    public void deployments(CommandSender sender, Resource r) {
        if (!check(sender, PERM_VIEW)) {
            return;
        }
        if (r.kind() != Resource.Kind.APPLICATION) {
            sender.sendMessage(prefix().append(Component.text(
                    "Only applications have deployments in Coolify. Try /coolify logs.", NamedTextColor.GRAY)));
            return;
        }
        whenDone(client().applicationDeployments(r.uuid(), 5), list -> {
            sender.sendMessage(prefix().append(Component.text("Latest deployments of " + r.name(), NamedTextColor.WHITE)));
            if (list.isEmpty()) {
                sender.sendMessage(Component.text(" (none)", NamedTextColor.GRAY));
            }
            for (Deployment d : list) {
                NamedTextColor c = switch (d.status() == null ? "" : d.status()) {
                    case "finished" -> NamedTextColor.GREEN;
                    case "failed" -> NamedTextColor.RED;
                    case "in_progress", "queued" -> NamedTextColor.YELLOW;
                    default -> NamedTextColor.GRAY;
                };
                String when = d.createdAt() == null ? "" : d.createdAt().replace('T', ' ');
                if (when.length() > 16) {
                    when = when.substring(0, 16);
                }
                String commit = d.commit() == null || d.commit().equals("HEAD") ? ""
                        : " " + LogFormatter.truncate(d.commit(), 8);
                sender.sendMessage(Component.text(" " + when + " ", NamedTextColor.GRAY)
                        .append(Component.text(nonEmpty(d.status(), "?"), c))
                        .append(Component.text(commit, NamedTextColor.DARK_GRAY))
                        .append(Component.space())
                        .append(button("log", "/coolify deploylog " + d.deploymentUuid(), "Open the deployment log as a book")));
            }
        }, sender);
    }

    // ------------------------------------------------------------------ logs

    /** Opens the log of one deployment as a book. */
    public void deploymentLog(CommandSender sender, String deploymentUuid) {
        if (!check(sender, PERM_LOGS)) {
            return;
        }
        whenDone(client().deployment(deploymentUuid), d -> {
            if (!d.logsVisible()) {
                sender.sendMessage(prefix().append(Component.text(
                        "Coolify hid this log: the token needs the read:sensitive ability.", NamedTextColor.RED)));
                return;
            }
            List<String> lines = LogFormatter.deploymentLines(d);
            String title = nonEmpty(d.applicationName(), "Deployment") + " · " + nonEmpty(d.status(), "?");
            deliver(sender, title, lines);
        }, sender);
    }

    /** The latest deployment log of an application, as a book. */
    public void latestDeploymentLog(CommandSender sender, Resource r) {
        if (!check(sender, PERM_LOGS)) {
            return;
        }
        whenDone(client().applicationDeployments(r.uuid(), 1), list -> {
            if (list.isEmpty()) {
                sender.sendMessage(prefix().append(Component.text(r.name() + " has no deployments yet.", NamedTextColor.GRAY)));
                return;
            }
            deploymentLog(sender, list.get(0).deploymentUuid());
        }, sender);
    }

    /**
     * Runtime logs. For a service without a part name, the first part is used and the other parts
     * are offered as links.
     *
     * @param asBook true for a book, false for the last lines in chat
     */
    public void runtimeLogs(CommandSender sender, Resource r, String part, boolean asBook) {
        if (!check(sender, PERM_LOGS)) {
            return;
        }
        int lines = asBook ? plugin.settings().bookLogLines() : plugin.settings().chatLogLines();
        if (r.kind() == Resource.Kind.SERVICE && (part == null || part.isBlank())) {
            whenDone(client().serviceParts(r.uuid()), parts -> {
                if (parts.isEmpty()) {
                    sender.sendMessage(prefix().append(Component.text("This service has no parts.", NamedTextColor.GRAY)));
                    return;
                }
                if (parts.size() > 1) {
                    Component links = prefix().append(Component.text("Parts: ", NamedTextColor.GRAY));
                    for (String p : parts) {
                        links = links.append(button(p, "/coolify logs " + r.uuid() + " " + p, "Logs of " + p)).append(Component.space());
                    }
                    sender.sendMessage(links);
                }
                runtimeLogs(sender, r, parts.get(0), asBook);
            }, sender);
            return;
        }
        whenDone(client().runtimeLogs(r, lines, part), text -> {
            List<String> all = LogFormatter.lines(text);
            String title = r.name() + (part == null || r.kind() != Resource.Kind.SERVICE ? "" : " / " + part);
            if (asBook) {
                deliver(sender, title, all);
                return;
            }
            sender.sendMessage(prefix().append(Component.text("Logs of " + title, NamedTextColor.WHITE))
                    .append(Component.space())
                    .append(button("book", "/coolify book " + r.uuid() + (part == null ? "" : " " + part), "Open more lines as a book")));
            if (all.isEmpty()) {
                sender.sendMessage(Component.text(" (empty)", NamedTextColor.GRAY));
            }
            for (String line : LogFormatter.tail(all, lines)) {
                sender.sendMessage(Component.text(LogFormatter.truncate(line, 200), NamedTextColor.GRAY));
            }
        }, sender);
    }

    /** A book for players, or the last lines for the console. */
    private void deliver(CommandSender sender, String title, List<String> lines) {
        if (!(sender instanceof Player player)) {
            for (String line : LogFormatter.tail(lines, 40)) {
                sender.sendMessage(line);
            }
            return;
        }
        List<String> pages = LogFormatter.bookPages(lines, 19, 14, plugin.settings().bookMaxPages());
        List<Component> components = new ArrayList<>();
        components.add(Component.text(LogFormatter.truncate(title, 60), NamedTextColor.DARK_PURPLE, TextDecoration.BOLD)
                .append(Component.newline())
                .append(Component.text(lines.size() + " lines, last " + pages.size() + " pages.", NamedTextColor.DARK_GRAY))
                .append(Component.newline())
                .append(Component.text("Turn the page →", NamedTextColor.DARK_GRAY)));
        for (String page : pages) {
            components.add(Component.text(page, NamedTextColor.BLACK));
        }
        player.openBook(Book.book(Component.text("Coolify logs"), Component.text("Coolify"), components));
    }

    // ------------------------------------------------------------------ helpers

    public boolean check(CommandSender sender, String permission) {
        if (sender.hasPermission(permission)) {
            return true;
        }
        sender.sendMessage(prefix().append(Component.text("You lack the permission " + permission + ".", NamedTextColor.RED)));
        return false;
    }

    public static Component prefix() {
        return Component.text("[Coolify] ", NamedTextColor.DARK_PURPLE);
    }

    static Component button(String label, String command, String hover) {
        return Component.text("[" + label + "]", NamedTextColor.AQUA)
                .clickEvent(ClickEvent.runCommand(command))
                .hoverEvent(HoverEvent.showText(Component.text(hover)));
    }

    static Component suggest(String label, String command, String hover) {
        return Component.text("[" + label + "]", NamedTextColor.GOLD)
                .clickEvent(ClickEvent.suggestCommand(command))
                .hoverEvent(HoverEvent.showText(Component.text(hover)));
    }

    private static String nonEmpty(String s, String fallback) {
        return s == null || s.isBlank() ? fallback : s;
    }

    private <T> void whenDone(CompletableFuture<T> future, Consumer<T> onSuccess, CommandSender sender) {
        whenDone(future, onSuccess, sender, null);
    }

    /** Runs the callback on the main thread, or reports the error to the sender. */
    private <T> void whenDone(CompletableFuture<T> future, Consumer<T> onSuccess, CommandSender sender, Runnable onFailure) {
        future.whenComplete((value, err) -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (err == null) {
                onSuccess.accept(value);
                return;
            }
            Throwable cause = err instanceof CompletionException && err.getCause() != null ? err.getCause() : err;
            String text = cause instanceof CoolifyException ce ? ce.describe() : String.valueOf(cause);
            sender.sendMessage(prefix().append(Component.text("Coolify error: " + text, NamedTextColor.RED)));
            if (onFailure != null) {
                onFailure.run();
            }
        }));
    }
}
