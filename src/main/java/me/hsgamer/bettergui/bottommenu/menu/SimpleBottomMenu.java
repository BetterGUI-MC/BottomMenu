package me.hsgamer.bettergui.bottommenu.menu;

import me.hsgamer.bettergui.api.button.WrappedButton;
import me.hsgamer.bettergui.bottommenu.BottomMenuAddon;
import me.hsgamer.bettergui.builder.ButtonBuilder;
import me.hsgamer.bettergui.util.SlotUtil;
import me.hsgamer.hscore.collections.map.CaseInsensitiveStringMap;
import me.hsgamer.hscore.config.Config;
import me.hsgamer.hscore.minecraft.gui.simple.SimpleButtonMap;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class SimpleBottomMenu extends BottomMenu<SimpleButtonMap> {
    public SimpleBottomMenu(BottomMenuAddon addon, Config config) {
        super(addon, config);
    }

    @Override
    protected SimpleButtonMap createButtonMap(Map<String, Object> configSettings) {
        SimpleButtonMap buttonMap = new SimpleButtonMap();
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
                    SlotUtil.getSlots(values).forEach(slot -> buttonMap.setButton(slot, button));
                });
            }
        }
        return buttonMap;
    }

    @Override
    protected void refresh(UUID uuid, SimpleButtonMap buttonMap) {
        buttonMap.getButtonSlotMap().values()
                .stream()
                .filter(WrappedButton.class::isInstance)
                .map(WrappedButton.class::cast)
                .forEach(button -> button.refresh(uuid));
        Optional.of(buttonMap.getDefaultButton())
                .filter(WrappedButton.class::isInstance)
                .map(WrappedButton.class::cast)
                .ifPresent(button -> button.refresh(uuid));
    }
}
