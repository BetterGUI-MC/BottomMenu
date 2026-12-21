package me.hsgamer.bettergui.bottommenu.handler;

import io.github.projectunified.minelib.scheduler.common.scheduler.Scheduler;
import io.github.projectunified.minelib.scheduler.common.task.Task;
import me.hsgamer.bettergui.bottommenu.BottomMenuAddon;
import me.hsgamer.bettergui.bottommenu.view.MenuView;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public abstract class BaseMenuHandler implements MenuHandler, Listener {
    protected final BottomMenuAddon addon;
    protected final Map<UUID, PlayerView> viewMap = new ConcurrentHashMap<>();

    protected BaseMenuHandler(BottomMenuAddon addon) {
        this.addon = addon;
    }

    @Override
    public boolean contains(Player player) {
        return viewMap.containsKey(player.getUniqueId());
    }

    protected void handleMenuClick(Player player, InventoryClickEvent event) {
        PlayerView playerView = viewMap.get(player.getUniqueId());
        if (playerView == null) return;

        MenuView view;
        synchronized (playerView) {
            view = playerView.view;
        }
        if (view != null) {
            view.onClick(event);
        }
    }

    protected PlayerView createPlayerView(Player player) {
        return new PlayerView();
    }

    protected void sendMenuPackets(Player player, PlayerView playerView, boolean force) {
        MenuView view = playerView.view;
        if (view == null) return;

        Map<Integer, ItemStack> menuItems = view.getItems();
        if (menuItems == null) return;

        Map<Integer, ItemStack> updates = new HashMap<>();
        for (int i = 0; i < 36; i++) {
            ItemStack newItem = menuItems.get(i);
            ItemStack cachedItem = playerView.fakedItems.get(i);
            if (force || !Objects.equals(newItem, cachedItem)) {
                if (newItem == null) {
                    playerView.fakedItems.remove(i);
                } else {
                    playerView.fakedItems.put(i, newItem);
                }
                updates.put(i, newItem);
            }
        }

        if (!updates.isEmpty()) {
            applyUpdates(player, updates);
        }
    }

    protected abstract void applyUpdates(Player player, Map<Integer, ItemStack> updates);

    protected abstract Scheduler getScheduler(Player player);

    protected Task scheduleUpdateTask(Player player, MenuView view, long interval) {
        UUID uuid = player.getUniqueId();
        return getScheduler(player).runTimer(() -> {
            PlayerView currentView = viewMap.get(uuid);
            if (currentView == null) return;
            synchronized (currentView) {
                if (currentView.view != view) return;
                Player onlinePlayer = Bukkit.getPlayer(uuid);
                if (onlinePlayer != null && onlinePlayer.isOnline()) {
                    sendMenuPackets(onlinePlayer, currentView, false);
                }
            }
        }, interval, interval);
    }

    // Must be called while synchronized on playerView
    protected void resetView(PlayerView playerView) {
        if (playerView.task != null) {
            playerView.task.cancel();
            playerView.task = null;
        }
        if (playerView.view != null) {
            playerView.view.onClose();
            playerView.view = null;
        }
    }

    @Override
    public void view(Player player, MenuView view) {
        UUID uuid = player.getUniqueId();
        PlayerView playerView = viewMap.computeIfAbsent(uuid, k -> createPlayerView(player));

        synchronized (playerView) {
            resetView(playerView);
            playerView.view = view;

            // Set initial items with force update
            sendMenuPackets(player, playerView, true);

            // Schedule update task if interval >= 0
            long interval = view.getUpdateInterval();
            if (interval >= 0) {
                playerView.task = scheduleUpdateTask(player, view, interval);
            }
        }
    }

    protected PlayerView closeInternal(UUID uuid) {
        PlayerView playerView = viewMap.remove(uuid);
        if (playerView != null) {
            synchronized (playerView) {
                resetView(playerView);
                playerView.fakedItems.clear();
            }
        }
        return playerView;
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player)) return;
        Player player = (Player) event.getPlayer();
        if (addon.getMainConfig().isCloseOnInventoryClose() && contains(player)) {
            close(player);
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        close(event.getPlayer());
    }

    @Override
    public void onEnable() {
        Bukkit.getPluginManager().registerEvents(this, addon.getPlugin());
    }

    @Override
    public void onDisable() {
        for (UUID uuid : viewMap.keySet()) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null && player.isOnline()) {
                close(player);
            } else {
                closeInternal(uuid);
            }
        }
        viewMap.clear();
        HandlerList.unregisterAll(this);
    }

    public static class PlayerView {
        public final Map<Integer, ItemStack> fakedItems = new ConcurrentHashMap<>();
        public MenuView view;
        public Task task;
    }
}
