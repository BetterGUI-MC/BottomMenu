package me.hsgamer.bettergui.bottommenu;

import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.defaults.BukkitCommand;
import org.bukkit.entity.Player;

import java.util.Collections;

public class BottomMenuCommand extends BukkitCommand {
    private final BottomMenuListener listener;

    public BottomMenuCommand(BottomMenuListener listener) {
        super("bottommenu", "Toggle the Bottom Menu in inventory", "/bottommenu", Collections.singletonList("bmenu"));
        this.listener = listener;
    }

    @Override
    public boolean execute(CommandSender sender, String commandLabel, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "This command can only be executed by players.");
            return true;
        }

        Player player = (Player) sender;
        listener.toggleMenu(player);
        return true;
    }
}
