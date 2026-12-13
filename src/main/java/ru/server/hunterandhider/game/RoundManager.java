package ru.server.hunterandhider.game;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import ru.server.hunterandhider.HunterAndHider;
import ru.server.hunterandhider.ability.AbilityManager;
import ru.server.hunterandhider.config.ConfigManager;
import ru.server.hunterandhider.effects.EffectManager;
import ru.server.hunterandhider.hunter.HunterSpeedService;
import ru.server.hunterandhider.item.CustomItemFactory;
import ru.server.hunterandhider.item.ItemType;
import ru.server.hunterandhider.team.TeamManager;
import ru.server.hunterandhider.team.TeamType;

import java.util.ArrayList;
import java.util.List;

/**
 * Starts and ends rounds, saves and restores player state, teleports teams,
 * gives ability items and cleans up temporary objects.
 */
public final class RoundManager {

    public enum StartResult {
        SUCCESS,
        ALREADY_RUNNING,
        NO_HUNTERS,
        NO_HIDERS,
        MISSING_SPAWNS
    }

    private final HunterAndHider plugin;
    private final GameManager gameManager;
    private final TeamManager teamManager;
    private final PlayerStateManager playerStateManager;
    private final CustomItemFactory itemFactory;
    private final AbilityManager abilityManager;
    private final HunterSpeedService hunterSpeedService;
    private final EffectManager effectManager;

    public RoundManager(HunterAndHider plugin, GameManager gameManager,
                        TeamManager teamManager, PlayerStateManager playerStateManager,
                        CustomItemFactory itemFactory, AbilityManager abilityManager,
                        HunterSpeedService hunterSpeedService, EffectManager effectManager) {
        this.plugin = plugin;
        this.gameManager = gameManager;
        this.teamManager = teamManager;
        this.playerStateManager = playerStateManager;
        this.itemFactory = itemFactory;
        this.abilityManager = abilityManager;
        this.hunterSpeedService = hunterSpeedService;
        this.effectManager = effectManager;
    }

    public StartResult startRound() {
        if (gameManager.isGameRunning()) {
            return StartResult.ALREADY_RUNNING;
        }
        if (gameManager.getActiveHunters().isEmpty()) {
            return StartResult.NO_HUNTERS;
        }
        if (gameManager.getActiveHiders().isEmpty()) {
            return StartResult.NO_HIDERS;
        }
        ConfigManager config = plugin.getConfigManager();
        if (config.getHunterSpawn() == null || config.getHiderSpawn() == null
                || config.getLobbySpawn() == null) {
            return StartResult.MISSING_SPAWNS;
        }

        abilityManager.stopTasks();
        effectManager.stop();
        hunterSpeedService.stop();

        gameManager.setGameState(GameState.RUNNING);
        gameManager.setRoundStartTime(System.currentTimeMillis());
        initializeRound();
        savePlayerSnapshots();
        teleportPlayers();
        giveTeamItems();
        abilityManager.startTasks();
        effectManager.start();
        hunterSpeedService.start();
        broadcast("game.started");
        return StartResult.SUCCESS;
    }

    /**
     * Clears per-round state before players are prepared.
     */
    public void initializeRound() {
        abilityManager.resetRound();
        hunterSpeedService.resetAll();
        effectManager.reset();
        plugin.getCooldownManager().clearAll();
    }

    public void endRound() {
        if (!gameManager.isGameRunning()) {
            return;
        }
        gameManager.setGameState(GameState.STOPPED);
        cleanupRound();
        restorePlayerSnapshots();
        teleportToLobby();
        broadcast("game.ended");
    }

    private void broadcast(String key) {
        plugin.getServer().broadcast(plugin.getMessageManager()
                .fromLegacy(plugin.getMessageManager().msg(key)));
    }

    /**
     * Stops tasks and removes all temporary objects and effects.
     */
    public void cleanupRound() {
        abilityManager.stopTasks();
        abilityManager.cleanupRound();
        effectManager.stop();
        hunterSpeedService.stop();
        plugin.getCooldownManager().clearAll();
    }

    /**
     * Removes temporary objects without ending the round. Used by /hs cleanup.
     */
    public void removeTemporaryObjects() {
        abilityManager.cleanupRound();
        plugin.getCleanupManager().removeMarkedArmorStands();
    }

    public void savePlayerSnapshots() {
        for (Player hunter : gameManager.getActiveHunters()) {
            playerStateManager.save(hunter);
        }
        for (Player hider : gameManager.getActiveHiders()) {
            playerStateManager.save(hider);
        }
    }

    public void restorePlayerSnapshots() {
        playerStateManager.restoreAllOnline();
    }

    public void teleportPlayers() {
        ConfigManager config = plugin.getConfigManager();
        Location hunterSpawn = config.getHunterSpawn();
        Location hiderSpawn = config.getHiderSpawn();
        for (Player hunter : gameManager.getActiveHunters()) {
            if (hunterSpawn != null) {
                hunter.teleport(hunterSpawn);
            }
        }
        for (Player hider : gameManager.getActiveHiders()) {
            if (hiderSpawn != null) {
                hider.teleport(hiderSpawn);
            }
        }
    }

    public void giveTeamItems() {
        ConfigManager config = plugin.getConfigManager();
        for (Player hunter : gameManager.getActiveHunters()) {
            preparePlayer(hunter);
            ItemStack trap = itemFactory.createTrapItem();
            trap.setAmount(Math.max(1, config.getTrapStartingAmount()));
            hunter.getInventory().addItem(trap);
            plugin.getMessageManager().send(hunter, "item.received");
        }
        for (Player hider : gameManager.getActiveHiders()) {
            preparePlayer(hider);
            hider.getInventory().addItem(itemFactory.createDecoyItem());
            hider.getInventory().addItem(itemFactory.createBlindnessItem());
            plugin.getMessageManager().send(hider, "item.received");
        }
    }

    private void preparePlayer(Player player) {
        player.getInventory().clear();
        player.getInventory().setArmorContents(new ItemStack[4]);
        player.getInventory().setItemInOffHand(null);
        player.setGameMode(GameMode.SURVIVAL);
        for (PotionEffect effect : player.getActivePotionEffects()) {
            player.removePotionEffect(effect.getType());
        }
        player.setFreezeTicks(0);
    }

    public void teleportToLobby() {
        ConfigManager config = plugin.getConfigManager();
        Location lobby = config.getLobbySpawn();
        if (lobby == null || lobby.getWorld() == null) {
            World world = Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0);
            if (world == null) {
                return;
            }
            lobby = world.getSpawnLocation();
        }
        for (Player hunter : gameManager.getActiveHunters()) {
            hunter.teleport(lobby);
        }
        for (Player hider : gameManager.getActiveHiders()) {
            hider.teleport(lobby);
        }
    }

    public void handleJoin(Player player) {
        playerStateManager.restorePending(player);
        if (!gameManager.isGameRunning() || !gameManager.isParticipant(player)) {
            return;
        }
        TeamType team = teamManager.getPlayerTeam(player.getUniqueId());
        ConfigManager config = plugin.getConfigManager();
        Location spawn = team == TeamType.HUNTERS ? config.getHunterSpawn() : config.getHiderSpawn();
        if (spawn != null) {
            player.teleport(spawn);
        }
        ensureRoundItems(player);
        if (team == TeamType.HUNTERS) {
            hunterSpeedService.startSpeedTracking(player);
        }
    }

    public void handleQuit(Player player) {
        if (!gameManager.isGameRunning() || !gameManager.isParticipant(player)) {
            return;
        }
        effectManager.handleQuit(player);
        hunterSpeedService.onHunterQuit(player);
    }

    public void handleDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        if (!gameManager.isGameRunning() || !gameManager.isParticipant(player)) {
            return;
        }
        event.setKeepInventory(true);
        event.setKeepLevel(true);
        event.getDrops().clear();
        event.setDroppedExp(0);
        effectManager.handleDeath(player);
        hunterSpeedService.onHunterQuit(player);
    }

    public void handleRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        if (!gameManager.isGameRunning() || !gameManager.isParticipant(player)) {
            return;
        }
        TeamType team = teamManager.getPlayerTeam(player.getUniqueId());
        ConfigManager config = plugin.getConfigManager();
        Location spawn = team == TeamType.HUNTERS ? config.getHunterSpawn() : config.getHiderSpawn();
        if (spawn != null) {
            event.setRespawnLocation(spawn);
        }
        if (team == TeamType.HUNTERS) {
            hunterSpeedService.startSpeedTracking(player);
        }
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (gameManager.isGameRunning()) {
                ensureRoundItems(player);
            }
        });
    }

    /**
     * Tops up ability items for a player who rejoined during a round.
     */
    private void ensureRoundItems(Player player) {
        if (player == null || !player.isOnline()) {
            return;
        }
        ConfigManager config = plugin.getConfigManager();
        TeamType team = teamManager.getPlayerTeam(player.getUniqueId());
        if (team == TeamType.HUNTERS) {
            if (!hasItemType(player, ItemType.TRAP)) {
                ItemStack trap = itemFactory.createTrapItem();
                trap.setAmount(Math.max(1, config.getTrapStartingAmount()));
                player.getInventory().addItem(trap);
            }
        } else if (team == TeamType.HIDERS) {
            if (!hasItemType(player, ItemType.DECOY)) {
                player.getInventory().addItem(itemFactory.createDecoyItem());
            }
            if (!hasItemType(player, ItemType.BLINDNESS)) {
                player.getInventory().addItem(itemFactory.createBlindnessItem());
            }
        }
    }

    private boolean hasItemType(Player player, ItemType type) {
        for (ItemStack item : player.getInventory().getContents()) {
            if (itemFactory.isCustomItem(item, type)) {
                return true;
            }
        }
        return itemFactory.isCustomItem(player.getInventory().getItemInOffHand(), type);
    }

    public List<Player> getParticipants() {
        List<Player> result = new ArrayList<>(gameManager.getActiveHunters());
        result.addAll(gameManager.getActiveHiders());
        return result;
    }
}
