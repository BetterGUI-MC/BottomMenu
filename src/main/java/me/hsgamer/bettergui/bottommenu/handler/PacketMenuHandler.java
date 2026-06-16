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
import me.hsgamer.bettergui.bottommenu.view.MenuView;
import me.hsgamer.bettergui.util.SchedulerUtil;
import me.hsgamer.hscore.logger.common.LogLevel;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType.SlotType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.lang.reflect.Method;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class PacketMenuHandler extends BaseMenuHandler<PacketMenuHandler.PlayerView> {
    private final Map<UUID, Integer> activeWindowIds = new ConcurrentHashMap<>();
    private final PacketListener packetListener = new PacketListener();
    private Method getTopInventoryMethod;

    public PacketMenuHandler(BottomMenuAddon addon) {
        super(addon);
        try {
            Class<?> viewClass = Class.forName("org.bukkit.inventory.InventoryView");
            getTopInventoryMethod = viewClass.getMethod("getTopInventory");
        } catch (Exception e) {
            addon.getLogger().log(LogLevel.WARN, "Failed to initialize reflection method", e);
        }
    }

    @Override
    protected PlayerView createPlayerView(Player player) {
        return new PlayerView();
    }

    @Override
    protected void sendMenuPackets(Player player, PlayerView playerView) {
        MenuView view = playerView.view;
        if (view == null) return;

        Map<Integer, ItemStack> menuItems = view.getItems();
        if (menuItems == null) return;

        Inventory topInv = getTopInventory(player);
        boolean isPlayerHolder = topInv == null || topInv.getHolder() instanceof Player;
        int activeWindowId = isPlayerHolder ? 0 : activeWindowIds.getOrDefault(player.getUniqueId(), 0);

        for (int i = 0; i < 36; i++) {
            ItemStack newItem = menuItems.get(i);
            ItemStack cachedItem = playerView.fakedItems.get(i);
            if (!Objects.equals(newItem, cachedItem)) {
                if (newItem == null) {
                    playerView.fakedItems.remove(i);
                } else {
                    playerView.fakedItems.put(i, newItem);
                }

                com.github.retrooper.packetevents.protocol.item.ItemStack packetItem = SpigotConversionUtil.fromBukkitItemStack(
                        newItem != null ? newItem : new ItemStack(Material.AIR)
                );
                int windowSlot = getWindowSlot(i, player);
                WrapperPlayServerSetSlot setSlot = new WrapperPlayServerSetSlot(activeWindowId, 0, windowSlot, packetItem);
                PacketEvents.getAPI().getPlayerManager().sendPacket(player, setSlot);
            }
        }
    }

    @Override
    protected AsyncScheduler getScheduler(Player player) {
        return SchedulerUtil.async();
    }

    private Inventory getTopInventory(Player player) {
        if (getTopInventoryMethod == null) return null;
        try {
            Object openInv = player.getOpenInventory();
            return (Inventory) getTopInventoryMethod.invoke(openInv);
        } catch (Exception e) {
            addon.getLogger().log(LogLevel.WARN, "Failed to invoke getTopInventory via reflection", e);
            return null;
        }
    }

    private int getContainerSize(Player player) {
        Inventory topInv = getTopInventory(player);
        return (topInv == null || topInv.getHolder() instanceof Player) ? 9 : topInv.getSize();
    }

    private int getWindowSlot(int internalSlot, Player player) {
        int containerSize = getContainerSize(player);
        if (internalSlot <= 8) {
            return containerSize + 27 + internalSlot;
        } else if (internalSlot <= 17) {
            return containerSize + (internalSlot - 9);
        } else if (internalSlot <= 26) {
            return containerSize + 9 + (internalSlot - 18);
        } else {
            return containerSize + 18 + (internalSlot - 27);
        }
    }

    private int getInternalSlot(int rawSlot, Player player) {
        int containerSize = getContainerSize(player);
        if (rawSlot >= containerSize && rawSlot < containerSize + 9) {
            return rawSlot - containerSize + 9;
        } else if (rawSlot >= containerSize + 9 && rawSlot < containerSize + 18) {
            return rawSlot - (containerSize + 9) + 18;
        } else if (rawSlot >= containerSize + 18 && rawSlot < containerSize + 27) {
            return rawSlot - (containerSize + 18) + 27;
        } else if (rawSlot >= containerSize + 27 && rawSlot < containerSize + 36) {
            return rawSlot - (containerSize + 27);
        }
        return -1;
    }

    @Override
    public void close(Player player) {
        UUID uuid = player.getUniqueId();
        activeWindowIds.remove(uuid);
        closeInternal(uuid);
        player.updateInventory();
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

    public static final class PlayerView extends BaseMenuHandler.PlayerView {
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

                Inventory topInv = getTopInventory(player);
                boolean isPlayerHolder = topInv == null || topInv.getHolder() instanceof Player;
                int windowId = wrapper.getWindowId();

                if (isPlayerHolder == (windowId == 0)) {
                    int packetSlot = wrapper.getSlot();
                    int internalSlot = getInternalSlot(packetSlot, player);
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
                        com.github.retrooper.packetevents.protocol.item.ItemStack packetItem = SpigotConversionUtil.fromBukkitItemStack(
                                item != null ? item : new ItemStack(Material.AIR)
                        );
                        WrapperPlayServerSetSlot setSlot = new WrapperPlayServerSetSlot(wrapper.getWindowId(), 0, packetSlot, packetItem);
                        PacketEvents.getAPI().getPlayerManager().sendPacket(player, setSlot);

                        ItemStack cursorItem = player.getItemOnCursor();
                        com.github.retrooper.packetevents.protocol.item.ItemStack packetCursorItem = SpigotConversionUtil.fromBukkitItemStack(cursorItem);
                        WrapperPlayServerSetSlot clearCursor = new WrapperPlayServerSetSlot(-1, 0, -1, packetCursorItem);
                        PacketEvents.getAPI().getPlayerManager().sendPacket(player, clearCursor);
                    });
                }
            } else if (event.getPacketType() == PacketType.Play.Client.CLOSE_WINDOW) {
                activeWindowIds.put(uuid, 0);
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
                activeWindowIds.put(uuid, 0);
            }

            PlayerView playerView = viewMap.get(uuid);
            if (playerView == null) return;

            Inventory topInv = getTopInventory(player);
            boolean isPlayerHolder = topInv == null || topInv.getHolder() instanceof Player;

            if (event.getPacketType() == PacketType.Play.Server.SET_SLOT) {
                WrapperPlayServerSetSlot wrapper = new WrapperPlayServerSetSlot(event);
                int windowId = wrapper.getWindowId();
                if (isPlayerHolder == (windowId == 0)) {
                    int slot = wrapper.getSlot();
                    int containerSize = isPlayerHolder ? 9 : topInv.getSize();
                    if (slot >= containerSize && slot < containerSize + 36) {
                        int internalSlot = getInternalSlot(slot, player);
                        if (internalSlot != -1 && playerView.view != null) {
                            ItemStack menuItem = playerView.fakedItems.get(internalSlot);
                            ItemStack packetItem = SpigotConversionUtil.toBukkitItemStack(wrapper.getItem());
                            if (!Objects.equals(menuItem, packetItem)) {
                                event.setCancelled(true);
                            }
                        }
                    }
                }
            } else if (event.getPacketType() == PacketType.Play.Server.WINDOW_ITEMS) {
                WrapperPlayServerWindowItems wrapper = new WrapperPlayServerWindowItems(event);
                int windowId = wrapper.getWindowId();
                if (isPlayerHolder == (windowId == 0)) {
                    if (playerView.view != null) {
                        int containerSize = isPlayerHolder ? 9 : topInv.getSize();
                        List<com.github.retrooper.packetevents.protocol.item.ItemStack> items = new ArrayList<>(wrapper.getItems());
                        if (items.size() >= containerSize + 36) {
                            for (int i = 0; i < 36; i++) {
                                int rawSlot = getWindowSlot(i, player);
                                ItemStack bukkitItem = playerView.fakedItems.get(i);
                                com.github.retrooper.packetevents.protocol.item.ItemStack packetItem = SpigotConversionUtil.fromBukkitItemStack(
                                        bukkitItem != null ? bukkitItem : new ItemStack(Material.AIR)
                                );
                                items.set(rawSlot, packetItem);
                            }
                            wrapper.setItems(items);
                        }
                    }
                }
            }
        }
    }
}
