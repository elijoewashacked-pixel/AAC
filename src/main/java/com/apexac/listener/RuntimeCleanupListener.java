package com.apexac.listener;

import com.apexac.alert.AlertService;
import com.apexac.punishment.PunishmentManager;
import com.apexac.violation.ViolationEngine;
import com.apexac.violation.ViolationPipeline;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

public final class RuntimeCleanupListener implements Listener {
    private final ViolationEngine violations;
    private final AlertService alerts;
    private final PunishmentManager punishments;
    private final ViolationPipeline pipeline;

    public RuntimeCleanupListener(ViolationEngine violations, AlertService alerts,
                                  PunishmentManager punishments, ViolationPipeline pipeline) {
        this.violations = violations;
        this.alerts = alerts;
        this.punishments = punishments;
        this.pipeline = pipeline;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        var id = event.getPlayer().getUniqueId();
        violations.clearPlayer(id);
        if (pipeline != null) pipeline.removePlayer(id);
        if (alerts != null) alerts.remove(id);
        if (punishments != null) punishments.remove(id);
    }
}
