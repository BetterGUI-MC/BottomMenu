package me.hsgamer.bettergui.bottommenu.handler;

import me.hsgamer.bettergui.bottommenu.view.MenuView;
import org.bukkit.entity.Player;

public interface MenuHandler {
    boolean contains(Player player);

    void view(Player player, MenuView view);

    void close(Player player);

    void onEnable();

    void onDisable();
}
