package ru.server.hunterandhider.effects;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import ru.server.hunterandhider.HunterAndHider;

/**
 * Central scheduler for the heartbeat and freezing stress effects.
 * A single repeating task drives both services; no per-player tasks exist.
 */
public final class EffectManager {

    private final HunterAndHider plugin;
    private final HeartbeatService heartbeatService;
    private final FreezeStressService freezeStressService;
    private BukkitTask task;

    public EffectManager(HunterAndHider plugin, HeartbeatService heartbeatService,
                         FreezeStressService freezeStressService) {
        this.plugin = plugin;
        this.heartbeatService = heartbeatService;
        this.freezeStressService = freezeStressService;
    }

    public void start() {
        stopTask();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 10L, 5L);
    }

    public void stop() {
        stopTask();
        heartbeatService.clearAll();
        freezeStressService.clearAll();
    }

    private void stopTask() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    private void tick() {
        if (!plugin.getGameManager().isGameRunning()) {
            return;
        }
        heartbeatService.update();
        freezeStressService.update();
    }

    /**
     * Clears per-round effect state without cancelling the task.
     */
    public void reset() {
        heartbeatService.clearAll();
        freezeStressService.clearAll();
    }

    public void handleQuit(Player player) {
        heartbeatService.clear(player);
        freezeStressService.clear(player);
    }

    public void handleDeath(Player player) {
        heartbeatService.clear(player);
        freezeStressService.clear(player);
    }

    public void cleanup() {
        stop();
    }

    public HeartbeatService getHeartbeatService() {
        return heartbeatService;
    }

    public FreezeStressService getFreezeStressService() {
        return freezeStressService;
    }
}
