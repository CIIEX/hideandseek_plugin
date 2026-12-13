package ru.server.hunterandhider.ability;

import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import ru.server.hunterandhider.HunterAndHider;
import ru.server.hunterandhider.config.ConfigManager;
import ru.server.hunterandhider.game.GameManager;

/**
 * Grants a Hider Speed I for a short time after taking real damage.
 */
public final class DamageBoostService {

    private final HunterAndHider plugin;
    private final GameManager gameManager;

    public DamageBoostService(HunterAndHider plugin, GameManager gameManager) {
        this.plugin = plugin;
        this.gameManager = gameManager;
    }

    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        ConfigManager config = plugin.getConfigManager();
        if (!config.isDamageBoostEnabled()) {
            return;
        }
        if (!gameManager.isGameRunning() || !gameManager.isActiveHider(player)) {
            return;
        }
        if (event.isCancelled() || event.getFinalDamage() <= 0.0) {
            return;
        }
        int amplifier = config.getDamageBoostAmplifier();
        PotionEffect current = player.getPotionEffect(PotionEffectType.SPEED);
        if (current != null && current.getAmplifier() > amplifier) {
            // Do not replace a stronger external Speed effect.
            return;
        }
        int durationTicks = config.getDamageBoostDurationSeconds() * 20;
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED,
                durationTicks, amplifier, false,
                config.isDamageBoostShowParticles(), config.isDamageBoostShowIcon()));
    }

    public void reset() {
        // The effect expires naturally; nothing to clean up.
    }
}
