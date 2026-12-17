package com.apexac.check;

import com.apexac.check.impl.AutoClickerCheck;
import com.apexac.check.impl.MultiAuraCheck;
import com.apexac.check.impl.NoSwingCheck;
import com.apexac.check.impl.TimerCheck;
import com.apexac.check.impl.WallHitCheck;
import com.apexac.check.impl.PacketSanityCheck;
import com.apexac.check.impl.SpeedCheck;
import com.apexac.check.impl.FlyCheck;
import com.apexac.check.impl.ReachCheck;
import com.apexac.check.impl.FastAttackCheck;
import com.apexac.check.impl.NoFallCheck;
import com.apexac.check.impl.NoSlowCheck;
import com.apexac.check.impl.WaterWalkCheck;
import com.apexac.check.impl.PhaseCheck;
import com.apexac.check.impl.AirJumpCheck;
import com.apexac.check.impl.SpiderCheck;
import com.apexac.check.impl.InventoryMoveCheck;
import com.apexac.check.impl.ImpulseResponseCheck;
import com.apexac.check.impl.MovementBurstCheck;
import com.apexac.check.impl.InvalidInteractCheck;
import com.apexac.check.impl.BlinkCheck;
import com.apexac.check.impl.JesusCheck;
import com.apexac.check.impl.NoclipCheck;
import com.apexac.check.impl.DeferredTelemetryCheck;
import com.apexac.movement.ImpulseRecord;
import com.apexac.config.ConfigManager;
import com.apexac.violation.ViolationPipeline;

/** Registers direct checks and review-only telemetry models; no-input compatibility entries remain disabled. */
public final class CheckBootstrap {
    private CheckBootstrap() { }

    public static CheckManager create(CheckRegistry registry, ConfigManager configs, ViolationPipeline pipeline) {
        return create(registry, configs, pipeline, null);
    }

    public static CheckManager create(CheckRegistry registry, ConfigManager configs, ViolationPipeline pipeline,
                                      java.util.logging.Logger logger) {
        CheckManager manager = new CheckManager(registry, logger);
        var modules = configs.get("checks.yml");
        var combat = configs.get("combat.yml");
        var movement = configs.get("movement.yml");
        var vehicles = configs.get("vehicles.yml");
        boolean combatModule = modules != null && modules.getBoolean("modules.combat.enabled", false);
        boolean movementModule = modules != null && modules.getBoolean("modules.movement.enabled", false);
        boolean packetModule = modules != null && modules.getBoolean("modules.packets.enabled", false);
        boolean combatMaster = combatModule && combat != null && combat.getBoolean("enabled", false);
        boolean movementMaster = movementModule && movement != null && movement.getBoolean("enabled", false);
        boolean vehicleMaster = modules != null && modules.getBoolean("modules.vehicles.enabled", false)
                && vehicles != null && vehicles.getBoolean("enabled", false);
        manager.register(new ReachCheck(pipeline::accept), combatMaster && combat.getBoolean("checks.reach.enabled", false));
        manager.register(new AutoClickerCheck(pipeline::accept), combatMaster && packetModule
                && combat.getBoolean("checks.autoclicker.enabled", false));
        manager.register(new NoSwingCheck(pipeline::accept), combatMaster && combat.getBoolean("checks.noswing.enabled", false));
        manager.register(new MultiAuraCheck(pipeline::accept), combatMaster && combat.getBoolean("checks.multiaura.enabled", false));
        manager.register(new WallHitCheck(pipeline::accept), combatMaster && combat.getBoolean("checks.wallhit.enabled", false));
        manager.register(new FastAttackCheck(pipeline::accept), combatMaster && combat.getBoolean("checks.fastattack.enabled", false));
        manager.register(new ImpulseResponseCheck("velocity", "Velocity Response",
                ImpulseRecord.ImpulseSource.VELOCITY_EVENT, pipeline::accept),
                combatMaster && combat.getBoolean("checks.velocity.enabled", false));
        manager.register(new ImpulseResponseCheck("antiknockback", "Knockback Response",
                ImpulseRecord.ImpulseSource.KNOCKBACK, pipeline::accept),
                combatMaster && combat.getBoolean("checks.antiknockback.enabled", false));
        manager.register(new InvalidInteractCheck(pipeline::accept), combatMaster && packetModule
                && combat.getBoolean("checks.invalidinteract.enabled", false));
        manager.register(new PacketSanityCheck(pipeline::accept), movementMaster && packetModule
                && movement.getBoolean("checks.packet-sanity.enabled", false));
        manager.register(new TimerCheck(pipeline::accept), movementMaster && packetModule
                && movement.getBoolean("checks.timer.enabled", false));
        manager.register(new SpeedCheck(pipeline::accept), movementMaster
                && movement.getBoolean("checks.speed.enabled", false));
        manager.register(new FlyCheck(pipeline::accept), movementMaster
                && movement.getBoolean("checks.fly.enabled", false));
        manager.register(new NoFallCheck(pipeline::accept), movementMaster && movement.getBoolean("checks.nofall.enabled", false));
        manager.register(new NoSlowCheck(pipeline::accept), movementMaster && movement.getBoolean("checks.noslow.enabled", false));
        manager.register(new WaterWalkCheck(pipeline::accept), movementMaster && movement.getBoolean("checks.waterwalk.enabled", false));
        manager.register(new JesusCheck(pipeline::accept), movementMaster && movement.getBoolean("checks.jesus.enabled", false));
        manager.register(new PhaseCheck(pipeline::accept), movementMaster && movement.getBoolean("checks.phase.enabled", false));
        manager.register(new NoclipCheck(pipeline::accept), movementMaster && movement.getBoolean("checks.noclip.enabled", false));
        manager.register(new AirJumpCheck(pipeline::accept), movementMaster && movement.getBoolean("checks.airjump.enabled", false));
        manager.register(new SpiderCheck(pipeline::accept), movementMaster && movement.getBoolean("checks.spider.enabled", false));
        manager.register(new InventoryMoveCheck(pipeline::accept), movementMaster && movement.getBoolean("checks.inventorymove.enabled", false));
        manager.register(new MovementBurstCheck("step", "Step Height Outlier",
                MovementBurstCheck.Mode.STEP, pipeline::accept),
                movementMaster && movement.getBoolean("checks.step.enabled", false));
        manager.register(new MovementBurstCheck("highjump", "High Jump Outlier",
                MovementBurstCheck.Mode.HIGH_JUMP, pipeline::accept),
                movementMaster && movement.getBoolean("checks.highjump.enabled", false));
        manager.register(new MovementBurstCheck("longjump", "Long Jump Outlier",
                MovementBurstCheck.Mode.LONG_JUMP, pipeline::accept),
                movementMaster && movement.getBoolean("checks.longjump.enabled", false));
        manager.register(new BlinkCheck(pipeline::accept), movementMaster && packetModule
                && movement.getBoolean("checks.blink.enabled", false));

        for (String id : ADDED_COMBAT) {
            // PingSpoof remains intentionally inactive: current packet-arrival and reported-ping
            // telemetry cannot distinguish manipulation from ordinary network scheduling.
            manager.register(new DeferredTelemetryCheck(id, CheckCategory.COMBAT, pipeline::accept),
                    !id.equals("pingspoof") && combatMaster && (!requiresPacketModule(id) || packetModule)
                            && combat.getBoolean("checks." + id + ".enabled", false));
        }
        for (String id : ADDED_MOVEMENT) {
            manager.register(new DeferredTelemetryCheck(id, CheckCategory.MOVEMENT, pipeline::accept),
                    movementMaster && (!requiresPacketModule(id) || packetModule)
                            && movement.getBoolean("checks." + id + ".enabled", false));
        }
        for (String id : ADDED_VEHICLES) {
            manager.register(new DeferredTelemetryCheck(id, CheckCategory.VEHICLE, pipeline::accept),
                    vehicleMaster && vehicles.getBoolean("checks." + id + ".enabled", false));
        }
        return manager;
    }

    public static void applyEnabledStates(CheckManager manager, ConfigManager configs) {
        var modules = configs.get("checks.yml");
        var combat = configs.get("combat.yml");
        var movement = configs.get("movement.yml");
        var vehicles = configs.get("vehicles.yml");
        boolean combatModule = modules != null && modules.getBoolean("modules.combat.enabled", false);
        boolean movementModule = modules != null && modules.getBoolean("modules.movement.enabled", false);
        boolean packetModule = modules != null && modules.getBoolean("modules.packets.enabled", false);
        boolean combatMaster = combatModule && combat != null && combat.getBoolean("enabled", false);
        boolean movementMaster = movementModule && movement != null && movement.getBoolean("enabled", false);
        boolean vehicleMaster = modules != null && modules.getBoolean("modules.vehicles.enabled", false)
                && vehicles != null && vehicles.getBoolean("enabled", false);
        manager.setConfiguredEnabled("reach", combatMaster && combat.getBoolean("checks.reach.enabled", false));
        manager.setConfiguredEnabled("autoclicker", combatMaster && packetModule
                && combat.getBoolean("checks.autoclicker.enabled", false));
        manager.setConfiguredEnabled("noswing", combatMaster && combat.getBoolean("checks.noswing.enabled", false));
        manager.setConfiguredEnabled("multiaura", combatMaster && combat.getBoolean("checks.multiaura.enabled", false));
        manager.setConfiguredEnabled("wallhit", combatMaster && combat.getBoolean("checks.wallhit.enabled", false));
        manager.setConfiguredEnabled("fastattack", combatMaster && combat.getBoolean("checks.fastattack.enabled", false));
        manager.setConfiguredEnabled("velocity", combatMaster && combat.getBoolean("checks.velocity.enabled", false));
        manager.setConfiguredEnabled("antiknockback", combatMaster && combat.getBoolean("checks.antiknockback.enabled", false));
        manager.setConfiguredEnabled("invalidinteract", combatMaster && packetModule
                && combat.getBoolean("checks.invalidinteract.enabled", false));
        manager.setConfiguredEnabled("packet-sanity", movementMaster && packetModule
                && movement.getBoolean("checks.packet-sanity.enabled", false));
        manager.setConfiguredEnabled("timer", movementMaster && packetModule
                && movement.getBoolean("checks.timer.enabled", false));
        manager.setConfiguredEnabled("speed", movementMaster && movement.getBoolean("checks.speed.enabled", false));
        manager.setConfiguredEnabled("fly", movementMaster && movement.getBoolean("checks.fly.enabled", false));
        manager.setConfiguredEnabled("nofall", movementMaster && movement.getBoolean("checks.nofall.enabled", false));
        manager.setConfiguredEnabled("noslow", movementMaster && movement.getBoolean("checks.noslow.enabled", false));
        manager.setConfiguredEnabled("waterwalk", movementMaster && movement.getBoolean("checks.waterwalk.enabled", false));
        manager.setConfiguredEnabled("jesus", movementMaster && movement.getBoolean("checks.jesus.enabled", false));
        manager.setConfiguredEnabled("phase", movementMaster && movement.getBoolean("checks.phase.enabled", false));
        manager.setConfiguredEnabled("noclip", movementMaster && movement.getBoolean("checks.noclip.enabled", false));
        manager.setConfiguredEnabled("airjump", movementMaster && movement.getBoolean("checks.airjump.enabled", false));
        manager.setConfiguredEnabled("spider", movementMaster && movement.getBoolean("checks.spider.enabled", false));
        manager.setConfiguredEnabled("inventorymove", movementMaster && movement.getBoolean("checks.inventorymove.enabled", false));
        manager.setConfiguredEnabled("step", movementMaster && movement.getBoolean("checks.step.enabled", false));
        manager.setConfiguredEnabled("highjump", movementMaster && movement.getBoolean("checks.highjump.enabled", false));
        manager.setConfiguredEnabled("longjump", movementMaster && movement.getBoolean("checks.longjump.enabled", false));
        manager.setConfiguredEnabled("blink", movementMaster && packetModule
                && movement.getBoolean("checks.blink.enabled", false));

        for (String id : ADDED_COMBAT) {
            manager.setConfiguredEnabled(id, !id.equals("pingspoof") && combatMaster
                    && (!requiresPacketModule(id) || packetModule)
                    && combat.getBoolean("checks." + id + ".enabled", false));
        }
        for (String id : ADDED_MOVEMENT) {
            manager.setConfiguredEnabled(id, movementMaster && (!requiresPacketModule(id) || packetModule)
                    && movement.getBoolean("checks." + id + ".enabled", false));
        }
        for (String id : ADDED_VEHICLES) {
            manager.setConfiguredEnabled(id, vehicleMaster && vehicles.getBoolean("checks." + id + ".enabled", false));
        }
    }

    private static final String[] ADDED_COMBAT = {
            "killaura", "aimassist", "aimbot", "triggerbot", "hitbox", "criticals", "autoblock",
            "backtrack", "fakelag", "pingspoof", "nocooldown", "projectileaim", "autototem", "autopotion"
    };
    private static final String[] ADDED_MOVEMENT = {
            "bunnyhop", "strafe", "elytrafly", "invalidmovement", "positionspoof", "rotationspoof"
    };
    private static final String[] ADDED_VEHICLES = {"boatfly", "vehiclefly", "entityfly"};

    private static boolean requiresPacketModule(String id) {
        return switch (id) {
            case "killaura", "aimassist", "aimbot", "triggerbot", "hitbox", "backtrack", "fakelag",
                    "pingspoof", "criticals", "invalidmovement", "positionspoof", "rotationspoof", "strafe" -> true;
            default -> false;
        };
    }
}
