package me.hsgamer.bettergui.bottommenu.handler;

import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;

import java.lang.reflect.Method;

final class InventoryUtil {
    private static final Method getTopInventoryMethod;

    static {
        try {
            Class<?> viewClass = Class.forName("org.bukkit.inventory.InventoryView");
            getTopInventoryMethod = viewClass.getMethod("getTopInventory");
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    static Inventory getTopInventory(InventoryView view) {
        try {
            return (Inventory) getTopInventoryMethod.invoke(view);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    static Inventory getTopInventory(Player player) {
        return getTopInventory(player.getOpenInventory());
    }
}
