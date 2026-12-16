package com.apexac.integration;

import com.apexac.violation.ViolationPipeline;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.logging.Logger;

/**
 * Loaded reflectively only when CultAC is installed and the bridge is enabled.
 * Keeping this bootstrap isolated prevents optional CultAC API types from being
 * resolved by APEX on servers that do not have CultAC installed.
 */
public final class CultFlagBridgeBootstrap {
    private CultFlagBridgeBootstrap() { }

    public static AutoCloseable register(JavaPlugin plugin, ViolationPipeline pipeline, Logger logger) {
        CultFlagBridgeListener listener = new CultFlagBridgeListener(pipeline, logger);
        plugin.getServer().getPluginManager().registerEvents(listener, plugin);
        return listener::clear;
    }
}
