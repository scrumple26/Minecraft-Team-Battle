package com.teambattle.mod.shop;

import com.teambattle.mod.registry.ModMenuTypes;
import com.teambattle.mod.team.BattleTeam;
import com.teambattle.mod.team.TeamManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public class ShopMenu extends AbstractContainerMenu {

    private final List<ShopItem> items;

    // Client-side constructor (called from packet)
    public ShopMenu(int windowId, Inventory playerInventory, FriendlyByteBuf buf) {
        this(windowId, playerInventory);
    }

    public ShopMenu(int windowId, Inventory playerInventory) {
        super(ModMenuTypes.SHOP_MENU.get(), windowId);
        this.items = ShopCatalog.getAll();

        // Add shop item slots (read-only display)
        int cols = 9;
        for (int i = 0; i < items.size(); i++) {
            int row = i / cols;
            int col = i % cols;
            final int index = i;
            ItemStack display = items.get(i).getDisplayStack();
            addSlot(new Slot(new net.minecraft.world.SimpleContainer(display), 0, 8 + col * 18, 18 + row * 18) {
                @Override public boolean mayPlace(ItemStack stack) { return false; }
                @Override public boolean mayPickup(Player player) { return false; }
                @Override public ItemStack getItem() { return items.get(index).getDisplayStack(); }
            });
        }

        // Player inventory slots
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 140 + row * 18));
            }
        }
        // Hotbar
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, 198));
        }
    }

    /** Handle clicks on shop slots — process purchase server-side. */
    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (slotId >= 0 && slotId < items.size() && player instanceof ServerPlayer serverPlayer) {
            ShopItem shopItem = items.get(slotId);
            BattleTeam team = TeamManager.get().getTeamOf(player.getUUID());
            if (team == null) return;

            if (team.spendCoins(shopItem.getCost())) {
                ItemStack grant = shopItem.getGrantStack();
                // If holding an enchant token, apply random enchantment
                if (!player.getMainHandItem().isEmpty()) {
                    ShopCatalog.applyRandomEnchantment(grant);
                }
                if (!player.getInventory().add(grant)) {
                    player.drop(grant, false);
                }
                serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                        "Purchased " + grant.getHoverName().getString() + " for " + shopItem.getCost() + " coins. Team balance: " + team.getCoins())
                        .withStyle(net.minecraft.ChatFormatting.GREEN));
            } else {
                serverPlayer.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                        "Not enough coins! Need " + shopItem.getCost() + ", have " + team.getCoins())
                        .withStyle(net.minecraft.ChatFormatting.RED));
            }
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }
}
