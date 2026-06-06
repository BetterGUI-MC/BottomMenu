package me.hsgamer.bettergui.bottommenu.view;

import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Map;

public interface MenuView {
    Map<Integer, ItemStack> getItems();

    void onClick(InventoryClickEvent event);

    void onClose();

    default long getUpdateInterval() {
        return 0;
    }
}
