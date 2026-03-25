package com.teambattle.mod.team;

import net.minecraft.ChatFormatting;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class BattleTeam {

    private final String name;
    private final ChatFormatting color;
    private final List<UUID> players = new ArrayList<>();
    private UUID king;
    private int coins;
    private int roundWins;

    public BattleTeam(String name, ChatFormatting color) {
        this.name = name;
        this.color = color;
        this.coins = 0;
        this.roundWins = 0;
    }

    public void addPlayer(UUID uuid) {
        if (!players.contains(uuid)) players.add(uuid);
    }

    public void removePlayer(UUID uuid) {
        players.remove(uuid);
    }

    public void addCoins(int amount) {
        coins += amount;
    }

    public boolean spendCoins(int amount) {
        if (coins >= amount) {
            coins -= amount;
            return true;
        }
        return false;
    }

    public void addRoundWin() {
        roundWins++;
    }

    public void reset() {
        coins = 0;
        roundWins = 0;
        king = null;
        players.clear();
    }

    // Getters
    public String getName() { return name; }
    public ChatFormatting getColor() { return color; }
    public List<UUID> getPlayers() { return players; }
    public UUID getKing() { return king; }
    public int getCoins() { return coins; }
    public int getRoundWins() { return roundWins; }

    public void setKing(UUID king) { this.king = king; }
}
