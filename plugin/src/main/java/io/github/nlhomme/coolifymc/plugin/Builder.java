package io.github.nlhomme.coolifymc.plugin;
import io.github.nlhomme.coolifymc.core.Resource;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.FaceAttachable;
import java.util.ArrayList;
import java.util.List;
/**
 * Builds the control room: one 3x3 panel per Coolify resource that has no bound block yet, in a
 * grid in front of the world spawn, and binds every block of it. Main thread only.
 *
 * <pre>
 *   top     lamp   lamp   lamp        status lamps (concrete)
 *   middle  lever  sign   button      start/stop, name and status, redeploy
 *   bottom  brick  lectern brick      logs
 * </pre>
 * The panel faces south (+Z), against a back wall of stone bricks.
 */
public final class Builder {
    private static final int PER_ROW = 5;
    private static final int SPACING_X = 4;
    private static final int SPACING_Z = 6;
    private final CoolifyBridgePlugin plugin;
    public Builder(CoolifyBridgePlugin plugin) {
        this.plugin = plugin;
    }
    /** Builds a panel for each resource without any bound block. Returns how many were built. */
    public int buildMissing() {
        List<Resource> missing = new ArrayList<>();
        for (Resource r : plugin.cache().resources()) {
            if (plugin.bindings().forResource(r.uuid()).isEmpty()) {
                missing.add(r);
            }
        }
        missing.sort(java.util.Comparator.comparing(Resource::name, String.CASE_INSENSITIVE_ORDER));
        int built = 0;
        for (Resource r : missing) {
            if (!build(r)) {
                break;
            }
            built++;
        }
        return built;
    }
    /**
     * Removes every panel of the grid (blocks and bindings), then builds them again. Panels that an
     * older version stacked on top of each other are removed too. Bound blocks outside the grid
     * are left alone. Returns how many panels were built.
     */
    public int rebuild() {
        World world = Bukkit.getWorlds().get(0);
        Location spawn = world.getSpawnLocation();
        int y = world.getHighestBlockYAt(spawn.getBlockX(), spawn.getBlockZ()) + 1;
        java.util.Set<String> bound = new java.util.HashSet<>();
        for (Binding b : plugin.bindings().all()) {
            bound.add(b.resourceUuid());
        }
        int slots = Math.max(plugin.cache().resources().size(), bound.size());
        for (int slot = 0; slot < slots; slot++) {
            int x = spawn.getBlockX() + SPACING_X * (slot % PER_ROW);
            int z = spawn.getBlockZ() - 6 - SPACING_Z * (slot / PER_ROW);
            // Panels stacked by an older version sit 3 blocks above each other: clear 3 blocks per slot.
            for (int dy = 0; dy < 3 + 3 * slots; dy++) {
                for (int dx = 0; dx < 3; dx++) {
                    for (int dz = -1; dz <= 0; dz++) {
                        Block block = world.getBlockAt(x + dx, y + dy, z + dz);
                        plugin.bindings().remove(block);
                        block.setType(Material.AIR, false);
                    }
                }
            }
        }
        return buildMissing();
    }

    private boolean build(Resource r) {
        World world = Bukkit.getWorlds().get(0);
        Location spawn = world.getSpawnLocation();
        // The ground at the spawn column, which no panel covers: the same height for every slot.
        int y = world.getHighestBlockYAt(spawn.getBlockX(), spawn.getBlockZ()) + 1;
        for (int slot = 0; slot < 1000; slot++) {
            int x = spawn.getBlockX() + SPACING_X * (slot % PER_ROW);
            int z = spawn.getBlockZ() - 6 - SPACING_Z * (slot / PER_ROW);
            // A slot is free when its middle block is air and not bound.
            Block middle = world.getBlockAt(x + 1, y + 1, z);
            if (middle.getType() == Material.AIR && plugin.bindings().get(middle) == null) {
                place(world, x, y, z, r);
                return true;
            }
        }
        plugin.getLogger().warning("No free place left to build a panel for " + r.name() + ".");
        return false;
    }
    private void place(World w, int x, int y, int z, Resource r) {
        Material wall = Material.STONE_BRICKS;
        for (int dx = 0; dx < 3; dx++) {
            for (int dy = 0; dy < 3; dy++) {
                w.getBlockAt(x + dx, y + dy, z - 1).setType(wall, false);
            }
        }
        w.getBlockAt(x, y, z).setType(wall, false);
        w.getBlockAt(x + 2, y, z).setType(wall, false);
        for (int dx = 0; dx < 3; dx++) {
            bind(w.getBlockAt(x + dx, y + 2, z), Material.GRAY_CONCRETE, null, r);
        }
        bind(w.getBlockAt(x, y + 1, z), Material.LEVER, BlockFace.SOUTH, r);
        bind(w.getBlockAt(x + 1, y + 1, z), Material.OAK_WALL_SIGN, BlockFace.SOUTH, r);
        bind(w.getBlockAt(x + 2, y + 1, z), Material.STONE_BUTTON, BlockFace.SOUTH, r);
        bind(w.getBlockAt(x + 1, y, z), Material.LECTERN, BlockFace.SOUTH, r);
        plugin.getLogger().info("Built a panel for " + r.name() + " at " + w.getName() + " " + x + " " + y + " " + z + ".");
    }
    private void bind(Block block, Material type, BlockFace facing, Resource r) {
        block.setType(type, false);
        BlockData data = block.getBlockData();
        if (facing != null && data instanceof Directional d) {
            d.setFacing(facing);
        }
        if (data instanceof FaceAttachable f) {
            f.setAttachedFace(FaceAttachable.AttachedFace.WALL);
        }
        block.setBlockData(data, false);
        Binding binding = new Binding(Binding.key(block), r.uuid(), Binding.Role.forMaterial(type));
        plugin.bindings().put(binding);
        plugin.dashboard().refresh(binding);
    }
}
