package com.teambattle.mod.event;

import com.teambattle.mod.economy.EconomyManager;
import com.teambattle.mod.game.EliminationTracker;
import com.teambattle.mod.game.GameManager;
import com.teambattle.mod.game.GameMode;
import com.teambattle.mod.game.GamePhase;
import com.teambattle.mod.game.KingManager;
import com.teambattle.mod.game.SetupType;
import com.teambattle.mod.team.BattleTeam;
import com.teambattle.mod.team.TeamManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import java.util.List;
import java.util.UUID;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.ServerChatEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public class GameEventHandler {

    /** Server tick — drives the strategize countdown. */
    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.getServer() != null) {
            GameManager.get().tick(event.getServer());
        }
    }

    /** Track damage dealt per attacker for elimination calculations. */
    @SubscribeEvent
    public void onLivingHurt(LivingHurtEvent event) {
        if (GameManager.get().getPhase() != GamePhase.BATTLE) return;
        if (!(event.getEntity() instanceof ServerPlayer victim)) return;
        if (!(event.getSource().getEntity() instanceof ServerPlayer attacker)) return;

        BattleTeam attackerTeam = TeamManager.get().getTeamOf(attacker.getUUID());
        BattleTeam victimTeam = TeamManager.get().getTeamOf(victim.getUUID());
        if (attackerTeam == null || attackerTeam == victimTeam) return;

        EliminationTracker.get().recordDamage(attacker.getUUID(), victim.getUUID(), event.getAmount());
    }

    /** Process eliminations on death, award coins, notify game logic. */
    @SubscribeEvent
    public void onLivingDeath(LivingDeathEvent event) {
        if (GameManager.get().getPhase() != GamePhase.BATTLE) return;
        if (!(event.getEntity() instanceof ServerPlayer victim)) return;

        // Process eliminations — anyone who dealt >= 1/3 damage gets credit
        List<UUID> eliminators = EliminationTracker.get().processEliminations(victim.getUUID());
        for (UUID elimUuid : eliminators) {
            EconomyManager.get().onKill(elimUuid);
            ServerPlayer elim = event.getSource().getServer() != null
                    ? event.getSource().getServer().getPlayerList().getPlayer(elimUuid) : null;
            if (elim != null) {
                GameManager.get().logKill(elim.getName().getString(), victim.getName().getString());
            }
        }

        KingManager.get().onKingDied(event.getSource().getServer(), victim);
        GameManager.get().onPlayerDied(event.getSource().getServer(), victim);
    }

    /**
     * CTF: right-clicking a flag block picks it up.
     * DTO: right-clicking the objective block picks it up.
     */
    @SubscribeEvent
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (GameManager.get().getPhase() != GamePhase.BATTLE) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        BlockPos pos = event.getPos();
        GameMode mode = GameManager.get().getGameMode();

        if (mode == GameMode.CAPTURE_THE_FLAG) {
            handleFlagPickup(player, pos, event);
        } else if (mode == GameMode.DELIVER_THE_OBJECTIVE) {
            handleObjectivePickup(player, pos, event);
        }
    }

    private void handleFlagPickup(ServerPlayer player, BlockPos pos, PlayerInteractEvent.RightClickBlock event) {
        BattleTeam playerTeam = TeamManager.get().getTeamOf(player.getUUID());
        if (playerTeam == null) return;

        GameManager gm = GameManager.get();
        boolean isRedFlag = pos.equals(gm.getRedFlagPos());
        boolean isBlueFlag = pos.equals(gm.getBlueFlagPos());

        if (!isRedFlag && !isBlueFlag) return;
        event.setCanceled(true);

        BattleTeam redTeam = TeamManager.get().getRedTeam();
        BattleTeam blueTeam = TeamManager.get().getBlueTeam();

        // Can only pick up the ENEMY flag
        if (isRedFlag && playerTeam == blueTeam && gm.getRedFlagCarrier() == null) {
            gm.setRedFlagCarrier(player.getUUID());
            player.getLevel().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            broadcast(player, player.getName().getString() + " picked up the Red Flag!", ChatFormatting.RED);
        } else if (isBlueFlag && playerTeam == redTeam && gm.getBlueFlagCarrier() == null) {
            gm.setBlueFlagCarrier(player.getUUID());
            player.getLevel().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            broadcast(player, player.getName().getString() + " picked up the Blue Flag!", ChatFormatting.BLUE);
        } else if (isRedFlag && playerTeam == redTeam) {
            // Red player touching their own flag = returning it (if stolen)
            // (flag is already at base if block exists — nothing to do)
        }

        // Check if carrier is at their own base to capture
        checkFlagCapture(player);
    }

    private void checkFlagCapture(ServerPlayer player) {
        GameManager gm = GameManager.get();
        BattleTeam team = TeamManager.get().getTeamOf(player.getUUID());
        if (team == null) return;

        boolean carryingFlag = team == TeamManager.get().getRedTeam()
                ? player.getUUID().equals(gm.getBlueFlagCarrier())
                : player.getUUID().equals(gm.getRedFlagCarrier());

        if (!carryingFlag) return;

        BlockPos base = (team == TeamManager.get().getRedTeam())
                ? gm.getRedFlagPos()
                : gm.getBlueFlagPos();

        if (player.blockPosition().closerThan(base, 3)) {
            gm.onFlagCaptured(player.getServer(), player);
        }
    }

    private void handleObjectivePickup(ServerPlayer player, BlockPos pos, PlayerInteractEvent.RightClickBlock event) {
        GameManager gm = GameManager.get();
        if (!pos.equals(gm.getObjectivePos())) return;
        if (gm.getObjectiveHolder() != null) return;

        event.setCanceled(true);
        gm.setObjectiveHolder(player.getUUID());
        player.getLevel().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        broadcast(player, player.getName().getString() + " picked up the Objective!", ChatFormatting.GOLD);
    }

    /** Check if objective carrier reaches enemy base (DTO). */
    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (GameManager.get().getPhase() != GamePhase.BATTLE) return;
        if (GameManager.get().getGameMode() != GameMode.DELIVER_THE_OBJECTIVE) return;
        if (!(event.player instanceof ServerPlayer player)) return;

        GameManager gm = GameManager.get();
        if (!player.getUUID().equals(gm.getObjectiveHolder())) return;

        BattleTeam team = TeamManager.get().getTeamOf(player.getUUID());
        if (team == null) return;

        // Enemy base = opposite team's spawn
        BlockPos enemyBase = (team == TeamManager.get().getRedTeam())
                ? com.teambattle.mod.world.StadiumBuilder.getBlueSpawn()
                : com.teambattle.mod.world.StadiumBuilder.getRedSpawn();

        if (player.blockPosition().closerThan(enemyBase, 3)) {
            gm.onObjectiveDelivered(player.getServer(), player);
        }
    }

    /**
     * Team-only chat during all active game phases.
     * In Two Gods STRATEGIZE: only kings can speak (already enforced by voice chat,
     * but also block text chat here).
     */
    @SubscribeEvent
    public void onChat(ServerChatEvent event) {
        GamePhase phase = GameManager.get().getPhase();
        if (phase == GamePhase.LOBBY || phase == GamePhase.POST_BATTLE) return;

        Player player = event.getPlayer();
        BattleTeam senderTeam = TeamManager.get().getTeamOf(player.getUUID());
        if (senderTeam == null) return;

        // Two Gods strategize: block non-kings
        if (phase == GamePhase.STRATEGIZE && GameManager.get().getSetupType() == SetupType.TWO_GODS) {
            if (!player.getUUID().equals(senderTeam.getKing())) {
                event.setCanceled(true);
                if (player instanceof ServerPlayer sp) {
                    sp.sendSystemMessage(Component.literal("[Two Gods] Only your team owner may speak during strategy phase.")
                            .withStyle(ChatFormatting.RED));
                }
                return;
            }
        }

        // Route message to team-only
        event.setCanceled(true);
        String prefix = "[" + senderTeam.getName() + "] ";
        Component teamMsg = Component.literal(prefix + player.getName().getString() + ": " + event.getMessage().getString())
                .withStyle(senderTeam.getColor());

        if (player.getServer() != null) {
            for (ServerPlayer teammate : player.getServer().getPlayerList().getPlayers()) {
                BattleTeam teammateTeam = TeamManager.get().getTeamOf(teammate.getUUID());
                if (teammateTeam == senderTeam) {
                    teammate.sendSystemMessage(teamMsg);
                }
            }
        }
    }

    private void broadcast(ServerPlayer player, String message, ChatFormatting color) {
        if (player.getServer() == null) return;
        Component msg = Component.literal(message).withStyle(color);
        player.getServer().getPlayerList().getPlayers().forEach(p -> p.sendSystemMessage(msg));
    }
}
