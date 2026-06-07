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
import io.github.projectunified.minelib.scheduler.common.task.Task;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import me.hsgamer.bettergui.bottommenu.BottomMenuAddon;
import me.hsgamer.bettergui.bottommenu.view.MenuView;
import me.hsgamer.bettergui.util.SchedulerUtil;
import me.hsgamer.hscore.logger.common.LogLevel;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType.SlotType;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class PacketMenuHandler extends PacketListenerAbstract implements MenuHandler, Listener {
    private final BottomMenuAddon addon;
    private final Map<UUID, PlayerView> viewMap = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> activeWindowIds = new ConcurrentHashMap<>();
    private Method getTopInventoryMethod;

    public PacketMenuHandler(BottomMenuAddon addon) {
        super(PacketListenerPriority.HIGH);
        this.addon = addon;
        try {
            Class<?> viewClass = Class.forName("org.bukkit.inventory.InventoryView");
            getTopInventoryMethod = viewClass.getMethod("getTopInventory");
        } catch (Exception e) {
            addon.getLogger().log(LogLevel.WARN, "Failed to initialize reflection method", e);
        }
    }

    @Override
    public boolean contains(Player player) {
        return viewMap.containsKey(player.getUniqueId());
    }

    @Override
    public void view(Player player, MenuView view) {
        UUID uuid = player.getUniqueId();
        PlayerView playerView = viewMap.computeIfAbsent(uuid, k -> new PlayerView());

        synchronized (playerView) {
            if (playerView.task != null) {
                playerView.task.cancel();
                playerView.task = null;
            }
            playerView.view = view;
            sendMenuPackets(player, view);

            long interval = view.getUpdateInterval();
            if (interval >= 0) {
                playerView.task = SchedulerUtil.entity(player).runTimer(() -> {
                    PlayerView currentView = viewMap.get(uuid);
                    if (currentView == null) return;
                    synchronized (currentView) {
                        if (currentView.view != view) return;
                        Player onlinePlayer = Bukkit.getPlayer(uuid);
                        if (onlinePlayer != null && onlinePlayer.isOnline()) {
                            sendMenuPackets(onlinePlayer, view);
                        }
                    }
                }, interval, interval);
            }
        }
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

    private int getContainerSize(int activeWindowId, Player player) {
        if (activeWindowId == 0) return 9;
        Inventory topInv = getTopInventory(player);
        return topInv != null ? topInv.getSize() : 9;
    }

    private int getWindowSlot(int activeWindowId, int internalSlot, Player player) {
        int containerSize = getContainerSize(activeWindowId, player);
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

    private int getInternalSlot(int activeWindowId, int rawSlot, Player player) {
        int containerSize = getContainerSize(activeWindowId, player);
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

    private void sendMenuPackets(Player player, MenuView view) {
        Inventory topInv = getTopInventory(player);
        boolean isPlayerHolder = topInv == null || topInv.getHolder() instanceof Player;
        int activeWindowId = isPlayerHolder ? 0 : activeWindowIds.getOrDefault(player.getUniqueId(), 0);

        Map<Integer, ItemStack> items = view.getItems();
        for (int i = 0; i < 36; i++) {
            ItemStack bukkitItem = items.get(i);
            com.github.retrooper.packetevents.protocol.item.ItemStack packetItem = SpigotConversionUtil.fromBukkitItemStack(
                    bukkitItem != null ? bukkitItem : new ItemStack(Material.AIR)
            );
            int windowSlot = getWindowSlot(activeWindowId, i, player);
            WrapperPlayServerSetSlot setSlot = new WrapperPlayServerSetSlot(activeWindowId, 0, windowSlot, packetItem);
            PacketEvents.getAPI().getPlayerManager().sendPacket(player, setSlot);
        }
    }

    @Override
    public void close(Player player) {
        UUID uuid = player.getUniqueId();
        activeWindowIds.remove(uuid);
        PlayerView playerView = viewMap.remove(uuid);
        if (playerView == null) return;

        synchronized (playerView) {
            if (playerView.task != null) {
                playerView.task.cancel();
            }
            playerView.view.onClose();
        }
        player.updateInventory();
    }

    @Override
    public void onEnable() {
        PacketEvents.getAPI().getEventManager().registerListener(this);
        Bukkit.getPluginManager().registerEvents(this, addon.getPlugin());
    }

    @Override
    public void onDisable() {
        PacketEvents.getAPI().getEventManager().unregisterListener(this);
        for (UUID uuid : new ArrayList<>(viewMap.keySet())) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null && player.isOnline()) {
                close(player);
            }
        }
        viewMap.clear();
        activeWindowIds.clear();
        HandlerList.unregisterAll(this);
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        close(event.getPlayer());
    }

    private boolean isSimilar(ItemStack item1, ItemStack item2) {
        boolean empty1 = item1 == null || item1.getType() == Material.AIR;
        boolean empty2 = item2 == null || item2.getType() == Material.AIR;
        if (empty1 && empty2) return true;
        if (empty1 || empty2) return false;
        return item1.isSimilar(item2);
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

            if ((isPlayerHolder && windowId == 0) || (!isPlayerHolder && windowId > 0)) {
                int packetSlot = wrapper.getSlot();
                int internalSlot = getInternalSlot(isPlayerHolder ? 0 : windowId, packetSlot, player);
                if (internalSlot == -1) return;

                event.setCancelled(true);

                Bukkit.getScheduler().runTask(addon.getPlugin(), () -> {
                    MenuView view;
                    synchronized (playerView) {
                        view = playerView.view;
                    }
                    if (view != null) {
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

                        // Create Click Event using the raw packetSlot
                        InventoryClickEvent clickEvent = new InventoryClickEvent(
                                player.getOpenInventory(),
                                SlotType.CONTAINER,
                                packetSlot,
                                bukkitClickType,
                                action
                        );
                        view.onClick(clickEvent);

                        // Reset slot and cursor on the main thread to avoid duplication on client cursor
                        ItemStack item = view.getItems().get(internalSlot);
                        com.github.retrooper.packetevents.protocol.item.ItemStack packetItem = SpigotConversionUtil.fromBukkitItemStack(
                                item != null ? item : new ItemStack(Material.AIR)
                        );
                        WrapperPlayServerSetSlot setSlot = new WrapperPlayServerSetSlot(wrapper.getWindowId(), 0, packetSlot, packetItem);
                        PacketEvents.getAPI().getPlayerManager().sendPacket(player, setSlot);

                        ItemStack cursorItem = player.getItemOnCursor();
                        com.github.retrooper.packetevents.protocol.item.ItemStack packetCursorItem = SpigotConversionUtil.fromBukkitItemStack(cursorItem);
                        WrapperPlayServerSetSlot clearCursor = new WrapperPlayServerSetSlot(-1, 0, -1, packetCursorItem);
                        PacketEvents.getAPI().getPlayerManager().sendPacket(player, clearCursor);
                    }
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
            if ((isPlayerHolder && windowId == 0) || (!isPlayerHolder && windowId > 0)) {
                int slot = wrapper.getSlot();
                int containerSize = isPlayerHolder ? 9 : topInv.getSize();
                if (slot >= containerSize && slot < containerSize + 36) {
                    int internalSlot = getInternalSlot(isPlayerHolder ? 0 : windowId, slot, player);
                    if (internalSlot != -1 && playerView.view != null) {
                        ItemStack menuItem = playerView.view.getItems().get(internalSlot);
                        ItemStack packetItem = SpigotConversionUtil.toBukkitItemStack(wrapper.getItem());
                        if (!isSimilar(menuItem, packetItem)) {
                            event.setCancelled(true);
                        }
                    }
                }
            }
        } else if (event.getPacketType() == PacketType.Play.Server.WINDOW_ITEMS) {
            WrapperPlayServerWindowItems wrapper = new WrapperPlayServerWindowItems(event);
            int windowId = wrapper.getWindowId();
            if ((isPlayerHolder && windowId == 0) || (!isPlayerHolder && windowId > 0)) {
                if (playerView.view != null) {
                    int containerSize = isPlayerHolder ? 9 : topInv.getSize();
                    List<com.github.retrooper.packetevents.protocol.item.ItemStack> items = new ArrayList<>(wrapper.getItems());
                    if (items.size() >= containerSize + 36) {
                        Map<Integer, ItemStack> menuItems = playerView.view.getItems();
                        for (int i = 0; i < 36; i++) {
                            int rawSlot = getWindowSlot(isPlayerHolder ? 0 : windowId, i, player);
                            ItemStack bukkitItem = menuItems.get(i);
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

    private static final class PlayerView {
        private MenuView view;
        private Task task;
    }
}
