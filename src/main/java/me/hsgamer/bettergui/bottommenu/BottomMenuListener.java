package me.hsgamer.bettergui.bottommenu;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

public class BottomMenuListener implements Listener {
    private final BottomMenu addon;
    // Store original inventory contents (all 36 slots) for players.
    private final Map<UUID, ItemStack[]> savedInventories = new HashMap<>();

    public BottomMenuListener(BottomMenu addon) {
        this.addon = addon;
    }

    public boolean hasMenuOpen(Player player) {
        return savedInventories.containsKey(player.getUniqueId());
    }

    public void toggleMenu(Player player) {
        if (hasMenuOpen(player)) {
            closeMenu(player);
        } else {
            openMenu(player);
        }
    }

    public void openMenu(Player player) {
        UUID uuid = player.getUniqueId();
        if (savedInventories.containsKey(uuid)) return;

        PlayerInventory inv = player.getInventory();
        ItemStack[] contents = new ItemStack[36];
        for (int i = 0; i < 36; i++) {
            contents[i] = inv.getItem(i);
        }
        savedInventories.put(uuid, contents);

        // Put custom menu items in the inventory
        // Clear everything first
        for (int i = 0; i < 36; i++) {
            inv.setItem(i, null);
        }

        // Hotbar (slots 0-8)
        inv.setItem(0, createMenuItem(Material.COMPASS, ChatColor.GREEN + "Server Selector", ChatColor.GRAY + "Right-click to select a server."));
        inv.setItem(1, createMenuItem(Material.BOOK, ChatColor.AQUA + "Information", ChatColor.GRAY + "Right-click to view info."));
        inv.setItem(2, createMenuItem(Material.GOLD_INGOT, ChatColor.GOLD + "Shop", ChatColor.GRAY + "Right-click to open shop."));
        inv.setItem(8, createMenuItem(Material.BARRIER, ChatColor.RED + "Close Menu", ChatColor.GRAY + "Right-click to close BottomMenu."));

        // Main inventory (slots 9-35)
        inv.setItem(13, createMenuItem(Material.DIAMOND, ChatColor.BLUE + "Player Profile", ChatColor.GRAY + "Right-click to view stats."));
        inv.setItem(22, createMenuItem(Material.NETHER_STAR, ChatColor.LIGHT_PURPLE + "Settings", ChatColor.GRAY + "Right-click to toggle settings."));

        // Place glass panes as decoration in other slots
        ItemStack placeholder = createMenuItem(Material.GRAY_STAINED_GLASS_PANE, " ", "");
        for (int i = 0; i < 36; i++) {
            if (inv.getItem(i) == null) {
                inv.setItem(i, placeholder);
            }
        }

        player.sendMessage(ChatColor.GREEN + "Bottom Menu enabled!");
    }

    public void closeMenu(Player player) {
        UUID uuid = player.getUniqueId();
        if (!savedInventories.containsKey(uuid)) return;

        ItemStack[] contents = savedInventories.remove(uuid);
        PlayerInventory inv = player.getInventory();
        for (int i = 0; i < 36; i++) {
            inv.setItem(i, contents[i]);
        }

        player.sendMessage(ChatColor.RED + "Bottom Menu disabled!");
    }

    public void closeAll() {
        for (UUID uuid : new ArrayList<>(savedInventories.keySet())) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null && player.isOnline()) {
                closeMenu(player);
            }
        }
        savedInventories.clear();
    }

    private ItemStack createMenuItem(Material material, String name, String lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            if (!lore.isEmpty()) {
                meta.setLore(Collections.singletonList(lore));
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;
        Player player = (Player) event.getWhoClicked();
        if (!hasMenuOpen(player)) return;

        int slot = event.getSlot();
        if (event.getClickedInventory() instanceof PlayerInventory && slot >= 0 && slot < 36) {
            event.setCancelled(true);
            handleMenuClick(player, slot);
        } else if (event.getHotbarButton() >= 0 && event.getHotbarButton() < 9) {
            // Block hotbar swapping
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (!hasMenuOpen(player)) return;

        ItemStack item = event.getItem();
        if (item != null && item.hasItemMeta() && item.getItemMeta().hasDisplayName()) {
            event.setCancelled(true);
            PlayerInventory inv = player.getInventory();
            int slot = inv.getHeldItemSlot();
            handleMenuClick(player, slot);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        if (!hasMenuOpen(player)) return;

        ItemStack item = event.getItemDrop().getItemStack();
        if (item != null && item.hasItemMeta() && item.getItemMeta().hasDisplayName()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;
        Player player = (Player) event.getWhoClicked();
        if (!hasMenuOpen(player)) return;

        // Prevent dragging menu items into any player inventory slots
        for (int slot : event.getRawSlots()) {
            if (slot >= event.getView().getTopInventory().getSize() && (slot - event.getView().getTopInventory().getSize()) < 36) {
                event.setCancelled(true);
                break;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onSwapHand(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        if (hasMenuOpen(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        closeMenu(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        if (hasMenuOpen(player)) {
            // Restore inventory before drops are calculated
            ItemStack[] contents = savedInventories.remove(player.getUniqueId());
            if (contents != null) {
                List<ItemStack> drops = event.getDrops();
                // Clear custom items from drops
                drops.removeIf(item -> item != null && item.hasItemMeta() && item.getItemMeta().hasDisplayName() && 
                        (item.getItemMeta().getDisplayName().contains("Server Selector") ||
                         item.getItemMeta().getDisplayName().contains("Information") ||
                         item.getItemMeta().getDisplayName().contains("Shop") ||
                         item.getItemMeta().getDisplayName().contains("Player Profile") ||
                         item.getItemMeta().getDisplayName().contains("Settings") ||
                         item.getItemMeta().getDisplayName().isEmpty() || // placeholder glass pane name
                         item.getItemMeta().getDisplayName().contains("Close Menu")));

                // Add original items to drops
                for (ItemStack item : contents) {
                    if (item != null && item.getType() != Material.AIR) {
                        drops.add(item);
                    }
                }
            }
        }
    }

    private void handleMenuClick(Player player, int slot) {
        switch (slot) {
            case 0:
                player.sendMessage(ChatColor.YELLOW + "Clicked Server Selector!");
                break;
            case 1:
                player.sendMessage(ChatColor.YELLOW + "Clicked Information!");
                break;
            case 2:
                player.sendMessage(ChatColor.YELLOW + "Clicked Shop!");
                break;
            case 13:
                player.sendMessage(ChatColor.YELLOW + "Clicked Player Profile!");
                break;
            case 22:
                player.sendMessage(ChatColor.YELLOW + "Clicked Settings!");
                break;
            case 8:
                closeMenu(player);
                break;
            default:
                break;
        }
    }
}
