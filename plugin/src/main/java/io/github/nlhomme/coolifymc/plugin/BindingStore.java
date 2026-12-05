package io.github.nlhomme.coolifymc.plugin;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/** The bindings, saved in {@code plugins/CoolifyBridge/bindings.yml}. Main thread only. */
public final class BindingStore {
    private final File file;
    private final Logger log;
    private final Map<String, Binding> byKey = new LinkedHashMap<>();

    public BindingStore(File file, Logger log) {
        this.file = file;
        this.log = log;
    }

    public void load() {
        byKey.clear();
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection section = yaml.getConfigurationSection("bindings");
        if (section == null) {
            return;
        }
        for (String id : section.getKeys(false)) {
            ConfigurationSection b = section.getConfigurationSection(id);
            if (b == null) {
                continue;
            }
            try {
                Binding binding = new Binding(
                        b.getString("block"),
                        b.getString("resource"),
                        Binding.Role.valueOf(b.getString("role", "LAMP").toUpperCase(java.util.Locale.ROOT)));
                if (binding.key() != null && binding.resourceUuid() != null) {
                    byKey.put(binding.key(), binding);
                }
            } catch (IllegalArgumentException e) {
                log.warning("Skipping binding " + id + " in bindings.yml: " + e.getMessage());
            }
        }
    }

    public void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        int i = 0;
        for (Binding b : byKey.values()) {
            String path = "bindings.b" + (i++);
            yaml.set(path + ".block", b.key());
            yaml.set(path + ".resource", b.resourceUuid());
            yaml.set(path + ".role", b.role().id());
        }
        try {
            yaml.save(file);
        } catch (IOException e) {
            log.severe("Cannot save " + file + ": " + e.getMessage());
        }
    }

    public Binding get(Block block) {
        return byKey.get(Binding.key(block));
    }

    public void put(Binding binding) {
        byKey.put(binding.key(), binding);
        save();
    }

    public Binding remove(Block block) {
        Binding removed = byKey.remove(Binding.key(block));
        if (removed != null) {
            save();
        }
        return removed;
    }

    public Collection<Binding> all() {
        return List.copyOf(byKey.values());
    }

    public List<Binding> forResource(String uuid) {
        List<Binding> out = new ArrayList<>();
        for (Binding b : byKey.values()) {
            if (b.resourceUuid().equals(uuid)) {
                out.add(b);
            }
        }
        return out;
    }

    /** The block of a binding, or null when its world is not loaded. */
    public static Block block(Binding b) {
        String[] parts = b.key().split(":");
        if (parts.length != 4) {
            return null;
        }
        World world = Bukkit.getWorld(parts[0]);
        if (world == null) {
            return null;
        }
        try {
            return world.getBlockAt(Integer.parseInt(parts[1]), Integer.parseInt(parts[2]), Integer.parseInt(parts[3]));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
