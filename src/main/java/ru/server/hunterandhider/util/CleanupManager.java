package ru.server.hunterandhider.util;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.persistence.PersistentDataType;
import ru.server.hunterandhider.HunterAndHider;

/**
 * Removes plugin-created temporary entities and state.
 * Used at the end of a round, on /hs cleanup and on plugin disable.
 */
public final class CleanupManager {

    private final HunterAndHider plugin;

    public CleanupManager(HunterAndHider plugin) {
        this.plugin = plugin;
    }

    /**
     * Scans all loaded worlds and removes ArmorStands marked as decoys.
     * This also catches decoys whose tracked entity reference was lost
     * (for example after a chunk unload/reload).
     */
    public void removeMarkedArmorStands() {
        for (World world : Bukkit.getWorlds()) {
            for (ArmorStand stand : world.getEntitiesByClass(ArmorStand.class)) {
                if (stand.getPersistentDataContainer().has(plugin.getDecoyService().getDecoyKey(),
                        PersistentDataType.STRING)) {
                    stand.remove();
                }
            }
        }
    }

    /**
     * Full cleanup used by /hs cleanup and onDisable.
     */
    public void cleanupAll() {
        removeMarkedArmorStands();
        if (plugin.getAbilityManager() != null) {
            plugin.getAbilityManager().cleanupRound();
        }
        if (plugin.getHunterSpeedService() != null) {
            plugin.getHunterSpeedService().stopAll();
        }
        if (plugin.getEffectManager() != null) {
            plugin.getEffectManager().cleanup();
        }
    }
}
