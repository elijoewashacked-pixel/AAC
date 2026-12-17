package com.apexac.command;

import com.apexac.ApexAcPlugin;
import com.apexac.check.DetectionCheck;
import com.apexac.check.CheckCategory;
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
import org.bukkit.inventory.ItemFlag;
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

/** Searchable, category-filtered, sortable GUI. Only real registered checks can be toggled. */
public final class CustomizeMenu implements Listener {
    private static final int MENU_SIZE = 54;
    private static final int FIRST_CHECK_SLOT = 9;
    private static final int CHECK_SLOTS = 36;
    private final ApexAcPlugin plugin;

    public CustomizeMenu(ApexAcPlugin plugin) { this.plugin = Objects.requireNonNull(plugin, "plugin"); }
    public void open(Player player) { open(player, "", Filter.ALL, Sort.NAME, 0); }
    public void open(Player player, String query) { open(player, query, Filter.ALL, Sort.NAME, 0); }

    private void open(Player player, String query, Filter filter, Sort sort, int requestedPage) {
        String safeQuery = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<CheckEntry> entries = getEntries(safeQuery, filter, sort);
        int pageCount = Math.max(1, (entries.size() + CHECK_SLOTS - 1) / CHECK_SLOTS);
        int page = Math.max(0, Math.min(requestedPage, pageCount - 1));
        MenuHolder holder = new MenuHolder(page, safeQuery, filter, sort);
        Inventory inventory = Bukkit.createInventory(holder, MENU_SIZE,
                Component.text("APEX | " + filter.label + " | " + sort.label + " | " + (page + 1) + "/" + pageCount, NamedTextColor.DARK_PURPLE));
        holder.inventory = inventory;
        ItemStack filler = item(Material.BLACK_STAINED_GLASS_PANE, " ", List.of());
        for (int slot = 0; slot < MENU_SIZE; slot++) inventory.setItem(slot, filler);

        inventory.setItem(0, filterItem(Filter.ALL, filter));
        inventory.setItem(1, filterItem(Filter.COMBAT, filter));
        inventory.setItem(2, filterItem(Filter.MOVEMENT, filter));
        inventory.setItem(3, filterItem(Filter.PACKET, filter));
        inventory.setItem(4, item(Material.NETHER_STAR, ChatColor.LIGHT_PURPLE + "APEX check browser",
                List.of(ChatColor.GREEN + "Green name = configured on", ChatColor.RED + "Red name = configured off",
                        ChatColor.DARK_GRAY + "Dim name = planned / unavailable", ChatColor.YELLOW + "Icons identify each check type.")));
        inventory.setItem(5, filterItem(Filter.VEHICLES, filter));
        inventory.setItem(7, item(Material.NAME_TAG, ChatColor.AQUA + "Search: " + (safeQuery.isEmpty() ? "(none)" : safeQuery),
                List.of(ChatColor.GRAY + "Run /apexac customize <word>", ChatColor.GRAY + "Searches check names and IDs.")));
        inventory.setItem(8, item(Material.HOPPER, ChatColor.YELLOW + "Sort: " + sort.label,
                List.of(ChatColor.GRAY + "Click to change sorting", ChatColor.GRAY + "Name → Enabled first → Category")));

        int start = page * CHECK_SLOTS;
        int end = Math.min(entries.size(), start + CHECK_SLOTS);
        for (int i = start; i < end; i++) {
            CheckEntry entry = entries.get(i);
            int slot = FIRST_CHECK_SLOT + (i - start);
            holder.checkSlots.put(slot, entry);
            inventory.setItem(slot, createCheckItem(entry));
        }

        inventory.setItem(45, item(Material.ARROW, ChatColor.YELLOW + "Previous page", List.of(ChatColor.GRAY + (page == 0 ? "No previous page" : "Click to go back"))));
        inventory.setItem(46, moduleItem("combat", "Combat module", Material.DIAMOND_SWORD));
        inventory.setItem(47, moduleItem("movement", "Movement module", Material.FEATHER));
        inventory.setItem(48, moduleItem("packets", "Packet module", Material.REDSTONE));
        inventory.setItem(49, item(Material.EMERALD, ChatColor.GREEN + "Enable implemented checks",
                List.of(ChatColor.GRAY + "Turns on every concrete check", ChatColor.GRAY + "Packet checks need PacketEvents.")));
        inventory.setItem(50, item(Material.BARRIER, ChatColor.RED + "Close", List.of(ChatColor.GRAY + "Close this menu")));
        inventory.setItem(52, item(Material.PAPER, ChatColor.AQUA + "Results: " + entries.size(),
                List.of(ChatColor.WHITE + "Runnable inputs: " + implementedCount(entries),
                        ChatColor.YELLOW + "Review-only modules collect evidence; they do not enforce.",
                        ChatColor.GRAY + "Unimplemented and inactive entries are view-only.")));
        inventory.setItem(53, item(Material.ARROW, ChatColor.YELLOW + "Next page", List.of(ChatColor.GRAY + (page + 1 >= pageCount ? "No next page" : "Click to continue"))));
        player.openInventory(inventory);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof MenuHolder holder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!player.hasPermission("apexac.customize")) { closeNextTick(player, holder); return; }
        int slot = event.getRawSlot();
        if (slot < 0 || slot >= MENU_SIZE) return;

        CheckEntry entry = holder.checkSlots.get(slot);
        if (entry != null) {
            if (!entry.implemented) {
                player.sendMessage(prefix() + ChatColor.RED + (entry.disabled
                        ? entry.id + " is intentionally disabled because it has no defensible server-observable input."
                        : entry.id + " is not implemented and cannot be enabled."));
                return;
            }
            boolean next = !plugin.isCheckConfigured(entry.id);
            if (!plugin.setCheckConfigured(entry.id, next)) {
                player.sendMessage(prefix() + ChatColor.RED + "Could not save that check setting. Check the console.");
                return;
            }
            player.sendMessage(prefix() + ChatColor.GREEN + entry.id + " set " + (next ? "ON" : "OFF") + ".");
            refreshNextTick(player, holder, holder.page, holder.query, holder.filter, holder.sort);
            return;
        }

        switch (slot) {
            case 0 -> refreshNextTick(player, holder, 0, holder.query, Filter.ALL, holder.sort);
            case 1 -> refreshNextTick(player, holder, 0, holder.query, Filter.COMBAT, holder.sort);
            case 2 -> refreshNextTick(player, holder, 0, holder.query, Filter.MOVEMENT, holder.sort);
            case 3 -> refreshNextTick(player, holder, 0, holder.query, Filter.PACKET, holder.sort);
            case 5 -> refreshNextTick(player, holder, 0, holder.query, Filter.VEHICLES, holder.sort);
            case 8 -> refreshNextTick(player, holder, 0, holder.query, holder.filter, holder.sort.next());
            case 45 -> refreshNextTick(player, holder, holder.page - 1, holder.query, holder.filter, holder.sort);
            case 46 -> toggleModule(player, "combat", holder);
            case 47 -> toggleModule(player, "movement", holder);
            case 48 -> toggleModule(player, "packets", holder);
            case 49 -> enableImplemented(player, holder);
            case 50 -> closeNextTick(player, holder);
            case 53 -> refreshNextTick(player, holder, holder.page + 1, holder.query, holder.filter, holder.sort);
            default -> { }
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof MenuHolder holder)) return;
        if (event.getWhoClicked() instanceof Player player && !player.hasPermission("apexac.customize")) {
            event.setCancelled(true); closeNextTick(player, holder); return;
        }
        for (int rawSlot : event.getRawSlots()) if (rawSlot < MENU_SIZE) { event.setCancelled(true); return; }
    }

    private void enableImplemented(Player player, MenuHolder holder) {
        int enabled = 0, skipped = 0, inactive = 0;
        for (DetectionCheck check : plugin.checks().all()) {
            if (!check.hasObservableInput()) { inactive++; continue; }
            if (isPacketDependent(check.id()) && !plugin.isPacketIntegrationAvailable()) { skipped++; continue; }
            if (plugin.setCheckConfigured(check.id(), true)) enabled++;
        }
        player.sendMessage(prefix() + ChatColor.GREEN + "Enabled " + enabled + " checks with observable inputs."
                + (skipped > 0 ? ChatColor.YELLOW + " Skipped " + skipped + " packet check(s): PacketEvents is unavailable." : "")
                + (inactive > 0 ? ChatColor.RED + " Left " + inactive + " intentionally inactive module(s) disabled." : ""));
        refreshNextTick(player, holder, holder.page, holder.query, holder.filter, holder.sort);
    }

    private void toggleModule(Player player, String module, MenuHolder holder) {
        boolean next = !plugin.isModuleConfigured(module);
        if (!plugin.setModuleConfigured(module, next)) {
            player.sendMessage(prefix() + ChatColor.RED + "Could not save the " + module + " module setting."); return;
        }
        player.sendMessage(prefix() + ChatColor.GREEN + module + " module " + (next ? "enabled" : "disabled") + ".");
        refreshNextTick(player, holder, holder.page, holder.query, holder.filter, holder.sort);
    }

    private void refreshNextTick(Player player, MenuHolder holder, int page, String query, Filter filter, Sort sort) {
        if (!plugin.isEnabled()) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (plugin.isEnabled() && player.isOnline() && player.hasPermission("apexac.customize")
                    && player.getOpenInventory().getTopInventory().getHolder() == holder) {
                open(player, query, filter, sort, page);
            }
        });
    }

    private void closeNextTick(Player player, MenuHolder holder) {
        if (!plugin.isEnabled()) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (plugin.isEnabled() && player.isOnline() && player.getOpenInventory().getTopInventory().getHolder() == holder) player.closeInventory();
        });
    }

    private ItemStack moduleItem(String module, String label, Material material) {
        boolean enabled = plugin.isModuleConfigured(module);
        List<String> lore = new ArrayList<>();
        lore.add(ChatColor.GRAY + "Configured: " + (enabled ? ChatColor.GREEN + "ON" : ChatColor.RED + "OFF"));
        lore.add(ChatColor.YELLOW + "Click to toggle this module");
        if (module.equals("packets") && !plugin.isPacketIntegrationAvailable()) lore.add(ChatColor.RED + "PacketEvents is not connected");
        return item(enabled ? material : Material.GRAY_DYE, (enabled ? ChatColor.GREEN : ChatColor.RED) + label, lore);
    }

    private ItemStack filterItem(Filter value, Filter selected) {
        boolean active = value == selected;
        return item(active ? Material.LIME_DYE : Material.GRAY_DYE,
                (active ? ChatColor.GREEN : ChatColor.YELLOW) + value.label,
                List.of(ChatColor.GRAY + (active ? "Selected category" : "Click to filter checks")));
    }

    private ItemStack createCheckItem(CheckEntry entry) {
        Material icon = iconFor(entry.id);
        if (entry.disabled) return item(Material.RED_DYE, ChatColor.RED + entry.displayName,
                List.of(ChatColor.RED + "DISABLED", ChatColor.GRAY + "No defensible server-observable input model exists.",
                        ChatColor.GRAY + "This module is intentionally inactive and cannot be enabled."));
        if (!entry.implemented) return item(icon, ChatColor.DARK_GRAY + entry.displayName,
                List.of(ChatColor.RED + "NOT IMPLEMENTED", ChatColor.GRAY + "Planned only; no detector is registered.",
                        ChatColor.GRAY + "This icon identifies the planned check."));
        boolean configured = plugin.isCheckConfigured(entry.id);
        DetectionCheck check = plugin.checks().all().stream().filter(candidate -> candidate.id().equalsIgnoreCase(entry.id)).findFirst().orElse(null);
        boolean running = check != null && check.isEnabled();
        List<String> lore = new ArrayList<>();
        lore.add(ChatColor.GRAY + "Category: " + entry.category);
        lore.add(ChatColor.GRAY + "Saved setting: " + (configured ? ChatColor.GREEN + "ON" : ChatColor.RED + "OFF"));
        lore.add(ChatColor.GRAY + "Actually running: " + (running ? ChatColor.GREEN + "YES" : ChatColor.RED + "NO"));
        lore.add(ChatColor.GRAY + "Detection status: " + (entry.reviewOnly ? ChatColor.YELLOW + "REVIEW-ONLY" : ChatColor.YELLOW + "PARTIAL"));
        lore.add(ChatColor.GRAY + "Enforcement: evidence and staff review only; flags do not independently cancel actions.");
        if (entry.reviewOnly) lore.add(ChatColor.YELLOW + "Telemetry correlation only; do not treat as proof of cheating.");
        if (isPacketDependent(entry.id) && !plugin.isPacketIntegrationAvailable()) lore.add(ChatColor.RED + "Needs PacketEvents (not connected)");
        lore.add(ChatColor.YELLOW + "Click to toggle");
        // Render the runtime state: a saved ON switch is not active when its parent module,
        // required packet integration, or runtime fault gate prevents dispatch.
        return item(running ? icon : Material.RED_DYE,
                (running ? ChatColor.GREEN : ChatColor.RED) + entry.displayName, lore);
    }

    /** A distinct, in-game item icon for every check ID currently shown by the browser. */
    private static Material iconFor(String id) {
        return switch (id.toLowerCase(Locale.ROOT)) {
            // Combat
            case "reach" -> Material.TRIDENT;
            case "autoclicker" -> Material.STONE_BUTTON;
            case "killaura" -> Material.MACE;
            case "multiaura" -> Material.CROSSBOW;
            case "aimassist" -> Material.SPYGLASS;
            case "aimbot" -> Material.TARGET;
            case "triggerbot" -> Material.TRIPWIRE_HOOK;
            case "hitbox" -> Material.GLASS_PANE;
            case "criticals" -> Material.GOLDEN_AXE;
            case "noswing" -> Material.IRON_SWORD;
            case "autoblock" -> Material.SHIELD;
            case "velocity" -> Material.SLIME_BALL;
            case "antiknockback" -> Material.ANVIL;
            case "backtrack" -> Material.ENDER_PEARL;
            case "fakelag" -> Material.REDSTONE_BLOCK;
            case "pingspoof" -> Material.CLOCK;
            case "fastattack" -> Material.NETHERITE_SWORD;
            case "nocooldown" -> Material.DIAMOND_SWORD;
            case "wallhit" -> Material.IRON_BARS;
            case "invalidinteract" -> Material.OAK_DOOR;
            case "projectileaim" -> Material.ARROW;
            case "autototem" -> Material.TOTEM_OF_UNDYING;
            case "autopotion" -> Material.POTION;

            // Movement and packet
            case "packet-sanity" -> Material.REDSTONE;
            case "fly" -> Material.FEATHER;
            case "speed" -> Material.SUGAR;
            case "timer" -> Material.REPEATER;
            case "jesus" -> Material.WATER_BUCKET;
            case "spider" -> Material.SPIDER_EYE;
            case "step" -> Material.IRON_BOOTS;
            case "highjump" -> Material.RABBIT_FOOT;
            case "longjump" -> Material.FIREWORK_ROCKET;
            case "bunnyhop" -> Material.SLIME_BLOCK;
            case "strafe" -> Material.COMPASS;
            case "nofall" -> Material.HAY_BLOCK;
            case "phase" -> Material.CHORUS_FRUIT;
            case "noclip" -> Material.GLASS;
            case "airjump" -> Material.DRAGON_BREATH;
            case "noslow" -> Material.HONEY_BOTTLE;
            case "inventorymove" -> Material.CHEST;
            case "elytrafly" -> Material.ELYTRA;
            case "waterwalk" -> Material.LILY_PAD;
            case "blink" -> Material.ENDER_EYE;
            case "invalidmovement" -> Material.BARRIER;
            case "positionspoof" -> Material.MAP;
            case "rotationspoof" -> Material.AMETHYST_SHARD;

            // Vehicles
            case "boatfly" -> Material.OAK_BOAT;
            case "vehiclefly" -> Material.MINECART;
            case "entityfly" -> Material.SADDLE;
            default -> Material.PAPER;
        };
    }

    private List<CheckEntry> getEntries(String query, Filter filter, Sort sort) {
        List<CheckEntry> all = new ArrayList<>();
        addEntries(all, "combat.yml", "Combat");
        addEntries(all, "movement.yml", "Movement");
        addEntries(all, "vehicles.yml", "Vehicles");
        return all.stream()
                .filter(entry -> filter == Filter.ALL || entry.category.equalsIgnoreCase(filter.label))
                .filter(entry -> query.isEmpty() || entry.id.contains(query)
                        || entry.displayName.toLowerCase(Locale.ROOT).contains(query)
                        || entry.category.toLowerCase(Locale.ROOT).contains(query))
                .sorted(comparator(sort)).toList();
    }

    private Comparator<CheckEntry> comparator(Sort sort) {
        Comparator<CheckEntry> byName = Comparator.comparing(CheckEntry::displayName, String.CASE_INSENSITIVE_ORDER);
        return switch (sort) {
            case NAME -> byName;
            case CATEGORY -> Comparator.comparing(CheckEntry::category).thenComparing(byName);
            case ENABLED_FIRST -> Comparator.<CheckEntry>comparingInt(e -> isActuallyRunning(e.id) ? 0 : 1).thenComparing(byName);
        };
    }


    private boolean isActuallyRunning(String id) {
        return plugin.checks().all().stream()
                .anyMatch(check -> check.id().equalsIgnoreCase(id) && check.isEnabled());
    }

    private void addEntries(List<CheckEntry> destination, String file, String defaultCategory) {
        var config = plugin.configs().get(file);
        ConfigurationSection section = config == null ? null : config.getConfigurationSection("checks");
        if (section == null) return;
        for (String id : section.getKeys(false)) {
            DetectionCheck check = plugin.checks().all().stream().filter(c -> c.id().equalsIgnoreCase(id)).findFirst().orElse(null);
            boolean implemented = check != null && check.hasObservableInput();
            boolean disabled = check != null && !check.hasObservableInput();
            boolean reviewOnly = check != null && check.isReviewOnly();
            String category = check != null && check.category() == CheckCategory.PACKET ? "Packet" : defaultCategory;
            destination.add(new CheckEntry(id.toLowerCase(Locale.ROOT), prettify(id), category, file,
                    implemented, disabled, reviewOnly));
        }
    }

    private int implementedCount(List<CheckEntry> entries) { return (int) entries.stream().filter(CheckEntry::implemented).count(); }
    private static boolean isPacketDependent(String id) {
        return switch (id.toLowerCase(Locale.ROOT)) {
            case "autoclicker", "packet-sanity", "timer", "invalidinteract", "blink",
                    "killaura", "aimassist", "aimbot", "triggerbot", "hitbox", "backtrack", "fakelag",
                    "pingspoof", "criticals", "invalidmovement", "positionspoof", "rotationspoof",
                    "strafe" -> true;
            default -> false;
        };
    }
    private static String prettify(String id) {
        String[] parts = id.replace('-', ' ').replace('_', ' ').split("\\s+");
        StringBuilder result = new StringBuilder();
        for (String part : parts) if (!part.isEmpty()) { if (!result.isEmpty()) result.append(' '); result.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1)); }
        return result.toString();
    }
    private static ItemStack item(Material material, String name, List<String> lore) {
        ItemStack stack = new ItemStack(material); ItemMeta meta = stack.getItemMeta();
        if (meta != null) { meta.setDisplayName(name); meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES); if (!lore.isEmpty()) meta.setLore(lore); stack.setItemMeta(meta); }
        return stack;
    }
    private static String prefix() { return ChatColor.DARK_PURPLE + "[APEX] "; }

    private record CheckEntry(String id, String displayName, String category, String file,
                              boolean implemented, boolean disabled, boolean reviewOnly) { }
    private enum Filter {
        ALL("All"), COMBAT("Combat"), MOVEMENT("Movement"), PACKET("Packet"), VEHICLES("Vehicles");
        private final String label; Filter(String label) { this.label = label; }
    }
    private enum Sort {
        NAME("Name A-Z"), ENABLED_FIRST("Enabled first"), CATEGORY("Category");
        private final String label; Sort(String label) { this.label = label; }
        private Sort next() { return values()[(ordinal() + 1) % values().length]; }
    }
    private static final class MenuHolder implements InventoryHolder {
        private final int page; private final String query; private final Filter filter; private final Sort sort;
        private final Map<Integer, CheckEntry> checkSlots = new HashMap<>(); private Inventory inventory;
        private MenuHolder(int page, String query, Filter filter, Sort sort) { this.page=page; this.query=query; this.filter=filter; this.sort=sort; }
        @Override public Inventory getInventory() { return inventory; }
    }
}
