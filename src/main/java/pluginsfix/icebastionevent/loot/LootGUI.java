package pluginsfix.icebastionevent.loot;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import pluginsfix.icebastionevent.IceBastionEvent;
import pluginsfix.icebastionevent.util.ColorUtil;

public final class LootGUI implements InventoryHolder, Listener {
    private static final LootGUI HOLDER = new LootGUI();
    private static Inventory activeInventory;

    public static void open(Player player) {
        IceBastionEvent plugin = IceBastionEvent.get();
        String title = ColorUtil.color(plugin.getConfig().getString("loot.gui-title", "&#00BDFF&l㒛 &fЛут"));
        activeInventory = Bukkit.createInventory(HOLDER, 54, title);
        for (ItemStack item : plugin.getLoot()) {
            if (item != null && !item.getType().isAir()) {
                activeInventory.addItem(item.clone());
            }
        }
        player.openInventory(activeInventory);
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof LootGUI)) {
            return;
        }
        IceBastionEvent plugin = IceBastionEvent.get();
        plugin.getLoot().clear();
        for (ItemStack item : event.getInventory().getContents()) {
            if (item != null && !item.getType().isAir()) {
                plugin.getLoot().add(item.clone());
            }
        }
        plugin.saveLoot();
    }

    @Override
    public Inventory getInventory() {
        return activeInventory;
    }
}
