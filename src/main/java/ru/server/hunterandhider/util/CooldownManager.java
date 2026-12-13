package ru.server.hunterandhider.util;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Simple per-player cooldown storage. Cooldowns are stored in memory and
 * expire automatically; they are reset between rounds.
 */
public final class CooldownManager {

    private final Map<UUID, Map<String, Long>> cooldowns = new HashMap<>();

    public boolean isReady(UUID playerId, String key) {
        return getRemainingMillis(playerId, key) <= 0L;
    }

    public long getRemainingMillis(UUID playerId, String key) {
        Map<String, Long> playerCooldowns = cooldowns.get(playerId);
        if (playerCooldowns == null) {
            return 0L;
        }
        Long until = playerCooldowns.get(key);
        if (until == null) {
            return 0L;
        }
        long remaining = until - System.currentTimeMillis();
        if (remaining <= 0L) {
            playerCooldowns.remove(key);
            if (playerCooldowns.isEmpty()) {
                cooldowns.remove(playerId);
            }
            return 0L;
        }
        return remaining;
    }

    public long getRemainingSeconds(UUID playerId, String key) {
        return Math.max(0L, (getRemainingMillis(playerId, key) + 999L) / 1000L);
    }

    public void set(UUID playerId, String key, long durationMillis) {
        if (durationMillis <= 0L) {
            return;
        }
        cooldowns.computeIfAbsent(playerId, ignored -> new HashMap<>())
                .put(key, System.currentTimeMillis() + durationMillis);
    }

    public void clear(UUID playerId) {
        cooldowns.remove(playerId);
    }

    public void clearAll() {
        cooldowns.clear();
    }
}
