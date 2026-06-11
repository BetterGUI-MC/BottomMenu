package me.hsgamer.bettergui.bottommenu.view;

import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.AbstractMap;
import java.util.Map;
import java.util.stream.Collectors;

public interface MenuView {
    Map<Integer, ItemStack> getItems();

    void onClick(InventoryClickEvent event);

    void onClose();

    default long getUpdateInterval() {
        return 0;
    }

    default Map<Integer, ItemStack> getNormalizedItems() {
        return getItems().entrySet().stream()
                .map(entry -> {
                    int slot = entry.getKey();
                    if (slot >= 0 && slot <= 26) {
                        slot += 9;
                    } else if (slot >= 27 && slot <= 35) {
                        slot -= 27;
                    }
                    return new AbstractMap.SimpleImmutableEntry<>(slot, entry.getValue());
                })
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }
}
