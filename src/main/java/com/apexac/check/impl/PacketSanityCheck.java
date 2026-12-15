package com.apexac.check.impl;

import com.apexac.check.AbstractDetectionCheck;
import com.apexac.check.CheckCategory;
import com.apexac.packet.PacketSample;
import com.apexac.packet.PacketMovementValidator;
import com.apexac.violation.CheckSignal;
import org.bukkit.entity.Player;

import java.util.function.Consumer;

/** High-confidence malformed movement-packet evidence. Cancellation, when enabled, is handled at packet receipt. */
public final class PacketSanityCheck extends AbstractDetectionCheck {
    public PacketSanityCheck(Consumer<CheckSignal> sink) {
        super("packet-sanity", "Invalid Movement Packet", CheckCategory.PACKET, sink);
    }

    @Override public boolean handlesPacket() { return true; }

    @Override
    public void onPacket(Player player, PacketSample sample) {
        if (player == null || sample == null || !sample.movementPacket()) return;
        String issue = PacketMovementValidator.findIssue(sample);
        if (issue != null) signal(player.getUniqueId(), 0.99, 3.0,
                "Malformed client movement packet (" + issue + "); packet=" + sample.packetName());
    }
}
