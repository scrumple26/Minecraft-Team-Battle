package com.teambattle.mod.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.teambattle.mod.economy.EconomyManager;
import com.teambattle.mod.game.GameManager;
import com.teambattle.mod.game.GameMode;
import com.teambattle.mod.game.GamePhase;
import com.teambattle.mod.game.KingManager;
import com.teambattle.mod.game.SetupType;
import com.teambattle.mod.team.BattleTeam;
import com.teambattle.mod.team.TeamManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public class TeamBattleCommand {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("tb")
            // /tb start <x> <y> <z>  — build stadium at coords and start game
            .then(Commands.literal("start")
                .requires(src -> src.hasPermission(2))
                .then(Commands.argument("x", IntegerArgumentType.integer())
                .then(Commands.argument("y", IntegerArgumentType.integer())
                .then(Commands.argument("z", IntegerArgumentType.integer())
                .executes(ctx -> {
                    int x = IntegerArgumentType.getInteger(ctx, "x");
                    int y = IntegerArgumentType.getInteger(ctx, "y");
                    int z = IntegerArgumentType.getInteger(ctx, "z");
                    GameManager.get().startGame(ctx.getSource().getServer(), new BlockPos(x, y, z));
                    return 1;
                })))))

            // /tb phase <purchase|strategize|setup|battle>
            .then(Commands.literal("phase")
                .requires(src -> src.hasPermission(2))
                .then(Commands.argument("name", StringArgumentType.word())
                .executes(ctx -> {
                    String name = StringArgumentType.getString(ctx, "name").toLowerCase();
                    var server = ctx.getSource().getServer();
                    switch (name) {
                        case "purchase"   -> GameManager.get().startPurchasePhase(server);
                        case "strategize" -> GameManager.get().startStrategizePhase(server);
                        case "setup"      -> GameManager.get().startSetupPhase(server);
                        case "battle"     -> GameManager.get().startBattlePhase(server);
                        default -> ctx.getSource().sendFailure(Component.literal("Unknown phase: " + name));
                    }
                    return 1;
                })))

            // /tb mode <ctf|tdm|dto>
            .then(Commands.literal("mode")
                .requires(src -> src.hasPermission(2))
                .then(Commands.argument("mode", StringArgumentType.word())
                .executes(ctx -> {
                    String mode = StringArgumentType.getString(ctx, "mode").toLowerCase();
                    switch (mode) {
                        case "ctf" -> GameManager.get().setGameMode(GameMode.CAPTURE_THE_FLAG);
                        case "tdm" -> GameManager.get().setGameMode(GameMode.TEAM_DEATHMATCH);
                        case "dto" -> GameManager.get().setGameMode(GameMode.DELIVER_THE_OBJECTIVE);
                        default -> { ctx.getSource().sendFailure(Component.literal("Unknown mode. Use: ctf, tdm, dto")); return 0; }
                    }
                    ctx.getSource().sendSuccess(() -> Component.literal("Game mode set to: " + mode.toUpperCase()), true);
                    return 1;
                })))

            // /tb setup <consistent|random|twogods>
            .then(Commands.literal("setup")
                .requires(src -> src.hasPermission(2))
                .then(Commands.argument("type", StringArgumentType.word())
                .executes(ctx -> {
                    String type = StringArgumentType.getString(ctx, "type").toLowerCase();
                    switch (type) {
                        case "consistent" -> GameManager.get().setSetupType(SetupType.CONSISTENT_TEAMS);
                        case "random"     -> GameManager.get().setSetupType(SetupType.RANDOM_TEAMS);
                        case "twogods"    -> GameManager.get().setSetupType(SetupType.TWO_GODS);
                        default -> { ctx.getSource().sendFailure(Component.literal("Use: consistent, random, twogods")); return 0; }
                    }
                    ctx.getSource().sendSuccess(() -> Component.literal("Setup type set to: " + type), true);
                    return 1;
                })))

            // /tb win <red|blue>  — manually declare a winner for testing
            .then(Commands.literal("win")
                .requires(src -> src.hasPermission(2))
                .then(Commands.argument("team", StringArgumentType.word())
                .executes(ctx -> {
                    String teamName = StringArgumentType.getString(ctx, "team").toLowerCase();
                    BattleTeam winner = teamName.equals("red")
                            ? TeamManager.get().getRedTeam()
                            : TeamManager.get().getBlueTeam();
                    GameManager.get().endRound(ctx.getSource().getServer(), winner);
                    return 1;
                })))

            // /tb shop — opens the purchase GUI
            .then(Commands.literal("shop")
                .executes(ctx -> {
                    if (!(ctx.getSource().getEntity() instanceof ServerPlayer player)) return 0;
                    GameManager.get().openShop(player);
                    return 1;
                }))

            // /tb bet <amount>
            .then(Commands.literal("bet")
                .then(Commands.argument("amount", IntegerArgumentType.integer(1))
                .executes(ctx -> {
                    if (!(ctx.getSource().getEntity() instanceof ServerPlayer player)) return 0;
                    if (GameManager.get().getPhase() != GamePhase.PURCHASE) {
                        ctx.getSource().sendFailure(Component.literal("You can only bet during the purchase phase."));
                        return 0;
                    }
                    int amount = IntegerArgumentType.getInteger(ctx, "amount");
                    EconomyManager.get().placeBet(player, amount);
                    return 1;
                })))

            // /tb coins  — check your team's coin balance
            .then(Commands.literal("coins")
                .executes(ctx -> {
                    if (!(ctx.getSource().getEntity() instanceof ServerPlayer player)) return 0;
                    BattleTeam team = TeamManager.get().getTeamOf(player.getUUID());
                    if (team == null) {
                        ctx.getSource().sendFailure(Component.literal("You are not on a team."));
                        return 0;
                    }
                    ctx.getSource().sendSuccess(() -> Component.literal(
                            team.getName() + " Team Coins: " + team.getCoins()), false);
                    return 1;
                }))

            // /tb assign <player> <red|blue> — manually put a player on a team
            .then(Commands.literal("assign")
                .requires(src -> src.hasPermission(2))
                .then(Commands.argument("player", EntityArgument.player())
                .then(Commands.argument("team", StringArgumentType.word())
                .executes(ctx -> {
                    ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                    String teamName = StringArgumentType.getString(ctx, "team").toLowerCase();
                    BattleTeam team = teamName.equals("red")
                            ? TeamManager.get().getRedTeam()
                            : TeamManager.get().getBlueTeam();
                    BattleTeam other = teamName.equals("red")
                            ? TeamManager.get().getBlueTeam()
                            : TeamManager.get().getRedTeam();
                    other.removePlayer(target.getUUID());
                    team.addPlayer(target.getUUID());
                    ctx.getSource().sendSuccess(() -> Component.literal(
                            target.getName().getString() + " assigned to " + team.getName() + " Team."), true);
                    return 1;
                }))))

            // /tb king <player> — manually assign a King
            .then(Commands.literal("king")
                .requires(src -> src.hasPermission(2))
                .then(Commands.argument("player", EntityArgument.player())
                .executes(ctx -> {
                    ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                    BattleTeam team = TeamManager.get().getTeamOf(target.getUUID());
                    if (team == null) {
                        ctx.getSource().sendFailure(Component.literal(target.getName().getString() + " is not on a team."));
                        return 0;
                    }
                    KingManager.get().assignKing(ctx.getSource().getServer(), team, target.getUUID());
                    ctx.getSource().sendSuccess(() -> Component.literal(
                            target.getName().getString() + " is now King of the " + team.getName() + " Team."), true);
                    return 1;
                })))

            // /tb status
            .then(Commands.literal("status")
                .executes(ctx -> {
                    GameManager gm = GameManager.get();
                    ctx.getSource().sendSuccess(() -> Component.literal(
                            "Phase: " + gm.getPhase() +
                            " | Round: " + gm.getCurrentRound() + "/" + GameManager.TOTAL_ROUNDS +
                            " | Mode: " + gm.getGameMode() +
                            " | Setup: " + gm.getSetupType()), false);
                    return 1;
                }))
        );
    }
}
