package io.github.nlhomme.coolifymc.plugin;

import io.github.nlhomme.coolifymc.core.LogFormatter;
import io.github.nlhomme.coolifymc.core.Resource;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Sign;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Powerable;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;

/** Makes bound blocks show the state of their resource. Main thread only. */
public final class Dashboard {
    private final BindingStore bindings;
    private final StateCache cache;

    public Dashboard(BindingStore bindings, StateCache cache) {
        this.bindings = bindings;
        this.cache = cache;
    }

    /** Updates every bound block whose chunk is loaded. */
    public void refreshAll() {
        for (Binding b : bindings.all()) {
            refresh(b);
        }
    }

    public void refreshResource(String uuid) {
        for (Binding b : bindings.forResource(uuid)) {
            refresh(b);
        }
    }

    public void refresh(Binding b) {
        Block block = BindingStore.block(b);
        if (block == null || !block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)) {
            return;
        }
        Resource r = cache.byUuid(b.resourceUuid());
        Resource.State state = cache.loaded() ? cache.shownState(r) : Resource.State.UNKNOWN;
        switch (b.role()) {
            case LAMP -> {
                Material m = lampMaterial(r == null ? Resource.State.UNKNOWN : state);
                if (block.getType() != m) {
                    block.setType(m, false);
                }
            }
            case SIGN -> updateSign(block, r, state);
            case POWER -> updateLever(block, r, state);
            case DEPLOY, LOGS -> {
                // Nothing to show.
            }
        }
    }

    private void updateLever(Block block, Resource r, Resource.State state) {
        if (r == null || state == Resource.State.UNKNOWN) {
            return;
        }
        boolean on = state != Resource.State.STOPPED;
        StateCache.PendingPower p = cache.pending(r.uuid());
        if (p != null) {
            if (p.running() == on) {
                cache.clearPending(r.uuid());
            } else {
                on = p.running();
            }
        }
        setPowered(block, on);
    }

    /** Moves a lever without a player, and updates the redstone around it. */
    public static void setPowered(Block block, boolean on) {
        BlockData data = block.getBlockData();
        if (data instanceof Powerable powerable && powerable.isPowered() != on) {
            powerable.setPowered(on);
            block.setBlockData(powerable, true);
        }
    }

    private void updateSign(Block block, Resource r, Resource.State state) {
        BlockState bs = block.getState();
        if (!(bs instanceof Sign sign)) {
            return;
        }
        SignSide front = sign.getSide(Side.FRONT);
        Component name = Component.text(r == null ? "(missing)" : LogFormatter.truncate(r.name(), 15), NamedTextColor.BLACK);
        Component status = Component.text(r == null ? "not found" : StateCache.label(state), color(state));
        Component kind = Component.text(r == null ? "" : StateCache.kindLabel(r), NamedTextColor.DARK_GRAY);
        Component[] lines = {Component.text("[Coolify]", NamedTextColor.DARK_PURPLE), name, status, kind};
        boolean changed = false;
        for (int i = 0; i < lines.length; i++) {
            if (!lines[i].equals(front.line(i))) {
                front.line(i, lines[i]);
                changed = true;
            }
        }
        if (changed) {
            sign.setWaxed(true);
            sign.update(true, false);
        }
    }

    public static Material lampMaterial(Resource.State state) {
        return switch (state) {
            case RUNNING -> Material.LIME_CONCRETE;
            case STARTING -> Material.YELLOW_CONCRETE;
            case DEGRADED -> Material.ORANGE_CONCRETE;
            case STOPPED -> Material.RED_CONCRETE;
            case UNKNOWN -> Material.GRAY_CONCRETE;
        };
    }

    public static TextColor color(Resource.State state) {
        return switch (state) {
            case RUNNING -> NamedTextColor.DARK_GREEN;
            case STARTING -> NamedTextColor.GOLD;
            case DEGRADED -> NamedTextColor.GOLD;
            case STOPPED -> NamedTextColor.DARK_RED;
            case UNKNOWN -> NamedTextColor.GRAY;
        };
    }

    /** The chat color for a state: brighter than the sign colors. */
    public static TextColor chatColor(Resource.State state) {
        return switch (state) {
            case RUNNING -> NamedTextColor.GREEN;
            case STARTING -> NamedTextColor.YELLOW;
            case DEGRADED -> NamedTextColor.GOLD;
            case STOPPED -> NamedTextColor.RED;
            case UNKNOWN -> NamedTextColor.GRAY;
        };
    }
}
