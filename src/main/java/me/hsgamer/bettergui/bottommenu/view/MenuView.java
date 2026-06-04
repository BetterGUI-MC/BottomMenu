package me.hsgamer.bettergui.bottommenu.view;

import org.bukkit.inventory.ItemStack;

import java.util.Map;

public interface MenuView {
    Map<Integer, ItemStack> getItems();

    void onClick(int slot);

    void onClose();

    default long getUpdateInterval() {
        return 0;
    }
}
