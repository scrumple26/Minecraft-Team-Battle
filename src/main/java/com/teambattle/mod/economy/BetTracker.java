package com.teambattle.mod.economy;

import com.teambattle.mod.team.BattleTeam;
import com.teambattle.mod.team.TeamManager;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class BetTracker {

    private static final BetTracker INSTANCE = new BetTracker();
    public static BetTracker get() { return INSTANCE; }

    // Maps player UUID -> amount bet
    private final Map<UUID, Integer> bets = new HashMap<>();

    private BetTracker() {}

    public void placeBet(UUID playerUuid, int amount) {
        bets.put(playerUuid, amount);
    }

    /** Winners get their bet doubled back; losers already had coins deducted. */
    public void resolve(BattleTeam winner) {
        for (Map.Entry<UUID, Integer> entry : bets.entrySet()) {
            UUID uuid = entry.getKey();
            int amount = entry.getValue();
            BattleTeam betterTeam = TeamManager.get().getTeamOf(uuid);
            if (betterTeam != null && betterTeam == winner) {
                betterTeam.addCoins(amount * 2);
            }
        }
        bets.clear();
    }

    public void clear() {
        bets.clear();
    }
}
