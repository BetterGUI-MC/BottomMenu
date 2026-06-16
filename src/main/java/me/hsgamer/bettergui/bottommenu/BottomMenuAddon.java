package me.hsgamer.bettergui.bottommenu;

import me.hsgamer.bettergui.api.addon.GetLogger;
import me.hsgamer.bettergui.api.addon.GetPlugin;
import me.hsgamer.bettergui.api.addon.Reloadable;
import me.hsgamer.bettergui.bottommenu.action.CloseBottomMenuAction;
import me.hsgamer.bettergui.bottommenu.config.MainConfig;
import me.hsgamer.bettergui.bottommenu.handler.MenuHandler;
import me.hsgamer.bettergui.bottommenu.handler.MenuHandlerType;
import me.hsgamer.bettergui.bottommenu.menu.MaskedBottomMenu;
import me.hsgamer.bettergui.bottommenu.menu.SimpleBottomMenu;
import me.hsgamer.bettergui.builder.ActionBuilder;
import me.hsgamer.bettergui.builder.MenuBuilder;
import me.hsgamer.bettergui.manager.AddonManager;
import me.hsgamer.hscore.bukkit.config.BukkitConfig;
import me.hsgamer.hscore.config.proxy.ConfigGenerator;
import me.hsgamer.hscore.expansion.common.Expansion;
import me.hsgamer.hscore.expansion.common.ExpansionClassLoader;
import me.hsgamer.hscore.expansion.common.ExpansionState;
import me.hsgamer.hscore.expansion.extra.expansion.DataFolder;

import java.io.File;

public final class BottomMenuAddon implements Expansion, Reloadable, GetPlugin, GetLogger, DataFolder {
    private final MainConfig mainConfig = ConfigGenerator.newInstance(MainConfig.class, new BukkitConfig(new File(getDataFolder(), "config.yml")));
    private MenuHandler menuHandler;

    @Override
    public void onEnable() {
        menuHandler = MenuHandlerType.find(this);
        menuHandler.onEnable();

        CloseBottomMenuAction closeAction = CloseBottomMenuAction.create(this);
        ActionBuilder.INSTANCE.register(input -> closeAction, "close-bottom-menu", "close-bottom");
        MenuBuilder.INSTANCE.register(config -> new SimpleBottomMenu(this, config), "bottom-menu", "bottom-gui", "bottom");
        if (getPlugin().get(AddonManager.class).getExpansionClassLoader("MaskedGUI").map(ExpansionClassLoader::getState).orElse(null) == ExpansionState.ENABLED) {
            try {
                Class.forName("me.hsgamer.bettergui.maskedgui.menu.BaseMaskedMenu");
                MenuBuilder.INSTANCE.register(config -> new MaskedBottomMenu(this, config), "masked-bottom-menu", "masked-bottom-gui", "masked-bottom");
            } catch (Exception ignored) {
                // IGNORED
            }
        }
    }

    @Override
    public void onDisable() {
        if (menuHandler != null) {
            menuHandler.onDisable();
            menuHandler = null;
        }
    }

    public MainConfig getMainConfig() {
        return mainConfig;
    }

    public MenuHandler getMenuHandler() {
        return menuHandler;
    }

    @Override
    public void onReload() {
        if (menuHandler != null) {
            menuHandler.onDisable();
            menuHandler = null;
        }

        mainConfig.reloadConfig();

        menuHandler = MenuHandlerType.find(this);
        menuHandler.onEnable();
    }
}
