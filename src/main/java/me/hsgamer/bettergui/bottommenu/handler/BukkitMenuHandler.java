package me.hsgamer.bettergui.bottommenu.handler;

import io.github.projectunified.minelib.scheduler.common.task.Task;
import me.hsgamer.bettergui.bottommenu.BottomMenu;
import me.hsgamer.bettergui.bottommenu.view.MenuView;
import me.hsgamer.bettergui.util.SchedulerUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class BukkitMenuHandler implements MenuHandler, Listener {
    private final BottomMenu addon;
    private final Map<UUID, PlayerView> viewMap = new ConcurrentHashMap<>();

    public BukkitMenuHandler(BottomMenu addon) {
        this.addon = addon;
    }

    @Override
    public boolean hasMenu(Player player) {
        return viewMap.containsKey(player.getUniqueId());
    }

    @Override
    public void view(Player player, MenuView view) {
        UUID uuid = player.getUniqueId();
        PlayerInventory inv = player.getInventory();

        PlayerView playerView = viewMap.compute(uuid, (key, current) -> {
            if (current != null) {
                return current;
            } else {
                Map<Integer, ItemStack> contents = new HashMap<>(36);
                for (int i = 0; i < 36; i++) {
                    ItemStack item = inv.getItem(i);
                    if (item != null && item.getType() != Material.AIR) {
                        contents.put(i, item);
                    }
                }
                return new PlayerView(contents);
            }
        });

        synchronized (playerView) {
            if (playerView.task != null) {
                playerView.task.cancel();
                playerView.task = null;
            }
            playerView.view = view;

            // Set initial items
            Map<Integer, ItemStack> menuItems = view.getItems();
            for (int i = 0; i < 36; i++) {
                inv.setItem(i, menuItems.getOrDefault(i, null));
            }

            // Schedule update task if interval > 0
            long interval = view.getUpdateInterval();
            if (interval > 0) {
                playerView.task = SchedulerUtil.entity(player).runTimer(() -> {
                    PlayerView currentView = viewMap.get(uuid);
                    if (currentView == null) {
                        return;
                    }
                    synchronized (currentView) {
                        if (currentView.view != view) {
                            return;
                        }
                        Player onlinePlayer = Bukkit.getPlayer(uuid);
                        if (onlinePlayer != null && onlinePlayer.isOnline()) {
                            Map<Integer, ItemStack> updatedItems = view.getItems();
                            PlayerInventory currentInv = onlinePlayer.getInventory();
                            for (int i = 0; i < 36; i++) {
                                currentInv.setItem(i, updatedItems.getOrDefault(i, null));
                            }
                        }
                    }
                }, interval, interval);
            }
        }
    }

    private Map<Integer, ItemStack> closeAndGetInventory(UUID uuid) {
        PlayerView playerView = viewMap.remove(uuid);
        if (playerView == null) {
            return Collections.emptyMap();
        }

        synchronized (playerView) {
            if (playerView.task != null) {
                playerView.task.cancel();
                playerView.task = null;
            }

            MenuView view = playerView.view;
            view.onClose();

            return playerView.savedInventories;
        }
    }

    @Override
    public void close(Player player) {
        UUID uuid = player.getUniqueId();
        if (!viewMap.containsKey(uuid)) return;

        Map<Integer, ItemStack> contents = closeAndGetInventory(uuid);

        PlayerInventory inv = player.getInventory();
        for (int i = 0; i < 36; i++) {
            inv.setItem(i, contents.getOrDefault(i, null));
        }
    }

    @Override
    public void onEnable() {
        Bukkit.getPluginManager().registerEvents(this, addon.getPlugin());
    }

    @Override
    public void onDisable() {
        for (UUID uuid : new ArrayList<>(viewMap.keySet())) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null && player.isOnline()) {
                close(player);
            } else {
                closeAndGetInventory(uuid);
            }
        }
        viewMap.clear();
        HandlerList.unregisterAll(this);
    }

    private void handleMenuClick(Player player, int slot) {
        PlayerView playerView = viewMap.get(player.getUniqueId());
        if (playerView == null) return;

        MenuView view;
        synchronized (playerView) {
            view = playerView.view;
        }
        if (view != null) {
            view.onClick(slot);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;
        Player player = (Player) event.getWhoClicked();
        if (!hasMenu(player)) return;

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
        if (!hasMenu(player)) return;

        event.setCancelled(true);
        PlayerInventory inv = player.getInventory();
        int slot = inv.getHeldItemSlot();
        handleMenuClick(player, slot);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        if (!hasMenu(player)) return;

        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;
        Player player = (Player) event.getWhoClicked();
        if (!hasMenu(player)) return;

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
        if (!hasMenu(player)) return;
        event.setCancelled(true);
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        close(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player)) return;
        Player player = (Player) event.getPlayer();
        if (!hasMenu(player)) return;

        // If the inventory being closed is a container (like a chest GUI) and not the PlayerInventory itself
        if (!(event.getInventory() instanceof PlayerInventory)) {
            close(player);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        if (!hasMenu(player)) return;

        Map<Integer, ItemStack> contents = closeAndGetInventory(player.getUniqueId());

        // Restore inventory before drops are calculated
        List<ItemStack> drops = event.getDrops();
        drops.clear();
        for (ItemStack item : contents.values()) {
            if (item != null && item.getType() != Material.AIR) {
                drops.add(item);
            }
        }
    }

    private static final class PlayerView {
        private final Map<Integer, ItemStack> savedInventories;
        private MenuView view;
        private Task task;

        private PlayerView(Map<Integer, ItemStack> savedInventories) {
            this.savedInventories = savedInventories;
        }
    }
}
