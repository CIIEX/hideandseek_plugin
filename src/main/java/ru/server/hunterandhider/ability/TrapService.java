package ru.server.hunterandhider.ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import ru.server.hunterandhider.HunterAndHider;
import ru.server.hunterandhider.config.ConfigManager;
import ru.server.hunterandhider.game.GameManager;
import ru.server.hunterandhider.item.ItemType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Hunter ability: a detection area that applies Glowing to Hiders.
 * The world is never modified. The Glowing effect is the vanilla potion
 * effect and is visible to all players; per-player visibility is not
 * achievable without packets/NMS (spec §6.3 accepts this simplification).
 */
public final class TrapService {

    private final HunterAndHider plugin;
    private final GameManager gameManager;
    private final List<TrapData> traps = new ArrayList<>();
    private final Set<UUID> glowingPlayers = new HashSet<>();
    private BukkitTask task;

    public TrapService(HunterAndHider plugin, GameManager gameManager) {
        this.plugin = plugin;
        this.gameManager = gameManager;
    }

    public void start() {
        stopTask();
        long interval = Math.max(1L, plugin.getConfigManager().getTrapCheckIntervalTicks());
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, interval, interval);
    }

    public void stop() {
        stopTask();
    }

    private void stopTask() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    public boolean placeTrap(Player hunter, Block clicked, BlockFace face) {
        ConfigManager config = plugin.getConfigManager();
        if (!config.isTrapEnabled()) {
            plugin.getMessageManager().send(hunter, "trap.disabled");
            return false;
        }
        if (!gameManager.isGameRunning()) {
            plugin.getMessageManager().send(hunter, "item.not-in-game");
            return false;
        }
        if (!gameManager.isActiveHunter(hunter)) {
            plugin.getMessageManager().send(hunter, "item.wrong-team");
            return false;
        }
        if (clicked == null || face == null) {
            plugin.getMessageManager().send(hunter, "trap.no-block");
            return false;
        }
        Location location = clicked.getRelative(face).getLocation().add(0.5, 0.5, 0.5);
        if (location.getWorld() == null) {
            plugin.getMessageManager().send(hunter, "trap.invalid-location");
            return false;
        }
        long now = System.currentTimeMillis();
        TrapData trap = new TrapData(
                hunter.getUniqueId(),
                location,
                config.getTrapDetectionRadius(),
                now,
                now + config.getTrapLifetimeSeconds() * 1000L,
                true);
        traps.add(trap);
        consumeOne(hunter);
        location.getWorld().spawnParticle(Particle.END_ROD, location,
                12, 0.2, 0.2, 0.2, 0.01);
        location.getWorld().playSound(location, "block.note_block.chime", 0.8f, 1.4f);
        plugin.getMessageManager().send(hunter, "trap.placed");
        return true;
    }

    private void consumeOne(Player player) {
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (!plugin.getItemFactory().isCustomItem(hand, ItemType.TRAP)) {
            return;
        }
        int amount = hand.getAmount();
        if (amount <= 1) {
            player.getInventory().setItemInMainHand(null);
        } else {
            hand.setAmount(amount - 1);
        }
    }

    public boolean isNearTrap(Location location, double radius) {
        if (location == null || location.getWorld() == null) {
            return false;
        }
        double radiusSquared = radius * radius;
        for (TrapData trap : traps) {
            if (!trap.isActive()) {
                continue;
            }
            Location trapLocation = trap.getLocation();
            if (trapLocation.getWorld() != null
                    && trapLocation.getWorld().equals(location.getWorld())
                    && trapLocation.distanceSquared(location) <= radiusSquared) {
                return true;
            }
        }
        return false;
    }

    private void tick() {
        if (!gameManager.isGameRunning()) {
            return;
        }
        long now = System.currentTimeMillis();
        Iterator<TrapData> iterator = traps.iterator();
        while (iterator.hasNext()) {
            TrapData trap = iterator.next();
            if (!trap.isActive() || now >= trap.getRemovalTime()) {
                iterator.remove();
                continue;
            }
            Location trapLocation = trap.getLocation();
            if (trapLocation.getWorld() == null) {
                iterator.remove();
                continue;
            }
            for (Player hider : gameManager.getActiveHiders()) {
                if (!hider.getWorld().equals(trapLocation.getWorld())) {
                    continue;
                }
                if (hider.getLocation().distanceSquared(trapLocation)
                        <= trap.getRadius() * trap.getRadius()) {
                    trigger(trap, hider);
                    if (plugin.getConfigManager().isTrapOneTimeUse()) {
                        iterator.remove();
                    } else {
                        trap.setActive(false);
                    }
                    break;
                }
            }
        }
    }

    private void trigger(TrapData trap, Player hider) {
        trap.setActive(false);
        int durationTicks = plugin.getConfigManager().getTrapGlowDurationSeconds() * 20;
        hider.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING,
                durationTicks, 0, false, false, true));
        glowingPlayers.add(hider.getUniqueId());
        Location location = trap.getLocation();
        hider.getWorld().spawnParticle(Particle.FLAME, location,
                20, 0.3, 0.3, 0.3, 0.02);
        hider.getWorld().playSound(location, "block.note_block.pling", 1.0f, 0.6f);
        plugin.getMessageManager().send(hider, "trap.triggered");
    }

    public void removeAll() {
        traps.clear();
        for (UUID playerId : new HashSet<>(glowingPlayers)) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) {
                player.removePotionEffect(PotionEffectType.GLOWING);
            }
        }
        glowingPlayers.clear();
    }

    public void reset() {
        removeAll();
    }

    public int getTrapCount() {
        return traps.size();
    }
}
