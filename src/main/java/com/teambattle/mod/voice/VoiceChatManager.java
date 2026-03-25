package com.teambattle.mod.voice;

import com.teambattle.mod.game.GamePhase;
import com.teambattle.mod.game.GameManager;
import com.teambattle.mod.game.SetupType;
import com.teambattle.mod.team.BattleTeam;
import com.teambattle.mod.team.TeamManager;
import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.ServerGroup;
import de.maxhenkel.voicechat.api.Group;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Manages voice chat groups for each team.
 * Requires Simple Voice Chat mod to be installed by all players.
 *
 * Group behavior by phase:
 *   LOBBY        — no groups, everyone hears everyone
 *   PURCHASE     — team groups active
 *   STRATEGIZE   — team groups; Two Gods: non-kings are muted
 *   SETUP        — team groups, all unmuted
 *   BATTLE       — team groups active
 *   POST_BATTLE  — groups dissolved
 */
public class VoiceChatManager {

    private static final VoiceChatManager INSTANCE = new VoiceChatManager();
    public static VoiceChatManager get() { return INSTANCE; }

    private VoicechatApi api;
    private VoicechatServerApi serverApi;

    private ServerGroup redGroup;
    private ServerGroup blueGroup;

    // Tracks muted players (Two Gods strategize)
    private final Map<UUID, Boolean> mutedPlayers = new HashMap<>();

    private VoiceChatManager() {}

    public void setApi(VoicechatApi api) { this.api = api; }
    public void setServerApi(VoicechatServerApi serverApi) { this.serverApi = serverApi; }

    /** Called when game starts — create team voice groups. */
    public void createTeamGroups() {
        if (serverApi == null) return;
        redGroup = serverApi.groupBuilder()
                .setName("Red Team")
                .setType(Group.Type.NORMAL)
                .setPersistent(true)
                .build();
        blueGroup = serverApi.groupBuilder()
                .setName("Blue Team")
                .setType(Group.Type.NORMAL)
                .setPersistent(true)
                .build();
    }

    /** Assigns a player to their team's voice group. */
    public void assignPlayerToTeamGroup(UUID playerUuid) {
        if (serverApi == null) return;
        BattleTeam team = TeamManager.get().getTeamOf(playerUuid);
        if (team == null) return;

        ServerGroup group = (team == TeamManager.get().getRedTeam()) ? redGroup : blueGroup;
        if (group == null) return;

        serverApi.getConnectionOf(playerUuid).ifPresent(conn ->
                serverApi.addPlayerToGroup(group, conn));
    }

    /** Dissolves all team groups after the game ends. */
    public void dissolveGroups() {
        if (serverApi == null) return;
        unmuteAll();
        mutedPlayers.clear();
        redGroup = null;
        blueGroup = null;
    }

    /**
     * Called at the start of the Strategize phase.
     * In Two Gods mode, mutes all non-kings.
     */
    public void applyStrategizeMuting() {
        if (serverApi == null) return;
        if (GameManager.get().getSetupType() != SetupType.TWO_GODS) return;

        for (BattleTeam team : TeamManager.get().getTeams()) {
            for (UUID uuid : team.getPlayers()) {
                boolean isKing = uuid.equals(team.getKing());
                if (!isKing) {
                    mutePlayer(uuid);
                }
            }
        }
    }

    /** Unmutes everyone (called at Setup phase start). */
    public void unmuteAll() {
        if (serverApi == null) return;
        for (UUID uuid : mutedPlayers.keySet()) {
            serverApi.getConnectionOf(uuid).ifPresent(conn -> conn.setMuted(false));
        }
        mutedPlayers.clear();
    }

    private void mutePlayer(UUID uuid) {
        serverApi.getConnectionOf(uuid).ifPresent(conn -> {
            conn.setMuted(true);
            mutedPlayers.put(uuid, true);
        });
    }

    /** When a player connects mid-game, put them in the right group. */
    public void onPlayerConnected(VoicechatConnection connection) {
        GamePhase phase = GameManager.get().getPhase();
        if (phase == GamePhase.LOBBY || phase == GamePhase.POST_BATTLE) return;
        assignPlayerToTeamGroup(connection.getPlayer().getUuid());
    }

    public void onPlayerDisconnected(VoicechatConnection connection) {
        mutedPlayers.remove(connection.getPlayer().getUuid());
    }
}
