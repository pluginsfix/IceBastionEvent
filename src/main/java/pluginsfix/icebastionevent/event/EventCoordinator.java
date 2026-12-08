package pluginsfix.icebastionevent.event;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

public final class EventCoordinator {
    private EventCoordinator() {
    }

    public static boolean isAnyOtherEventActive(Plugin self) {
        return isRunning(self, "IceZevsEvent", "getEventService", "isRunning")
                || isRunning(self, "IceShulkerEvent", "getEventManager", "isActive")
                || isRunning(self, "IceBastionEvent", "getBastionManager", "isActive");
    }

    private static boolean isRunning(Plugin self, String pluginName, String managerGetter, String activeMethod) {
        Plugin target = Bukkit.getPluginManager().getPlugin(pluginName);
        if (target == null || !target.isEnabled() || target.equals(self)) {
            return false;
        }
        try {
            Object manager = target.getClass().getMethod(managerGetter).invoke(target);
            if (manager == null) {
                return false;
            }
            Object result = manager.getClass().getMethod(activeMethod).invoke(manager);
            return Boolean.TRUE.equals(result);
        } catch (Throwable ignored) {
            return false;
        }
    }
}
