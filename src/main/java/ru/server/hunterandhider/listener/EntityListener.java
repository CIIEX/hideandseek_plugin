package ru.server.hunterandhider.listener;

import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.projectiles.ProjectileSource;
import ru.server.hunterandhider.HunterAndHider;

/**
 * Protects decoys and cleans up decoys from unloaded chunks.
 */
public final class EntityListener implements Listener {

    private final HunterAndHider plugin;

    public EntityListener(HunterAndHider plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDecoyHit(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof ArmorStand stand)) {
            return;
        }
        if (!stand.getPersistentDataContainer().has(
                plugin.getDecoyService().getDecoyKey(), PersistentDataType.STRING)) {
            return;
        }
        event.setCancelled(true);
        Player damager = resolveAttacker(event.getDamager());
        if (damager != null && plugin.getGameManager().isActiveHunter(damager)) {
            plugin.getAbilityManager().getDecoyService().handleHit(stand, damager);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onArmorStandManipulate(PlayerArmorStandManipulateEvent event) {
        ArmorStand stand = event.getRightClicked();
        if (stand.getPersistentDataContainer().has(
                plugin.getDecoyService().getDecoyKey(), PersistentDataType.STRING)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        for (Entity entity : event.getChunk().getEntities()) {
            plugin.getAbilityManager().getDecoyService().handleChunkLoad(entity);
        }
    }

    private Player resolveAttacker(Entity damager) {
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
