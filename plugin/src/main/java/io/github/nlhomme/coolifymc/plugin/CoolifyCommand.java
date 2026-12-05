package io.github.nlhomme.coolifymc.plugin;

import io.github.nlhomme.coolifymc.core.CoolifyClient;
import io.github.nlhomme.coolifymc.core.Resource;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** {@code /coolify <subcommand>}. */
public final class CoolifyCommand implements TabExecutor {
    private static final List<String> SUBCOMMANDS = List.of(
            "list", "logs", "book", "deployments", "deploylog", "deploy", "redeploy",
            "start", "stop", "restart", "bind", "build", "rebuild", "unbind", "info", "reload", "help");

    private final CoolifyBridgePlugin plugin;

    public CoolifyCommand(CoolifyBridgePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "help" : args[0].toLowerCase(Locale.ROOT);
        Actions actions = plugin.actions();
        switch (sub) {
            case "list" -> actions.list(sender);
            case "logs" -> withResource(sender, args, r -> actions.runtimeLogs(sender, r, arg(args, 2), false));
            case "book" -> withResource(sender, args, r -> actions.runtimeLogs(sender, r, arg(args, 2), true));
            case "deployments" -> withResource(sender, args, r -> actions.deployments(sender, r));
            case "deploylog" -> {
                if (args.length < 2) {
                    usage(sender, "/coolify deploylog <deployment-uuid>");
                } else {
                    actions.deploymentLog(sender, args[1]);
                }
            }
            case "deploy", "redeploy" -> withResource(sender, args,
                    r -> actions.deploy(sender, r, "force".equalsIgnoreCase(arg(args, 2))));
            case "start" -> withResource(sender, args, r -> actions.power(sender, r, CoolifyClient.Action.START));
            case "stop" -> withResource(sender, args, r -> actions.power(sender, r, CoolifyClient.Action.STOP));
            case "restart" -> withResource(sender, args, r -> actions.power(sender, r, CoolifyClient.Action.RESTART));
            case "bind" -> bind(sender, args);
            case "build" -> {
                if (actions.check(sender, Actions.PERM_ADMIN)) {
                    int n = plugin.cache().loaded() ? plugin.builder().buildMissing() : 0;
                    sender.sendMessage(Actions.prefix().append(Component.text(n == 0
                            ? "Nothing to build: every resource already has a bound block (or resources are not loaded yet)."
                            : "Built " + n + " panel(s) in front of the spawn.", NamedTextColor.GREEN)));
                }
            }
            case "rebuild" -> {
                if (actions.check(sender, Actions.PERM_ADMIN)) {
                    if (!plugin.cache().loaded()) {
                        sender.sendMessage(Actions.prefix().append(Component.text(
                                "Coolify resources are not loaded yet.", NamedTextColor.RED)));
                    } else {
                        int n = plugin.builder().rebuild();
                        sender.sendMessage(Actions.prefix().append(Component.text(
                                "Removed the panels and built " + n + " new one(s).", NamedTextColor.GREEN)));
                    }
                }
            }
            case "unbind" -> unbind(sender);
            case "info" -> info(sender);
            case "reload" -> {
                if (actions.check(sender, Actions.PERM_ADMIN)) {
                    plugin.reload();
                    sender.sendMessage(Actions.prefix().append(Component.text(
                            "Reloaded config.yml and bindings.yml.", NamedTextColor.GREEN)));
                }
            }
            default -> help(sender);
        }
        return true;
    }

    private void bind(CommandSender sender, String[] args) {
        if (!plugin.actions().check(sender, Actions.PERM_ADMIN)) {
            return;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only a player can bind the block they look at.");
            return;
        }
        if (args.length < 2) {
            usage(sender, "/coolify bind <resource>  (look at a button, lever, lectern, sign or any block)");
            return;
        }
        Resource r = resolve(sender, args[1]);
        if (r == null) {
            return;
        }
        Block block = player.getTargetBlockExact(6);
        if (block == null || block.getType() == Material.AIR) {
            sender.sendMessage(Actions.prefix().append(Component.text(
                    "Look at a block within 6 blocks.", NamedTextColor.RED)));
            return;
        }
        Binding.Role role = Binding.Role.forMaterial(block.getType());
        Binding binding = new Binding(Binding.key(block), r.uuid(), role);
        plugin.bindings().put(binding);
        plugin.dashboard().refresh(binding);
        String what = switch (role) {
            case DEPLOY -> "Pressing this button redeploys " + r.name() + ".";
            case POWER -> "This lever starts (ON) and stops (OFF) " + r.name() + ", and follows its state.";
            case LOGS -> r.kind() == Resource.Kind.APPLICATION
                    ? "Right-click this lectern for the latest deployment log, sneak + right-click for runtime logs."
                    : "Right-click this lectern for the runtime logs of " + r.name() + ".";
            case SIGN -> "This sign shows the status of " + r.name() + ".";
            case LAMP -> "This block now shows the status of " + r.name() + " by its color.";
        };
        sender.sendMessage(Actions.prefix().append(Component.text("Bound. " + what, NamedTextColor.GREEN)));
    }

    private void unbind(CommandSender sender) {
        if (!plugin.actions().check(sender, Actions.PERM_ADMIN)) {
            return;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only a player can unbind the block they look at.");
            return;
        }
        Block block = player.getTargetBlockExact(6);
        Binding removed = block == null ? null : plugin.bindings().remove(block);
        sender.sendMessage(Actions.prefix().append(removed == null
                ? Component.text("That block is not bound.", NamedTextColor.GRAY)
                : Component.text("Binding removed.", NamedTextColor.YELLOW)));
    }

    private void info(CommandSender sender) {
        if (!plugin.actions().check(sender, Actions.PERM_VIEW)) {
            return;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only a player can inspect the block they look at.");
            return;
        }
        Block block = player.getTargetBlockExact(6);
        Binding b = block == null ? null : plugin.bindings().get(block);
        if (b == null) {
            sender.sendMessage(Actions.prefix().append(Component.text("That block is not bound.", NamedTextColor.GRAY)));
            return;
        }
        Resource r = plugin.cache().byUuid(b.resourceUuid());
        sender.sendMessage(Actions.prefix().append(Component.text(
                b.role().id() + " → " + (r == null ? b.resourceUuid() + " (not found)" : r.name() + " (" + r.status() + ")"),
                NamedTextColor.WHITE)));
    }

    private void help(CommandSender sender) {
        sender.sendMessage(Actions.prefix().append(Component.text("Commands", NamedTextColor.WHITE)));
        String[][] lines = {
                {"list", "resources and their status"},
                {"logs <resource> [part]", "last runtime log lines in chat"},
                {"book <resource> [part]", "runtime logs as a book"},
                {"deployments <app>", "latest deployments, with their logs"},
                {"deploy <resource> [force]", "redeploy"},
                {"start|stop|restart <resource>", "control a resource"},
                {"bind <resource>", "bind the block you look at"},
                {"build", "build a panel for each resource without a bound block"},
                {"rebuild", "remove all panels and build them again"},
                {"unbind | info", "remove or inspect the binding of the block you look at"},
                {"reload", "reload config.yml and bindings.yml"},
        };
        for (String[] l : lines) {
            sender.sendMessage(Component.text(" /coolify " + l[0], NamedTextColor.AQUA)
                    .append(Component.text("  " + l[1], NamedTextColor.GRAY)));
        }
    }

    private void withResource(CommandSender sender, String[] args, java.util.function.Consumer<Resource> action) {
        if (args.length < 2) {
            usage(sender, "/coolify " + args[0].toLowerCase(Locale.ROOT) + " <resource>");
            return;
        }
        Resource r = resolve(sender, args[1]);
        if (r != null) {
            action.accept(r);
        }
    }

    private Resource resolve(CommandSender sender, String query) {
        Resource r = plugin.cache().find(query);
        if (r == null) {
            sender.sendMessage(Actions.prefix().append(Component.text(plugin.cache().loaded()
                    ? "No resource named " + query + ". Try /coolify list."
                    : "Coolify resources are not loaded yet.", NamedTextColor.RED)));
        }
        return r;
    }

    private static void usage(CommandSender sender, String usage) {
        sender.sendMessage(Actions.prefix().append(Component.text("Usage: " + usage, NamedTextColor.GRAY)));
    }

    private static String arg(String[] args, int i) {
        return args.length > i ? args[i] : null;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return filter(SUBCOMMANDS, args[0]);
        }
        if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("deploylog") || sub.equals("unbind") || sub.equals("info") || sub.equals("reload") || sub.equals("build") || sub.equals("rebuild") || sub.equals("list")) {
                return List.of();
            }
            return filter(plugin.cache().slugs(), args[1]);
        }
        if (args.length == 3 && (args[0].equalsIgnoreCase("deploy") || args[0].equalsIgnoreCase("redeploy"))) {
            return filter(List.of("force"), args[2]);
        }
        return List.of();
    }

    private static List<String> filter(List<String> options, String prefix) {
        String p = prefix.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String o : options) {
            if (o.toLowerCase(Locale.ROOT).startsWith(p)) {
                out.add(o);
            }
        }
        return out;
    }
}
