package me.hsgamer.bettergui.bottommenu.menu;

import me.hsgamer.bettergui.api.menu.Menu;
import me.hsgamer.bettergui.bottommenu.BottomMenuAddon;
import me.hsgamer.bettergui.bottommenu.view.MenuView;
import me.hsgamer.bettergui.menu.BaseMenu;
import me.hsgamer.bettergui.util.ProcessApplierConstants;
import me.hsgamer.bettergui.util.SchedulerUtil;
import me.hsgamer.hscore.bukkit.gui.event.BukkitClickEvent;
import me.hsgamer.hscore.bukkit.gui.object.BukkitItem;
import me.hsgamer.hscore.common.MapUtils;
import me.hsgamer.hscore.config.Config;
import me.hsgamer.hscore.minecraft.gui.button.ButtonMap;
import me.hsgamer.hscore.minecraft.gui.button.DisplayButton;
import me.hsgamer.hscore.minecraft.gui.object.InventorySize;
import me.hsgamer.hscore.task.BatchRunnable;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.AbstractMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

public abstract class BottomMenu<T extends ButtonMap> extends BaseMenu {
    protected static final InventorySize SIZE = new InventorySize() {
        @Override
        public int getSize() {
            return 9 * 4;
        }

        @Override
        public int getSlotPerRow() {
            return 9;
        }
    };
    protected final BottomMenuAddon addon;
    protected final T buttonMap;
    private final long updateTicks;

    protected BottomMenu(BottomMenuAddon addon, Config config) {
        super(config);
        this.addon = addon;

        updateTicks = Optional.ofNullable(MapUtils.getIfFound(menuSettings, "auto-refresh", "ticks"))
                .map(String::valueOf)
                .map(s -> {
                    try {
                        return Long.parseLong(s);
                    } catch (Exception e) {
                        return null;
                    }
                })
                .orElse(0L);

        this.buttonMap = createButtonMap(configSettings);
    }

    protected abstract T createButtonMap(Map<String, Object> configSettings);

    protected abstract void refresh(UUID uuid, T buttonMap);

    @Override
    protected boolean createChecked(Player player, String[] args, boolean bypass) {
        UUID uuid = player.getUniqueId();

        refresh(uuid, buttonMap);

        if (!openActionApplier.isEmpty()) {
            BatchRunnable batchRunnable = new BatchRunnable();
            batchRunnable.getTaskPool(ProcessApplierConstants.ACTION_STAGE).addLast(process -> openActionApplier.accept(uuid, process));
            SchedulerUtil.async().run(batchRunnable);
        }

        MenuView view = new MenuView() {
            private final AtomicReference<Map<Integer, DisplayButton>> displayButtonMapRef = new AtomicReference<>(null);

            @Override
            public Map<Integer, ItemStack> getItems() {
                Map<Integer, DisplayButton> displayButtonMap = buttonMap.getButtons(player.getUniqueId(), SIZE);
                displayButtonMapRef.set(displayButtonMap);
                return displayButtonMap.entrySet().stream()
                        .map(entry -> new AbstractMap.SimpleImmutableEntry<>(entry.getKey(), entry.getValue().getItem()))
                        .filter(entry -> entry.getValue() instanceof BukkitItem)
                        .map(entry -> new AbstractMap.SimpleImmutableEntry<>(entry.getKey(), ((BukkitItem) entry.getValue()).getItemStack()))
                        .map(entry -> {
                            int slot = entry.getKey();
                            if (slot >= 0 && slot <= 26) {
                                slot += 9;
                            } else if (slot >= 27 && slot <= 35) {
                                slot -= 27;
                            }
                            return new AbstractMap.SimpleImmutableEntry<>(slot, entry.getValue());
                        })
                        .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
            }

            @Override
            public void onClick(InventoryClickEvent event) {
                int slot = event.getSlot();
                if (slot >= 0 && slot <= 8) {
                    slot += 27;
                } else if (slot >= 9 && slot <= 35) {
                    slot -= 9;
                }

                int finalSlot = slot;
                Optional.ofNullable(displayButtonMapRef.get())
                        .map(map -> map.get(finalSlot))
                        .map(DisplayButton::getAction)
                        .ifPresent(action -> action.accept(new BukkitClickEvent(event)));
            }

            @Override
            public void onClose() {
                if (!closeActionApplier.isEmpty()) {
                    BatchRunnable batchRunnable = new BatchRunnable();
                    batchRunnable.getTaskPool(ProcessApplierConstants.ACTION_STAGE).addLast(process -> closeActionApplier.accept(uuid, process));
                    SchedulerUtil.async().run(batchRunnable);
                }
            }

            @Override
            public long getUpdateInterval() {
                return updateTicks;
            }
        };
        addon.getMenuHandler().view(player, view);
        return true;
    }

    @Override
    public void update(Player player) {
        // EMPTY
    }

    @Override
    public void close(Player player) {
        addon.getMenuHandler().close(player);
    }

    @Override
    public void closeAll() {
        // EMPTY
    }

    @Override
    public void setParentMenu(UUID uuid, Menu menu) {
        // DISABLED - this is a secondary menu
    }
}
