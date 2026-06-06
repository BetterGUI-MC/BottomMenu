package me.hsgamer.bettergui.bottommenu;

import me.hsgamer.bettergui.api.addon.GetPlugin;
import me.hsgamer.bettergui.bottommenu.action.CloseBottomMenuAction;
import me.hsgamer.bettergui.bottommenu.handler.BukkitMenuHandler;
import me.hsgamer.bettergui.bottommenu.handler.MenuHandler;
import me.hsgamer.bettergui.bottommenu.menu.BottomMenu;
import me.hsgamer.bettergui.builder.ActionBuilder;
import me.hsgamer.bettergui.builder.MenuBuilder;
import me.hsgamer.hscore.expansion.common.Expansion;

public final class BottomMenuAddon implements Expansion, GetPlugin {
    private MenuHandler menuHandler;

    @Override
    public void onEnable() {
        menuHandler = new BukkitMenuHandler(this);
        menuHandler.onEnable();

        CloseBottomMenuAction closeAction = CloseBottomMenuAction.create(this);
        ActionBuilder.INSTANCE.register(input -> closeAction, "close-bottom-menu", "close-bottom");
        MenuBuilder.INSTANCE.register(config -> new BottomMenu(this, config), "bottom-menu", "bottom-gui", "bottom");
    }

    @Override
    public void onDisable() {
        if (menuHandler != null) {
            menuHandler.onDisable();
            menuHandler = null;
        }
    }

    public MenuHandler getMenuHandler() {
        return menuHandler;
    }
}
