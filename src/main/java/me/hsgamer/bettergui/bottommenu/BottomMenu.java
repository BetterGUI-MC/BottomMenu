package me.hsgamer.bettergui.bottommenu;

import io.github.projectunified.minelib.plugin.command.CommandComponent;
import me.hsgamer.bettergui.api.addon.GetPlugin;
import me.hsgamer.hscore.expansion.common.Expansion;
import org.bukkit.Bukkit;

public final class BottomMenu implements Expansion, GetPlugin {
    private BottomMenuListener listener;
    private BottomMenuCommand command;

    @Override
    public void onEnable() {
        listener = new BottomMenuListener(this);
        command = new BottomMenuCommand(listener);

        Bukkit.getPluginManager().registerEvents(listener, getPlugin());
        getPlugin().get(CommandComponent.class).register(command);
    }

    @Override
    public void onDisable() {
        if (listener != null) {
            listener.closeAll();
        }
        getPlugin().get(CommandComponent.class).unregister(command);
    }
}
