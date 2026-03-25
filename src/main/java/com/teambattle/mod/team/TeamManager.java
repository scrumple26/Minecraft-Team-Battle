package com.teambattle.mod.team;

import com.teambattle.mod.game.SetupType;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;

import java.util.*;

public class TeamManager {

    private static final TeamManager INSTANCE = new TeamManager();
    public static TeamManager get() { return INSTANCE; }

    private final BattleTeam redTeam = new BattleTeam("Red", ChatFormatting.RED);
    private final BattleTeam blueTeam = new BattleTeam("Blue", ChatFormatting.BLUE);

    // Tracks kills per player for tiebreaker in RANDOM_TEAMS mode
    private final Map<UUID, Integer> playerKills = new HashMap<>();

    private TeamManager() {}

    public void assignTeams(List<ServerPlayer> players, SetupType setupType, boolean randomize) {
        redTeam.getPlayers().clear();
        blueTeam.getPlayers().clear();

        List<ServerPlayer> shuffled = new ArrayList<>(players);
        if (setupType == SetupType.RANDOM_TEAMS || randomize) {
            Collections.shuffle(shuffled);
        }

        for (int i = 0; i < shuffled.size(); i++) {
            UUID uuid = shuffled.get(i).getUUID();
            if (i % 2 == 0) redTeam.addPlayer(uuid);
            else blueTeam.addPlayer(uuid);
        }

        // Assign kings
        assignKings();
    }

    private void assignKings() {
        if (!redTeam.getPlayers().isEmpty())
            redTeam.setKing(redTeam.getPlayers().get(0));
        if (!blueTeam.getPlayers().isEmpty())
            blueTeam.setKing(blueTeam.getPlayers().get(0));
    }

    public BattleTeam getTeamOf(UUID playerUuid) {
        if (redTeam.getPlayers().contains(playerUuid)) return redTeam;
        if (blueTeam.getPlayers().contains(playerUuid)) return blueTeam;
        return null;
    }

    public BattleTeam getOpposingTeam(UUID playerUuid) {
        BattleTeam team = getTeamOf(playerUuid);
        if (team == redTeam) return blueTeam;
        if (team == blueTeam) return redTeam;
        return null;
    }

    public void recordKill(UUID killerUuid) {
        playerKills.merge(killerUuid, 1, Integer::sum);
    }

    public int getKills(UUID playerUuid) {
        return playerKills.getOrDefault(playerUuid, 0);
    }

    public void resetKills() {
        playerKills.clear();
    }

    public BattleTeam getRedTeam() { return redTeam; }
    public BattleTeam getBlueTeam() { return blueTeam; }
    public List<BattleTeam> getTeams() { return List.of(redTeam, blueTeam); }
}
