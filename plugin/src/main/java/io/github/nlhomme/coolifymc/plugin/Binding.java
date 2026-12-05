package io.github.nlhomme.coolifymc.plugin;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;

import java.util.Locale;

/**
 * A block tied to a Coolify resource.
 *
 * @param key          the block position, {@code world:x:y:z}
 * @param resourceUuid the Coolify resource UUID
 * @param role         what the block does
 */
public record Binding(String key, String resourceUuid, Role role) {

    /** What a bound block does. The role follows from the block type when it is bound. */
    public enum Role {
        /** A button: redeploys the resource. */
        DEPLOY,
        /** A lever: ON starts the resource, OFF stops it, and it follows the real state. */
        POWER,
        /** A lectern: opens a book with the latest deployment log (applications) or runtime log. */
        LOGS,
        /** A sign: shows the name and the status. */
        SIGN,
        /** Any other block: becomes a colored concrete block that shows the status. */
        LAMP;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        /** The role for a block type. */
        public static Role forMaterial(Material m) {
            if (Tag.BUTTONS.isTagged(m)) {
                return DEPLOY;
            }
            if (m == Material.LEVER) {
                return POWER;
            }
            if (m == Material.LECTERN) {
                return LOGS;
            }
            if (Tag.ALL_SIGNS.isTagged(m)) {
                return SIGN;
            }
            return LAMP;
        }
    }

    public static String key(Block block) {
        return key(block.getLocation());
    }

    public static String key(Location loc) {
        return loc.getWorld().getName() + ":" + loc.getBlockX() + ":" + loc.getBlockY() + ":" + loc.getBlockZ();
    }
}
