package pluginsfix.icebastionevent.schem;

import com.sk89q.worldedit.EditSession;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.WorldEditException;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.extent.clipboard.Clipboard;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardFormat;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardFormats;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardReader;
import com.sk89q.worldedit.function.operation.Operation;
import com.sk89q.worldedit.function.operation.Operations;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.session.ClipboardHolder;
import com.sk89q.worldedit.world.World;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.protection.ApplicableRegionSet;
import com.sk89q.worldguard.protection.flags.Flags;
import com.sk89q.worldguard.protection.flags.StateFlag;
import com.sk89q.worldguard.protection.managers.RegionManager;
import com.sk89q.worldguard.protection.regions.ProtectedCuboidRegion;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.UUID;
import org.bukkit.Location;
import pluginsfix.icebastionevent.IceBastionEvent;

public final class SchematicManager {
    private static EditSession eventSession;
    private static String currentRegionId;
    private static final String REGION_PREFIX = "icebastion_";

    private SchematicManager() {
    }

    public static boolean hasOverlappingRegion(Location loc, int radius) {
        if (loc == null || loc.getWorld() == null) {
            return true;
        }
        try {
            World weWorld = BukkitAdapter.adapt(loc.getWorld());
            RegionManager regionManager = WorldGuard.getInstance().getPlatform().getRegionContainer().get(weWorld);
            if (regionManager == null) {
                return false;
            }
            BlockVector3 min = BlockVector3.at(loc.getBlockX() - radius, loc.getWorld().getMinHeight(), loc.getBlockZ() - radius);
            BlockVector3 max = BlockVector3.at(loc.getBlockX() + radius, loc.getWorld().getMaxHeight() - 1, loc.getBlockZ() + radius);
            ProtectedCuboidRegion probe = new ProtectedCuboidRegion("__probe__", min, max);
            ApplicableRegionSet set = regionManager.getApplicableRegions(probe);
            return set.size() > 0;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean paste(Location loc) {
        IceBastionEvent plugin = IceBastionEvent.get();
        String schemName = plugin.getConfig().getString("schematic.name", "bastion.schem");
        File file = new File(plugin.getDataFolder(), schemName);
        if (!file.exists()) {
            plugin.saveResource(schemName, false);
        }
        if (!file.exists()) {
            return false;
        }
        ClipboardFormat format = ClipboardFormats.findByFile(file);
        if (format == null) {
            return false;
        }
        try (ClipboardReader reader = format.getReader(new FileInputStream(file))) {
            Clipboard clipboard = reader.read();
            World weWorld = BukkitAdapter.adapt(loc.getWorld());
            String uniqueId = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
            currentRegionId = REGION_PREFIX + uniqueId;
            eventSession = WorldEdit.getInstance().newEditSession(weWorld);
            eventSession.setSideEffectApplier(com.sk89q.worldedit.util.SideEffectSet.none());
            BlockVector3 center = BukkitAdapter.asBlockVector(loc);
            Operation operation = new ClipboardHolder(clipboard)
                    .createPaste(eventSession)
                    .to(center)
                    .ignoreAirBlocks(!plugin.getConfig().getBoolean("schematic.paste-air", false))
                    .build();
            Operations.complete(operation);
            eventSession.close();
            if (plugin.getConfig().getBoolean("region.enabled", true)) {
                int size = plugin.getConfig().getInt("region.size", 50);
                createRegion(loc.getWorld(), weWorld, currentRegionId, center, size);
            }
            return true;
        } catch (WorldEditException | IOException e) {
            plugin.getLogger().severe("Failed to paste bastion schematic: " + e.getMessage());
            return false;
        }
    }

    private static void createRegion(org.bukkit.World bukkitWorld, World weWorld, String regionId, BlockVector3 center, int radius) {
        try {
            RegionManager regionManager = WorldGuard.getInstance().getPlatform().getRegionContainer().get(weWorld);
            if (regionManager == null) {
                return;
            }
            BlockVector3 min = BlockVector3.at(center.x() - radius, bukkitWorld.getMinHeight(), center.z() - radius);
            BlockVector3 max = BlockVector3.at(center.x() + radius, bukkitWorld.getMaxHeight() - 1, center.z() + radius);
            ProtectedCuboidRegion region = new ProtectedCuboidRegion(regionId, min, max);
            region.setFlag(Flags.BUILD, StateFlag.State.DENY);
            region.setFlag(Flags.BLOCK_BREAK, StateFlag.State.DENY);
            region.setFlag(Flags.BLOCK_PLACE, StateFlag.State.DENY);
            region.setFlag(Flags.INTERACT, StateFlag.State.DENY);
            region.setFlag(Flags.PVP, StateFlag.State.ALLOW);
            region.setFlag(Flags.MOB_SPAWNING, StateFlag.State.DENY);
            region.setFlag(Flags.CREEPER_EXPLOSION, StateFlag.State.DENY);
            region.setFlag(Flags.OTHER_EXPLOSION, StateFlag.State.DENY);
            region.setFlag(Flags.TNT, StateFlag.State.DENY);
            region.setFlag(Flags.LIGHTER, StateFlag.State.DENY);
            region.setFlag(Flags.LAVA_FIRE, StateFlag.State.DENY);
            region.setFlag(Flags.PISTONS, StateFlag.State.DENY);
            region.setFlag(Flags.USE, StateFlag.State.ALLOW);
            region.setFlag(Flags.CHEST_ACCESS, StateFlag.State.ALLOW);
            regionManager.addRegion(region);
            regionManager.save();
        } catch (Exception e) {
            IceBastionEvent.get().getLogger().severe("Failed to create bastion region: " + e.getMessage());
        }
    }

    public static void undo() {
        if (eventSession == null) {
            return;
        }
        try {
            if (currentRegionId != null) {
                deleteRegion(eventSession.getWorld(), currentRegionId);
            }
            try (EditSession undoSession = WorldEdit.getInstance().newEditSession(eventSession.getWorld())) {
                eventSession.undo(undoSession);
            }
        } catch (Exception e) {
            IceBastionEvent.get().getLogger().severe("Failed to undo bastion schematic: " + e.getMessage());
        } finally {
            eventSession = null;
            currentRegionId = null;
        }
    }

    private static void deleteRegion(World weWorld, String regionId) {
        try {
            RegionManager regionManager = WorldGuard.getInstance().getPlatform().getRegionContainer().get(weWorld);
            if (regionManager != null && regionManager.hasRegion(regionId)) {
                regionManager.removeRegion(regionId);
                regionManager.save();
            }
        } catch (Exception e) {
            IceBastionEvent.get().getLogger().severe("Failed to delete bastion region: " + e.getMessage());
        }
    }

    public static boolean isInEventRegion(Location location) {
        if (currentRegionId == null || location == null || location.getWorld() == null) {
            return false;
        }
        try {
            World weWorld = BukkitAdapter.adapt(location.getWorld());
            RegionManager regionManager = WorldGuard.getInstance().getPlatform().getRegionContainer().get(weWorld);
            if (regionManager == null) {
                return false;
            }
            ProtectedRegion region = regionManager.getRegion(currentRegionId);
            return region != null && region.contains(BukkitAdapter.asBlockVector(location));
        } catch (Throwable ignored) {
            return false;
        }
    }
}
