package me.hsgamer.bettergui.bottommenu.view;

import me.hsgamer.bettergui.bottommenu.BottomMenu;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class SampleMenuView implements MenuView {
    private final BottomMenu addon;
    private final UUID uuid;
    private int counter = 0;

    public SampleMenuView(BottomMenu addon, UUID uuid) {
        this.addon = addon;
        this.uuid = uuid;
    }

    @Override
    public Map<Integer, ItemStack> getItems() {
        counter++;
        Map<Integer, ItemStack> items = new HashMap<>();

        // Hotbar (slots 0-8)
        items.put(0, createMenuItem(Material.COMPASS, ChatColor.GREEN + "Server Selector", ChatColor.GRAY + "Right-click to select a server."));
        items.put(1, createMenuItem(Material.BOOK, ChatColor.AQUA + "Information", ChatColor.GRAY + "Right-click to view info."));
        items.put(2, createMenuItem(Material.GOLD_INGOT, ChatColor.GOLD + "Shop", ChatColor.GRAY + "Right-click to open shop."));
        items.put(8, createMenuItem(Material.BARRIER, ChatColor.RED + "Close Menu", ChatColor.GRAY + "Right-click to close BottomMenu."));

        // Main inventory (slots 9-35)
        items.put(13, createMenuItem(Material.DIAMOND, ChatColor.BLUE + "Player Profile", ChatColor.GRAY + "Updates: " + ChatColor.YELLOW + counter));
        items.put(22, createMenuItem(Material.NETHER_STAR, ChatColor.LIGHT_PURPLE + "Settings", ChatColor.GRAY + "Right-click to toggle settings."));

        // Decorative glass panes in other slots
        ItemStack placeholder = createMenuItem(Material.GRAY_STAINED_GLASS_PANE, " ", "");
        for (int i = 0; i < 36; i++) {
            if (!items.containsKey(i)) {
                items.put(i, placeholder);
            }
        }

        return items;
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

    @Override
    public void onClick(int slot) {
        Player player = Bukkit.getPlayer(uuid);
        if (player == null) return;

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
                player.sendMessage(ChatColor.YELLOW + "Clicked Player Profile! Updates so far: " + counter);
                break;
            case 22:
                player.sendMessage(ChatColor.YELLOW + "Clicked Settings!");
                break;
            case 8:
                addon.getMenuHandler().close(player);
                break;
            default:
                break;
        }
    }

    @Override
    public void onClose() {
    }

    @Override
    public long getUpdateInterval() {
        return 20L; // Update every 1 second (20 ticks)
    }
}

