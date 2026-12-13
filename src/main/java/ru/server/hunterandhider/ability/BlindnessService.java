package ru.server.hunterandhider.ability;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import ru.server.hunterandhider.HunterAndHider;
import ru.server.hunterandhider.game.GameManager;
import ru.server.hunterandhider.item.ItemType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Hider ability: blinds all Hunters within a radius. The ability is consumed
 * only when at least one Hunter is affected.
 */
public final class BlindnessService {

    private final HunterAndHider plugin;
    private final GameManager gameManager;
    private final Map<UUID, Integer> uses = new HashMap<>();
    private final Set<UUID> blindedPlayers = new HashSet<>();

    public BlindnessService(HunterAndHider plugin, GameManager gameManager) {
        this.plugin = plugin;
        this.gameManager = gameManager;
    }

    public boolean activateBlindness(Player hider) {
        if (!plugin.getConfigManager().isBlindnessEnabled()) {
            plugin.getMessageManager().send(hider, "blindness.disabled");
            return false;
        }
        if (!gameManager.isGameRunning()) {
            plugin.getMessageManager().send(hider, "item.not-in-game");
            return false;
        }
        if (!gameManager.isActiveHider(hider)) {
            plugin.getMessageManager().send(hider, "item.wrong-team");
            return false;
        }
        UUID playerId = hider.getUniqueId();
        if (hasUsedAbility(playerId)) {
            plugin.getMessageManager().send(hider, "blindness.already-used");
            return false;
        }
        List<Player> hunters = findHuntersInRadius(hider);
        if (hunters.isEmpty()) {
            plugin.getMessageManager().send(hider, "blindness.no-target");
            return false;
        }
        for (Player hunter : hunters) {
            applyBlindness(hunter);
        }
        markAbilityUsed(playerId);
        consumeOne(hider);
        plugin.getMessageManager().send(hider, "blindness.activated",
                "%count%", String.valueOf(hunters.size()));
        return true;
    }

    public List<Player> findHuntersInRadius(Player hider) {
        List<Player> result = new ArrayList<>();
        if (hider == null || hider.getWorld() == null) {
            return result;
        }
        double radius = plugin.getConfigManager().getBlindnessRadius();
        double radiusSquared = radius * radius;
        for (Player hunter : gameManager.getActiveHunters()) {
            if (!hunter.getWorld().equals(hider.getWorld())) {
                continue;
            }
            if (hunter.getLocation().distanceSquared(hider.getLocation()) <= radiusSquared) {
                result.add(hunter);
            }
        }
        return result;
    }

    public void applyBlindness(Player hunter) {
        if (hunter == null) {
            return;
        }
        int durationTicks = plugin.getConfigManager().getBlindnessDurationSeconds() * 20;
        hunter.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS,
                durationTicks, 0, false, false, true));
        blindedPlayers.add(hunter.getUniqueId());
    }

    public boolean hasUsedAbility(UUID playerId) {
        if (playerId == null) {
            return false;
        }
        int maxUses = plugin.getConfigManager().getBlindnessUsesPerRound();
        return uses.getOrDefault(playerId, 0) >= maxUses;
    }

    public void markAbilityUsed(UUID playerId) {
        if (playerId == null) {
            return;
        }
        uses.merge(playerId, 1, Integer::sum);
    }

    public void resetAbility(UUID playerId) {
        if (playerId != null) {
            uses.remove(playerId);
        }
    }

    /**
     * Removes plugin-applied Blindness and clears per-round uses.
     */
    public void reset() {
        for (UUID playerId : new HashSet<>(blindedPlayers)) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) {
                player.removePotionEffect(PotionEffectType.BLINDNESS);
            }
        }
        blindedPlayers.clear();
        uses.clear();
    }

    private void consumeOne(Player player) {
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (!plugin.getItemFactory().isCustomItem(hand, ItemType.BLINDNESS)) {
            return;
        }
        int amount = hand.getAmount();
        if (amount <= 1) {
            player.getInventory().setItemInMainHand(null);
        } else {
            hand.setAmount(amount - 1);
        }
    }
}
