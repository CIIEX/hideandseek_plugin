package ru.server.hunterandhider.effects;

import org.bukkit.entity.Player;
import ru.server.hunterandhider.HunterAndHider;
import ru.server.hunterandhider.config.ConfigManager;
import ru.server.hunterandhider.game.GameManager;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Plays the vanilla Warden heartbeat to each Hider based on the distance to
 * the nearest active Hunter. Playback is individual and uses timestamps
 * instead of per-player scheduler tasks.
 */
public final class HeartbeatService {

    private final HunterAndHider plugin;
    private final GameManager gameManager;
    private final Map<UUID, Long> nextPlay = new HashMap<>();

    public HeartbeatService(HunterAndHider plugin, GameManager gameManager) {
        this.plugin = plugin;
        this.gameManager = gameManager;
    }

    public void update() {
        ConfigManager config = plugin.getConfigManager();
        if (!config.isHeartbeatEnabled() || !gameManager.isGameRunning()) {
            nextPlay.clear();
            return;
        }
        long now = System.currentTimeMillis();
        double radius = config.getHeartbeatDetectionRadius();
        double radiusSquared = radius * radius;
        double maxIntensityDistance = config.getHeartbeatMaxIntensityDistance();
        double range = Math.max(0.001, radius - maxIntensityDistance);

        for (Player hider : gameManager.getActiveHiders()) {
            UUID hiderId = hider.getUniqueId();
            Player nearest = findNearestHunter(hider);
            if (nearest == null) {
                nextPlay.remove(hiderId);
                continue;
            }
            double distanceSquared = hider.getLocation().distanceSquared(nearest.getLocation());
            if (distanceSquared > radiusSquared) {
                nextPlay.remove(hiderId);
                continue;
            }
            double distance = Math.sqrt(distanceSquared);
            double intensity = clamp((radius - distance) / range, 0.0, 1.0);

            long maxInterval = config.getHeartbeatMaxIntervalMs();
            long minInterval = config.getHeartbeatMinIntervalMs();
            long interval = Math.round(maxInterval + (minInterval - maxInterval) * intensity);
            double minVolume = config.getHeartbeatMinVolume();
            double maxVolume = config.getHeartbeatMaxVolume();
            float volume = (float) (minVolume + (maxVolume - minVolume) * intensity);

            Long next = nextPlay.get(hiderId);
            if (next == null || now >= next) {
                hider.playSound(hider.getLocation(), config.getHeartbeatSound(), volume, 1.0f);
                nextPlay.put(hiderId, now + interval);
            }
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

    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    public void clear(Player player) {
        if (player != null) {
            nextPlay.remove(player.getUniqueId());
        }
    }

    public void clearAll() {
        nextPlay.clear();
    }
}
