package ru.server.hunterandhider.game;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import ru.server.hunterandhider.HunterAndHider;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Saves and restores player inventories, effects, game mode and other state
 * for the duration of a round.
 */
public final class PlayerStateManager {

    private final HunterAndHider plugin;
    private final Map<UUID, PlayerSnapshot> snapshots = new HashMap<>();

    public PlayerStateManager(HunterAndHider plugin) {
        this.plugin = plugin;
    }

    public void save(Player player) {
        if (player == null) {
            return;
        }
        snapshots.put(player.getUniqueId(), new PlayerSnapshot(
                player.getInventory().getContents(),
                player.getInventory().getArmorContents(),
                player.getInventory().getItemInOffHand(),
                player.getExp(),
                player.getLevel(),
                player.getGameMode(),
                player.getAllowFlight(),
                player.isFlying(),
                player.getHealth(),
                player.getFoodLevel(),
                player.getSaturation(),
                new ArrayList<>(player.getActivePotionEffects()),
                player.getFreezeTicks(),
                player.getLocation()
        ));
    }

    /**
     * Restores the saved state and removes the snapshot.
     */
    public boolean restore(Player player) {
        if (player == null) {
            return false;
        }
        PlayerSnapshot snapshot = snapshots.remove(player.getUniqueId());
        if (snapshot == null) {
            return false;
        }
        player.getInventory().clear();
        player.getInventory().setContents(snapshot.contents());
        player.getInventory().setArmorContents(snapshot.armor());
        player.getInventory().setItemInOffHand(snapshot.offhand());
        player.setExp(snapshot.exp());
        player.setLevel(snapshot.level());
        player.setGameMode(snapshot.gameMode());
        player.setAllowFlight(snapshot.allowFlight());
        player.setFlying(snapshot.flying());
        player.setHealth(Math.max(1.0, Math.min(snapshot.health(), player.getMaxHealth())));
        player.setFoodLevel(snapshot.foodLevel());
        player.setSaturation(snapshot.saturation());
        for (PotionEffect effect : player.getActivePotionEffects()) {
            player.removePotionEffect(effect.getType());
        }
        for (PotionEffect effect : snapshot.effects()) {
            player.addPotionEffect(effect);
        }
        player.setFreezeTicks(Math.max(0, snapshot.freezeTicks()));
        return true;
    }

    /**
     * Restores a pending snapshot if the round is not running. Snapshots of
     * players who were offline at the end of a round stay stored until they
     * rejoin.
     */
    public void restorePending(Player player) {
        if (player == null || plugin.getGameManager() == null
                || plugin.getGameManager().isGameRunning()) {
            return;
        }
        restore(player);
    }

    /**
     * Restores snapshots of all online players. Offline players keep their
     * snapshots for later restoration.
     */
    public void restoreAllOnline() {
        for (UUID playerId : new HashSet<>(snapshots.keySet())) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) {
                restore(player);
            }
        }
    }

    public boolean hasSnapshot(UUID playerId) {
        return snapshots.containsKey(playerId);
    }

    public int size() {
        return snapshots.size();
    }

    public void clear() {
        snapshots.clear();
    }
}
