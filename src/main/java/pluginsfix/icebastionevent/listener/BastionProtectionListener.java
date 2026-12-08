package pluginsfix.icebastionevent.listener;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import pluginsfix.icebastionevent.IceBastionEvent;
import pluginsfix.icebastionevent.bossbar.BossBarManager;
import pluginsfix.icebastionevent.event.BastionManager;
import pluginsfix.icebastionevent.util.ColorUtil;

public final class BastionProtectionListener implements Listener {
    private final IceBastionEvent plugin;

    public BastionProtectionListener(IceBastionEvent plugin) {
        this.plugin = plugin;
    }

    private boolean isProtected(Location loc) {
        BastionManager manager = plugin.getBastionManager();
        if (!manager.isActive() || manager.getCenter() == null || loc == null || loc.getWorld() == null) {
            return false;
        }
        if (!loc.getWorld().equals(manager.getCenter().getWorld())) {
            return false;
        }
        int radius = plugin.getConfig().getInt("block-protect.radius", 50);
        return loc.distanceSquared(manager.getCenter()) <= (double) radius * radius;
    }

    private boolean isChestBlock(Block block) {
        BastionManager manager = plugin.getBastionManager();
        return manager.isActive() && manager.getChestLocation() != null && block != null
                && block.getLocation().equals(manager.getChestLocation());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (isProtected(event.getBlock().getLocation())) {
            event.setCancelled(true);
            for (String msg : plugin.getConfig().getStringList("block-protect.message")) {
                event.getPlayer().sendMessage(ColorUtil.color(msg));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (isProtected(event.getBlock().getLocation())) {
            event.setCancelled(true);
            String msg = plugin.getConfig().getString("messages.block-place-deny", "");
            if (!msg.isEmpty()) {
                event.getPlayer().sendMessage(ColorUtil.color(msg));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBucket(PlayerBucketEmptyEvent event) {
        if (isProtected(event.getBlockClicked().getLocation())) {
            event.setCancelled(true);
            String msg = plugin.getConfig().getString("messages.fluid-place-deny", "");
            if (!msg.isEmpty()) {
                event.getPlayer().sendMessage(ColorUtil.color(msg));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChestClick(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) {
            return;
        }
        if (isChestBlock(event.getClickedBlock())) {
            event.setCancelled(true);
            plugin.getBastionManager().onChestRightClick(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChestOpen(InventoryOpenEvent event) {
        if (event.getInventory().getHolder() instanceof Container container && isChestBlock(container.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryMove(InventoryMoveItemEvent event) {
        if (event.getSource().getHolder() instanceof Container src && isChestBlock(src.getBlock())) {
            event.setCancelled(true);
        } else if (event.getDestination().getHolder() instanceof Container dst && isChestBlock(dst.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        if (plugin.getBastionManager().isActive()) {
            event.blockList().removeIf(b -> isProtected(b.getLocation()));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        if (plugin.getBastionManager().isActive()) {
            event.blockList().removeIf(b -> isProtected(b.getLocation()));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (!plugin.getBastionManager().isActive()) {
            return;
        }
        for (Block block : event.getBlocks()) {
            if (isProtected(block.getLocation()) || isProtected(block.getRelative(event.getDirection()).getLocation())) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (!plugin.getBastionManager().isActive()) {
            return;
        }
        for (Block block : event.getBlocks()) {
            if (isProtected(block.getLocation())) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        BossBarManager.addPlayer(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        BossBarManager.removePlayer(event.getPlayer());
    }
}
