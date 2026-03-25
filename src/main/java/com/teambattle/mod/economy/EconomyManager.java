package com.teambattle.mod.economy;

import com.teambattle.mod.team.BattleTeam;
import com.teambattle.mod.team.TeamManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

public class EconomyManager {

    private static final EconomyManager INSTANCE = new EconomyManager();
    public static EconomyManager get() { return INSTANCE; }

    public static final int COINS_PER_ROUND = 5;
    public static final int COINS_PER_KILL = 3;
    public static final int COINS_PER_LOSS = 3;

    private EconomyManager() {}

    /** Called at the start of each round to grant base coins per player. */
    public void grantRoundCoins() {
        for (BattleTeam team : TeamManager.get().getTeams()) {
            int bonus = team.getPlayers().size() * COINS_PER_ROUND;
            team.addCoins(bonus);
        }
    }

    /** Called when a kill happens. Awards coins to the killer's team. */
    public void onKill(UUID killerUuid) {
        BattleTeam team = TeamManager.get().getTeamOf(killerUuid);
        if (team != null) {
            team.addCoins(COINS_PER_KILL);
            TeamManager.get().recordKill(killerUuid);
        }
    }

    /** Called when a player's team loses a round. */
    public void onLoss(BattleTeam losingTeam) {
        losingTeam.addCoins(COINS_PER_LOSS);
    }

    /**
     * Lets a player gamble coins on their team winning.
     * Returns true if the bet was placed, false if insufficient funds.
     */
    public boolean placeBet(ServerPlayer player, int amount) {
        BattleTeam team = TeamManager.get().getTeamOf(player.getUUID());
        if (team == null) return false;

        if (team.spendCoins(amount)) {
            // Store the bet — resolved in PostBattle phase
            BetTracker.get().placeBet(player.getUUID(), amount);
            player.sendSystemMessage(Component.literal(
                    "Bet placed: " + amount + " coins on team " + team.getName()));
            return true;
        }

        player.sendSystemMessage(Component.literal("Not enough coins. You have " + team.getCoins()));
        return false;
    }

    /** Resolves all bets after a round ends. Winners get double back. */
    public void resolveBets(BattleTeam winner) {
        BetTracker.get().resolve(winner);
    }
}
