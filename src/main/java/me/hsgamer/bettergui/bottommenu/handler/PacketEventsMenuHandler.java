package me.hsgamer.bettergui.bottommenu.handler;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientClickWindow;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerOpenWindow;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetSlot;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerWindowItems;
import io.github.projectunified.minelib.scheduler.async.AsyncScheduler;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import me.hsgamer.bettergui.bottommenu.BottomMenuAddon;
import me.hsgamer.bettergui.util.SchedulerUtil;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType.SlotType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class PacketEventsMenuHandler extends BaseMenuHandler {
    private final Map<UUID, Integer> activeWindowIds = new ConcurrentHashMap<>();
    private final PacketListener packetListener = new PacketListener();

    public PacketEventsMenuHandler(BottomMenuAddon addon) {
        super(addon);
    }

    @Override
    protected void applyUpdates(Player player, Map<Integer, ItemStack> updates) {
        Inventory topInv = InventoryUtil.getTopInventory(player);
        int activeWindowId = isPlayerInventoryView(topInv) ? 0 : activeWindowIds.getOrDefault(player.getUniqueId(), 0);
        int containerSize = getContainerSize(topInv);

        for (Map.Entry<Integer, ItemStack> entry : updates.entrySet()) {
            sendSetSlot(player, activeWindowId, getWindowSlot(entry.getKey(), containerSize), entry.getValue());
        }
    }

    @Override
    protected AsyncScheduler getScheduler(Player player) {
        return SchedulerUtil.async();
    }

    private boolean isPlayerInventoryView(Inventory topInv) {
        return topInv == null || topInv.getHolder() instanceof Player;
    }

    private int getContainerSize(Inventory topInv) {
        return isPlayerInventoryView(topInv) ? 9 : topInv.getSize();
    }

    private int getWindowSlot(int slot, int containerSize) {
        int row = slot / 9;
        return containerSize + (row == 0 ? 3 : row - 1) * 9 + slot % 9;
    }

    private int getInternalSlot(int rawSlot, int containerSize) {
        int offset = rawSlot - containerSize;
        if (offset < 0 || offset >= 36) return -1;
        int row = offset / 9;
        return (row == 3 ? 0 : row + 1) * 9 + offset % 9;
    }

    private com.github.retrooper.packetevents.protocol.item.ItemStack toPacketItem(ItemStack item) {
        return SpigotConversionUtil.fromBukkitItemStack(item != null ? item : new ItemStack(Material.AIR));
    }

    private void sendSetSlot(Player player, int windowId, int slot, ItemStack item) {
        WrapperPlayServerSetSlot packet = new WrapperPlayServerSetSlot(windowId, 0, slot, toPacketItem(item));
        PacketEvents.getAPI().getPlayerManager().sendPacket(player, packet);
    }

    @Override
    public void close(Player player) {
        UUID uuid = player.getUniqueId();
        activeWindowIds.remove(uuid);
        if (closeInternal(uuid) == null) return;
        SchedulerUtil.global().run(() -> {
            if (player.isOnline() && !contains(player)) {
                player.updateInventory();
            }
        });
    }

    @Override
    public void onEnable() {
        super.onEnable();
        PacketEvents.getAPI().getEventManager().registerListener(packetListener);
    }

    @Override
    public void onDisable() {
        PacketEvents.getAPI().getEventManager().unregisterListener(packetListener);
        super.onDisable();
        activeWindowIds.clear();
    }

    private InventoryClickEvent createClickEvent(Player player, WrapperPlayClientClickWindow wrapper, int packetSlot) {
        ClickType bukkitClickType = ClickType.LEFT;
        InventoryAction action = InventoryAction.NOTHING;

        int button = wrapper.getButton();
        WrapperPlayClientClickWindow.WindowClickType clickType = wrapper.getWindowClickType();

        if (clickType == WrapperPlayClientClickWindow.WindowClickType.QUICK_MOVE) {
            bukkitClickType = (button == 0) ? ClickType.SHIFT_LEFT : ClickType.SHIFT_RIGHT;
            action = InventoryAction.MOVE_TO_OTHER_INVENTORY;
        } else if (clickType == WrapperPlayClientClickWindow.WindowClickType.PICKUP) {
            if (button == 0) {
                action = InventoryAction.PICKUP_ALL;
            } else if (button == 1) {
                bukkitClickType = ClickType.RIGHT;
                action = InventoryAction.PICKUP_HALF;
            }
        }

        return new InventoryClickEvent(
                player.getOpenInventory(),
                SlotType.CONTAINER,
                packetSlot,
                bukkitClickType,
                action
        );
    }

    private class PacketListener extends PacketListenerAbstract {
        public PacketListener() {
            super(PacketListenerPriority.HIGH);
        }

        @Override
        public void onPacketReceive(PacketReceiveEvent event) {
            Player player = event.getPlayer();
            if (player == null || !contains(player)) return;

            UUID uuid = player.getUniqueId();
            if (event.getPacketType() == PacketType.Play.Client.CLICK_WINDOW) {
                WrapperPlayClientClickWindow wrapper = new WrapperPlayClientClickWindow(event);
                PlayerView playerView = viewMap.get(uuid);
                if (playerView == null) return;

                Inventory topInv = InventoryUtil.getTopInventory(player);
                if (isPlayerInventoryView(topInv) != (wrapper.getWindowId() == 0)) return;

                int packetSlot = wrapper.getSlot();
                int internalSlot = getInternalSlot(packetSlot, getContainerSize(topInv));
                if (internalSlot == -1) return;

                event.setCancelled(true);

                SchedulerUtil.global().run(() -> {
                    InventoryClickEvent clickEvent = createClickEvent(player, wrapper, packetSlot);
                    handleMenuClick(player, clickEvent);

                    // Reset slot and cursor on the main thread to avoid duplication on client cursor
                    ItemStack item;
                    synchronized (playerView) {
                        item = playerView.fakedItems.get(internalSlot);
                    }
                    sendSetSlot(player, wrapper.getWindowId(), packetSlot, item);
                    sendSetSlot(player, -1, -1, player.getItemOnCursor());
                });
            } else if (event.getPacketType() == PacketType.Play.Client.CLOSE_WINDOW) {
                activeWindowIds.remove(uuid);
            }
        }

        @Override
        public void onPacketSend(PacketSendEvent event) {
            Player player = event.getPlayer();
            if (player == null) return;
            UUID uuid = player.getUniqueId();

            if (event.getPacketType() == PacketType.Play.Server.OPEN_WINDOW) {
                WrapperPlayServerOpenWindow wrapper = new WrapperPlayServerOpenWindow(event);
                activeWindowIds.put(uuid, wrapper.getContainerId());
            } else if (event.getPacketType() == PacketType.Play.Server.CLOSE_WINDOW) {
                activeWindowIds.remove(uuid);
            }

            PlayerView playerView = viewMap.get(uuid);
            if (playerView == null) return;

            Inventory topInv = InventoryUtil.getTopInventory(player);
            boolean isPlayerHolder = isPlayerInventoryView(topInv);

            if (event.getPacketType() == PacketType.Play.Server.SET_SLOT) {
                WrapperPlayServerSetSlot wrapper = new WrapperPlayServerSetSlot(event);
                int windowId = wrapper.getWindowId();
                if (isPlayerHolder == (windowId == 0)) {
                    int containerSize = getContainerSize(topInv);
                    int slot = wrapper.getSlot();
                    if (slot >= containerSize && slot < containerSize + 36) {
                        int internalSlot = getInternalSlot(slot, containerSize);
                        if (internalSlot != -1 && playerView.view != null) {
                            ItemStack menuItem = playerView.fakedItems.get(internalSlot);
                            if (menuItem != null) {
                                ItemStack packetItem = SpigotConversionUtil.toBukkitItemStack(wrapper.getItem());
                                if (!Objects.equals(menuItem, packetItem)) {
                                    event.setCancelled(true);
                                }
                            }
                        }
                    }
                }
            } else if (event.getPacketType() == PacketType.Play.Server.WINDOW_ITEMS) {
                WrapperPlayServerWindowItems wrapper = new WrapperPlayServerWindowItems(event);
                int windowId = wrapper.getWindowId();
                if (isPlayerHolder == (windowId == 0) && playerView.view != null) {
                    int containerSize = getContainerSize(topInv);
                    List<com.github.retrooper.packetevents.protocol.item.ItemStack> items = new ArrayList<>(wrapper.getItems());
                    if (items.size() >= containerSize + 36) {
                        for (int i = 0; i < 36; i++) {
                            items.set(getWindowSlot(i, containerSize), toPacketItem(playerView.fakedItems.get(i)));
                        }
                        wrapper.setItems(items);
                    }
                }
            }
        }
    }
}
