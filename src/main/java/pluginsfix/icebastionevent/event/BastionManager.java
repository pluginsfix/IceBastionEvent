package pluginsfix.icebastionevent.event;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import pluginsfix.icebastionevent.IceBastionEvent;
import pluginsfix.icebastionevent.bossbar.BossBarManager;
import pluginsfix.icebastionevent.hologram.HologramManager;
import pluginsfix.icebastionevent.schem.SchematicManager;
import pluginsfix.icebastionevent.util.ColorUtil;

public final class BastionManager {
    private final IceBastionEvent plugin;
    private final List<BukkitTask> activeTasks = new ArrayList<>();
    private Location center;
    private Location chestLocation;
    private boolean active;
    private boolean starting;
    private boolean opening;
    private boolean opened;
    private int openTimer;
    private int maxTimer;
    private int finishTimer;
    private boolean fiftyTriggered;
    private BukkitTask autoStartTask;

    public BastionManager(IceBastionEvent plugin) {
        this.plugin = plugin;
    }

    public void startAutoEvent() {
        if (autoStartTask != null) {
            autoStartTask.cancel();
            autoStartTask = null;
        }
        if (!plugin.getConfig().getBoolean("auto-event.enabled", true)) {
            return;
        }
        long interval = plugin.getConfig().getLong("auto-event.interval-seconds", 7200L) * 20L;
        autoStartTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!active && !Bukkit.getOnlinePlayers().isEmpty() && !EventCoordinator.isAnyOtherEventActive(plugin)) {
                startEvent();
            }
        }, interval, interval);
    }

    public boolean startEvent() {
        if (active || starting || EventCoordinator.isAnyOtherEventActive(plugin)) {
            return false;
        }
        World world = resolveWorld();
        if (world == null) {
            broadcast("messages.spawn-failed", null);
            return false;
        }
        starting = true;
        int min = plugin.getConfig().getInt("coords.min", -2000);
        int max = plugin.getConfig().getInt("coords.max", 2000);
        int regionRadius = plugin.getConfig().getInt("region.size", 50);
        findValidLocationAsync(world, min, max, regionRadius, 30);
        return true;
    }

    private void findValidLocationAsync(World world, int min, int max, int regionRadius, int attemptsLeft) {
        if (!starting || attemptsLeft <= 0) {
            starting = false;
            broadcast("messages.spawn-failed", null);
            return;
        }
        Random random = ThreadLocalRandom.current();
        int x = min + random.nextInt(Math.max(1, max - min + 1));
        int z = min + random.nextInt(Math.max(1, max - min + 1));
        world.getChunkAtAsync(x >> 4, z >> 4, true).thenAccept(chunk ->
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (!starting) {
                        return;
                    }
                    int y = world.getHighestBlockYAt(x, z);
                    if (y <= world.getMinHeight() + 5 || y >= world.getMaxHeight() - 30) {
                        findValidLocationAsync(world, min, max, regionRadius, attemptsLeft - 1);
                        return;
                    }
                    Block ground = world.getBlockAt(x, y, z);
                    if (!ground.getType().isSolid() || ground.isLiquid()) {
                        findValidLocationAsync(world, min, max, regionRadius, attemptsLeft - 1);
                        return;
                    }
                    Location candidate = ground.getLocation().add(0.5, 1.0, 0.5);
                    if (SchematicManager.hasOverlappingRegion(candidate, regionRadius)) {
                        findValidLocationAsync(world, min, max, regionRadius, attemptsLeft - 1);
                        return;
                    }
                    preloadSurroundingAndStart(candidate);
                }));
    }

    private void preloadSurroundingAndStart(Location candidate) {
        World world = candidate.getWorld();
        int cx = candidate.getBlockX() >> 4;
        int cz = candidate.getBlockZ() >> 4;
        List<CompletableFuture<Chunk>> futures = new ArrayList<>(9);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                futures.add(world.getChunkAtAsync(cx + dx, cz + dz, true));
            }
        }
        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).thenRun(() ->
                Bukkit.getScheduler().runTask(plugin, () -> finishStart(candidate)));
    }

    private void finishStart(Location candidate) {
        if (!starting || active) {
            starting = false;
            return;
        }
        starting = false;
        if (!SchematicManager.paste(candidate)) {
            broadcast("messages.spawn-failed", null);
            return;
        }

        this.active = true;
        this.opening = false;
        this.opened = false;
        this.fiftyTriggered = false;
        this.center = candidate;
        this.chestLocation = findChest(candidate);
        this.openTimer = this.maxTimer = Math.max(1, plugin.getConfig().getInt("chest.open-delay", 120));
        this.finishTimer = Math.max(10, plugin.getConfig().getInt("chest.finish-seconds", 120));

        BossBarManager.createClosed();
        if (chestLocation != null) {
            HologramManager.spawn(chestLocation.clone().add(0.5, 1.8, 0.5), openTimer);
        }
        broadcast("messages.start", center);
        playSoundToAll("sounds.start");

        if (plugin.getConfig().getBoolean("chest.auto-stop-if-not-opened", true)) {
            long waitTicks = plugin.getConfig().getLong("chest.wait-open-seconds", 180L) * 20L;
            trackTask(Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (active && !opening && !opened) {
                    stopEvent("messages.auto-stop");
                }
            }, waitTicks));
        }
    }

    private World resolveWorld() {
        String worldName = plugin.getConfig().getString("world", "world");
        List<String> blocked = plugin.getConfig().getStringList("blocked-worlds");
        World world = Bukkit.getWorld(worldName);
        if (world != null && !blocked.contains(world.getName())) {
            return world;
        }
        for (World candidate : Bukkit.getWorlds()) {
            if (candidate.getEnvironment() == World.Environment.NORMAL && !blocked.contains(candidate.getName())) {
                return candidate;
            }
        }
        return null;
    }

    public void onChestRightClick(Player player) {
        if (!active || chestLocation == null || opened) {
            return;
        }
        if (opening) {
            String msg = plugin.getConfig().getString("messages.chest-wait", "");
            if (!msg.isEmpty()) {
                player.sendMessage(ColorUtil.color(msg));
            }
            String soundName = plugin.getConfig().getString("sounds.chest-wait.sound");
            if (soundName != null && !soundName.isEmpty()) {
                try {
                    Sound sound = Sound.valueOf(soundName.toUpperCase());
                    float volume = (float) plugin.getConfig().getDouble("sounds.chest-wait.volume", 1.0);
                    float pitch = (float) plugin.getConfig().getDouble("sounds.chest-wait.pitch", 1.0);
                    player.playSound(player.getLocation(), sound, volume, pitch);
                } catch (IllegalArgumentException ignored) {
                }
            }
            Vector kb = player.getLocation().toVector().subtract(chestLocation.toVector());
            if (kb.lengthSquared() < 0.01) {
                kb = new Vector(0.5, 0.0, 0.5);
            }
            player.setVelocity(kb.normalize().multiply(1.1).setY(0.35));
            return;
        }

        opening = true;
        String openedMsg = plugin.getConfig().getString("messages.chest-opened", "").replace("%player%", player.getName());
        if (!openedMsg.isEmpty()) {
            Bukkit.broadcastMessage(ColorUtil.color(openedMsg));
        }
        playSoundToAll("sounds.open");
        startOpeningWave();
        startOpenTimer();
    }

    private void startOpenTimer() {
        trackTask(Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!active || opened) {
                return;
            }
            openTimer--;
            HologramManager.update(Math.max(0, openTimer));
            BossBarManager.updateOpening(Math.max(0, openTimer), maxTimer);
            if (openTimer <= 50 && !fiftyTriggered) {
                fiftyTriggered = true;
                fiftySecondWave();
            }
            if (openTimer <= 0) {
                openChest();
            }
        }, 20L, 20L));
    }

    private void startOpeningWave() {
        int radius = plugin.getConfig().getInt("effects.radius", 20);
        int slowLevel = Math.max(0, plugin.getConfig().getInt("effects.slow.level", 3) - 1);
        int slowDuration = plugin.getConfig().getInt("effects.slow.duration", 30) * 20;
        for (Player p : center.getWorld().getPlayers()) {
            if (p.getLocation().distanceSquared(center) <= (double) radius * radius) {
                p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, slowDuration, slowLevel));
                p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 200, 1));
            }
        }
        playSoundToAll("sounds.wave");
        for (int r = 1; r <= radius; r++) {
            int rr = r;
            trackTask(Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!active || center == null) {
                    return;
                }
                for (double a = 0.0; a < Math.PI * 2; a += Math.PI / 16.0) {
                    center.getWorld().spawnParticle(
                            Particle.FLAME,
                            center.clone().add(Math.cos(a) * rr, 1.0, Math.sin(a) * rr),
                            2, 0.0, 0.0, 0.0, 0.0);
                }
            }, r * 2L));
        }
    }

    private void fiftySecondWave() {
        broadcast("messages.fifty-seconds", null);
        playSoundToAll("sounds.fifty");
        int radius = plugin.getConfig().getInt("effects.radius", 20);
        for (Player p : center.getWorld().getPlayers()) {
            if (p.getLocation().distanceSquared(center) <= (double) radius * radius) {
                p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 200, 1));
                p.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 200, 0));
                p.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 1200, 0));
            }
        }
    }

    private void openChest() {
        if (opened || chestLocation == null) {
            return;
        }
        opened = true;
        broadcast("messages.opened", null);
        Location chestCenter = chestLocation.clone().add(0.5, 0.5, 0.5);
        World world = chestCenter.getWorld();
        world.playSound(chestCenter, Sound.ENTITY_GENERIC_EXPLODE, 3.0f, 1.0f);
        world.spawnParticle(Particle.EXPLOSION_EMITTER, chestCenter, 1);

        double radius = plugin.getConfig().getDouble("chest.explosion.radius", 15.0);
        double damage = plugin.getConfig().getDouble("chest.explosion.damage", 10.0);
        trackTask(Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!active) {
                return;
            }
            for (Player p : world.getPlayers()) {
                if (p.getLocation().distanceSquared(chestCenter) <= radius * radius) {
                    Vector dir = p.getLocation().toVector().subtract(chestCenter.toVector());
                    if (dir.lengthSquared() < 0.01) {
                        dir = new Vector(Math.random() - 0.5, 0.0, Math.random() - 0.5);
                    }
                    p.setVelocity(dir.normalize().multiply(2.2).setY(0.9));
                    p.setHealth(Math.max(1.0, p.getHealth() - damage));
                }
            }
        }, 1L));

        HologramManager.opened();
        BossBarManager.opened(finishTimer);
        Block chestBlock = chestLocation.getBlock();
        if (chestBlock.getState() instanceof Chest chest) {
            chest.open();
        }

        trackTask(Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!active || !opened) {
                return;
            }
            world.spawnParticle(Particle.HAPPY_VILLAGER, chestCenter, 6, 0.4, 0.3, 0.4, 0.01);
            world.spawnParticle(Particle.INSTANT_EFFECT, chestCenter, 4, 0.3, 0.3, 0.3, 0.02);
        }, 0L, 10L));

        Location dropLoc = chestLocation.clone().add(0.5, 1.2, 0.5);
        int delayBetweenDrops = plugin.getConfig().getInt("loot.drop-delay-ticks", 15);
        List<ItemStack> lootSnapshot = new ArrayList<>();
        for (ItemStack item : plugin.getLoot()) {
            if (item != null && !item.getType().isAir()) {
                lootSnapshot.add(item.clone());
            }
        }
        Random random = ThreadLocalRandom.current();
        for (int i = 0; i < lootSnapshot.size(); i++) {
            ItemStack item = lootSnapshot.get(i);
            long delay = (long) i * delayBetweenDrops;
            trackTask(Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!active) {
                    return;
                }
                Item dropped = world.dropItem(dropLoc, item.clone());
                dropped.setPickupDelay(40);
                dropped.setGlowing(true);
                dropped.setVelocity(new Vector((random.nextDouble() - 0.5) * 1.2, 0.6, (random.nextDouble() - 0.5) * 1.2));
                world.spawnParticle(Particle.ENCHANTED_HIT, dropLoc, 12, 0.3, 0.3, 0.3, 0.05);
                world.playSound(dropLoc, Sound.ENTITY_ITEM_PICKUP, 0.7f, 1.6f);
            }, delay));
        }

        trackTask(Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!active) {
                return;
            }
            if (finishTimer <= 0) {
                if (chestBlock.getState() instanceof Chest chest) {
                    chest.close();
                }
                stopEvent("messages.finish");
                return;
            }
            finishTimer--;
            BossBarManager.tickOpened();
        }, 20L, 20L));
    }

    public boolean stopEvent(String messagePath) {
        if (!active) {
            return false;
        }
        active = false;
        opening = false;
        opened = false;
        for (BukkitTask task : activeTasks) {
            task.cancel();
        }
        activeTasks.clear();

        SchematicManager.undo();
        HologramManager.remove();
        BossBarManager.remove();
        if (messagePath != null) {
            broadcast(messagePath, null);
        }
        playSoundToAll("sounds.stop");
        center = null;
        chestLocation = null;
        return true;
    }

    public boolean forceStop() {
        return stopEvent("messages.stop");
    }

    public void disable() {
        if (autoStartTask != null) {
            autoStartTask.cancel();
            autoStartTask = null;
        }
        stopEvent(null);
    }

    private void trackTask(BukkitTask task) {
        activeTasks.add(task);
    }

    private Location findChest(Location center) {
        int radius = 12;
        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    Block b = center.clone().add(x, y, z).getBlock();
                    if (b.getType() == Material.CHEST || b.getType() == Material.TRAPPED_CHEST || b.getType() == Material.BARREL) {
                        return b.getLocation();
                    }
                }
            }
        }
        return null;
    }

    private void broadcast(String path, Location loc) {
        for (String s : plugin.getConfig().getStringList(path)) {
            String msg = s.replace("%x%", loc == null ? "" : String.valueOf(loc.getBlockX()))
                    .replace("%y%", loc == null ? "" : String.valueOf(loc.getBlockY()))
                    .replace("%z%", loc == null ? "" : String.valueOf(loc.getBlockZ()));
            Bukkit.broadcastMessage(ColorUtil.color(msg));
        }
    }

    private void playSoundToAll(String path) {
        String soundName = plugin.getConfig().getString(path);
        if (soundName == null || soundName.isEmpty()) {
            return;
        }
        try {
            Sound sound = Sound.valueOf(soundName.toUpperCase());
            for (Player player : Bukkit.getOnlinePlayers()) {
                player.playSound(player.getLocation(), sound, 1.0f, 1.0f);
            }
        } catch (IllegalArgumentException ignored) {
        }
    }

    public boolean isActive() {
        return active;
    }

    public Location getCenter() {
        return center;
    }

    public Location getChestLocation() {
        return chestLocation;
    }
}
