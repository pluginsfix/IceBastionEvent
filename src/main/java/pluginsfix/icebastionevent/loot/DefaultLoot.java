package pluginsfix.icebastionevent.loot;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

public final class DefaultLoot {
    private DefaultLoot() {
    }

    public static List<ItemStack> createDefaultItems() {
        List<ItemStack> items = new ArrayList<>();
        items.add(new ItemStack(Material.NETHERITE_INGOT, 4));
        items.add(new ItemStack(Material.NETHERITE_SCRAP, 8));
        items.add(new ItemStack(Material.ANCIENT_DEBRIS, 6));
        items.add(new ItemStack(Material.DIAMOND_BLOCK, 4));
        items.add(new ItemStack(Material.EMERALD_BLOCK, 4));
        items.add(new ItemStack(Material.GOLD_BLOCK, 6));
        items.add(new ItemStack(Material.IRON_BLOCK, 8));
        items.add(new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 2));
        items.add(new ItemStack(Material.GOLDEN_APPLE, 16));
        items.add(new ItemStack(Material.TOTEM_OF_UNDYING, 2));
        items.add(new ItemStack(Material.ENDER_PEARL, 16));
        items.add(new ItemStack(Material.EXPERIENCE_BOTTLE, 32));
        items.add(new ItemStack(Material.OBSIDIAN, 32));
        items.add(new ItemStack(Material.TNT, 16));
        items.add(new ItemStack(Material.END_CRYSTAL, 8));
        items.add(new ItemStack(Material.RESPAWN_ANCHOR, 4));
        items.add(new ItemStack(Material.GLOWSTONE, 16));
        items.add(new ItemStack(Material.SHULKER_SHELL, 4));
        items.add(new ItemStack(Material.BLAZE_ROD, 16));
        items.add(new ItemStack(Material.FIREWORK_ROCKET, 32));
        return items;
    }
}
