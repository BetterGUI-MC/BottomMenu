package me.hsgamer.bettergui.bottommenu.handler;

import io.github.projectunified.minelib.scheduler.entity.EntityScheduler;
import me.hsgamer.bettergui.bottommenu.BottomMenuAddon;
import me.hsgamer.bettergui.util.SchedulerUtil;
import org.bukkit.GameRule;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCreativeEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.player.PlayerPickupItemEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class BukkitMenuHandler extends BaseMenuHandler {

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
    protected void applyUpdates(Player player, Map<Integer, ItemStack> updates) {
        PlayerInventory inv = player.getInventory();
        for (Map.Entry<Integer, ItemStack> entry : updates.entrySet()) {
            inv.setItem(entry.getKey(), entry.getValue());
        }
    }

    @Override
    protected EntityScheduler getScheduler(Player player) {
        return SchedulerUtil.entity(player);
    }

    private void restoreInventory(Player player, Map<Integer, ItemStack> savedInventories) {
        PlayerInventory inv = player.getInventory();
        for (int i = 0; i < 36; i++) {
            inv.setItem(i, savedInventories.getOrDefault(i, null));
        }
    }

    @Override
    public void close(Player player) {
        PlayerView playerView = (PlayerView) closeInternal(player.getUniqueId());
        if (playerView == null) return;
        restoreInventory(player, playerView.savedInventories);
        SchedulerUtil.global().run(() -> {
            if (player.isOnline() && !contains(player)) {
                player.updateInventory();
            }
        });
    }

    private boolean isHoldingMenuItem(Player player) {
        BaseMenuHandler.PlayerView playerView = viewMap.get(player.getUniqueId());
        return playerView != null && playerView.fakedItems.containsKey(player.getInventory().getHeldItemSlot());
    }

    private void cancelIfActive(Player player, Cancellable event) {
        if (contains(player)) {
            event.setCancelled(true);
        }
    }

    private void cancelIfUsingMenuItem(Player player, EquipmentSlot hand, Cancellable event) {
        if (hand == EquipmentSlot.HAND && isHoldingMenuItem(player)) {
            event.setCancelled(true);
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
            return;
        }

        int hotbarButton = event.getHotbarButton();
        InventoryAction action = event.getAction();
        if (event instanceof InventoryCreativeEvent
                || (hotbarButton >= 0 && hotbarButton < 9)
                || action == InventoryAction.MOVE_TO_OTHER_INVENTORY
                || action == InventoryAction.COLLECT_TO_CURSOR) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerInteract(PlayerInteractEvent event) {
        cancelIfUsingMenuItem(event.getPlayer(), event.getHand(), event);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerInteractEntity(PlayerInteractEntityEvent event) {
        cancelIfUsingMenuItem(event.getPlayer(), event.getHand(), event);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerInteractAtEntity(PlayerInteractAtEntityEvent event) {
        cancelIfUsingMenuItem(event.getPlayer(), event.getHand(), event);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onArmorStandManipulate(PlayerArmorStandManipulateEvent event) {
        cancelIfUsingMenuItem(event.getPlayer(), event.getHand(), event);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        cancelIfActive(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;
        Player player = (Player) event.getWhoClicked();
        if (!contains(player)) return;

        Inventory topInventory = InventoryUtil.getTopInventory(event.getView());
        for (int slot : event.getRawSlots()) {
            if (slot >= topInventory.getSize() && (slot - topInventory.getSize()) < 36) {
                event.setCancelled(true);
                break;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onSwapHand(PlayerSwapHandItemsEvent event) {
        cancelIfActive(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onEntityPickupItem(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player) {
            cancelIfActive((Player) event.getEntity(), event);
        }
    }

    @SuppressWarnings("deprecation")
    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerPickupItem(PlayerPickupItemEvent event) {
        cancelIfActive(event.getPlayer(), event);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerItemDamage(PlayerItemDamageEvent event) {
        Player player = event.getPlayer();
        BaseMenuHandler.PlayerView playerView = viewMap.get(player.getUniqueId());
        if (playerView == null) return;
        ItemStack fake = playerView.fakedItems.get(player.getInventory().getHeldItemSlot());
        if (fake != null && fake.equals(event.getItem())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onBlockDamage(BlockDamageEvent event) {
        if (isHoldingMenuItem(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onBlockBreak(BlockBreakEvent event) {
        if (isHoldingMenuItem(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player && isHoldingMenuItem((Player) event.getDamager())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        PlayerView playerView = (PlayerView) closeInternal(player.getUniqueId());
        if (playerView == null) return;

        restoreInventory(player, playerView.savedInventories);

        List<ItemStack> drops = event.getDrops();
        drops.clear();
        if (!Boolean.TRUE.equals(player.getWorld().getGameRuleValue(GameRule.KEEP_INVENTORY))) {
            for (ItemStack item : playerView.savedInventories.values()) {
                if (item != null && item.getType() != Material.AIR) {
                    drops.add(item);
                }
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
