package me.hsgamer.bettergui.bottommenu.config;

import me.hsgamer.hscore.config.annotation.Comment;
import me.hsgamer.hscore.config.annotation.ConfigPath;

public interface MainConfig {
    @ConfigPath("handler-type")
    @Comment({
            "The type of menu handlers this addon will use",
            "Available: BUKKIT, PACKET"
    })
    default String getHandlerType() {
        return "BUKKIT";
    }

    void reloadConfig();
}
