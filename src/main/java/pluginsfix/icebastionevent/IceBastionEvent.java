package pluginsfix.icebastionevent;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import pluginsfix.icebastionevent.command.IceBastionCommand;
import pluginsfix.icebastionevent.event.BastionManager;
import pluginsfix.icebastionevent.listener.BastionProtectionListener;
import pluginsfix.icebastionevent.loot.LootGUI;

public final class IceBastionEvent extends JavaPlugin {
    private static IceBastionEvent instance;
    private BastionManager bastionManager;
    private final List<ItemStack> loot = new ArrayList<>();
    private File lootFile;
    private FileConfiguration lootConfig;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        saveResource("bastion.schem", false);
        initLootFile();
        loadLoot();
        this.bastionManager = new BastionManager(this);

        PluginCommand cmd = getCommand("icebastion");
        if (cmd != null) {
            IceBastionCommand executor = new IceBastionCommand(this);
            cmd.setExecutor(executor);
            cmd.setTabCompleter(executor);
        }

        Bukkit.getPluginManager().registerEvents(new BastionProtectionListener(this), this);
        Bukkit.getPluginManager().registerEvents(new LootGUI(), this);
        bastionManager.startAutoEvent();
    }

    @Override
    public void onDisable() {
        saveLoot();
        if (bastionManager != null) {
            bastionManager.disable();
        }
    }

    private void initLootFile() {
        lootFile = new File(getDataFolder(), "loot.yml");
        if (!lootFile.exists()) {
            saveResource("loot.yml", false);
        }
        lootConfig = YamlConfiguration.loadConfiguration(lootFile);
    }

    public void loadLoot() {
        loot.clear();
        if (lootFile == null) {
            initLootFile();
        } else {
            lootConfig = YamlConfiguration.loadConfiguration(lootFile);
        }
        List<?> list = lootConfig.getList("loot");
        if (list != null) {
            for (Object obj : list) {
                if (obj instanceof ItemStack item) {
                    loot.add(item);
                }
            }
        }
        if (loot.isEmpty()) {
            loot.addAll(pluginsfix.icebastionevent.loot.DefaultLoot.createDefaultItems());
            saveLoot();
        }
    }

    public void saveLoot() {
        if (lootConfig == null || lootFile == null) {
            return;
        }
        lootConfig.set("loot", loot);
        try {
            lootConfig.save(lootFile);
        } catch (IOException e) {
            getLogger().warning("Failed to save loot.yml: " + e.getMessage());
        }
    }

    public List<ItemStack> getLoot() {
        return loot;
    }

    public static IceBastionEvent get() {
        return instance;
    }

    public BastionManager getBastionManager() {
        return bastionManager;
    }
}
