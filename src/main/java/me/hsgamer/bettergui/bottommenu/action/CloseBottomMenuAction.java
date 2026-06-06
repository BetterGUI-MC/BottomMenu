package me.hsgamer.bettergui.bottommenu.action;

import me.hsgamer.bettergui.bottommenu.BottomMenuAddon;
import me.hsgamer.bettergui.util.SchedulerUtil;
import me.hsgamer.hscore.action.common.Action;
import me.hsgamer.hscore.common.StringReplacer;
import me.hsgamer.hscore.task.element.TaskProcess;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.UUID;

public class CloseBottomMenuAction implements Action {
    private final BottomMenuAddon addon;

    private CloseBottomMenuAction(BottomMenuAddon addon) {
        this.addon = addon;
    }

    public static CloseBottomMenuAction create(BottomMenuAddon addon) {
        return new CloseBottomMenuAction(addon);
    }

    @Override
    public void apply(UUID uuid, TaskProcess process, StringReplacer stringReplacer) {
        Player player = Bukkit.getPlayer(uuid);
        if (player == null) {
            process.next();
            return;
        }
        SchedulerUtil.entity(player).run(() -> {
            addon.getMenuHandler().close(player);
            process.next();
        }, process::next);
    }
}
