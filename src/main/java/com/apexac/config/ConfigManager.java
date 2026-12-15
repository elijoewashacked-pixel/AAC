package com.apexac.config;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.AtomicMoveNotSupportedException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Level;

/** Loads all bundled YAML files as one transaction, retaining the previous snapshot on failure. */
public final class ConfigManager {
    public static final List<String> CONFIG_FILES = List.of(
            "config.yml", "checks.yml", "combat.yml", "movement.yml", "vehicles.yml",
            "mitigation.yml", "punishments.yml", "alerts.yml", "messages.yml",
            "database.yml", "integrations.yml", "debug.yml"
    );
    public static final int MIN_HISTORY_SAMPLES = 5;
    public static final int MAX_HISTORY_SAMPLES = 500;
    public static final int DEFAULT_HISTORY_SAMPLES = 40;

    private final JavaPlugin plugin;
    private volatile Map<String, FileConfiguration> loadedConfigs = Map.of();
    private volatile boolean debugEnabled;

    public ConfigManager(JavaPlugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    public boolean loadAll() {
        File dataFolder = plugin.getDataFolder();
        try {
            Files.createDirectories(dataFolder.toPath());
            Files.createDirectories(new File(dataFolder, "history").toPath());
            Files.createDirectories(new File(dataFolder, "logs").toPath());
        } catch (IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "Could not create APEX AC data directories.", ex);
            return false;
        }

        Map<String, FileConfiguration> nextConfigs = new LinkedHashMap<>();
        for (String fileName : CONFIG_FILES) {
            File target = new File(dataFolder, fileName);
            try {
                if (!target.exists() && !copyDefaultResource(fileName, target)) {
                    throw new IOException("Bundled resource is missing: " + fileName);
                }
                YamlConfiguration yaml = new YamlConfiguration();
                yaml.load(target);
                nextConfigs.put(fileName, yaml);
            } catch (IOException | InvalidConfigurationException ex) {
                plugin.getLogger().log(Level.SEVERE, "Failed to load " + fileName + "; keeping the previous configuration snapshot.", ex);
                return false;
            }
        }

        FileConfiguration main = nextConfigs.get("config.yml");
        FileConfiguration debug = nextConfigs.get("debug.yml");
        boolean nextDebug = main.getBoolean("debug", false) || debug.getBoolean("enabled", false);
        this.loadedConfigs = Collections.unmodifiableMap(new LinkedHashMap<>(nextConfigs));
        this.debugEnabled = nextDebug;
        return true;
    }

    public boolean reloadAll() { return loadAll(); }

    /** Persists a boolean setting for a known bundled configuration file. */
    public synchronized boolean setBooleanAndSave(String fileName, String path, boolean value) {
        if (fileName == null || !CONFIG_FILES.contains(fileName) || path == null || path.isBlank()) return false;
        FileConfiguration config = loadedConfigs.get(fileName);
        if (config == null) return false;
        Object previous = config.get(path);
        config.set(path, value);
        Path root = plugin.getDataFolder().toPath().toAbsolutePath().normalize();
        Path target = root.resolve(fileName).normalize();
        Path temporary = null;
        try {
            Files.createDirectories(root);
            if (!target.startsWith(root)) throw new IOException("Configuration path escaped the plugin data folder.");
            temporary = Files.createTempFile(root, ".apexac-config-", ".tmp");
            config.save(temporary.toFile());
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException ex) {
            config.set(path, previous);
            plugin.getLogger().log(Level.SEVERE, "Could not save " + fileName + " setting " + path + ".", ex);
            return false;
        } finally {
            if (temporary != null) {
                try { Files.deleteIfExists(temporary); }
                catch (IOException ex) { plugin.getLogger().log(Level.FINE, "Could not remove temporary configuration file.", ex); }
            }
        }
    }

    public FileConfiguration get(String fileName) {
        return fileName == null ? null : loadedConfigs.get(fileName);
    }

    public Map<String, FileConfiguration> getAll() { return loadedConfigs; }
    public boolean isDebugEnabled() { return debugEnabled; }
    public void setDebugEnabled(boolean enabled) { this.debugEnabled = enabled; }

    public int getMaxHistorySamples() {
        FileConfiguration cfg = get("config.yml");
        int configured = cfg == null ? DEFAULT_HISTORY_SAMPLES : cfg.getInt("max-history-samples", DEFAULT_HISTORY_SAMPLES);
        return Math.max(MIN_HISTORY_SAMPLES, Math.min(MAX_HISTORY_SAMPLES, configured));
    }

    private boolean copyDefaultResource(String fileName, File target) throws IOException {
        try (InputStream in = plugin.getResource(fileName)) {
            if (in == null) {
                plugin.getLogger().log(Level.SEVERE, "Missing bundled resource: {0}", fileName);
                return false;
            }
            Files.copy(in, target.toPath());
            return true;
        }
    }
}
