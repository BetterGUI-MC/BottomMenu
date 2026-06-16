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
        for (MenuHandlerType type : MenuHandlerType.values()) {
            if (type == AUTO) {
                continue;
            }
            if (!type.available.getAsBoolean()) {
                continue;
            }
            return type.handlerFunction.apply(addon);
        }
        return null;
    }

    public static MenuHandler find(BottomMenuAddon addon) {
        return Optional.ofNullable(addon.getMainConfig().getHandlerType())
                .map(String::toUpperCase)
                .map(s -> {
                    try {
                        return MenuHandlerType.valueOf(addon.getMainConfig().getHandlerType().toUpperCase(Locale.ROOT));
                    } catch (Exception e) {
                        return null;
                    }
                })
                .flatMap(menuHandlerType -> menuHandlerType.getHandler(addon))
                .orElseGet(() -> {
                    addon.getLogger().log(LogLevel.WARN, "Invalid menu handler type: " + addon.getMainConfig().getHandlerType() + ". Fallback to Bukkit Menu Handler");
                    return new BukkitMenuHandler(addon);
                });
    }

    public Optional<MenuHandler> getHandler(BottomMenuAddon addon) {
        if (!available.getAsBoolean()) {
            return Optional.empty();
        }
        return Optional.ofNullable(handlerFunction.apply(addon));
    }
}
