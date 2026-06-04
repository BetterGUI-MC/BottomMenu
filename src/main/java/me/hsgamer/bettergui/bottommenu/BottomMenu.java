package me.hsgamer.bettergui.bottommenu;

import io.github.projectunified.minelib.plugin.command.CommandComponent;
import me.hsgamer.bettergui.api.addon.GetPlugin;
import me.hsgamer.bettergui.bottommenu.handler.BukkitMenuHandler;
import me.hsgamer.bettergui.bottommenu.handler.MenuHandler;
import me.hsgamer.hscore.expansion.common.Expansion;

public final class BottomMenu implements Expansion, GetPlugin {
    private BottomMenuCommand command;
    private MenuHandler menuHandler;

    @Override
    public void onEnable() {
        menuHandler = new BukkitMenuHandler(this);
        command = new BottomMenuCommand(this);

        menuHandler.onEnable();
        getPlugin().get(CommandComponent.class).register(command);
    }

    @Override
    public void onDisable() {
        if (menuHandler != null) {
            menuHandler.onDisable();
            menuHandler = null;
        }
        getPlugin().get(CommandComponent.class).unregister(command);
    }

    public MenuHandler getMenuHandler() {
        return menuHandler;
    }
}
