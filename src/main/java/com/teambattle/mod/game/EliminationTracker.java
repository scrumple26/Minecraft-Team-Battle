package com.teambattle.mod.game;

import java.util.*;

/**
 * Tracks damage dealt by each player to each victim.
 * An elimination is awarded when a victim dies and an attacker
 * dealt at least 1/3 of the total damage that victim received.
 */
public class EliminationTracker {

    private static final EliminationTracker INSTANCE = new EliminationTracker();
    public static EliminationTracker get() { return INSTANCE; }

    // victim UUID -> (attacker UUID -> total damage dealt)
    private final Map<UUID, Map<UUID, Float>> damageLog = new HashMap<>();

    // attacker UUID -> elimination count this round
    private final Map<UUID, Integer> eliminations = new HashMap<>();

    private EliminationTracker() {}

    /** Record damage dealt by attacker to victim. */
    public void recordDamage(UUID attacker, UUID victim, float amount) {
        damageLog.computeIfAbsent(victim, k -> new HashMap<>())
                 .merge(attacker, amount, Float::sum);
    }

    /**
     * Called when victim dies. Awards eliminations to anyone who
     * dealt >= 1/3 of the victim's total received damage.
     *
     * @return list of UUIDs that earned an elimination
     */
    public List<UUID> processEliminations(UUID victim) {
        Map<UUID, Float> attackers = damageLog.remove(victim);
        if (attackers == null || attackers.isEmpty()) return List.of();

        float totalDamage = attackers.values().stream().reduce(0f, Float::sum);
        float threshold = totalDamage / 3f;

        List<UUID> earners = new ArrayList<>();
        for (Map.Entry<UUID, Float> entry : attackers.entrySet()) {
            if (entry.getValue() >= threshold) {
                eliminations.merge(entry.getKey(), 1, Integer::sum);
                earners.add(entry.getKey());
            }
        }
        return earners;
    }

    public int getEliminations(UUID playerUuid) {
        return eliminations.getOrDefault(playerUuid, 0);
    }

    /** Returns the player UUID with the most eliminations, or empty if none. */
    public Optional<UUID> getMvp() {
        return eliminations.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey);
    }

    public void reset() {
        damageLog.clear();
        eliminations.clear();
    }
}
