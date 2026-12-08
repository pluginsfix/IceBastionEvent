package pluginsfix.icebastionevent.hologram;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import pluginsfix.icebastionevent.IceBastionEvent;
import pluginsfix.icebastionevent.util.ColorUtil;

public final class HologramManager {
    private static Object hologram;

    private HologramManager() {
    }

    private static boolean isEnabled() {
        return Bukkit.getPluginManager().getPlugin("DecentHolograms") != null;
    }

    public static void spawn(Location loc, int initialTime) {
        if (!isEnabled() || loc == null) {
            return;
        }
        remove();
        try {
            Class<?> dhApi = Class.forName("eu.decentsoftware.holograms.api.DHAPI");
            String id = "icebastion_" + UUID.randomUUID();
            Method create = dhApi.getMethod("createHologram", String.class, Location.class);
            hologram = create.invoke(null, id, loc);
            setLines("hologram.closed-idle", initialTime);
        } catch (Throwable t) {
            IceBastionEvent.get().getLogger().warning("Failed to spawn hologram: " + t.getMessage());
        }
    }

    public static void update(int time) {
        setLines("hologram.opening", time);
    }

    public static void opened() {
        setLines("hologram.opened", 0);
    }

    private static void setLines(String path, int time) {
        if (!isEnabled() || hologram == null) {
            return;
        }
        try {
            Class<?> dhApi = Class.forName("eu.decentsoftware.holograms.api.DHAPI");
            Method setLines = dhApi.getMethod("setHologramLines", hologram.getClass(), List.class);
            List<String> lines = new ArrayList<>();
            for (String s : IceBastionEvent.get().getConfig().getStringList(path)) {
                lines.add(ColorUtil.color(s.replace("%time%", String.valueOf(time))));
            }
            if (!lines.isEmpty()) {
                setLines.invoke(null, hologram, lines);
            }
        } catch (Throwable t) {
            IceBastionEvent.get().getLogger().warning("Failed to update hologram: " + t.getMessage());
        }
    }

    public static void remove() {
        if (!isEnabled() || hologram == null) {
            return;
        }
        try {
            Method delete = hologram.getClass().getMethod("delete");
            delete.invoke(hologram);
        } catch (Throwable t) {
            IceBastionEvent.get().getLogger().warning("Failed to delete hologram: " + t.getMessage());
        } finally {
            hologram = null;
        }
    }
}
