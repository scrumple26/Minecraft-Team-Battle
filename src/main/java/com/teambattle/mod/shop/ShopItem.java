package com.teambattle.mod.shop;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

public class ShopItem {

    private final ItemStack stack;
    private final int cost;

    public ShopItem(ItemStack stack, int cost) {
        this.stack = stack.copy();
        this.cost = cost;

        // Add cost to lore
        this.stack.getOrCreateTag(); // ensure tag exists
    }

    public ItemStack getDisplayStack() {
        ItemStack display = stack.copy();
        display.setHoverName(Component.literal(stack.getHoverName().getString())
                .append(Component.literal(" [" + cost + " coins]")
                        .withStyle(net.minecraft.ChatFormatting.GOLD)));
        return display;
    }

    public ItemStack getGrantStack() {
        return stack.copy();
    }

    public int getCost() { return cost; }
}
