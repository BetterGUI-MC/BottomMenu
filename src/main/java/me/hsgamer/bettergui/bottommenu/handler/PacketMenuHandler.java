package me.hsgamer.bettergui.bottommenu.handler;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientClickWindow;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetSlot;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerWindowItems;
import io.github.projectunified.minelib.scheduler.common.task.Task;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import me.hsgamer.bettergui.bottommenu.BottomMenuAddon;
import me.hsgamer.bettergui.bottommenu.view.MenuView;
import me.hsgamer.bettergui.util.SchedulerUtil;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType.SlotType;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class PacketMenuHandler extends PacketListenerAbstract implements MenuHandler, Listener {
    private final BottomMenuAddon addon;
    private final Map<UUID, PlayerView> viewMap = new ConcurrentHashMap<>();

    public PacketMenuHandler(BottomMenuAddon addon) {
        super(PacketListenerPriority.HIGH);
        this.addon = addon;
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

    private int getWindowSlot(int internalSlot) {
        return (internalSlot >= 0 && internalSlot <= 8) ? (internalSlot + 36) : internalSlot;
    }

    private int getInternalSlot(int windowSlot) {
        if (windowSlot >= 36 && windowSlot <= 44) return windowSlot - 36;
        if (windowSlot >= 9 && windowSlot <= 35) return windowSlot;
        return -1;
    }

    private void sendMenuPackets(Player player, MenuView view) {
        Map<Integer, ItemStack> items = view.getItems();
        for (int i = 0; i < 36; i++) {
            ItemStack bukkitItem = items.get(i);
            com.github.retrooper.packetevents.protocol.item.ItemStack packetItem = SpigotConversionUtil.fromBukkitItemStack(
                    bukkitItem != null ? bukkitItem : new ItemStack(org.bukkit.Material.AIR)
            );
            WrapperPlayServerSetSlot setSlot = new WrapperPlayServerSetSlot(0, 0, getWindowSlot(i), packetItem);
            PacketEvents.getAPI().getPlayerManager().sendPacket(player, setSlot);
        }
    }

    @Override
    public void close(Player player) {
        PlayerView playerView = viewMap.remove(player.getUniqueId());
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
        HandlerList.unregisterAll(this);
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        close(event.getPlayer());
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        Player player = event.getPlayer();
        if (player == null || !contains(player)) return;

        if (event.getPacketType() == PacketType.Play.Client.CLICK_WINDOW) {
            WrapperPlayClientClickWindow wrapper = new WrapperPlayClientClickWindow(event);
            if (wrapper.getWindowId() == 0) {
                int packetSlot = wrapper.getSlot();
                int internalSlot = getInternalSlot(packetSlot);
                if (internalSlot == -1) return;

                event.setCancelled(true);

                Bukkit.getScheduler().runTask(addon.getPlugin(), () -> {
                    PlayerView playerView = viewMap.get(player.getUniqueId());
                    if (playerView == null) return;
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

                        InventoryClickEvent clickEvent = new InventoryClickEvent(
                                player.getOpenInventory(),
                                SlotType.CONTAINER,
                                packetSlot,
                                bukkitClickType,
                                action
                        );
                        view.onClick(clickEvent);
                    }
                });

                PlayerView playerView = viewMap.get(player.getUniqueId());
                if (playerView != null) {
                    synchronized (playerView) {
                        if (playerView.view != null) {
                            ItemStack item = playerView.view.getItems().get(internalSlot);
                            com.github.retrooper.packetevents.protocol.item.ItemStack packetItem = SpigotConversionUtil.fromBukkitItemStack(
                                    item != null ? item : new ItemStack(org.bukkit.Material.AIR)
                            );
                            WrapperPlayServerSetSlot setSlot = new WrapperPlayServerSetSlot(0, 0, packetSlot, packetItem);
                            PacketEvents.getAPI().getPlayerManager().sendPacket(player, setSlot);
                        }
                    }
                }
            }
        }
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        Player player = event.getPlayer();
        if (player == null || !contains(player)) return;

        if (event.getPacketType() == PacketType.Play.Server.SET_SLOT) {
            WrapperPlayServerSetSlot wrapper = new WrapperPlayServerSetSlot(event);
            if (wrapper.getWindowId() == 0) {
                int slot = wrapper.getSlot();
                if ((slot >= 36 && slot <= 44) || (slot >= 9 && slot <= 35)) {
                    event.setCancelled(true);
                }
            }
        } else if (event.getPacketType() == PacketType.Play.Server.WINDOW_ITEMS) {
            WrapperPlayServerWindowItems wrapper = new WrapperPlayServerWindowItems(event);
            if (wrapper.getWindowId() == 0) {
                event.setCancelled(true);
            }
        }
    }

    private static final class PlayerView {
        private MenuView view;
        private Task task;
    }
}
