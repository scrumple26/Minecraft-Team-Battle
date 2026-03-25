package com.teambattle.mod.game;

import com.teambattle.mod.team.BattleTeam;
import com.teambattle.mod.team.TeamManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.UUID;

/**
 * Manages King mechanics across all game modes.
 *
 * King perks (all modes):
 *  - Receives a golden crown (enchanted golden helmet) at round start
 *  - When the King dies, the enemy team earns 5 bonus coins
 *  - King's death is announced to all players
 *
 * Two Gods mode adds:
 *  - King makes all purchasing decisions for the team
 *  - Only King can speak during Strategize phase (enforced in GameEventHandler)
 */
public class KingManager {

    private static final KingManager INSTANCE = new KingManager();
    public static KingManager get() { return INSTANCE; }

    public static final int KING_DEATH_BONUS = 5;

    private KingManager() {}

    /** Gives each team's King their crown at the start of a round. */
    public void crownKings(MinecraftServer server) {
        for (BattleTeam team : TeamManager.get().getTeams()) {
            UUID kingUuid = team.getKing();
            if (kingUuid == null) continue;
            ServerPlayer king = server.getPlayerList().getPlayer(kingUuid);
            if (king == null) continue;

            ItemStack crown = makeCrown(team);
            // Place in helmet slot if empty
            if (king.getInventory().armor.get(3).isEmpty()) {
                king.getInventory().armor.set(3, crown);
            } else {
                king.getInventory().add(crown);
            }

            king.sendSystemMessage(Component.literal(
                    "You are the " + team.getName() + " Team King! Lead your team to victory.")
                    .withStyle(team.getColor()).withStyle(ChatFormatting.BOLD));
        }
    }

    private ItemStack makeCrown(BattleTeam team) {
        ItemStack helmet = new ItemStack(Items.GOLDEN_HELMET);
        helmet.enchant(Enchantments.PROTECTION, 2);
        helmet.setHoverName(Component.literal(team.getName() + " King's Crown")
                .withStyle(team.getColor()).withStyle(ChatFormatting.BOLD));
        return helmet;
    }

    /**
     * Called when a player dies. If they were a King, awards bonus coins
     * to the enemy team and broadcasts the announcement.
     *
     * @return true if the victim was a King
     */
    public boolean onKingDied(MinecraftServer server, ServerPlayer victim) {
        BattleTeam victimTeam = TeamManager.get().getTeamOf(victim.getUUID());
        if (victimTeam == null) return false;
        if (!victim.getUUID().equals(victimTeam.getKing())) return false;

        // Award bonus coins to enemy
        BattleTeam enemy = TeamManager.get().getOpposingTeam(victim.getUUID());
        if (enemy != null) {
            enemy.addCoins(KING_DEATH_BONUS);
        }

        // Broadcast
        Component msg = Component.literal(
                "👑 The " + victimTeam.getName() + " Team King has fallen! " +
                (enemy != null ? enemy.getName() + " Team earns " + KING_DEATH_BONUS + " bonus coins!" : ""))
                .withStyle(ChatFormatting.GOLD);
        server.getPlayerList().getPlayers().forEach(p -> p.sendSystemMessage(msg));

        return true;
    }

    /**
     * Manually assigns a new King for a team.
     * Used by operators via /tb king <player>.
     */
    public void assignKing(MinecraftServer server, BattleTeam team, UUID newKingUuid) {
        team.setKing(newKingUuid);
        ServerPlayer newKing = server.getPlayerList().getPlayer(newKingUuid);
        if (newKing != null) {
            // Give them the crown immediately if game is active
            if (GameManager.get().isInProgress()) {
                ItemStack crown = makeCrown(team);
                if (!newKing.getInventory().add(crown)) {
                    newKing.drop(crown, false);
                }
            }
            newKing.sendSystemMessage(Component.literal(
                    "You have been crowned King of the " + team.getName() + " Team!")
                    .withStyle(team.getColor()).withStyle(ChatFormatting.BOLD));
        }
    }
}
