package me.hsgamer.bettergui.bottommenu.handler;

import me.hsgamer.bettergui.bottommenu.BottomMenuAddon;
import me.hsgamer.hscore.logger.common.LogLevel;
import org.bukkit.Bukkit;

import java.util.Locale;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Function;

public enum MenuHandlerType {
    AUTO(() -> true, MenuHandlerType::findAuto),
    PACKETEVENTS(() -> Bukkit.getPluginManager().isPluginEnabled("packetevents"), PacketEventsMenuHandler::new),
    BUKKIT(() -> true, BukkitMenuHandler::new);

    private final BooleanSupplier available;
    private final Function<BottomMenuAddon, MenuHandler> handlerFunction;

    MenuHandlerType(BooleanSupplier available, Function<BottomMenuAddon, MenuHandler> handlerFunction) {
        this.available = available;
        this.handlerFunction = handlerFunction;
    }

    private static MenuHandler findAuto(BottomMenuAddon addon) {
        for (MenuHandlerType type : values()) {
            if (type != AUTO && type.available.getAsBoolean()) {
                return type.handlerFunction.apply(addon);
            }
        }
        return null;
    }

    private static MenuHandler fallback(BottomMenuAddon addon, String type) {
        addon.getLogger().log(LogLevel.WARN, "Invalid menu handler type: " + type + ". Fallback to Bukkit Menu Handler");
        return new BukkitMenuHandler(addon);
    }

    public static MenuHandler find(BottomMenuAddon addon) {
        String type = addon.getMainConfig().getHandlerType();
        try {
            return MenuHandlerType.valueOf(type.toUpperCase(Locale.ROOT)).getHandler(addon)
                    .orElseGet(() -> fallback(addon, type));
        } catch (Exception e) {
            return fallback(addon, type);
        }
    }

    public Optional<MenuHandler> getHandler(BottomMenuAddon addon) {
        if (!available.getAsBoolean()) {
            return Optional.empty();
        }
        return Optional.ofNullable(handlerFunction.apply(addon));
    }
}
