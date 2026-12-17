package com.apexac.check.impl;

import com.apexac.check.AbstractDetectionCheck;
import com.apexac.check.CheckCategory;
import com.apexac.combat.CombatAction;
import com.apexac.combat.CombatActionType;
import com.apexac.movement.MovementStateSnapshot;
import com.apexac.packet.PacketSample;
import com.apexac.violation.CheckSignal;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Server-observable, review-only models for the remaining catalogue entries.
 *
 * The model records bounded packet, rotation, movement, combat-action and mount telemetry.
 * It never cancels packets, corrects movement, or punishes a player. Models that concern
 * hidden client intent (aim assistance, trigger automation, backtrack, and similar) emit
 * correlation evidence only; they cannot prove which client-side feature caused an event.
 */
public final class DeferredTelemetryCheck extends AbstractDetectionCheck {
    private static final int MAX_STATES = 2048;
    private static final long ALERT_COOLDOWN_MILLIS = 12_000L;

    private final String mode;
    private final Map<UUID, State> states = new LinkedHashMap<>(128, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<UUID, State> eldest) {
            return size() > MAX_STATES;
        }
    };

    public DeferredTelemetryCheck(String id, CheckCategory category, Consumer<CheckSignal> sink) {
        super(id, displayName(id), category, sink);
        this.mode = id.toLowerCase(Locale.ROOT);
    }

    @Override public boolean isReviewOnly() { return true; }

    @Override public boolean handlesPacket() { return isPacketModel(mode); }
    @Override public boolean handlesMovement() { return isMovementModel(mode) || isVehicleModel(mode); }
    @Override public boolean handlesConfirmedHit() { return isCombatHitModel(mode); }
    @Override public boolean handlesCombatAction() { return isCombatActionModel(mode); }

    @Override
    public void onPacket(Player player, PacketSample sample) {
        if (player == null || sample == null) return;
        State s = state(player.getUniqueId());
        long now = sample.timestampNanos();

        if (sample.inputChanged()) {
            s.inputKnown = true;
            s.inputLeft = sample.inputLeft();
            s.inputRight = sample.inputRight();
            s.inputForward = sample.inputForward();
            s.inputBackward = sample.inputBackward();
            s.inputTimestampNanos = now;
        }

        if (sample.movementPacket()) {
            if (sample.positionChanged()) {
                s.lastClientGround = sample.clientReportedOnGround();
                s.lastClientGroundKnown = true;
                s.lastGroundSampleNanos = now;
            }
            if (sample.rotationChanged() && Float.isFinite(sample.yaw()) && Float.isFinite(sample.pitch())) {
                if (s.hasRotation && now > s.lastRotationNanos) {
                    double yawDelta = Math.abs(shortestAngle(s.lastYaw, sample.yaw()));
                    double pitchDelta = Math.abs(sample.pitch() - s.lastPitch);
                    long deltaNanos = now - s.lastRotationNanos;
                    if ("rotationspoof".equals(mode)
                            && TelemetryModelRules.isRapidRotationDiscontinuity(yawDelta, pitchDelta, deltaNanos)) {
                        s.rotationDiscontinuities++;
                        if (s.rotationDiscontinuities >= 3) report(player, s, 0.34, 0.18,
                                "Repeated very large rotation discontinuities arrived in a short packet interval. High-sensitivity input and packet batching can resemble this; review only.");
                    } else if (deltaNanos > 100_000_000L) {
                        s.rotationDiscontinuities = 0;
                    }
                }
                s.hasRotation = true;
                s.lastYaw = sample.yaw();
                s.lastPitch = sample.pitch();
                s.lastRotationNanos = now;
            }

            if (sample.positionChanged()) {
                if ("invalidmovement".equals(mode)) inspectPacketPosition(player, sample, s);
                if ("positionspoof".equals(mode)) inspectPositionAgreement(player, sample, s);
                if ("rotationspoof".equals(mode)) inspectRotationAgreement(player, sample, s);
            }
        }

        long packetGap = s.previousPacketNanos == 0L ? 0L : now - s.previousPacketNanos;
        if (packetGap > 0L && packetGap < 10_000_000_000L) {
            if ("fakelag".equals(mode) && (s.lastGapEvidenceNanos == 0L
                    || now < s.lastGapEvidenceNanos || now - s.lastGapEvidenceNanos > 15_000_000_000L)) {
                s.networkGapCount = 0;
            }
            if ("pingspoof".equals(mode) && (s.lastGapEvidenceNanos == 0L
                    || now < s.lastGapEvidenceNanos || now - s.lastGapEvidenceNanos > 15_000_000_000L)) {
                s.pingMismatchCount = 0;
            }
            if ("backtrack".equals(mode) && (s.lastGapEvidenceNanos == 0L
                    || now < s.lastGapEvidenceNanos || now - s.lastGapEvidenceNanos > 15_000_000_000L)) {
                s.backtrackGapCount = 0;
                s.backtrackAttackAfterGap = 0;
            }
            if ("fakelag".equals(mode) && TelemetryModelRules.isLargePacketGap(packetGap, 350_000_000L)) {
                s.networkGapCount++;
                if (s.networkGapCount >= 3) report(player, s, 0.30, 0.15,
                        "Repeated packet-arrival gaps were observed in the movement/action stream. Ordinary network jitter, device stalls and server scheduling can cause this; it is not proof of artificial lag.");
                s.lastGapNanos = now;
                s.lastGapEvidenceNanos = now;
            } else if ("pingspoof".equals(mode) && TelemetryModelRules.isPingGapMismatch(player.getPing(), packetGap)) {
                s.pingMismatchCount++;
                if (s.pingMismatchCount >= 3) report(player, s, 0.28, 0.12,
                        "The reported application ping remained low while repeated large packet-arrival gaps were observed. This is a weak network-consistency observation, not proof of ping spoofing.");
                s.lastGapNanos = now;
                s.lastGapEvidenceNanos = now;
            }
            if ("backtrack".equals(mode) && sample.attack()
                    && TelemetryModelRules.isLargePacketGap(packetGap, 250_000_000L)) {
                s.backtrackGapCount++;
                s.lastGapEvidenceNanos = now;
                if (s.backtrackGapCount >= 3) report(player, s, 0.26, 0.12,
                        "Attack packets repeatedly followed long arrival gaps. This cannot determine whether target history was manipulated; network delay and client stalls are common alternatives.");
            }
        }
        if (now > s.previousPacketNanos) s.previousPacketNanos = now;

        if (sample.attack()) {
            if ("triggerbot".equals(mode) && s.lastRotationNanos > 0L) {
                long afterRotation = now - s.lastRotationNanos;
                if (TelemetryModelRules.isVeryFastRotationToAttack(afterRotation)) {
                    if (s.lastTriggerCorrelationNanos == 0L || now < s.lastTriggerCorrelationNanos
                            || now - s.lastTriggerCorrelationNanos > 2_000_000_000L) s.triggerCorrelations = 0;
                    s.lastTriggerCorrelationNanos = now;
                    s.triggerCorrelations++;
                    if (s.triggerCorrelations >= 6) report(player, s, 0.30, 0.14,
                            "Repeated attack packets followed a rotation update within a very short interval. Skilled manual timing and packet order can produce the same pattern; review only.");
                }
            }
            if ("killaura".equals(mode)) {
                if (s.lastAttackTarget != sample.targetEntityId() && s.lastAttackTarget != -1) {
                    if (s.lastTargetSwitchNanos == 0L || now < s.lastTargetSwitchNanos
                            || now - s.lastTargetSwitchNanos > 2_000_000_000L) s.targetSwitches = 0;
                    s.lastTargetSwitchNanos = now;
                    s.targetSwitches++;
                    if (s.targetSwitches >= 4) report(player, s, 0.42, 0.20,
                            "Repeated rapid attack-target switching was observed in the packet stream. Multi-target fights and ordinary target changes can resemble this; corroborate with accepted-hit evidence.");
                }
                s.lastAttackTarget = sample.targetEntityId();
            }
            if ("backtrack".equals(mode) && s.backtrackGapCount > 0) {
                s.backtrackAttackAfterGap++;
                if (s.backtrackAttackAfterGap >= 3) report(player, s, 0.27, 0.12,
                        "Attacks repeatedly occurred immediately after large packet-arrival gaps. Server telemetry cannot identify client-side backtrack behavior; inspect target history and network conditions.");
            }
        }
    }

    private void inspectPacketPosition(Player player, PacketSample sample, State s) {
        Location location = new Location(player.getWorld(), sample.x(), sample.y(), sample.z());
        boolean outsideHeight = sample.y() < player.getWorld().getMinHeight() - 1.0
                || sample.y() > player.getWorld().getMaxHeight() + 1.0;
        boolean outsideBorder = !player.getWorld().getWorldBorder().isInside(location);
        if (outsideHeight || outsideBorder) {
            s.invalidPositionPackets++;
            if (s.invalidPositionPackets >= 2) report(player, s, 0.52, 0.28,
                    "Repeated movement packet coordinates were outside the world's legal height or border. These are protocol/state integrity observations; the server may already reject them.");
        }
    }

    private void inspectPositionAgreement(Player player, PacketSample sample, State s) {
        Location accepted = player.getLocation();
        double distanceSquared = square(sample.x() - accepted.getX())
                + square(sample.y() - accepted.getY()) + square(sample.z() - accepted.getZ());
        // Packet observations are drained on the next server tick. Use a deliberately wide
        // tolerance so ordinary event ordering does not become a signal.
        if (distanceSquared > 30.25) {
            s.positionMismatches++;
            if (s.positionMismatches >= 3) report(player, s, 0.25, 0.10,
                    "Repeated packet positions differed substantially from the server's current accepted position when drained. Queue timing, teleports and packet backlogs can explain this; review only.");
        } else if (s.positionMismatches > 0) {
            s.positionMismatches--;
        }
    }

    private void inspectRotationAgreement(Player player, PacketSample sample, State s) {
        Location accepted = player.getLocation();
        double yawDelta = Math.abs(shortestAngle(accepted.getYaw(), sample.yaw()));
        double pitchDelta = Math.abs(accepted.getPitch() - sample.pitch());
        if (yawDelta > 135.0 || pitchDelta > 75.0) {
            s.rotationMismatches++;
            if (s.rotationMismatches >= 3) report(player, s, 0.24, 0.10,
                    "Repeated packet rotations differed greatly from the server rotation when observations were drained. Delayed packet processing or rapid manual turns can explain this; it is not proof of spoofing.");
        } else if (s.rotationMismatches > 0) {
            s.rotationMismatches--;
        }
    }

    @Override
    public void onConfirmedHit(Player attacker, Entity target, CombatAction action) {
        if (attacker == null || target == null || action == null) return;
        State s = state(attacker.getUniqueId());
        if (s.lastCombatNanos == 0L || action.timestampNanos() < s.lastCombatNanos
                || action.timestampNanos() - s.lastCombatNanos > 5_000_000_000L) {
            s.preciseAimHits = 0;
            s.tightAimHits = 0;
            s.hitboxRayMisses = 0;
            s.groundClaimMismatches = 0;
            s.blockingHits = 0;
            s.cooldownHits = 0;
            s.backtrackLongRangeHits = 0;
            s.auraHitConfirmations = 0;
        }
        s.lastCombatNanos = action.timestampNanos();
        if ("projectileaim".equals(mode)) {
            if (action.projectile()) {
                s.projectileEntityHits++;
                evaluateProjectileImpactRate(attacker, s);
            }
            return;
        }
        if (!(target instanceof Player)) return;

        if ("aimassist".equals(mode) || "aimbot".equals(mode) || "hitbox".equals(mode)) {
            Location eye = attacker.getEyeLocation();
            BoundingBox box = target.getBoundingBox();
            Vector direction = eye.getDirection().normalize();
            Vector center = new Vector((box.getMinX() + box.getMaxX()) * 0.5,
                    (box.getMinY() + box.getMaxY()) * 0.5,
                    (box.getMinZ() + box.getMaxZ()) * 0.5);
            double alignment = TelemetryModelRules.angularErrorDegrees(
                    eye.getX(), eye.getY(), eye.getZ(), direction.getX(), direction.getY(), direction.getZ(),
                    center.getX(), center.getY(), center.getZ());
            if (!Double.isFinite(alignment)) return;

            if ("aimbot".equals(mode)) {
                if (alignment <= 0.65) s.preciseAimHits++;
                else s.preciseAimHits = Math.max(0, s.preciseAimHits - 1);
                if (TelemetryModelRules.isHighAccuracyRun(s.preciseAimHits, 8, 0.65)) report(attacker, s, 0.28, 0.12,
                        String.format(Locale.ROOT, "Eight or more recent accepted hits had very small view-to-target angular error (latest %.2f degrees). This is a weak accuracy correlation and cannot identify an aim algorithm.", alignment));
            } else if ("aimassist".equals(mode)) {
                if (alignment <= 2.0) s.tightAimHits++;
                else s.tightAimHits = Math.max(0, s.tightAimHits - 1);
                if (TelemetryModelRules.isHighAccuracyRun(s.tightAimHits, 10, 2.0)) report(attacker, s, 0.26, 0.11,
                        String.format(Locale.ROOT, "Repeated accepted hits had a narrow view-to-target angle (latest %.2f degrees). Skilled aim and target movement can produce this; review only.", alignment));
            } else if ("hitbox".equals(mode)) {
                if (s.lastRotationNanos > 0L && action.timestampNanos() >= s.lastRotationNanos
                        && action.timestampNanos() - s.lastRotationNanos <= 150_000_000L
                        && !rayIntersectsBox(eye.toVector(), direction, box, 6.0)) {
                    s.hitboxRayMisses++;
                    if (s.hitboxRayMisses >= 3) report(attacker, s, 0.32, 0.14,
                            "Several accepted direct hits were observed while the latest available view ray did not intersect the target bounds. Packet/event ordering can make the sampled view stale; review only.");
                }
            }
        } else if ("criticals".equals(mode)) {
            if (s.lastClientGroundKnown && action.timestampNanos() >= s.lastGroundSampleNanos
                    && action.timestampNanos() - s.lastGroundSampleNanos <= 150_000_000L) {
                Location below = attacker.getLocation().clone().subtract(0.0, 0.06, 0.0);
                boolean supported = !below.getBlock().isPassable();
                boolean nearZeroVertical = Math.abs(attacker.getVelocity().getY()) < 0.035
                        && attacker.getFallDistance() < 0.10f;
                if (!s.lastClientGround && supported && nearZeroVertical) {
                    s.groundClaimMismatches++;
                    if (s.groundClaimMismatches >= 3) report(attacker, s, 0.35, 0.16,
                            "Repeated attack-time movement samples claimed airborne state while the player was supported with near-zero vertical motion. This can be a timing/half-block artefact; it does not prove a critical-hit modification.");
                }
            }
        } else if ("autoblock".equals(mode)) {
            if (attacker.isBlocking()) {
                s.blockingHits++;
                if (s.blockingHits >= 5) report(attacker, s, 0.25, 0.10,
                        "Repeated accepted hits occurred while the server reported an active blocking state. Legitimate shield timing and weapon-switch tactics can explain this; review only.");
            } else {
                s.blockingHits = Math.max(0, s.blockingHits - 1);
            }
        } else if ("nocooldown".equals(mode)) {
            if (action.projectile() || action.itemType().toUpperCase(Locale.ROOT).contains("SPEAR")) return;
            double power = attacker.getAttackCooldown();
            long tick = action.serverTick();
            if (power < 0.55 && s.lastHitTick != Long.MIN_VALUE && tick - s.lastHitTick <= 1L) {
                s.cooldownHits++;
            } else if (power >= 0.55) {
                s.cooldownHits = 0;
            }
            s.lastHitTick = tick;
            if (s.cooldownHits >= 5) report(attacker, s, 0.30, 0.14,
                    "Repeated direct hits arrived on adjacent server ticks while the server attack cooldown was still low. Vanilla weak hits and modified weapon attributes can explain this; review only.");
        } else if ("backtrack".equals(mode)) {
            if (action.distanceToTarget() > 3.2 && attacker.getPing() < 100) {
                s.backtrackLongRangeHits++;
                if (s.backtrackLongRangeHits >= 3) report(attacker, s, 0.24, 0.10,
                        "Repeated accepted hits were recorded at extended target-bound distances under a low reported ping. This overlaps range/context checks and does not prove target-history manipulation.");
            }
        } else if ("killaura".equals(mode)) {
            if (s.targetSwitches >= 4 && s.lastAuraHitTick != Long.MIN_VALUE
                    && action.serverTick() - s.lastAuraHitTick >= 0L
                    && action.serverTick() - s.lastAuraHitTick <= 6L) {
                s.auraHitConfirmations++;
                if (s.auraHitConfirmations >= 3) report(attacker, s, 0.35, 0.16,
                        "Packet target-switch bursts were corroborated by accepted direct hits. Multiple opponents and fast manual target changes remain valid alternatives.");
            }
            s.lastAuraHitTick = action.serverTick();
        }
    }

    @Override
    public void onCombatAction(Player player, CombatAction action) {
        if (player == null || action == null) return;
        State s = state(player.getUniqueId());
        long now = action.timestampNanos();
        if ("autototem".equals(mode)) {
            if (action.type() == CombatActionType.TOTEM_POP) {
                s.lastTotemPopNanos = now;
            } else if (action.type() == CombatActionType.HAND_SWAP && s.lastTotemPopNanos > 0L
                    && now >= s.lastTotemPopNanos && now - s.lastTotemPopNanos <= 250_000_000L) {
                s.totemRecoverySwaps++;
                if (s.totemRecoverySwaps >= 2) report(player, s, 0.25, 0.10,
                        "Repeated hand swaps followed totem activation very quickly. This can be deliberate manual recovery; inventory packet telemetry is not sufficient to identify an auto-totem client.");
                s.lastTotemPopNanos = 0L;
            }
        } else if ("autopotion".equals(mode)) {
            if (action.type() == CombatActionType.HOTBAR_CHANGE) {
                s.lastHotbarChangeNanos = now;
                s.lastHotbarItem = action.itemType();
            } else if (action.type() == CombatActionType.ITEM_USE && action.itemType().contains("POTION")) {
                if (s.lastHotbarChangeNanos > 0L && now >= s.lastHotbarChangeNanos
                        && now - s.lastHotbarChangeNanos <= 350_000_000L
                        && s.lastHotbarItem.contains("POTION")) {
                    s.potionSwitchConsumes++;
                    if (s.potionSwitchConsumes >= 4) report(player, s, 0.26, 0.11,
                            "Repeated rapid potion-slot selection followed by a right-click use event. Fast manual item use is indistinguishable from automation with these events alone.");
                }
            }
        } else if ("projectileaim".equals(mode) && action.type() == CombatActionType.PROJECTILE_LAUNCH) {
            s.projectileLaunches++;
            if (s.projectileLaunches > 40) {
                s.projectileLaunches = Math.max(20, s.projectileLaunches / 2);
                s.projectileEntityHits = s.projectileEntityHits / 2;
                s.projectileImpacts = s.projectileImpacts / 2;
            }
        } else if ("projectileaim".equals(mode) && action.type() == CombatActionType.PROJECTILE_IMPACT) {
            s.projectileImpacts++;
            evaluateProjectileImpactRate(player, s);
        }
    }

    private void evaluateProjectileImpactRate(Player player, State s) {
        if (s.projectileImpacts >= 8 && s.projectileLaunches >= 8) {
            double entityHitRate = (double) s.projectileEntityHits / Math.max(1, s.projectileImpacts);
            if (entityHitRate >= 0.90) report(player, s, 0.20, 0.08,
                    String.format(Locale.ROOT, "High projectile entity-hit ratio observed: %d entity hits / %d impacts from %d launches. Sample size and combat context are small; accuracy alone is not evidence of an aimbot.",
                            s.projectileEntityHits, s.projectileImpacts, s.projectileLaunches));
        }
    }

    @Override
    public void onMovement(Player player, MovementStateSnapshot previous, MovementStateSnapshot current) {
        if (player == null || previous == null || current == null) return;
        State s = state(player.getUniqueId());
        if ("boatfly".equals(mode) || "vehiclefly".equals(mode) || "entityfly".equals(mode)) {
            inspectVehicleMovement(player, previous, current, s);
            return;
        }
        if (!previous.worldId().equals(current.worldId()) || current.recentTeleport()
                || current.recentImpulse() || previous.recentImpulse()) {
            s.resetMovementWindows();
            return;
        }

        double dx = current.x() - previous.x();
        double dz = current.z() - previous.z();
        double horizontal = Math.hypot(dx, dz);
        double vertical = current.y() - previous.y();
        long tickGap = current.serverTick() - previous.serverTick();
        if (tickGap <= 0L || tickGap > 2L || !Double.isFinite(horizontal) || !Double.isFinite(vertical)) return;

        if ("bunnyhop".equals(mode)) {
            boolean takeoff = TelemetryModelRules.isBunnyHopTakeoff(
                    !isAir(previous.blockBelowMaterialName()), current.velocityY(), horizontal);
            if (takeoff && (s.lastJumpTick == Long.MIN_VALUE
                    || current.serverTick() - s.lastJumpTick >= 4L)) {
                if (s.lastJumpTick != Long.MIN_VALUE && current.serverTick() - s.lastJumpTick > 60L) s.jumpCount = 0;
                if (s.lastJumpTick != Long.MIN_VALUE) s.jumpCount++;
                s.lastJumpTick = current.serverTick();
                if (s.jumpCount >= 6) report(player, s, 0.28, 0.12,
                        "Repeated high-momentum jump takeoffs were observed in a short movement window. Normal bunny-hopping and movement plugins can produce this; review only.");
            }
        } else if ("strafe".equals(mode)) {
            if (!current.isReportedAirborne() || horizontal < 0.18 || horizontal > 1.2
                    || !s.inputKnown || System.nanoTime() - s.inputTimestampNanos > 500_000_000L
                    || s.inputLeft || s.inputRight) {
                s.strafeTicks = Math.max(0, s.strafeTicks - 1);
                return;
            }
            double yaw = Math.toRadians(current.yaw());
            double forwardX = -Math.sin(yaw);
            double forwardZ = Math.cos(yaw);
            double lateral = Math.abs((dx * forwardZ) - (dz * forwardX)) / Math.max(0.0001, horizontal);
            if (TelemetryModelRules.isUncommandedLateralMotion(lateral)) s.strafeTicks++;
            else s.strafeTicks = Math.max(0, s.strafeTicks - 1);
            if (s.strafeTicks >= 8) report(player, s, 0.26, 0.10,
                    "Repeated strong lateral movement was observed while recent client input did not report a left/right direction. Knockback, stale input samples and server timing can create this; review only.");
        } else if ("elytrafly".equals(mode)) {
            if (!current.gliding() || current.recentImpulse()) {
                s.glideRiseTicks = 0;
                return;
            }
            if (TelemetryModelRules.isElytraRise(current.gliding(), current.recentImpulse(), current.velocityY(), vertical)) s.glideRiseTicks++;
            else s.glideRiseTicks = Math.max(0, s.glideRiseTicks - 1);
            if (s.glideRiseTicks >= 6) report(player, s, 0.32, 0.14,
                    "Sustained upward velocity was observed while gliding without a tracked external impulse. Firework boosts and movement plugins must be ruled out; review only.");
        }
    }

    private void inspectVehicleMovement(Player player, MovementStateSnapshot previous,
                                        MovementStateSnapshot current, State s) {
        Entity mount = player.getVehicle();
        if (mount == null || !current.riding() || !previous.worldId().equals(current.worldId())
                || current.recentTeleport() || current.recentImpulse()) {
            s.vehicleRiseTicks = 0;
            return;
        }
        String type = mount.getType().name();
        boolean boat = type.contains("BOAT");
        boolean livingMount = mount instanceof LivingEntity;
        if ("boatfly".equals(mode) && !boat) return;
        if ("vehiclefly".equals(mode) && boat) return;
        if ("entityfly".equals(mode) && !livingMount) return;

        double vertical = current.y() - previous.y();
        double horizontal = Math.hypot(current.x() - previous.x(), current.z() - previous.z());
        double verticalVelocity = mount.getVelocity().getY();
        if (current.inWater() || current.inLava() || mount.isOnGround()) {
            s.vehicleRiseTicks = 0;
            return;
        }
        if (TelemetryModelRules.isVehicleRise(current.riding(), current.inWater() || current.inLava(), mount.isOnGround(), vertical, verticalVelocity, horizontal)) s.vehicleRiseTicks++;
        else s.vehicleRiseTicks = Math.max(0, s.vehicleRiseTicks - 1);
        if (s.vehicleRiseTicks >= 4) report(player, s, 0.30, 0.13,
                "Repeated upward movement was observed while riding " + type.toLowerCase(Locale.ROOT)
                        + " outside fluid/ground context. Slopes, collision resolution and vehicle plugins can explain this; review only.");
    }

    private void report(Player player, State s, double confidence, double vl, String detail) {
        long now = System.currentTimeMillis();
        if (now < s.lastAlertMillis || now - s.lastAlertMillis < ALERT_COOLDOWN_MILLIS) return;
        signal(player.getUniqueId(), confidence, vl, detail);
        s.lastAlertMillis = now;
        s.decayBurstCounters();
    }

    private State state(UUID playerId) {
        State result = states.get(playerId);
        if (result == null) {
            result = new State();
            states.put(playerId, result);
        }
        return result;
    }

    private static boolean isPacketModel(String id) {
        return switch (id) {
            // PingSpoof is intentionally excluded: packet arrival gaps plus Player#getPing()
            // cannot distinguish deliberate manipulation from ordinary network scheduling.
            // Packet-gap and packet-to-next-tick position/rotation comparisons are not
            // synchronized strongly enough to distinguish ordinary latency, jitter, batching,
            // and queue delay from deliberate manipulation. Keep these entries registered but
            // inactive until a sequence-aligned model has defensible negative fixtures.
            case "killaura", "aimassist", "aimbot", "triggerbot", "hitbox", "backtrack",
                    "invalidmovement", "criticals", "strafe" -> true;
            default -> false;
        };
    }

    private static boolean isMovementModel(String id) {
        return switch (id) {
            case "bunnyhop", "strafe", "elytrafly" -> true;
            default -> false;
        };
    }

    private static boolean isVehicleModel(String id) {
        return id.equals("boatfly") || id.equals("vehiclefly") || id.equals("entityfly");
    }

    private static boolean isCombatHitModel(String id) {
        return switch (id) {
            case "killaura", "aimassist", "aimbot", "hitbox", "criticals",
                    "autoblock", "backtrack", "nocooldown", "projectileaim" -> true;
            default -> false;
        };
    }

    private static boolean isCombatActionModel(String id) {
        return id.equals("autototem") || id.equals("autopotion") || id.equals("projectileaim");
    }

    private static String displayName(String id) {
        String[] parts = id.replace('-', ' ').split("\\s+");
        StringBuilder name = new StringBuilder();
        for (String part : parts) {
            if (part.isBlank()) continue;
            if (!name.isEmpty()) name.append(' ');
            name.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return name.toString() + " Telemetry Model";
    }

    private static boolean isAir(String material) {
        return material == null || material.equals("AIR") || material.equals("CAVE_AIR") || material.equals("VOID_AIR");
    }

    private static double shortestAngle(float from, float to) {
        double delta = (to - from) % 360.0;
        if (delta > 180.0) delta -= 360.0;
        if (delta < -180.0) delta += 360.0;
        return delta;
    }

    private static double square(double value) { return value * value; }

    private static boolean rayIntersectsBox(Vector origin, Vector direction, BoundingBox box, double maximumDistance) {
        double tMin = 0.0;
        double tMax = maximumDistance;
        double[] o = {origin.getX(), origin.getY(), origin.getZ()};
        double[] d = {direction.getX(), direction.getY(), direction.getZ()};
        double[] min = {box.getMinX(), box.getMinY(), box.getMinZ()};
        double[] max = {box.getMaxX(), box.getMaxY(), box.getMaxZ()};
        for (int axis = 0; axis < 3; axis++) {
            if (Math.abs(d[axis]) < 1.0E-8) {
                if (o[axis] < min[axis] || o[axis] > max[axis]) return false;
            } else {
                double first = (min[axis] - o[axis]) / d[axis];
                double second = (max[axis] - o[axis]) / d[axis];
                if (first > second) {
                    double swap = first;
                    first = second;
                    second = swap;
                }
                tMin = Math.max(tMin, first);
                tMax = Math.min(tMax, second);
                if (tMax < tMin) return false;
            }
        }
        return tMax >= 0.0 && tMin <= maximumDistance;
    }

    @Override public void onQuit(UUID playerId) { states.remove(playerId); }
    @Override public void onTeleport(UUID playerId) {
        State s = states.get(playerId);
        if (s != null) s.resetMovementWindows();
    }
    @Override public void clear() { states.clear(); }

    private static final class State {
        long previousPacketNanos, lastRotationNanos, lastAttackTarget=-1L, lastAttackTick=Long.MIN_VALUE;
        long lastGroundSampleNanos, lastGapEvidenceNanos, lastTargetSwitchNanos, lastTriggerCorrelationNanos;
        long lastCombatNanos;
        long lastHotbarChangeNanos, lastTotemPopNanos, lastHitTick=Long.MIN_VALUE, lastAuraHitTick=Long.MIN_VALUE;
        float lastYaw, lastPitch;
        boolean hasRotation, lastClientGround, lastClientGroundKnown, inputKnown, inputLeft, inputRight, inputForward, inputBackward;
        String lastHotbarItem = "";
        int networkGapCount, pingMismatchCount, backtrackGapCount, backtrackAttackAfterGap;
        int triggerCorrelations, targetSwitches, auraHitConfirmations, invalidPositionPackets;
        int positionMismatches, rotationMismatches, rotationDiscontinuities, groundClaimMismatches;
        int preciseAimHits, tightAimHits, hitboxRayMisses, blockingHits, cooldownHits, backtrackLongRangeHits;
        int totemRecoverySwaps, potionSwitchConsumes, projectileLaunches, projectileImpacts, projectileEntityHits;
        int jumpCount, strafeTicks, glideRiseTicks, vehicleRiseTicks;
        long lastGapNanos, inputTimestampNanos, lastJumpTick=Long.MIN_VALUE, lastAlertMillis;

        void decayBurstCounters() {
            networkGapCount = Math.max(0, networkGapCount - 1);
            pingMismatchCount = Math.max(0, pingMismatchCount - 1);
            backtrackGapCount = Math.max(0, backtrackGapCount - 1);
            backtrackAttackAfterGap = Math.max(0, backtrackAttackAfterGap - 1);
            triggerCorrelations = Math.max(0, triggerCorrelations - 2);
            targetSwitches = Math.max(0, targetSwitches - 2);
            preciseAimHits = Math.max(0, preciseAimHits - 2);
            tightAimHits = Math.max(0, tightAimHits - 2);
            hitboxRayMisses = Math.max(0, hitboxRayMisses - 1);
            blockingHits = Math.max(0, blockingHits - 2);
            cooldownHits = Math.max(0, cooldownHits - 2);
            groundClaimMismatches = Math.max(0, groundClaimMismatches - 1);
            totemRecoverySwaps = Math.max(0, totemRecoverySwaps - 1);
            potionSwitchConsumes = Math.max(0, potionSwitchConsumes - 1);
            jumpCount = Math.max(0, jumpCount - 2);
            strafeTicks = Math.max(0, strafeTicks - 2);
            glideRiseTicks = Math.max(0, glideRiseTicks - 2);
            vehicleRiseTicks = Math.max(0, vehicleRiseTicks - 1);
        }

        void resetMovementWindows() {
            jumpCount = 0;
            strafeTicks = 0;
            glideRiseTicks = 0;
            vehicleRiseTicks = 0;
        }
    }
}
