package ru.server.hunterandhider.hunter;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import ru.server.hunterandhider.HunterAndHider;
import ru.server.hunterandhider.config.ConfigManager;
import ru.server.hunterandhider.game.GameManager;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Speed accumulation for Hunters.
 *
 * The mechanic only accumulates while exactly one Hunter is active (unless
 * configured otherwise). After the configured delay without a successful hit
 * the Hunter gains Speed I, and the level increases every interval up to the
 * configured maximum. A successful hit resets the timer and starts a longer
 * delay.
 */
public final class HunterSpeedService {

    private static final long TICK_INTERVAL = 20L;
    private static final int EFFECT_DURATION_TICKS = 40;

    private final HunterAndHider plugin;
    private final GameManager gameManager;
    private final Map<UUID, HunterSpeedState> states = new HashMap<>();
    private BukkitTask task;

    public HunterSpeedService(HunterAndHider plugin, GameManager gameManager) {
        this.plugin = plugin;
        this.gameManager = gameManager;
    }

    public void start() {
        stopTask();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::checkHunterCount,
                TICK_INTERVAL, TICK_INTERVAL);
    }

    public void stop() {
        stopTask();
        stopAll();
    }

    private void stopTask() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    public void startSpeedTracking(Player hunter) {
        if (hunter == null || !plugin.getConfigManager().isHunterSpeedEnabled()) {
            return;
        }
        states.computeIfAbsent(hunter.getUniqueId(),
                ignored -> new HunterSpeedState(System.currentTimeMillis(),
                        plugin.getConfigManager().getInitialDelaySeconds() * 1000L));
    }

    public void stopSpeedTracking(Player hunter) {
        if (hunter == null) {
            return;
        }
        HunterSpeedState state = states.remove(hunter.getUniqueId());
        if (state != null) {
            removePluginSpeedEffect(hunter);
        }
    }

    /**
     * Called when a Hunter successfully damages a Hider.
     */
    public void onSuccessfulHit(Player hunter, Player hider) {
        if (hunter == null || hider == null) {
            return;
        }
        ConfigManager config = plugin.getConfigManager();
        if (!config.isHunterSpeedEnabled() || !gameManager.isGameRunning()) {
            return;
        }
        if (config.requiresExactlyOneHunter() && gameManager.getActiveHunters().size() != 1) {
            return;
        }
        HunterSpeedState state = states.computeIfAbsent(hunter.getUniqueId(),
                ignored -> new HunterSpeedState(System.currentTimeMillis(),
                        config.getInitialDelaySeconds() * 1000L));
        long now = System.currentTimeMillis();
        state.setLastHitTime(now);
        state.setWaitingAfterHit(true);
        state.setSpeedStartTime(now + config.getAfterHitDelaySeconds() * 1000L);
        removePluginSpeedEffect(hunter);
        plugin.getMessageManager().send(hunter, "speed.reset");
    }

    /**
     * Resets accumulation and removes the plugin-owned Speed effect.
     */
    public void resetSpeed(Player hunter) {
        if (hunter == null) {
            return;
        }
        removePluginSpeedEffect(hunter);
        HunterSpeedState state = states.get(hunter.getUniqueId());
        if (state != null) {
            state.setWaitingAfterHit(false);
            state.setSpeedStartTime(System.currentTimeMillis()
                    + plugin.getConfigManager().getInitialDelaySeconds() * 1000L);
        }
    }

    /**
     * Recalculates and applies the current speed level.
     */
    public void updateSpeedLevel(Player hunter) {
        if (hunter == null || !hunter.isOnline()) {
            return;
        }
        HunterSpeedState state = states.get(hunter.getUniqueId());
        if (state == null) {
            return;
        }
        ConfigManager config = plugin.getConfigManager();
        long now = System.currentTimeMillis();
        if (state.isWaitingAfterHit()) {
            if (now < state.getSpeedStartTime()) {
                removePluginSpeedEffect(hunter);
                return;
            }
            state.setWaitingAfterHit(false);
        }
        long elapsed = now - state.getSpeedStartTime();
        if (elapsed < 0L) {
            removePluginSpeedEffect(hunter);
            return;
        }
        int level = 1 + (int) (elapsed / Math.max(1L,
                config.getIncreaseIntervalSeconds() * 1000L));
        level = Math.min(level, config.getMaxSpeedLevel());
        applySpeed(hunter, state, level);
    }

    private void applySpeed(Player hunter, HunterSpeedState state, int level) {
        int amplifier = Math.max(0, level - 1);
        PotionEffect current = hunter.getPotionEffect(PotionEffectType.SPEED);
        if (current != null) {
            if (current.getAmplifier() > amplifier) {
                // Do not replace a stronger external effect with a weaker one.
                state.setAppliedAmplifier(-1);
                return;
            }
            if (current.getAmplifier() == amplifier && current.getDuration() > EFFECT_DURATION_TICKS + 5) {
                // External effect with the same level and a longer duration.
                state.setAppliedAmplifier(-1);
                return;
            }
        }
        boolean showParticles = false;
        hunter.addPotionEffect(new PotionEffect(PotionEffectType.SPEED,
                EFFECT_DURATION_TICKS, amplifier, false, showParticles, true));
        state.setAppliedAmplifier(amplifier);
        if (state.getAppliedLevel() != level) {
            state.setAppliedLevel(level);
            plugin.getMessageManager().send(hunter, "speed.level-up",
                    "%level%", String.valueOf(level));
        }
    }

    /**
     * Removes only the Speed effect granted by this service.
     */
    public void removePluginSpeedEffect(Player hunter) {
        if (hunter == null) {
            return;
        }
        HunterSpeedState state = states.get(hunter.getUniqueId());
        PotionEffect current = hunter.getPotionEffect(PotionEffectType.SPEED);
        if (current != null && state != null
                && current.getAmplifier() == state.getAppliedAmplifier()
                && current.getDuration() <= EFFECT_DURATION_TICKS + 5) {
            hunter.removePotionEffect(PotionEffectType.SPEED);
        }
        if (state != null) {
            state.setAppliedAmplifier(-1);
            state.setAppliedLevel(0);
        }
    }

    /**
     * Centralized check of the active Hunter count. Runs once per second.
     */
    public void checkHunterCount() {
        ConfigManager config = plugin.getConfigManager();
        if (!gameManager.isGameRunning() || !config.isHunterSpeedEnabled()) {
            stopAll();
            return;
        }
        var hunters = gameManager.getActiveHunters();
        if (config.requiresExactlyOneHunter() && hunters.size() != 1) {
            for (Player hunter : hunters) {
                removePluginSpeedEffect(hunter);
            }
            states.clear();
            return;
        }
        if (hunters.isEmpty()) {
            states.clear();
            return;
        }
        for (Player hunter : hunters) {
            startSpeedTracking(hunter);
            updateSpeedLevel(hunter);
        }
    }

    public void startTrackingAll() {
        if (!plugin.getConfigManager().isHunterSpeedEnabled()) {
            return;
        }
        for (Player hunter : gameManager.getActiveHunters()) {
            startSpeedTracking(hunter);
        }
    }

    /**
     * Removes all plugin Speed effects and clears tracking. Does not cancel
     * the scheduler task.
     */
    public void stopAll() {
        for (UUID hunterId : new java.util.HashSet<>(states.keySet())) {
            Player hunter = Bukkit.getPlayer(hunterId);
            if (hunter != null && hunter.isOnline()) {
                removePluginSpeedEffect(hunter);
            }
        }
        states.clear();
    }

    /**
     * Clears state at the beginning of a round.
     */
    public void resetAll() {
        stopAll();
    }

    public void onHunterQuit(Player hunter) {
        stopSpeedTracking(hunter);
    }
}
