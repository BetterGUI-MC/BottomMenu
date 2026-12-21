package me.hsgamer.bettergui.bottommenu.config;

import me.hsgamer.hscore.config.annotation.Comment;
import me.hsgamer.hscore.config.annotation.ConfigPath;

public interface MainConfig {
    @ConfigPath("handler-type")
    @Comment({
            "The type of menu handlers this addon will use",
            "Available: AUTO, BUKKIT, PACKETEVENTS"
    })
    default String getHandlerType() {
        return "AUTO";
    }

    @ConfigPath("close-on-inventory-close")
    @Comment({
            "Close the bottom menu when the player closes an inventory"
    })
    default boolean isCloseOnInventoryClose() {
        return true;
    }

    void reloadConfig();
}
