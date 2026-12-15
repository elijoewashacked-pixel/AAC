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

    /** Persists one boolean setting using the same rollback-safe multi-file path. */
    public boolean setBooleanAndSave(String fileName, String path, boolean value) {
        if (fileName == null || !CONFIG_FILES.contains(fileName) || path == null || path.isBlank()) return false;
        return setBooleansAndSave(Map.of(fileName, Map.of(path, value)));
    }

    /**
     * Persists a small group of boolean settings together. All YAML files are staged before
     * any target is replaced; on a commit failure, already-replaced targets are restored
     * from backups and the in-memory snapshot is rolled back.
     */
    public synchronized boolean setBooleansAndSave(Map<String, Map<String, Boolean>> updates) {
        if (updates == null || updates.isEmpty()) return false;
        Map<String, Map<String, Object>> previousValues = new LinkedHashMap<>();
        Map<String, Path> stagedFiles = new LinkedHashMap<>();
        Map<String, Path> backupFiles = new LinkedHashMap<>();
        List<String> committed = new java.util.ArrayList<>();
        java.util.Set<String> retainedBackups = new java.util.HashSet<>();
        Path root = plugin.getDataFolder().toPath().toAbsolutePath().normalize();

        try {
            Files.createDirectories(root);
            for (Map.Entry<String, Map<String, Boolean>> fileUpdate : updates.entrySet()) {
                String fileName = fileUpdate.getKey();
                Map<String, Boolean> values = fileUpdate.getValue();
                if (fileName == null || !CONFIG_FILES.contains(fileName) || values == null || values.isEmpty()) {
                    throw new IOException("Unknown configuration file or empty setting update.");
                }
                FileConfiguration config = loadedConfigs.get(fileName);
                if (config == null) throw new IOException("Configuration is not loaded: " + fileName);
                Map<String, Object> filePrevious = new LinkedHashMap<>();
                previousValues.put(fileName, filePrevious);
                for (Map.Entry<String, Boolean> setting : values.entrySet()) {
                    String path = setting.getKey();
                    if (path == null || path.isBlank() || setting.getValue() == null) {
                        throw new IOException("Invalid boolean setting in " + fileName);
                    }
                    filePrevious.put(path, config.get(path));
                    config.set(path, setting.getValue());
                }

                Path target = root.resolve(fileName).normalize();
                if (!target.startsWith(root)) throw new IOException("Configuration path escaped the plugin data folder.");
                Path staged = Files.createTempFile(root, ".apexac-config-", ".tmp");
                Path backup = Files.createTempFile(root, ".apexac-backup-", ".tmp");
                stagedFiles.put(fileName, staged);
                backupFiles.put(fileName, backup);
                config.save(staged.toFile());
                Files.copy(target, backup, StandardCopyOption.REPLACE_EXISTING);
            }

            for (String fileName : updates.keySet()) {
                Path target = root.resolve(fileName).normalize();
                Path staged = stagedFiles.get(fileName);
                try {
                    Files.move(staged, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException ignored) {
                    Files.move(staged, target, StandardCopyOption.REPLACE_EXISTING);
                }
                committed.add(fileName);
            }
            return true;
        } catch (IOException ex) {
            for (Map.Entry<String, Map<String, Object>> filePrevious : previousValues.entrySet()) {
                FileConfiguration config = loadedConfigs.get(filePrevious.getKey());
                if (config != null) filePrevious.getValue().forEach(config::set);
            }
            for (String fileName : committed) {
                Path backup = backupFiles.get(fileName);
                Path target = root.resolve(fileName).normalize();
                try {
                    if (backup != null && Files.exists(backup)) {
                        Files.move(backup, target, StandardCopyOption.REPLACE_EXISTING);
                    }
                } catch (IOException restoreFailure) {
                    retainedBackups.add(fileName);
                    plugin.getLogger().log(Level.SEVERE,
                            "Could not restore configuration file after a failed settings update: " + fileName
                                    + ". Original backup retained at " + backup,
                            restoreFailure);
                }
            }
            plugin.getLogger().log(Level.SEVERE, "Could not save APEX AC configuration settings; previous settings were restored where possible.", ex);
            return false;
        } finally {
            for (Path path : stagedFiles.values()) {
                try { Files.deleteIfExists(path); }
                catch (IOException ex) { plugin.getLogger().log(Level.FINE, "Could not remove staged configuration file.", ex); }
            }
            for (Map.Entry<String, Path> backup : backupFiles.entrySet()) {
                if (retainedBackups.contains(backup.getKey())) continue;
                try { Files.deleteIfExists(backup.getValue()); }
                catch (IOException ex) { plugin.getLogger().log(Level.FINE, "Could not remove configuration backup.", ex); }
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
