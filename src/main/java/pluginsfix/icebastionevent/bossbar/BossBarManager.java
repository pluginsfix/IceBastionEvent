package pluginsfix.icebastionevent.bossbar;

import org.bukkit.Bukkit;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import pluginsfix.icebastionevent.IceBastionEvent;
import pluginsfix.icebastionevent.util.ColorUtil;

public final class BossBarManager {
    private static BossBar bar;
    private static int openedSeconds;
    private static int openedMaxSeconds;

    private BossBarManager() {
    }

    public static void createClosed() {
        remove();
        IceBastionEvent plugin = IceBastionEvent.get();
        if (!plugin.getConfig().getBoolean("bossbar.enabled", true)) {
            return;
        }
        String title = ColorUtil.color(plugin.getConfig().getString("bossbar.title-closed", ""));
        BarColor color = parseColor(plugin.getConfig().getString("bossbar.color", "BLUE"));
        BarStyle style = parseStyle(plugin.getConfig().getString("bossbar.style", "SOLID"));
        bar = Bukkit.createBossBar(title, color, style);
        bar.setProgress(1.0);
        Bukkit.getOnlinePlayers().forEach(bar::addPlayer);
    }

    public static void updateOpening(int time, int maxTime) {
        if (bar == null) {
            return;
        }
        String title = ColorUtil.color(IceBastionEvent.get().getConfig().getString("bossbar.title-opening", "")
                .replace("%time%", String.valueOf(time)));
        bar.setTitle(title);
        double progress = maxTime <= 0 ? 0.0 : Math.max(0.0, Math.min(1.0, (double) time / (double) maxTime));
        bar.setProgress(progress);
    }

    public static void opened(int seconds) {
        openedSeconds = seconds;
        openedMaxSeconds = Math.max(1, seconds);
        tickOpened();
    }

    public static void tickOpened() {
        if (bar == null) {
            return;
        }
        String title = ColorUtil.color(IceBastionEvent.get().getConfig().getString("bossbar.title-opened", "")
                .replace("%time%", String.valueOf(Math.max(0, openedSeconds))));
        bar.setTitle(title);
        bar.setProgress(Math.max(0.0, Math.min(1.0, (double) openedSeconds / (double) openedMaxSeconds)));
        openedSeconds--;
    }

    public static void addPlayer(Player player) {
        if (bar != null) {
            bar.addPlayer(player);
        }
    }

    public static void removePlayer(Player player) {
        if (bar != null) {
            bar.removePlayer(player);
        }
    }

    public static void remove() {
        if (bar != null) {
            bar.removeAll();
            bar = null;
        }
    }

    private static BarColor parseColor(String name) {
        try {
            return BarColor.valueOf(name.toUpperCase());
        } catch (Exception ignored) {
            return BarColor.BLUE;
        }
    }

    private static BarStyle parseStyle(String name) {
        try {
            return BarStyle.valueOf(name.toUpperCase());
        } catch (Exception ignored) {
            return BarStyle.SOLID;
        }
    }
}
