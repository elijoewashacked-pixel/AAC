# Third-party notices

## PacketEvents 2.15.1

The APEX AC 0.5.5-alpha Maven build is configured to embed PacketEvents 2.15.1 for Bukkit/Paper packet observation in the resulting shaded plugin JAR. The POM configures the dependency to be shaded and relocated into `com.apexac.internal.packetevents.*`; upstream code is not intentionally modified.

- Project: https://github.com/retrooper/packetevents
- Documentation: https://docs.packetevents.com/
- License: GNU General Public License v3.0 only (GPL-3.0-only).
- The full license text is included in `LICENSE`.

The PacketEvents maintainers recommend considering the operational consequences of bundling and keeping the embedded version updated. See their FAQ and shading guide.

## Distribution note

Because PacketEvents is GPL-3.0-only, this combined distribution is provided under GPL-3.0-only. Preserve the license and notices, provide the corresponding source and build materials when distributing the combined work, and review the GPL requirements for your distribution model. This notice is informational, not legal advice.

Upstream source: https://github.com/retrooper/packetevents/tree/v2.15.1
