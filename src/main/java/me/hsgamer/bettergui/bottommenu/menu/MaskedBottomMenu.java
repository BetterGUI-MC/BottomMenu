package me.hsgamer.bettergui.bottommenu.menu;

import me.hsgamer.bettergui.bottommenu.BottomMenuAddon;
import me.hsgamer.bettergui.maskedgui.menu.BaseMaskedMenu;
import me.hsgamer.bettergui.maskedgui.menu.mask.CraftUXButtonMap;
import me.hsgamer.hscore.config.Config;
import me.hsgamer.hscore.minecraft.gui.object.InventorySize;

import java.util.Map;
import java.util.UUID;

public class MaskedBottomMenu extends BottomMenu<CraftUXButtonMap> implements BaseMaskedMenu {
    public MaskedBottomMenu(BottomMenuAddon addon, Config config) {
        super(addon, config);
    }

    @Override
    protected CraftUXButtonMap createButtonMap(Map<String, Object> configSettings) {
        return BaseMaskedMenu.createButtonMap(configSettings, this);
    }

    @Override
    protected void refresh(UUID uuid, CraftUXButtonMap buttonMap) {
        buttonMap.refresh(uuid);
    }

    @Override
    public CraftUXButtonMap getButtonMap() {
        return buttonMap;
    }

    @Override
    public InventorySize makeFakeInventorySize() {
        return new InventorySize() {
            @Override
            public int getSize() {
                return 9 * 4;
            }

            @Override
            public int getSlotPerRow() {
                return 9;
            }
        };
    }
}
