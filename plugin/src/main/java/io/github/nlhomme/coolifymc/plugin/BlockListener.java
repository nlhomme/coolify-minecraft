package io.github.nlhomme.coolifymc.plugin;

import io.github.nlhomme.coolifymc.core.CoolifyClient;
import io.github.nlhomme.coolifymc.core.Resource;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.block.Block;
import org.bukkit.block.data.Powerable;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.EquipmentSlot;

/** Reacts to players using bound blocks, and protects those blocks. */
public final class BlockListener implements Listener {
    private final CoolifyBridgePlugin plugin;

    public BlockListener(CoolifyBridgePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Block block = event.getClickedBlock();
        if (block == null) {
            return;
        }
        Binding binding = plugin.bindings().get(block);
        if (binding == null) {
            return;
        }
        Player player = event.getPlayer();
        Resource r = plugin.cache().byUuid(binding.resourceUuid());
        if (r == null) {
            if (binding.role() != Binding.Role.DEPLOY) {
                event.setUseInteractedBlock(Event.Result.DENY);
            }
            player.sendMessage(Actions.prefix().append(Component.text(plugin.cache().loaded()
                    ? "This block is bound to a resource Coolify no longer lists (" + binding.resourceUuid() + ")."
                    : "Coolify resources are not loaded yet.", NamedTextColor.RED)));
            return;
        }
        switch (binding.role()) {
            case DEPLOY -> plugin.actions().deploy(player, r, false);
            case POWER -> {
                // The lever moves when Coolify accepts the request, not on the click.
                event.setUseInteractedBlock(Event.Result.DENY);
                event.setUseItemInHand(Event.Result.DENY);
                boolean on = block.getBlockData() instanceof Powerable p && p.isPowered();
                plugin.actions().power(player, r, on ? CoolifyClient.Action.STOP : CoolifyClient.Action.START);
            }
            case LOGS -> {
                event.setUseInteractedBlock(Event.Result.DENY);
                event.setUseItemInHand(Event.Result.DENY);
                if (r.kind() == Resource.Kind.APPLICATION && !player.isSneaking()) {
                    plugin.actions().latestDeploymentLog(player, r);
                } else {
                    plugin.actions().runtimeLogs(player, r, null, true);
                }
            }
            case SIGN -> {
                // Waxed signs cannot be edited; show the details in chat instead.
                event.setUseInteractedBlock(Event.Result.DENY);
                Resource.State state = plugin.cache().shownState(r);
                player.sendMessage(Actions.prefix()
                        .append(Component.text(r.name() + ": ", NamedTextColor.WHITE))
                        .append(Component.text(r.status() == null ? "?" : r.status(), Dashboard.chatColor(state)))
                        .append(Component.space())
                        .append(Actions.button("logs", "/coolify logs " + r.uuid(), "Show runtime logs")));
            }
            case LAMP -> {
                // A plain block: nothing to do on click.
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Binding binding = plugin.bindings().get(event.getBlock());
        if (binding == null) {
            return;
        }
        Player player = event.getPlayer();
        if (!player.hasPermission(Actions.PERM_ADMIN) || !player.isSneaking()) {
            event.setCancelled(true);
            player.sendMessage(Actions.prefix().append(Component.text(
                    "This block is bound to Coolify. Sneak and break it with coolify.admin, or use /coolify unbind.",
                    NamedTextColor.GRAY)));
            return;
        }
        plugin.bindings().remove(event.getBlock());
        player.sendMessage(Actions.prefix().append(Component.text("Binding removed.", NamedTextColor.YELLOW)));
    }

    @EventHandler(ignoreCancelled = true)
    public void onBurn(BlockBurnEvent event) {
        if (plugin.bindings().get(event.getBlock()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(b -> plugin.bindings().get(b) != null);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(b -> plugin.bindings().get(b) != null);
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        String prefix = event.getWorld().getName() + ":";
        for (Binding b : plugin.bindings().all()) {
            if (!b.key().startsWith(prefix)) {
                continue;
            }
            Block block = BindingStore.block(b);
            if (block != null && block.getX() >> 4 == event.getChunk().getX() && block.getZ() >> 4 == event.getChunk().getZ()) {
                // Change blocks on the next tick, not while the chunk is loading.
                plugin.getServer().getScheduler().runTask(plugin, () -> plugin.dashboard().refresh(b));
            }
        }
    }
}
