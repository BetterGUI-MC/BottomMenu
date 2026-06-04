package me.hsgamer.bettergui.bottommenu;

import me.hsgamer.bettergui.bottommenu.handler.MenuHandler;
import me.hsgamer.bettergui.bottommenu.view.SampleMenuView;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.defaults.BukkitCommand;
import org.bukkit.entity.Player;

import java.util.Collections;

public class BottomMenuCommand extends BukkitCommand {
    private final BottomMenu addon;

    public BottomMenuCommand(BottomMenu addon) {
        super("bottommenu", "Toggle the Bottom Menu in inventory", "/bottommenu", Collections.singletonList("bmenu"));
        this.addon = addon;
    }

    @Override
    public boolean execute(CommandSender sender, String commandLabel, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "This command can only be executed by players.");
            return true;
        }

        Player player = (Player) sender;
        MenuHandler menuHandler = addon.getMenuHandler();
        if (menuHandler.hasMenu(player)) {
            menuHandler.close(player);
        } else {
            menuHandler.view(player, new SampleMenuView(player.getUniqueId()));
        }
        return true;
    }
}
