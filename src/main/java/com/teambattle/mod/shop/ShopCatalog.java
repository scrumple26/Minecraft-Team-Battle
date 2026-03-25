package com.teambattle.mod.shop;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class ShopCatalog {

    private static final List<ShopItem> ITEMS = new ArrayList<>();

    static {
        // Weapons
        ITEMS.add(new ShopItem(new ItemStack(Items.WOODEN_SWORD), 2));
        ITEMS.add(new ShopItem(new ItemStack(Items.STONE_SWORD), 4));
        ITEMS.add(new ShopItem(new ItemStack(Items.IRON_SWORD), 7));
        ITEMS.add(new ShopItem(new ItemStack(Items.DIAMOND_SWORD), 15));

        // Ranged
        ITEMS.add(new ShopItem(new ItemStack(Items.BOW), 8));
        ITEMS.add(new ShopItem(new ItemStack(Items.CROSSBOW), 10));
        ItemStack arrows = new ItemStack(Items.ARROW, 16);
        ITEMS.add(new ShopItem(arrows, 2));

        // Armor
        ITEMS.add(new ShopItem(new ItemStack(Items.IRON_HELMET), 5));
        ITEMS.add(new ShopItem(new ItemStack(Items.IRON_CHESTPLATE), 8));
        ITEMS.add(new ShopItem(new ItemStack(Items.IRON_LEGGINGS), 7));
        ITEMS.add(new ShopItem(new ItemStack(Items.IRON_BOOTS), 5));

        ITEMS.add(new ShopItem(new ItemStack(Items.DIAMOND_HELMET), 12));
        ITEMS.add(new ShopItem(new ItemStack(Items.DIAMOND_CHESTPLATE), 18));
        ITEMS.add(new ShopItem(new ItemStack(Items.DIAMOND_LEGGINGS), 15));
        ITEMS.add(new ShopItem(new ItemStack(Items.DIAMOND_BOOTS), 12));

        // Defense
        ITEMS.add(new ShopItem(new ItemStack(Items.SHIELD), 5));

        // Consumables
        ITEMS.add(new ShopItem(new ItemStack(Items.GOLDEN_APPLE), 8));
        ITEMS.add(new ShopItem(new ItemStack(Items.ENCHANTED_GOLDEN_APPLE), 25));
        ITEMS.add(new ShopItem(new ItemStack(Items.COOKED_BEEF, 8), 3));

        // Blocks
        ITEMS.add(new ShopItem(new ItemStack(Items.TORCH, 16), 1));
        ITEMS.add(new ShopItem(new ItemStack(Items.COBBLESTONE, 16), 1));
        ITEMS.add(new ShopItem(new ItemStack(Items.OAK_PLANKS, 16), 1));
        ITEMS.add(new ShopItem(new ItemStack(Items.SAND, 16), 1));

        // Explosives
        ITEMS.add(new ShopItem(new ItemStack(Items.TNT, 4), 6));
        ITEMS.add(new ShopItem(new ItemStack(Items.FLINT_AND_STEEL), 3));
    }

    public static List<ShopItem> getAll() {
        return ITEMS;
    }

    /** Applies a random enchantment appropriate for the given item. */
    public static void applyRandomEnchantment(ItemStack stack) {
        List<Enchantment> applicable = getApplicableEnchantments(stack);
        if (applicable.isEmpty()) return;
        Enchantment chosen = applicable.get(new Random().nextInt(applicable.size()));
        int maxLevel = chosen.getMaxLevel();
        int level = 1 + new Random().nextInt(maxLevel);
        stack.enchant(chosen, level);
    }

    private static List<Enchantment> getApplicableEnchantments(ItemStack stack) {
        List<Enchantment> list = new ArrayList<>();
        List<Enchantment> candidates = List.of(
                Enchantments.SHARPNESS, Enchantments.SMITE, Enchantments.KNOCKBACK,
                Enchantments.FIRE_ASPECT, Enchantments.POWER_ARROWS,
                Enchantments.PUNCH_ARROWS, Enchantments.PROTECTION,
                Enchantments.BLAST_PROTECTION, Enchantments.PROJECTILE_PROTECTION,
                Enchantments.FEATHER_FALLING, Enchantments.UNBREAKING
        );
        for (Enchantment e : candidates) {
            if (e.canEnchant(stack)) list.add(e);
        }
        return list;
    }
}
