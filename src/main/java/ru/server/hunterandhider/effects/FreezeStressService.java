package ru.server.hunterandhider.effects;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import ru.server.hunterandhider.HunterAndHider;
import ru.server.hunterandhider.config.ConfigManager;
import ru.server.hunterandhider.game.GameManager;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Applies the vanilla freezing visual effect to Hiders as a Hunter gets
 * closer. Freeze ticks are changed gradually and the player's original freeze
 * state is restored afterwards.
 */
public final class FreezeStressService {

    private static final int MAX_NATURAL_FREEZE_TICKS = 140;

    private final HunterAndHider plugin;
    private final GameManager gameManager;
    private final Map<UUID, StressState> states = new HashMap<>();

    public FreezeStressService(HunterAndHider plugin, GameManager gameManager) {
        this.plugin = plugin;
        this.gameManager = gameManager;
    }

    private static final class StressState {
        private int baseline;
        private int stressTicks;

        private StressState(int baseline, int stressTicks) {
            this.baseline = Math.max(0, baseline);
            this.stressTicks = Math.max(0, stressTicks);
        }
    }

    public void update() {
        ConfigManager config = plugin.getConfigManager();
        if (!config.isStressEnabled() || !gameManager.isGameRunning()) {
            clearAll();
            return;
        }
        double radius = config.getStressDetectionRadius();
        double radiusSquared = radius * radius;
        double maxIntensityDistance = config.getStressMaxIntensityDistance();
        double range = Math.max(0.001, radius - maxIntensityDistance);

        for (Player hider : gameManager.getActiveHiders()) {
            UUID hiderId = hider.getUniqueId();
            Player nearest = findNearestHunter(hider);
            if (nearest == null) {
                clear(hider);
                continue;
            }
            double distanceSquared = hider.getLocation().distanceSquared(nearest.getLocation());
            if (distanceSquared > radiusSquared) {
                clear(hider);
                continue;
            }
            double distance = Math.sqrt(distanceSquared);
            double intensity = clamp((radius - distance) / range, 0.0, 1.0);
            int target = (int) Math.round(config.getMaxFreezeTicks() * intensity);

            StressState state = states.get(hiderId);
            if (state == null) {
                state = new StressState(hider.getFreezeTicks(), 0);
                states.put(hiderId, state);
            }
            int current = hider.getFreezeTicks();
            // If another mechanic raised freeze ticks above our value, shift the
            // baseline so that mechanic's state is preserved.
            if (current > state.baseline + state.stressTicks) {
                state = new StressState(current - state.stressTicks, state.stressTicks);
            }
            int nextStress = approach(state.stressTicks, target, config.getTransitionSpeed());
            int newValue = Math.min(MAX_NATURAL_FREEZE_TICKS, state.baseline + nextStress);
            hider.setFreezeTicks(Math.max(0, newValue));
            states.put(hiderId, new StressState(state.baseline, nextStress));
        }
    }

    private Player findNearestHunter(Player hider) {
        Player nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (Player hunter : gameManager.getActiveHunters()) {
            if (!hunter.getWorld().equals(hider.getWorld())) {
                continue;
            }
            double distance = hider.getLocation().distanceSquared(hunter.getLocation());
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = hunter;
            }
        }
        return nearest;
    }

    private int approach(int current, int target, int step) {
        if (current < target) {
            return Math.min(target, current + step);
        }
        if (current > target) {
            return Math.max(target, current - step);
        }
        return current;
    }

    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    /**
     * @return intensity between 0 and 1 for the given distance.
     */
    public double calculateFreezeIntensity(double distance) {
        ConfigManager config = plugin.getConfigManager();
        double radius = config.getStressDetectionRadius();
        if (distance >= radius) {
            return 0.0;
        }
        double range = Math.max(0.001, radius - config.getStressMaxIntensityDistance());
        return clamp((radius - distance) / range, 0.0, 1.0);
    }

    /**
     * Applies freeze ticks directly. Used for manual/testing purposes.
     */
    public void applyFreezeStress(Player hider, int freezeTicks) {
        if (hider == null) {
            return;
        }
        hider.setFreezeTicks(Math.max(0, Math.min(MAX_NATURAL_FREEZE_TICKS, freezeTicks)));
    }

    public boolean isStressActive(UUID playerId) {
        return playerId != null && states.containsKey(playerId);
    }

    /**
     * @return baseline + stress ticks currently applied by this service.
     */
    public int getAppliedTotal(UUID playerId) {
        StressState state = states.get(playerId);
        return state == null ? 0 : state.baseline + state.stressTicks;
    }

    /**
     * Restores the player's original freeze state and removes stress tracking.
     */
    public void clear(Player hider) {
        if (hider == null) {
            return;
        }
        StressState state = states.remove(hider.getUniqueId());
        if (state != null) {
            hider.setFreezeTicks(Math.max(0, Math.min(MAX_NATURAL_FREEZE_TICKS, state.baseline)));
        }
    }

    public void restorePreviousFreezeState(Player hider) {
        clear(hider);
    }

    public void clearAll() {
        for (UUID playerId : new HashSet<>(states.keySet())) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) {
                clear(player);
            } else {
                states.remove(playerId);
            }
        }
        states.clear();
    }
}
