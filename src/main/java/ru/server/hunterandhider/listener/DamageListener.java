package ru.server.hunterandhider.listener;

import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.projectiles.ProjectileSource;
import ru.server.hunterandhider.HunterAndHider;
import ru.server.hunterandhider.effects.FreezeStressService;
import ru.server.hunterandhider.team.TeamType;

/**
 * Handles friendly fire, stress freezing damage, the Hider damage speed boost
 * and Hunter hit resets.
 */
public final class DamageListener implements Listener {

    private final HunterAndHider plugin;

    public DamageListener(HunterAndHider plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onFriendlyFire(EntityDamageByEntityEvent event) {
        if (plugin.getConfigManager().isFriendlyFire()) {
            return;
        }
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        Player attacker = resolveAttacker(event.getDamager());
        if (attacker == null) {
            return;
        }
        TeamType attackerTeam = plugin.getTeamManager().getPlayerTeam(attacker.getUniqueId());
        TeamType victimTeam = plugin.getTeamManager().getPlayerTeam(victim.getUniqueId());
        if (attackerTeam != null && attackerTeam == victimTeam) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getCause() == EntityDamageEvent.DamageCause.FREEZE
                && plugin.getConfigManager().isPreventFreezingDamage()
                && event.getEntity() instanceof Player player) {
            FreezeStressService stress = plugin.getEffectManager().getFreezeStressService();
            if (stress.isStressActive(player.getUniqueId())) {
                int applied = stress.getAppliedTotal(player.getUniqueId());
                if (player.getFreezeTicks() <= applied + 1) {
                    event.setCancelled(true);
                }
            }
        }
        plugin.getAbilityManager().getDamageBoostService().onDamage(event);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHunterHit(EntityDamageByEntityEvent event) {
        Player attacker = resolveAttacker(event.getDamager());
        if (attacker == null || !(event.getEntity() instanceof Player victim)) {
            return;
        }
        if (event.getFinalDamage() <= 0.0) {
            return;
        }
        if (plugin.getGameManager().isActiveHunter(attacker)
                && plugin.getGameManager().isActiveHider(victim)) {
            plugin.getHunterSpeedService().onSuccessfulHit(attacker, victim);
        }
    }

    private Player resolveAttacker(org.bukkit.entity.Entity damager) {
        if (damager instanceof Player player) {
            return player;
        }
        if (damager instanceof Projectile projectile) {
            ProjectileSource shooter = projectile.getShooter();
            if (shooter instanceof Player player) {
                return player;
            }
        }
        return null;
    }
}
