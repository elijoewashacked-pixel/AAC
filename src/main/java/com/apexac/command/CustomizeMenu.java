package com.apexac.command;

import com.apexac.ApexAcPlugin;
import com.apexac.check.DetectionCheck;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/** Paginated configuration GUI. Only concrete registered checks can be changed. */
public final class CustomizeMenu implements Listener {
    private static final int MENU_SIZE = 54;
    private static final int FIRST_CHECK_SLOT = 9;
    private static final int CHECK_SLOTS = 36;

    private final ApexAcPlugin plugin;

    public CustomizeMenu(ApexAcPlugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    public void open(Player player) { open(player, 0); }

    private void open(Player player, int requestedPage) {
        List<CheckEntry> entries = getEntries();
        int pageCount = Math.max(1, (entries.size() + CHECK_SLOTS - 1) / CHECK_SLOTS);
        int page = Math.max(0, Math.min(requestedPage, pageCount - 1));
        MenuHolder holder = new MenuHolder(page);
        Inventory inventory = Bukkit.createInventory(holder, MENU_SIZE,
                Component.text("APEX | Configure " + (page + 1) + "/" + pageCount, NamedTextColor.DARK_PURPLE));
        holder.inventory = inventory;

        ItemStack filler = item(Material.BLACK_STAINED_GLASS_PANE, " ", List.of());
        for (int slot = 0; slot < MENU_SIZE; slot++) inventory.setItem(slot, filler);
        inventory.setItem(4, item(Material.NETHER_STAR, ChatColor.LIGHT_PURPLE + "Detection configuration",
                List.of(ChatColor.GRAY + "Green = configured on", ChatColor.GRAY + "Red = configured off",
                        ChatColor.GRAY + "Gray barrier = not implemented",
                        ChatColor.YELLOW + "Only real registered checks can run.")));

        int start = page * CHECK_SLOTS;
        int end = Math.min(entries.size(), start + CHECK_SLOTS);
        for (int i = start; i < end; i++) {
            CheckEntry entry = entries.get(i);
            int slot = FIRST_CHECK_SLOT + (i - start);
            holder.checkSlots.put(slot, entry);
            inventory.setItem(slot, createCheckItem(entry));
        }

        inventory.setItem(45, item(Material.ARROW, ChatColor.YELLOW + "Previous page",
                List.of(ChatColor.GRAY + (page == 0 ? "No previous page" : "Click to go back"))));
        inventory.setItem(46, moduleItem("combat", "Combat module", Material.DIAMOND_SWORD));
        inventory.setItem(47, moduleItem("movement", "Movement module", Material.FEATHER));
        inventory.setItem(48, moduleItem("packets", "Packet module", Material.REDSTONE));
        inventory.setItem(49, item(Material.BARRIER, ChatColor.DARK_GRAY + "Vehicle module (not implemented)",
                List.of(ChatColor.RED + "No vehicle detection checks are registered.",
                        ChatColor.GRAY + "This module is view-only until vehicle checks exist.")));
        inventory.setItem(50, item(Material.BARRIER, ChatColor.RED + "Close",
                List.of(ChatColor.GRAY + "Close this menu")));
        inventory.setItem(52, item(Material.PAPER, ChatColor.AQUA + "Implemented checks",
                List.of(ChatColor.WHITE.toString() + plugin.checks().all().size() + " / " + entries.size() + " configured entries",
                        ChatColor.GRAY + "Unimplemented entries are view-only.")));
        inventory.setItem(53, item(Material.ARROW, ChatColor.YELLOW + "Next page",
                List.of(ChatColor.GRAY + (page + 1 >= pageCount ? "No next page" : "Click to continue"))));
        player.openInventory(inventory);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof MenuHolder holder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!player.hasPermission("apexac.customize")) {
            closeNextTick(player, holder);
            return;
        }
        int slot = event.getRawSlot();
        if (slot < 0 || slot >= MENU_SIZE) return;

        CheckEntry entry = holder.checkSlots.get(slot);
        if (entry != null) {
            if (!entry.implemented) {
                player.sendMessage(prefix() + ChatColor.RED + entry.id + " is not implemented yet and cannot be enabled.");
                return;
            }
            boolean next = !plugin.isCheckConfigured(entry.id);
            if (!plugin.setCheckConfigured(entry.id, next)) {
                player.sendMessage(prefix() + ChatColor.RED + "Could not save that check setting. Check the console.");
                return;
            }
            player.sendMessage(prefix() + ChatColor.GREEN + entry.id + " configured " + (next ? "ON" : "OFF") + ".");
            openNextTick(player, holder.page, holder);
            return;
        }

        switch (slot) {
            case 45 -> openNextTick(player, holder.page - 1, holder);
            case 46 -> toggleModule(player, "combat", holder);
            case 47 -> toggleModule(player, "movement", holder);
            case 48 -> toggleModule(player, "packets", holder);
            case 49 -> player.sendMessage(prefix() + ChatColor.RED + "Vehicle detection is not implemented yet.");
            case 50 -> closeNextTick(player, holder);
            case 53 -> openNextTick(player, holder.page + 1, holder);
            default -> { }
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof MenuHolder holder)) return;
        if (event.getWhoClicked() instanceof Player player && !player.hasPermission("apexac.customize")) {
            event.setCancelled(true);
            closeNextTick(player, holder);
            return;
        }
        for (int rawSlot : event.getRawSlots()) {
            if (rawSlot < MENU_SIZE) {
                event.setCancelled(true);
                return;
            }
        }
    }

    private void toggleModule(Player player, String module, MenuHolder holder) {
        boolean next = !plugin.isModuleConfigured(module);
        if (!plugin.setModuleConfigured(module, next)) {
            player.sendMessage(prefix() + ChatColor.RED + "Could not save the " + module + " module setting.");
            return;
        }
        player.sendMessage(prefix() + ChatColor.GREEN + module + " module configured " + (next ? "ON" : "OFF") + ".");
        openNextTick(player, holder.page, holder);
    }

    /** Inventory view changes must happen next tick and only while this menu is still open. */
    private void openNextTick(Player player, int page, MenuHolder expectedHolder) {
        if (!plugin.isEnabled()) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (plugin.isEnabled() && player.isOnline() && player.hasPermission("apexac.customize")
                    && player.getOpenInventory().getTopInventory().getHolder() == expectedHolder) {
                open(player, page);
            }
        });
    }

    private void closeNextTick(Player player, MenuHolder expectedHolder) {
        if (!plugin.isEnabled()) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (plugin.isEnabled() && player.isOnline()
                    && player.getOpenInventory().getTopInventory().getHolder() == expectedHolder) {
                player.closeInventory();
            }
        });
    }

    private ItemStack moduleItem(String module, String label, Material material) {
        boolean enabled = plugin.isModuleConfigured(module);
        List<String> lore = new ArrayList<>();
        lore.add(ChatColor.GRAY + "Configured: " + (enabled ? ChatColor.GREEN + "ON" : ChatColor.RED + "OFF"));
        lore.add(ChatColor.YELLOW + "Click to toggle this module");
        if (module.equals("packets") && !plugin.isPacketIntegrationAvailable()) {
            lore.add(ChatColor.RED + "PacketEvents is not connected");
        }
        return item(enabled ? material : Material.GRAY_DYE,
                (enabled ? ChatColor.GREEN : ChatColor.RED) + label, lore);
    }

    private ItemStack createCheckItem(CheckEntry entry) {
        if (!entry.implemented) {
            return item(Material.BARRIER, ChatColor.DARK_GRAY + entry.displayName,
                    List.of(ChatColor.RED + "NOT IMPLEMENTED", ChatColor.GRAY + "This is a planned config entry.",
                            ChatColor.GRAY + "It has no detection code and cannot flag players."));
        }
        boolean configured = plugin.isCheckConfigured(entry.id);
        DetectionCheck check = plugin.checks().all().stream()
                .filter(candidate -> candidate.id().equalsIgnoreCase(entry.id)).findFirst().orElse(null);
        boolean running = check != null && check.isEnabled();
        List<String> lore = new ArrayList<>();
        lore.add(ChatColor.GRAY + "Category: " + entry.category);
        lore.add(ChatColor.GRAY + "Configured: " + (configured ? ChatColor.GREEN + "ON" : ChatColor.RED + "OFF"));
        lore.add(ChatColor.GRAY + "Currently running: " + (running ? ChatColor.GREEN + "YES" : ChatColor.RED + "NO"));
        if (isPacketDependent(entry.id) && !plugin.isPacketIntegrationAvailable()) {
            lore.add(ChatColor.RED + "Requires PacketEvents (not connected)");
        }
        lore.add(ChatColor.YELLOW + "Click to toggle this check");
        return item(configured ? Material.LIME_DYE : Material.RED_DYE,
                (configured ? ChatColor.GREEN : ChatColor.RED) + entry.displayName, lore);
    }

    private List<CheckEntry> getEntries() {
        List<CheckEntry> result = new ArrayList<>();
        addEntries(result, "combat.yml", "Combat", "checks");
        addEntries(result, "movement.yml", "Movement", "checks");
        addEntries(result, "vehicles.yml", "Vehicles", "checks");
        result.sort(Comparator.comparing(CheckEntry::category).thenComparing(CheckEntry::id));
        return result;
    }

    private void addEntries(List<CheckEntry> destination, String file, String category, String sectionPath) {
        var config = plugin.configs().get(file);
        ConfigurationSection section = config == null ? null : config.getConfigurationSection(sectionPath);
        if (section == null) return;
        for (String id : section.getKeys(false)) {
            boolean implemented = plugin.checks().all().stream()
                    .anyMatch(check -> check.id().equalsIgnoreCase(id));
            destination.add(new CheckEntry(id.toLowerCase(Locale.ROOT), prettify(id), category, file, implemented));
        }
    }

    private static ItemStack item(Material material, String name, List<String> lore) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            if (!lore.isEmpty()) meta.setLore(lore);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private static boolean isPacketDependent(String id) {
        return id.equalsIgnoreCase("autoclicker") || id.equalsIgnoreCase("packet-sanity")
                || id.equalsIgnoreCase("timer");
    }

    private static String prettify(String id) {
        String[] parts = id.replace('-', ' ').replace('_', ' ').split("\\s+");
        StringBuilder result = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) continue;
            if (!result.isEmpty()) result.append(' ');
            result.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return result.toString();
    }

    private String prefix() { return ChatColor.DARK_PURPLE + "[APEX] "; }

    private record CheckEntry(String id, String displayName, String category, String file, boolean implemented) { }

    private static final class MenuHolder implements InventoryHolder {
        private final int page;
        private final Map<Integer, CheckEntry> checkSlots = new HashMap<>();
        private Inventory inventory;

        private MenuHolder(int page) { this.page = page; }
        @Override public Inventory getInventory() { return inventory; }
    }
}
