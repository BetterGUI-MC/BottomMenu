package me.hsgamer.bettergui.bottommenu.menu;

import me.hsgamer.bettergui.api.button.WrappedButton;
import me.hsgamer.bettergui.api.menu.Menu;
import me.hsgamer.bettergui.bottommenu.BottomMenuAddon;
import me.hsgamer.bettergui.bottommenu.view.MenuView;
import me.hsgamer.bettergui.builder.ButtonBuilder;
import me.hsgamer.bettergui.menu.BaseMenu;
import me.hsgamer.bettergui.util.ProcessApplierConstants;
import me.hsgamer.bettergui.util.SchedulerUtil;
import me.hsgamer.bettergui.util.SlotUtil;
import me.hsgamer.hscore.bukkit.gui.event.BukkitClickEvent;
import me.hsgamer.hscore.bukkit.gui.object.BukkitItem;
import me.hsgamer.hscore.collections.map.CaseInsensitiveStringMap;
import me.hsgamer.hscore.common.MapUtils;
import me.hsgamer.hscore.config.Config;
import me.hsgamer.hscore.minecraft.gui.button.DisplayButton;
import me.hsgamer.hscore.minecraft.gui.simple.SimpleButtonMap;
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

public class BottomMenu extends BaseMenu {
    private final BottomMenuAddon addon;
    private final SimpleButtonMap buttonMap;
    private final long updateTicks;
    private final boolean normalizeSlots;

    public BottomMenu(BottomMenuAddon addon, Config config) {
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

        normalizeSlots = Optional.ofNullable(MapUtils.getIfFound(menuSettings, "normalize-slots"))
                .map(String::valueOf)
                .map(Boolean::parseBoolean)
                .orElse(true);

        this.buttonMap = new SimpleButtonMap();
        for (Map.Entry<String, Object> entry : configSettings.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            if (!(value instanceof Map)) {
                continue;
            }
            //noinspection unchecked
            Map<String, Object> values = new CaseInsensitiveStringMap<>((Map<String, Object>) value);
            if (key.equalsIgnoreCase("default-icon") || key.equalsIgnoreCase("default-button")) {
                ButtonBuilder.INSTANCE.build(new ButtonBuilder.Input(this, "button_" + key, values)).ifPresent(button -> {
                    button.init();
                    buttonMap.setDefaultButton(button);
                });
            } else {
                ButtonBuilder.INSTANCE.build(new ButtonBuilder.Input(this, "button_" + key, values)).ifPresent(button -> {
                    button.init();
                    SlotUtil.getSlots(values).map(this::normalizeSlot).forEach(slot -> buttonMap.setButton(slot, button));
                });
            }
        }
    }

    private int normalizeSlot(int slot) {
        if (!normalizeSlots) {
            return slot;
        }

        if (slot >= 0 && slot <= 26) {
            slot += 9;
        } else if (slot >= 27 && slot <= 35) {
            slot -= 27;
        }

        return slot;
    }

    @Override
    protected boolean createChecked(Player player, String[] args, boolean bypass) {
        UUID uuid = player.getUniqueId();

        buttonMap.getButtonSlotMap().values()
                .stream()
                .filter(WrappedButton.class::isInstance)
                .map(WrappedButton.class::cast)
                .forEach(button -> button.refresh(uuid));
        Optional.of(buttonMap.getDefaultButton())
                .filter(WrappedButton.class::isInstance)
                .map(WrappedButton.class::cast)
                .ifPresent(button -> button.refresh(uuid));

        if (!openActionApplier.isEmpty()) {
            BatchRunnable batchRunnable = new BatchRunnable();
            batchRunnable.getTaskPool(ProcessApplierConstants.ACTION_STAGE).addLast(process -> openActionApplier.accept(uuid, process));
            SchedulerUtil.async().run(batchRunnable);
        }

        MenuView view = new MenuView() {
            private final AtomicReference<Map<Integer, DisplayButton>> displayButtonMapRef = new AtomicReference<>(null);

            @Override
            public Map<Integer, ItemStack> getItems() {
                Map<Integer, DisplayButton> displayButtonMap = buttonMap.getButtons(player.getUniqueId(), () -> 9 * 4);
                displayButtonMapRef.set(displayButtonMap);
                return displayButtonMap.entrySet().stream()
                        .map(entry -> new AbstractMap.SimpleImmutableEntry<>(entry.getKey(), entry.getValue().getItem()))
                        .filter(entry -> entry.getValue() instanceof BukkitItem)
                        .map(entry -> new AbstractMap.SimpleImmutableEntry<>(entry.getKey(), ((BukkitItem) entry.getValue()).getItemStack()))
                        .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
            }

            @Override
            public void onClick(InventoryClickEvent event) {
                int slot = event.getSlot();
                Optional.ofNullable(displayButtonMapRef.get())
                        .map(map -> map.get(slot))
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
