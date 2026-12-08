package pluginsfix.icebastionevent.command;

import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import pluginsfix.icebastionevent.IceBastionEvent;
import pluginsfix.icebastionevent.loot.LootGUI;
import pluginsfix.icebastionevent.util.ColorUtil;

public final class IceBastionCommand implements CommandExecutor, TabCompleter {
    private static final List<String> SUBCOMMANDS = List.of("start", "stop", "lootgui", "reload");
    private final IceBastionEvent plugin;

    public IceBastionCommand(IceBastionEvent plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("icebastion.admin")) {
            sender.sendMessage(ColorUtil.color(plugin.getConfig().getString("messages.no-permission", "")));
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage(ColorUtil.color(plugin.getConfig().getString("messages.usage", "")));
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "start" -> {
                if (!plugin.getBastionManager().startEvent()) {
                    sender.sendMessage(ColorUtil.color(plugin.getConfig().getString("messages.already-running", "")));
                }
            }
            case "stop" -> {
                if (!plugin.getBastionManager().forceStop()) {
                    sender.sendMessage(ColorUtil.color(plugin.getConfig().getString("messages.not-running", "")));
                }
            }
            case "lootgui" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(ColorUtil.color(plugin.getConfig().getString("messages.only-player", "")));
                    return true;
                }
                LootGUI.open(player);
            }
            case "reload" -> {
                plugin.reloadConfig();
                plugin.loadLoot();
                plugin.getBastionManager().startAutoEvent();
                sender.sendMessage(ColorUtil.color(plugin.getConfig().getString("messages.reloaded", "")));
            }
            default -> sender.sendMessage(ColorUtil.color(plugin.getConfig().getString("messages.usage", "")));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("icebastion.admin") || args.length != 1) {
            return List.of();
        }
        String prefix = args[0].toLowerCase();
        return SUBCOMMANDS.stream().filter(sub -> sub.startsWith(prefix)).toList();
    }
}
