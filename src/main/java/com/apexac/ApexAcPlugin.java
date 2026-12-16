package com.apexac;

import com.apexac.alert.AlertService;
import com.apexac.api.ApexAcAPI;
import com.apexac.check.CheckBootstrap;
import com.apexac.check.CheckManager;
import com.apexac.check.CheckRegistry;
import com.apexac.combat.CombatTrackerListener;
import com.apexac.combat.CombatTrackingService;
import com.apexac.command.ApexAcCommand;
import com.apexac.command.CustomizeMenu;
import com.apexac.config.ConfigManager;
import com.apexac.diagnostics.DiagnosticsService;
import com.apexac.evidence.EvidenceService;
import com.apexac.integration.DiscordWebhookService;
import com.apexac.listener.PlayerLifecycleListener;
import com.apexac.listener.RuntimeCleanupListener;
import com.apexac.mitigation.MitigationPolicy;
import com.apexac.mitigation.MovementCollisionMitigationListener;
import com.apexac.movement.MovementTrackerListener;
import com.apexac.movement.MovementTrackingService;
import com.apexac.packet.PacketDrainTask;
import com.apexac.packet.PacketEventsBridge;
import com.apexac.packet.PacketLifecycleListener;
import com.apexac.packet.PacketObservationService;
import com.apexac.player.PlayerTracker;
import com.apexac.punishment.PunishmentManager;
import com.apexac.storage.DatabaseManager;
import com.apexac.violation.ViolationEngine;
import com.apexac.violation.ViolationPipeline;
import com.github.retrooper.packetevents.PacketEvents;
import io.github.retrooper.packetevents.factory.spigot.SpigotPacketEventsBuilder;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.Map;

/** Main lifecycle for the complete APEX AC monitoring/review pipeline. */
public final class ApexAcPlugin extends JavaPlugin {
    private ConfigManager configManager;
    private PlayerTracker playerTracker;
    private CheckRegistry checkRegistry;
    private MitigationPolicy mitigationPolicy;
    private DiagnosticsService diagnosticsService;
    private MovementTrackingService movementTrackingService;
    private CombatTrackingService combatTrackingService;
    private PacketObservationService packetObservationService;
    private PacketEventsBridge packetEventsBridge;
    private PacketDrainTask packetDrainTask;
    private boolean packetIntegrationAvailable;
    private boolean bundledPacketEventsLoaded;
    private boolean bundledPacketEventsInitialized;
    private boolean externalPacketEventsDetected;
    private volatile boolean malformedPacketMitigationEnabled;
    private volatile boolean collisionCorrectionEnabled;
    private ViolationEngine violationEngine;
    private DatabaseManager databaseManager;
    private EvidenceService evidenceService;
    private AlertService alertService;
    private PunishmentManager punishmentManager;
    private ViolationPipeline violationPipeline;
    private CheckManager checkManager;
    private ApexAcAPI api;
    private CustomizeMenu customizeMenu;
    private AutoCloseable cultBridgeRegistration;


    @Override
    public void onLoad() {
        // Bundled mode: APEX owns this PacketEvents instance. Do not start a second copy
        // when the standalone PacketEvents plugin is also installed.
        if (getServer().getPluginManager().getPlugin("packetevents") != null) {
            externalPacketEventsDetected = true;
            return;
        }
        try {
            PacketEvents.setAPI(SpigotPacketEventsBuilder.build(this));
            // Set this as soon as the API object exists so partial load failures can still be terminated.
            bundledPacketEventsLoaded = true;
            PacketEvents.getAPI().getSettings().checkForUpdates(false).debug(false).reEncodeByDefault(false);
            PacketEvents.getAPI().load();
            bundledPacketEventsLoaded = true;
        } catch (LinkageError | RuntimeException ex) {
            getLogger().log(java.util.logging.Level.SEVERE,
                    "Could not load bundled PacketEvents. Packet-dependent checks will stay unavailable.", ex);
            // Do not clear bundledPacketEventsLoaded here: it is set immediately after
            // setAPI succeeds. If load() fails part-way through, onDisable must still
            // attempt terminate() on the partially loaded instance.
        }
    }

    @Override
    public void onEnable() {
        configManager = new ConfigManager(this);
        if (!configManager.loadAll()) {
            getLogger().severe("APEX AC could not load its required configuration files; disabling plugin.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        initializeBundledPacketEvents();

        playerTracker = new PlayerTracker(configManager.getMaxHistorySamples());
        checkRegistry = new CheckRegistry();
        mitigationPolicy = new MitigationPolicy();
        diagnosticsService = new DiagnosticsService(this, configManager, checkRegistry);
        movementTrackingService = new MovementTrackingService(configManager.getMaxHistorySamples());
        combatTrackingService = new CombatTrackingService();
        packetObservationService = new PacketObservationService(512);

        var databaseCfg = configManager.get("database.yml");
        boolean databaseEnabled = databaseCfg != null && databaseCfg.getBoolean("enabled", true)
                && "sqlite".equalsIgnoreCase(databaseCfg.getString("type", "sqlite"));
        String databaseName = databaseCfg == null ? "data.db" : databaseCfg.getString("sqlite.file", "data.db");
        File databaseFile = resolveDataFile(databaseName);
        boolean retentionEnabled = databaseCfg != null && databaseCfg.getBoolean("retention.enabled", true);
        int retentionDays = retentionEnabled && databaseCfg != null
                ? databaseCfg.getInt("retention.days", 30) : 0;
        int maxPendingWrites = databaseCfg == null ? 2048 : databaseCfg.getInt("queue.max-pending-writes", 2048);
        String journalMode = databaseCfg == null ? "WAL" : databaseCfg.getString("sqlite.journal-mode", "WAL");
        int busyTimeoutMillis = databaseCfg == null ? 5000 : databaseCfg.getInt("sqlite.busy-timeout-ms", 5000);
        databaseManager = new DatabaseManager(this, databaseFile, databaseEnabled, retentionDays,
                maxPendingWrites, journalMode, busyTimeoutMillis);
        databaseManager.start();
        evidenceService = new EvidenceService(databaseManager);

        var integrations = configManager.get("integrations.yml");
        int webhookTimeout = integrations == null ? 5 : integrations.getInt("discord.timeout-seconds", 5);
        DiscordWebhookService discord = new DiscordWebhookService(getLogger(), webhookTimeout);
        alertService = new AlertService(this, configManager, discord);
        violationEngine = new ViolationEngine(configManager.get("config.yml").getDouble("violation-half-life-seconds", 30.0));
        punishmentManager = new PunishmentManager(this, configManager, violationEngine);
        violationPipeline = new ViolationPipeline(this, violationEngine, checkRegistry, evidenceService, alertService, punishmentManager);
        checkManager = CheckBootstrap.create(checkRegistry, configManager, violationPipeline, getLogger());
        api = new ApexAcAPI(checkManager, movementTrackingService, combatTrackingService,
                violationEngine, evidenceService, violationPipeline);
        getServer().getServicesManager().register(ApexAcAPI.class, api, this, ServicePriority.Normal);

        applyReloadedSettings();
        registerListeners();
        if (!registerCommand()) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        startPacketIntegration();

        for (Player player : getServer().getOnlinePlayers()) {
            playerTracker.getOrCreate(player);
            movementTrackingService.captureFromPlayer(player, Bukkit.getCurrentTick(), player.getLocation());
            combatTrackingService.getOrCreate(player.getUniqueId());
        }

        long activeChecks = checkManager.all().stream().filter(check -> check.isEnabled()).count();
        getLogger().info("APEX AC enabled. Registered checks: " + checkManager.all().size()
                + "; active checks: " + activeChecks + "; PacketEvents: "
                + (packetIntegrationAvailable ? "connected" : "unavailable")
                + ". Use /apexac customize to configure implemented checks. Punishments remain REVIEW/off by default.");
    }

    private void initializeBundledPacketEvents() {
        var integrations = configManager.get("integrations.yml");
        boolean enabled = integrations == null || integrations.getBoolean("packetevents.enabled", true);
        if (!enabled) {
            getLogger().info("Bundled PacketEvents is disabled by integrations.yml.");
            return;
        }
        if (externalPacketEventsDetected) {
            getLogger().severe("PacketEvents integration is disabled because a standalone PacketEvents plugin is installed. Remove that JAR and restart.");
            return;
        }
        if (!bundledPacketEventsLoaded) {
            getLogger().warning("Bundled PacketEvents did not load; packet-dependent checks will remain unavailable.");
            return;
        }
        try {
            PacketEvents.getAPI().init();
            bundledPacketEventsInitialized = true;
            getLogger().info("Bundled PacketEvents initialized.");
        } catch (LinkageError | RuntimeException ex) {
            getLogger().log(java.util.logging.Level.SEVERE,
                    "Could not initialize bundled PacketEvents; packet checks are unavailable.", ex);
            bundledPacketEventsInitialized = false;
        }
    }

    private void registerListeners() {
        getServer().getPluginManager().registerEvents(
                new PlayerLifecycleListener(playerTracker, checkRegistry, mitigationPolicy), this);
        getServer().getPluginManager().registerEvents(new MovementTrackerListener(this, movementTrackingService, checkManager), this);
        getServer().getPluginManager().registerEvents(
                new MovementCollisionMitigationListener(this, movementTrackingService), this);
        getServer().getPluginManager().registerEvents(new CombatTrackerListener(combatTrackingService, checkManager), this);
        getServer().getPluginManager().registerEvents(new PacketLifecycleListener(packetObservationService), this);
        getServer().getPluginManager().registerEvents(
                new RuntimeCleanupListener(violationEngine, alertService, punishmentManager, violationPipeline), this);
        var integrationConfig = configManager.get("integrations.yml");
        boolean cultBridgeEnabled = integrationConfig != null
                && integrationConfig.getBoolean("cultac-bridge.enabled", false);
        if (cultBridgeEnabled) {
            if (getServer().getPluginManager().getPlugin("CultAC") == null) {
                getLogger().warning("CultAC observer bridge is enabled in integrations.yml, but CultAC is not installed.");
            } else {
                try {
                    Class<?> bootstrap = Class.forName(
                            "com.apexac.integration.CultFlagBridgeBootstrap", true, getClassLoader());
                    Object registration = bootstrap.getMethod(
                                    "register", JavaPlugin.class, ViolationPipeline.class, java.util.logging.Logger.class)
                            .invoke(null, this, violationPipeline, getLogger());
                    if (registration instanceof AutoCloseable closeable) {
                        cultBridgeRegistration = closeable;
                        getLogger().info("CultAC observer bridge enabled: upstream flags are copied to APEX evidence only.");
                    } else {
                        getLogger().warning("CultAC observer bridge bootstrap returned no cleanup handle.");
                    }
                } catch (ReflectiveOperationException | LinkageError ex) {
                    getLogger().log(java.util.logging.Level.WARNING,
                            "CultAC observer bridge could not be loaded; APEX will continue without it.", ex);
                }
            }
        }

        customizeMenu = new CustomizeMenu(this);
        getServer().getPluginManager().registerEvents(customizeMenu, this);
    }

    private boolean registerCommand() {
        ApexAcCommand command = new ApexAcCommand(this, diagnosticsService, customizeMenu);
        var registeredCommand = getCommand("apexac");
        if (registeredCommand == null) {
            getLogger().severe("The apexac command is missing from plugin.yml.");
            return false;
        }
        registeredCommand.setExecutor(command);
        registeredCommand.setTabCompleter(command);
        return true;
    }

    private void startPacketIntegration() {
        var packetConfig = configManager.get("integrations.yml");
        boolean packetEnabled = packetConfig == null || packetConfig.getBoolean("packetevents.enabled", true);
        if (externalPacketEventsDetected) {
            // initializeBundledPacketEvents already emitted the one actionable conflict warning.
            return;
        }
        if (!packetEnabled || !bundledPacketEventsInitialized) {
            getLogger().warning("Bundled PacketEvents is unavailable/disabled. Packet-dependent checks will remain unavailable.");
            return;
        }
        packetEventsBridge = new PacketEventsBridge(this, packetObservationService, this::isMalformedPacketMitigationEnabled);
        if (packetEventsBridge.start()) {
            packetIntegrationAvailable = true;
            packetDrainTask = new PacketDrainTask(this, packetObservationService, checkManager);
            packetDrainTask.start();
            // Packet-backed checks are enabled only after the adapter is actually running.
            CheckBootstrap.applyEnabledStates(checkManager, configManager);
        } else {
            packetIntegrationAvailable = false;
            applyPacketDependencyGate();
        }
    }

    private File resolveDataFile(String configuredName) {
        String name = configuredName == null || configuredName.isBlank() ? "data.db" : configuredName;
        java.nio.file.Path root = getDataFolder().toPath().toAbsolutePath().normalize();
        java.nio.file.Path candidate = root.resolve(name).normalize();
        if (!candidate.startsWith(root)) {
            getLogger().warning("Database file path escaped the plugin data folder; using data.db.");
            candidate = root.resolve("data.db");
        }
        return candidate.toFile();
    }

    @Override
    public void onDisable() {
        // Remove the public service registration even when startup aborts part-way through.
        getServer().getServicesManager().unregisterAll(this);
        if (packetDrainTask != null) packetDrainTask.stop();
        if (packetEventsBridge != null) packetEventsBridge.stop();
        packetIntegrationAvailable = false;
        if (bundledPacketEventsLoaded) {
            try { PacketEvents.getAPI().terminate(); }
            catch (LinkageError | RuntimeException ex) { getLogger().log(java.util.logging.Level.WARNING, "Could not terminate bundled PacketEvents cleanly.", ex); }
            bundledPacketEventsInitialized = false;
            bundledPacketEventsLoaded = false;
        }
        if (databaseManager != null) databaseManager.close();
        if (packetObservationService != null) packetObservationService.clearAll();
        if (combatTrackingService != null) combatTrackingService.clearAll();
        if (movementTrackingService != null) movementTrackingService.clearAll();
        if (playerTracker != null) playerTracker.clearAll();
        if (checkManager != null) checkManager.clear();
        if (checkRegistry != null) checkRegistry.clearAll();
        if (violationEngine != null) violationEngine.clearAll();
        if (violationPipeline != null) violationPipeline.clearAutomaticReviewState();
        if (cultBridgeRegistration != null) {
            try {
                cultBridgeRegistration.close();
            } catch (Exception ex) {
                getLogger().log(java.util.logging.Level.FINE, "Could not clear CultAC observer bridge state.", ex);
            }
            cultBridgeRegistration = null;
        }
        if (alertService != null) alertService.clear();
        if (punishmentManager != null) punishmentManager.clear();
        if (evidenceService != null) evidenceService.clearMemory();
    }

    public void applyReloadedSettings() {
        if (playerTracker != null) playerTracker.setMaxSamplesPerPlayer(configManager.getMaxHistorySamples());
        if (movementTrackingService != null) movementTrackingService.setHistoryCapacity(configManager.getMaxHistorySamples());
        if (violationEngine != null) {
            var cfg = configManager.get("config.yml");
            if (cfg != null) violationEngine.setHalfLifeSeconds(cfg.getDouble("violation-half-life-seconds", 30.0));
        }
        if (mitigationPolicy != null) {
            var cfg = configManager.get("mitigation.yml");
            mitigationPolicy.setMitigationActive(cfg != null && cfg.getBoolean("enabled", false));
            if (cfg != null) mitigationPolicy.setActivationThreshold(cfg.getDouble("activation-threshold", 10.0));
            malformedPacketMitigationEnabled = cfg != null && cfg.getBoolean("enabled", false)
                    && cfg.getBoolean("packets.enabled", false)
                    && cfg.getBoolean("packets.cancel-malformed", false);
            collisionCorrectionEnabled = cfg != null && cfg.getBoolean("enabled", false)
                    && cfg.getBoolean("movement.enabled", false)
                    && cfg.getBoolean("movement.collision-correction", false);
            if (cfg != null && cfg.getBoolean("movement.setback", false)) {
                getLogger().warning("Movement setbacks are configured but not active: no verified movement simulator is bundled in this build.");
            }
        }
        if (checkManager != null) {
            CheckBootstrap.applyEnabledStates(checkManager, configManager);
            applyPacketDependencyGate();
        }
    }

    private void applyPacketDependencyGate() {
        if (checkManager == null || packetIntegrationAvailable) return;
        checkManager.setEnabled("autoclicker", false);
        checkManager.setEnabled("packet-sanity", false);
        checkManager.setEnabled("timer", false);
        checkManager.setEnabled("invalidinteract", false);
        checkManager.setEnabled("blink", false);
    }

    /** Returns the saved per-check switch, distinct from whether its parent module is active. */
    public boolean isCheckConfigured(String checkId) {
        if (checkId == null || checkManager == null) return false;
        var check = checkManager.all().stream()
                .filter(candidate -> candidate.id().equalsIgnoreCase(checkId)).findFirst().orElse(null);
        if (check == null) return false;
        String file = switch (check.category()) {
            case COMBAT -> "combat.yml";
            case MOVEMENT, PACKET -> "movement.yml";
            case VEHICLE -> "vehicles.yml";
            default -> null;
        };
        var cfg = file == null ? null : configManager.get(file);
        return cfg != null && cfg.getBoolean("checks." + check.id() + ".enabled", false);
    }

    /** Saves a switch only for a concrete registered check; config-only placeholders cannot be enabled. */
    public boolean setCheckConfigured(String checkId, boolean enabled) {
        if (checkId == null || checkManager == null) return false;
        var check = checkManager.all().stream()
                .filter(candidate -> candidate.id().equalsIgnoreCase(checkId)).findFirst().orElse(null);
        if (check == null) return false;
        String file = switch (check.category()) {
            case COMBAT -> "combat.yml";
            case MOVEMENT, PACKET -> "movement.yml";
            case VEHICLE -> "vehicles.yml";
            default -> null;
        };
        if (file == null) return false;
        if (!enabled) {
            if (!configManager.setBooleanAndSave(file, "checks." + check.id() + ".enabled", false)) return false;
        } else {
            String module = switch (check.category()) {
                case COMBAT -> "combat";
                case MOVEMENT, PACKET -> "movement";
                case VEHICLE -> "vehicles";
                default -> null;
            };
            if (module == null) return false;
            Map<String, Boolean> moduleSettings = new LinkedHashMap<>();
            moduleSettings.put("modules." + module + ".enabled", true);
            if (requiresPacketModule(check.id())) moduleSettings.put("modules.packets.enabled", true);
            Map<String, Map<String, Boolean>> updates = new LinkedHashMap<>();
            updates.put("checks.yml", moduleSettings);
            updates.put(file, Map.of("enabled", true, "checks." + check.id() + ".enabled", true));
            if (!configManager.setBooleansAndSave(updates)) return false;
            // A deliberate GUI enable is the explicit administrator action that re-arms a faulted check.
            checkManager.rearm(checkId, true);
        }
        applyReloadedSettings();
        return true;
    }

    private static boolean requiresPacketModule(String checkId) {
        return switch (checkId.toLowerCase(java.util.Locale.ROOT)) {
            case "autoclicker", "packet-sanity", "timer", "invalidinteract", "blink",
                    "killaura", "aimassist", "aimbot", "triggerbot", "hitbox", "backtrack", "fakelag",
                    "pingspoof", "criticals", "invalidmovement", "positionspoof", "rotationspoof",
                    "strafe" -> true;
            default -> false;
        };
    }

    public boolean isModuleConfigured(String module) {
        if (module == null) return false;
        var cfg = configManager.get("checks.yml");
        return cfg != null && cfg.getBoolean("modules." + module.toLowerCase(java.util.Locale.ROOT) + ".enabled", false);
    }

    /** Updates the category master switch and its legacy category-level switch in one staged write. */
    public boolean setModuleConfigured(String module, boolean enabled) {
        if (module == null) return false;
        String normalized = module.toLowerCase(java.util.Locale.ROOT);
        if (!java.util.Set.of("combat", "movement", "packets", "vehicles").contains(normalized)) return false;
        Map<String, Map<String, Boolean>> updates = new LinkedHashMap<>();
        updates.put("checks.yml", Map.of("modules." + normalized + ".enabled", enabled));
        String categoryFile = switch (normalized) {
            case "combat" -> "combat.yml";
            case "movement" -> "movement.yml";
            case "vehicles" -> "vehicles.yml";
            default -> null;
        };
        if (categoryFile != null) updates.put(categoryFile, Map.of("enabled", enabled));
        if (!configManager.setBooleansAndSave(updates)) return false;
        applyReloadedSettings();
        return true;
    }


    public boolean isMalformedPacketMitigationEnabled() { return malformedPacketMitigationEnabled; }

    public boolean setMalformedPacketMitigationEnabled(boolean enabled) {
        Map<String, Boolean> settings = new LinkedHashMap<>();
        settings.put("enabled", enabled || collisionCorrectionEnabled);
        settings.put("packets.enabled", enabled);
        settings.put("packets.cancel-malformed", enabled);
        if (!configManager.setBooleansAndSave(Map.of("mitigation.yml", settings))) return false;
        applyReloadedSettings();
        return true;
    }

    public boolean isCollisionCorrectionEnabled() { return collisionCorrectionEnabled; }

    public boolean setCollisionCorrectionEnabled(boolean enabled) {
        Map<String, Boolean> settings = new LinkedHashMap<>();
        settings.put("enabled", enabled || malformedPacketMitigationEnabled);
        settings.put("movement.enabled", enabled);
        settings.put("movement.collision-correction", enabled);
        if (!configManager.setBooleansAndSave(Map.of("mitigation.yml", settings))) return false;
        applyReloadedSettings();
        return true;
    }

    public boolean isPacketIntegrationAvailable() { return packetIntegrationAvailable; }
    public boolean isExternalPacketEventsDetected() { return externalPacketEventsDetected; }
    public boolean isBundledPacketEventsLoaded() { return bundledPacketEventsLoaded; }
    public CustomizeMenu customizeMenu() { return customizeMenu; }

    public ConfigManager configs() { return configManager; }
    public PlayerTracker playerTracker() { return playerTracker; }
    public CheckRegistry checkRegistry() { return checkRegistry; }
    public MitigationPolicy mitigationPolicy() { return mitigationPolicy; }
    public DiagnosticsService diagnostics() { return diagnosticsService; }
    public MovementTrackingService movementTracking() { return movementTrackingService; }
    public CombatTrackingService combatTracking() { return combatTrackingService; }
    public PacketObservationService packetObservations() { return packetObservationService; }
    public ViolationEngine violations() { return violationEngine; }
    public EvidenceService evidence() { return evidenceService; }
    public CheckManager checks() { return checkManager; }
    public DatabaseManager database() { return databaseManager; }
    public AlertService alerts() { return alertService; }
    public PunishmentManager punishments() { return punishmentManager; }
    public PacketEventsBridge packetBridge() { return packetEventsBridge; }
    public ViolationPipeline violationPipeline() { return violationPipeline; }
    public ApexAcAPI api() { return api; }
}
