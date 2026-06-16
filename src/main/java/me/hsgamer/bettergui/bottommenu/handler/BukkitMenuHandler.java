package me.hsgamer.bettergui.bottommenu.handler;

import io.github.projectunified.minelib.scheduler.entity.EntityScheduler;
import me.hsgamer.bettergui.bottommenu.BottomMenuAddon;
import me.hsgamer.bettergui.bottommenu.view.MenuView;
import me.hsgamer.bettergui.util.SchedulerUtil;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class BukkitMenuHandler extends BaseMenuHandler<BukkitMenuHandler.PlayerView> {

    public BukkitMenuHandler(BottomMenuAddon addon) {
        super(addon);
    }

    @Override
    protected PlayerView createPlayerView(Player player) {
        PlayerInventory inv = player.getInventory();
        Map<Integer, ItemStack> contents = new HashMap<>(36);
        for (int i = 0; i < 36; i++) {
            ItemStack item = inv.getItem(i);
            if (item != null && item.getType() != Material.AIR) {
                contents.put(i, item);
            }
        }
        return new PlayerView(contents);
    }

    @Override
    protected void sendMenuPackets(Player player, PlayerView playerView) {
        MenuView view = playerView.view;
        if (view == null) return;

        Map<Integer, ItemStack> menuItems = view.getItems();
        if (menuItems == null) return;

        PlayerInventory inv = player.getInventory();
        for (int i = 0; i < 36; i++) {
            ItemStack newItem = menuItems.get(i);
            ItemStack cachedItem = playerView.fakedItems.get(i);
            if (!Objects.equals(newItem, cachedItem)) {
                if (newItem == null) {
                    playerView.fakedItems.remove(i);
                    inv.setItem(i, null);
                } else {
                    playerView.fakedItems.put(i, newItem);
                    inv.setItem(i, newItem);
                }
            }
        }
    }

    @Override
    protected EntityScheduler getScheduler(Player player) {
        return SchedulerUtil.entity(player);
    }

    @Override
    public void close(Player player) {
        PlayerView playerView = closeInternal(player.getUniqueId());
        if (playerView == null) return;

        PlayerInventory inv = player.getInventory();
        for (int i = 0; i < 36; i++) {
            inv.setItem(i, playerView.savedInventories.getOrDefault(i, null));
        }
    }


    @EventHandler(priority = EventPriority.HIGH)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;
        Player player = (Player) event.getWhoClicked();
        if (!contains(player)) return;

        int slot = event.getSlot();
        if (event.getClickedInventory() instanceof PlayerInventory && slot >= 0 && slot < 36) {
            event.setCancelled(true);
            handleMenuClick(player, event);
        } else if (event.getHotbarButton() >= 0 && event.getHotbarButton() < 9) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (contains(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        if (contains(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;
        Player player = (Player) event.getWhoClicked();
        if (!contains(player)) return;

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
        if (contains(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        PlayerView playerView = closeInternal(player.getUniqueId());
        if (playerView == null) return;

        List<ItemStack> drops = event.getDrops();
        drops.clear();
        for (ItemStack item : playerView.savedInventories.values()) {
            if (item != null && item.getType() != Material.AIR) {
                drops.add(item);
            }
        }
    }

    public static final class PlayerView extends BaseMenuHandler.PlayerView {
        private final Map<Integer, ItemStack> savedInventories;

        private PlayerView(Map<Integer, ItemStack> savedInventories) {
            this.savedInventories = savedInventories;
        }
    }
}
