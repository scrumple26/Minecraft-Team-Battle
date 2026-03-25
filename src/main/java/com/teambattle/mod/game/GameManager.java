package com.teambattle.mod.game;

import com.teambattle.mod.economy.BetTracker;
import com.teambattle.mod.economy.EconomyManager;
import com.teambattle.mod.game.EliminationTracker;
import com.teambattle.mod.game.KingManager;
import com.teambattle.mod.team.BattleTeam;
import com.teambattle.mod.team.TeamManager;
import com.teambattle.mod.voice.VoiceChatManager;
import com.teambattle.mod.world.StadiumBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.Blocks;

import java.util.*;

public class GameManager {

    private static final GameManager INSTANCE = new GameManager();
    public static GameManager get() { return INSTANCE; }

    public static final int TOTAL_ROUNDS = 5;
    public static final int STRATEGIZE_TICKS = 20 * 120; // 2 minutes

    private GamePhase phase = GamePhase.LOBBY;
    private GameMode gameMode = GameMode.TEAM_DEATHMATCH;
    private SetupType setupType = SetupType.CONSISTENT_TEAMS;
    private boolean randomizeConsistentTeams = false;

    private int currentRound = 0;
    private int phaseTimer = 0;
    private boolean timerActive = false;

    // Tracks which players are sitting out this round (Random Teams odd-player logic)
    private UUID sittingOutPlayer = null;

    // Kill summary for post-battle
    private final List<String> killLog = new ArrayList<>();

    // Alive players in battle phase (for TDM win detection)
    private final Set<UUID> alivePlayers = new HashSet<>();

    // CTF: flag carriers
    private UUID redFlagCarrier = null;
    private UUID blueFlagCarrier = null;
    private BlockPos redFlagPos = null;
    private BlockPos blueFlagPos = null;

    // DTO: objective item holder
    private UUID objectiveHolder = null;
    private BlockPos objectivePos = null;

    private GameManager() {}

    // -------------------------------------------------------------------------
    // Phase transitions
    // -------------------------------------------------------------------------

    public void startGame(MinecraftServer server, BlockPos stadiumOrigin) {
        ServerLevel level = server.overworld();
        StadiumBuilder.build(level, stadiumOrigin);
        VoiceChatManager.get().createTeamGroups();
        currentRound = 1;
        broadcast(server, "Game starting! Head to the lobby.", ChatFormatting.GOLD);
        sendPlayersToLobby(server);
        assignTeamsForRound(server);
        startPurchasePhase(server);
    }

    private void sendPlayersToLobby(MinecraftServer server) {
        BlockPos lobby = StadiumBuilder.getLobbySpawn();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            player.teleportTo(server.overworld(),
                    lobby.getX() + 0.5, lobby.getY(), lobby.getZ() + 0.5,
                    player.getYRot(), player.getXRot());
        }
    }

    public void startPurchasePhase(MinecraftServer server) {
        phase = GamePhase.PURCHASE;
        killLog.clear();
        BetTracker.get().clear();
        EconomyManager.get().grantRoundCoins();
        StadiumBuilder.restoreCentralWall(server.overworld());

        spawnTeams(server);
        spawnPurchaseChests(server);

        broadcast(server, "=== Round " + currentRound + " — Purchase Phase ===", ChatFormatting.YELLOW);
        broadcast(server, "Use /tb shop to open the item shop, or /tb bet <amount> to gamble.", ChatFormatting.WHITE);

        // Put sitting-out player in spectator
        if (sittingOutPlayer != null) {
            ServerPlayer sp = server.getPlayerList().getPlayer(sittingOutPlayer);
            if (sp != null) {
                sp.setGameMode(GameType.SPECTATOR);
                sp.sendSystemMessage(Component.literal("You are sitting out this round.").withStyle(ChatFormatting.GRAY));
            }
        }

        // Assign voice groups
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            VoiceChatManager.get().assignPlayerToTeamGroup(player.getUUID());
        }
    }

    public void startStrategizePhase(MinecraftServer server) {
        phase = GamePhase.STRATEGIZE;
        phaseTimer = STRATEGIZE_TICKS;
        timerActive = true;
        broadcast(server, "=== Strategize Phase — 2 minutes ===", ChatFormatting.AQUA);
        if (setupType == SetupType.TWO_GODS) {
            broadcast(server, "Two Gods mode: only team owners may speak.", ChatFormatting.GRAY);
            VoiceChatManager.get().applyStrategizeMuting();
        }
    }

    public void startSetupPhase(MinecraftServer server) {
        phase = GamePhase.SETUP;
        timerActive = false;
        VoiceChatManager.get().unmuteAll();
        broadcast(server, "=== Setup Phase — Grab your gear from the chest! ===", ChatFormatting.GREEN);
    }

    public void startBattlePhase(MinecraftServer server) {
        KingManager.get().crownKings(server);
        phase = GamePhase.BATTLE;
        alivePlayers.clear();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!player.getUUID().equals(sittingOutPlayer)) {
                alivePlayers.add(player.getUUID());
                player.setGameMode(GameType.SURVIVAL);
            }
        }

        if (gameMode == GameMode.CAPTURE_THE_FLAG) setupFlags(server);
        else if (gameMode == GameMode.DELIVER_THE_OBJECTIVE) setupObjective(server);

        StadiumBuilder.dropCentralWall(server.overworld());
        broadcast(server, "=== BATTLE! ===", ChatFormatting.RED);
    }

    public void onPlayerDied(MinecraftServer server, ServerPlayer victim) {
        if (phase != GamePhase.BATTLE) return;
        alivePlayers.remove(victim.getUUID());

        if (gameMode == GameMode.TEAM_DEATHMATCH) {
            checkTdmWinCondition(server);
        } else if (gameMode == GameMode.CAPTURE_THE_FLAG) {
            // Drop flag if carrier died
            if (victim.getUUID().equals(redFlagCarrier)) redFlagCarrier = null;
            if (victim.getUUID().equals(blueFlagCarrier)) blueFlagCarrier = null;
        } else if (gameMode == GameMode.DELIVER_THE_OBJECTIVE) {
            if (victim.getUUID().equals(objectiveHolder)) objectiveHolder = null;
        }
    }

    private void checkTdmWinCondition(MinecraftServer server) {
        BattleTeam red = TeamManager.get().getRedTeam();
        BattleTeam blue = TeamManager.get().getBlueTeam();

        boolean redAlive = red.getPlayers().stream().anyMatch(alivePlayers::contains);
        boolean blueAlive = blue.getPlayers().stream().anyMatch(alivePlayers::contains);

        if (!redAlive && blueAlive) endRound(server, blue);
        else if (!blueAlive && redAlive) endRound(server, red);
        else if (!redAlive && !blueAlive) endRound(server, null); // draw
    }

    /** Called when a player captures a flag (CTF mode). */
    public void onFlagCaptured(MinecraftServer server, ServerPlayer player) {
        BattleTeam team = TeamManager.get().getTeamOf(player.getUUID());
        if (team == null) return;
        broadcast(server, player.getName().getString() + " captured the flag! " + team.getName() + " Team wins!", team.getColor());
        endRound(server, team);
    }

    /** Called when a player delivers the objective (DTO mode). */
    public void onObjectiveDelivered(MinecraftServer server, ServerPlayer player) {
        BattleTeam team = TeamManager.get().getTeamOf(player.getUUID());
        if (team == null) return;
        broadcast(server, player.getName().getString() + " delivered the objective! " + team.getName() + " Team wins!", team.getColor());
        endRound(server, team);
    }

    public void endRound(MinecraftServer server, BattleTeam winner) {
        if (winner != null) {
            winner.addRoundWin();
            BattleTeam loser = TeamManager.get().getTeams().stream()
                    .filter(t -> t != winner).findFirst().orElse(null);
            if (loser != null) EconomyManager.get().onLoss(loser);
            EconomyManager.get().resolveBets(winner);
        }
        startPostBattle(server, winner);
    }

    private void startPostBattle(MinecraftServer server, BattleTeam winner) {
        phase = GamePhase.POST_BATTLE;

        if (winner != null) {
            broadcast(server, "=== Round " + currentRound + " Over — " + winner.getName() + " Team Wins! ===", winner.getColor());
        } else {
            broadcast(server, "=== Round " + currentRound + " — Draw! ===", ChatFormatting.YELLOW);
        }

        if (!killLog.isEmpty()) {
            broadcast(server, "Kill Summary:", ChatFormatting.YELLOW);
            for (String entry : killLog) {
                broadcast(server, "  " + entry, ChatFormatting.WHITE);
            }
        }

        for (BattleTeam team : TeamManager.get().getTeams()) {
            broadcast(server, team.getName() + " Team — Coins: " + team.getCoins() + " | Round Wins: " + team.getRoundWins(), team.getColor());
        }

        // MVP announcement
        EliminationTracker.get().getMvp().ifPresent(mvpUuid -> {
            ServerPlayer mvp = server.getPlayerList().getPlayer(mvpUuid);
            String mvpName = mvp != null ? mvp.getName().getString() : mvpUuid.toString();
            int elims = EliminationTracker.get().getEliminations(mvpUuid);
            broadcast(server, "⭐ MVP: " + mvpName + " with " + elims + " elimination" + (elims == 1 ? "" : "s") + "!", ChatFormatting.GOLD);
        });
        EliminationTracker.get().reset();

        if (currentRound >= TOTAL_ROUNDS) {
            endGame(server);
        } else {
            currentRound++;
            // Re-assign sit-out for Random Teams
            if (setupType == SetupType.RANDOM_TEAMS) {
                assignTeamsForRound(server);
            }
        }
    }

    private void endGame(MinecraftServer server) {
        BattleTeam red = TeamManager.get().getRedTeam();
        BattleTeam blue = TeamManager.get().getBlueTeam();
        BattleTeam gameWinner;

        if (red.getRoundWins() != blue.getRoundWins()) {
            gameWinner = red.getRoundWins() > blue.getRoundWins() ? red : blue;
        } else {
            int redKills = red.getPlayers().stream().mapToInt(TeamManager.get()::getKills).sum();
            int blueKills = blue.getPlayers().stream().mapToInt(TeamManager.get()::getKills).sum();
            gameWinner = redKills >= blueKills ? red : blue;
        }

        broadcast(server, "=== GAME OVER — " + gameWinner.getName() + " Team Wins the Match! ===", gameWinner.getColor());
        VoiceChatManager.get().dissolveGroups();
        TeamManager.get().resetKills();
        phase = GamePhase.LOBBY;
        currentRound = 0;
        sittingOutPlayer = null;
    }

    // -------------------------------------------------------------------------
    // Team assignment
    // -------------------------------------------------------------------------

    private void assignTeamsForRound(MinecraftServer server) {
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        sittingOutPlayer = null;

        if (setupType == SetupType.RANDOM_TEAMS && players.size() % 2 != 0) {
            // Randomly pick someone to sit out, rotating so the same person doesn't always sit
            List<UUID> candidates = players.stream().map(Player::getUUID)
                    .filter(uuid -> !uuid.equals(sittingOutPlayer)).toList();
            sittingOutPlayer = candidates.get(new Random().nextInt(candidates.size()));
        } else if (setupType == SetupType.CONSISTENT_TEAMS && players.size() % 2 != 0) {
            // Consistent mode: same spectator each game (last player alphabetically)
            sittingOutPlayer = players.stream()
                    .max(Comparator.comparing(p -> p.getName().getString()))
                    .map(Player::getUUID).orElse(null);
        }

        List<ServerPlayer> activePlayers = players.stream()
                .filter(p -> !p.getUUID().equals(sittingOutPlayer))
                .toList();

        boolean randomize = (setupType == SetupType.RANDOM_TEAMS)
                || (setupType == SetupType.CONSISTENT_TEAMS && randomizeConsistentTeams && currentRound == 1);
        TeamManager.get().assignTeams(activePlayers, setupType, randomize);
    }

    // -------------------------------------------------------------------------
    // Purchase chests
    // -------------------------------------------------------------------------

    private void spawnPurchaseChests(MinecraftServer server) {
        ServerLevel level = server.overworld();
        spawnTeamChest(level, StadiumBuilder.getRedChestPos(), TeamManager.get().getRedTeam());
        spawnTeamChest(level, StadiumBuilder.getBlueChestPos(), TeamManager.get().getBlueTeam());
    }

    private void spawnTeamChest(ServerLevel level, BlockPos pos, BattleTeam team) {
        level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
        if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
            chest.setCustomName(Component.literal(team.getName() + " Team Chest").withStyle(team.getColor()));
            // Pre-stock the chest with a few basic supplies
            chest.setItem(0, new ItemStack(Items.BREAD, 8));
        }
    }

    // -------------------------------------------------------------------------
    // CTF / DTO setup
    // -------------------------------------------------------------------------

    private void setupFlags(MinecraftServer server) {
        ServerLevel level = server.overworld();
        redFlagPos = StadiumBuilder.getRedFlagPos();
        blueFlagPos = StadiumBuilder.getBlueFlagPos();
        // Place colored wool as flag markers
        level.setBlockAndUpdate(redFlagPos, Blocks.RED_WOOL.defaultBlockState());
        level.setBlockAndUpdate(blueFlagPos, Blocks.BLUE_WOOL.defaultBlockState());
        broadcast(server, "CTF: Steal the enemy flag and return it to your base!", ChatFormatting.YELLOW);
    }

    private void setupObjective(MinecraftServer server) {
        ServerLevel level = server.overworld();
        objectivePos = StadiumBuilder.getObjectivePos();
        level.setBlockAndUpdate(objectivePos, Blocks.GOLD_BLOCK.defaultBlockState());
        broadcast(server, "Deliver the Objective: carry the gold block to the enemy base!", ChatFormatting.YELLOW);
    }

    // -------------------------------------------------------------------------
    // Tick
    // -------------------------------------------------------------------------

    public void tick(MinecraftServer server) {
        if (timerActive && phase == GamePhase.STRATEGIZE) {
            phaseTimer--;
            if (phaseTimer <= 0) {
                timerActive = false;
                startSetupPhase(server);
            } else if (phaseTimer == 20 * 30) {
                broadcast(server, "30 seconds left in Strategize phase.", ChatFormatting.AQUA);
            }
        }
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private void spawnTeams(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.getUUID().equals(sittingOutPlayer)) continue;
            BattleTeam team = TeamManager.get().getTeamOf(player.getUUID());
            if (team == null) continue;
            BlockPos spawn = (team == TeamManager.get().getRedTeam())
                    ? StadiumBuilder.getRedSpawn()
                    : StadiumBuilder.getBlueSpawn();
            player.teleportTo(server.overworld(),
                    spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5,
                    player.getYRot(), player.getXRot());
            player.setGameMode(GameType.SURVIVAL);
            player.getInventory().clearContent();
        }
    }

    public void logKill(String killerName, String victimName) {
        killLog.add(killerName + " killed " + victimName);
    }

    private void broadcast(MinecraftServer server, String message, ChatFormatting color) {
        Component msg = Component.literal(message).withStyle(color);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            player.sendSystemMessage(msg);
        }
    }

    /** Opens the shop GUI for a player. */
    public void openShop(ServerPlayer player) {
        if (phase != GamePhase.PURCHASE) {
            player.sendSystemMessage(Component.literal("The shop is only open during the Purchase phase.").withStyle(ChatFormatting.RED));
            return;
        }
        player.openMenu(new net.minecraft.world.MenuProvider() {
            @Override
            public Component getDisplayName() { return Component.literal("Team Battle Shop"); }
            @Override
            public net.minecraft.world.inventory.AbstractContainerMenu createMenu(int id, net.minecraft.world.entity.player.Inventory inv, Player p) {
                return new com.teambattle.mod.shop.ShopMenu(id, inv);
            }
        });
    }

    // -------------------------------------------------------------------------
    // Getters / Setters
    // -------------------------------------------------------------------------

    public GamePhase getPhase() { return phase; }
    public GameMode getGameMode() { return gameMode; }
    public SetupType getSetupType() { return setupType; }
    public int getCurrentRound() { return currentRound; }
    public Set<UUID> getAlivePlayers() { return alivePlayers; }
    public UUID getSittingOutPlayer() { return sittingOutPlayer; }

    public void setGameMode(GameMode mode) { this.gameMode = mode; }
    public void setSetupType(SetupType type) { this.setupType = type; }
    public void setRandomizeConsistentTeams(boolean b) { this.randomizeConsistentTeams = b; }

    public boolean isInProgress() { return phase != GamePhase.LOBBY; }

    // CTF getters
    public BlockPos getRedFlagPos() { return redFlagPos; }
    public BlockPos getBlueFlagPos() { return blueFlagPos; }
    public UUID getRedFlagCarrier() { return redFlagCarrier; }
    public UUID getBlueFlagCarrier() { return blueFlagCarrier; }
    public void setRedFlagCarrier(UUID uuid) { this.redFlagCarrier = uuid; }
    public void setBlueFlagCarrier(UUID uuid) { this.blueFlagCarrier = uuid; }

    // DTO getters
    public BlockPos getObjectivePos() { return objectivePos; }
    public UUID getObjectiveHolder() { return objectiveHolder; }
    public void setObjectiveHolder(UUID uuid) { this.objectiveHolder = uuid; }
}
