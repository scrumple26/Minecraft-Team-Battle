package com.teambattle.mod.shop;

import com.teambattle.mod.economy.EconomyManager;
import com.teambattle.mod.registry.ModMenuTypes;
import com.teambattle.mod.team.BattleTeam;
import com.teambattle.mod.team.TeamManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

public class ShopMenu extends AbstractContainerMenu {

    private final List<ShopItem> shopItems;

    // Bet options: 5, 10, 25 coins
    private static final int[] BET_AMOUNTS = {5, 10, 25};
    private final int betSlotsStart;

    public ShopMenu(int windowId, Inventory playerInventory, FriendlyByteBuf buf) {
        this(windowId, playerInventory);
    }

    public ShopMenu(int windowId, Inventory playerInventory) {
        super(ModMenuTypes.SHOP_MENU.get(), windowId);
        this.shopItems = ShopCatalog.getAll();

        // Shop item slots (rows 1–3)
        int cols = 9;
        for (int i = 0; i < shopItems.size(); i++) {
            int row = i / cols;
            int col = i % cols;
            final int index = i;
            addSlot(new Slot(new net.minecraft.world.SimpleContainer(shopItems.get(i).getDisplayStack()), 0,
                    8 + col * 18, 18 + row * 18) {
                @Override public boolean mayPlace(ItemStack s) { return false; }
                @Override public boolean mayPickup(Player p) { return false; }
                @Override public ItemStack getItem() { return shopItems.get(index).getDisplayStack(); }
            });
        }

        // Bet slots (row below items)
        betSlotsStart = shopItems.size();
        int betRow = (shopItems.size() + cols - 1) / cols + 1; // one row gap
        for (int i = 0; i < BET_AMOUNTS.length; i++) {
            final int betAmount = BET_AMOUNTS[i];
            ItemStack betIcon = makeBetIcon(betAmount);
            addSlot(new Slot(new net.minecraft.world.SimpleContainer(betIcon), 0,
                    8 + i * 18, 18 + betRow * 18) {
                @Override public boolean mayPlace(ItemStack s) { return false; }
                @Override public boolean mayPickup(Player p) { return false; }
                @Override public ItemStack getItem() { return makeBetIcon(betAmount); }
            });
        }

        // Player inventory
        int invY = 18 + (betRow + 2) * 18;
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++)
                addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, invY + row * 18));
        for (int col = 0; col < 9; col++)
            addSlot(new Slot(playerInventory, col, 8 + col * 18, invY + 58));
    }

    private ItemStack makeBetIcon(int amount) {
        ItemStack icon = new ItemStack(amount == 5 ? Items.GOLD_NUGGET : amount == 10 ? Items.GOLD_INGOT : Items.GOLD_BLOCK);
        icon.setHoverName(Component.literal("Bet " + amount + " Coins")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        return icon;
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;

        // Shop item click
        if (slotId >= 0 && slotId < shopItems.size()) {
            ShopItem shopItem = shopItems.get(slotId);
            BattleTeam team = TeamManager.get().getTeamOf(player.getUUID());
            if (team == null) return;

            if (team.spendCoins(shopItem.getCost())) {
                ItemStack grant = shopItem.getGrantStack();
                if (!player.getInventory().add(grant)) player.drop(grant, false);
                serverPlayer.sendSystemMessage(Component.literal(
                        "Purchased " + grant.getHoverName().getString() +
                        " for " + shopItem.getCost() + " coins. Balance: " + team.getCoins())
                        .withStyle(ChatFormatting.GREEN));
            } else {
                serverPlayer.sendSystemMessage(Component.literal(
                        "Not enough coins! Need " + shopItem.getCost() + ", have " + team.getCoins())
                        .withStyle(ChatFormatting.RED));
            }
            return;
        }

        // Bet slot click
        int betIndex = slotId - betSlotsStart;
        if (betIndex >= 0 && betIndex < BET_AMOUNTS.length) {
            EconomyManager.get().placeBet(serverPlayer, BET_AMOUNTS[betIndex]);
            return;
        }

        super.clicked(slotId, button, clickType, player);
    }

    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
    @Override public boolean stillValid(Player player) { return true; }
}
