package ru.server.hunterandhider.ability;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.EulerAngle;
import ru.server.hunterandhider.HunterAndHider;
import ru.server.hunterandhider.config.ConfigManager;
import ru.server.hunterandhider.game.GameManager;
import ru.server.hunterandhider.util.CooldownManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Hider ability: a stationary ArmorStand decoy that imitates a player
 * silhouette using the player's equipment. It does not copy the player model
 * or skin; only the head item can carry the player's skin through the
 * standard SkullMeta owner API.
 */
public final class DecoyService {

    private static final String COOLDOWN_KEY = "decoy";

    private final HunterAndHider plugin;
    private final GameManager gameManager;
    private final CooldownManager cooldownManager;

    private final NamespacedKey decoyKey;
    private final NamespacedKey ownerKey;
    private final NamespacedKey createdKey;

    private final Set<UUID> entityIds = new HashSet<>();
    private final Map<UUID, UUID> ownerByEntity = new HashMap<>();
    private BukkitTask task;

    public DecoyService(HunterAndHider plugin, GameManager gameManager, CooldownManager cooldownManager) {
        this.plugin = plugin;
        this.gameManager = gameManager;
        this.cooldownManager = cooldownManager;
        this.decoyKey = new NamespacedKey(plugin, "decoy");
        this.ownerKey = new NamespacedKey(plugin, "decoy_owner");
        this.createdKey = new NamespacedKey(plugin, "decoy_created");
    }

    public NamespacedKey getDecoyKey() {
        return decoyKey;
    }

    public void start() {
        stopTask();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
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

    public boolean placeDecoy(Player player, Block clicked, BlockFace face) {
        ConfigManager config = plugin.getConfigManager();
        if (!config.isDecoyEnabled()) {
            plugin.getMessageManager().send(player, "decoy.disabled");
            return false;
        }
        if (!gameManager.isGameRunning()) {
            plugin.getMessageManager().send(player, "item.not-in-game");
            return false;
        }
        if (!gameManager.isActiveHider(player)) {
            plugin.getMessageManager().send(player, "item.wrong-team");
            return false;
        }
        UUID playerId = player.getUniqueId();
        if (!cooldownManager.isReady(playerId, COOLDOWN_KEY)) {
            plugin.getMessageManager().send(player, "decoy.cooldown",
                    "%seconds%", String.valueOf(cooldownManager.getRemainingSeconds(playerId, COOLDOWN_KEY)));
            return false;
        }
        if (clicked == null || face == null) {
            plugin.getMessageManager().send(player, "decoy.no-block");
            return false;
        }
        Block baseBlock = clicked.getRelative(face);
        Location location = baseBlock.getLocation().add(0.5, 0.0, 0.5);
        if (!isValidPlacement(baseBlock)) {
            plugin.getMessageManager().send(player, "decoy.invalid-location");
            return false;
        }
        Location hiderSpawn = config.getHiderSpawn();
        if (hiderSpawn != null && hiderSpawn.getWorld() != null
                && !hiderSpawn.getWorld().equals(location.getWorld())) {
            plugin.getMessageManager().send(player, "decoy.invalid-location");
            return false;
        }
        if (isNearDecoy(location, 1.5) || isNearTrap(location, 1.5)) {
            plugin.getMessageManager().send(player, "decoy.invalid-location");
            return false;
        }
        if (getActiveCount(player) >= config.getDecoyMaxActivePerPlayer()) {
            plugin.getMessageManager().send(player, "decoy.max-active");
            return false;
        }
        ArmorStand stand = spawnDecoy(player, location);
        if (stand == null) {
            plugin.getMessageManager().send(player, "decoy.invalid-location");
            return false;
        }
        entityIds.add(stand.getUniqueId());
        ownerByEntity.put(stand.getUniqueId(), playerId);
        cooldownManager.set(playerId, COOLDOWN_KEY,
                config.getDecoyCooldownSeconds() * 1000L);
        location.getWorld().spawnParticle(Particle.POOF, location.clone().add(0, 1.0, 0),
                15, 0.25, 0.5, 0.25, 0.01);
        location.getWorld().playSound(location, "entity.illusioner.cast_spell", 0.8f, 1.2f);
        plugin.getMessageManager().send(player, "decoy.placed");
        return true;
    }

    private boolean isValidPlacement(Block baseBlock) {
        if (baseBlock == null || baseBlock.getWorld() == null) {
            return false;
        }
        Block head = baseBlock.getRelative(BlockFace.UP);
        return baseBlock.isPassable() && head.isPassable();
    }

    private ArmorStand spawnDecoy(Player player, Location location) {
        Location spawnLocation = location.clone();
        spawnLocation.setYaw(player.getLocation().getYaw());
        ArmorStand stand = (ArmorStand) spawnLocation.getWorld()
                .spawnEntity(spawnLocation, EntityType.ARMOR_STAND);
        stand.setVisible(false);
        stand.setGravity(false);
        stand.setArms(true);
        stand.setBasePlate(false);
        stand.setMarker(false);
        stand.setHeadPose(new EulerAngle(0.0, Math.toRadians(-spawnLocation.getYaw()), 0.0));
        stand.setBodyPose(new EulerAngle(0.0, 0.0, 0.0));
        stand.setRightArmPose(new EulerAngle(-0.15, 0.0, 0.08));
        stand.setLeftArmPose(new EulerAngle(-0.15, 0.0, -0.08));
        stand.setRightLegPose(new EulerAngle(0.05, 0.0, 0.02));
        stand.setLeftLegPose(new EulerAngle(-0.05, 0.0, -0.02));

        EntityEquipment source = player.getEquipment();
        EntityEquipment target = stand.getEquipment();
        if (source != null && target != null) {
            target.setHelmet(source.getHelmet());
            target.setChestplate(source.getChestplate());
            target.setLeggings(source.getLeggings());
            target.setBoots(source.getBoots());
            target.setItemInMainHand(source.getItemInMainHand());
            target.setItemInOffHand(source.getItemInOffHand());
            if (source.getHelmet() == null) {
                target.setHelmet(createPlayerHead(player));
            }
        }

        stand.getPersistentDataContainer().set(decoyKey, PersistentDataType.STRING, "decoy");
        stand.getPersistentDataContainer().set(ownerKey, PersistentDataType.STRING,
                player.getUniqueId().toString());
        stand.getPersistentDataContainer().set(createdKey, PersistentDataType.LONG,
                System.currentTimeMillis());
        return stand;
    }

    private ItemStack createPlayerHead(Player player) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        if (meta != null) {
            meta.setOwningPlayer(player);
            head.setItemMeta(meta);
        }
        return head;
    }

    public boolean isNearDecoy(Location location, double radius) {
        if (location == null || location.getWorld() == null) {
            return false;
        }
        double radiusSquared = radius * radius;
        for (UUID entityId : new ArrayList<>(entityIds)) {
            Entity entity = Bukkit.getEntity(entityId);
            if (entity == null || !entity.isValid() || !entity.getWorld().equals(location.getWorld())) {
                continue;
            }
            if (entity.getLocation().distanceSquared(location) <= radiusSquared) {
                return true;
            }
        }
        return false;
    }

    private boolean isNearTrap(Location location, double radius) {
        TrapService trapService = plugin.getTrapService();
        return trapService != null && trapService.isNearTrap(location, radius);
    }

    public int getActiveCount(Player player) {
        if (player == null) {
            return 0;
        }
        int count = 0;
        for (UUID entityId : new ArrayList<>(entityIds)) {
            if (!player.getUniqueId().equals(ownerByEntity.get(entityId))) {
                continue;
            }
            Entity entity = Bukkit.getEntity(entityId);
            if (entity == null) {
                // Entity may be in an unloaded chunk; it still exists.
                count++;
            } else if (entity.isValid() && !entity.isDead()) {
                count++;
            } else {
                entityIds.remove(entityId);
                ownerByEntity.remove(entityId);
            }
        }
        return count;
    }

    /**
     * Called when a Hunter damages a decoy.
     */
    public void handleHit(ArmorStand stand, Player hunter) {
        if (stand == null) {
            return;
        }
        if (!plugin.getConfigManager().isDecoyDisappearOnHit()) {
            return;
        }
        UUID ownerId = ownerByEntity.get(stand.getUniqueId());
        removeDecoy(stand, true);
        if (ownerId != null) {
            Player owner = Bukkit.getPlayer(ownerId);
            if (owner != null && owner.isOnline()) {
                plugin.getMessageManager().send(owner, "decoy.removed-hit");
            }
        }
        if (hunter != null) {
            plugin.getMessageManager().send(hunter, "decoy.removed-hit");
        }
    }

    public void removeDecoy(Entity entity, boolean hit) {
        if (entity == null) {
            return;
        }
        if (hit) {
            Location location = entity.getLocation().clone().add(0, 1.0, 0);
            entity.getWorld().spawnParticle(Particle.BLOCK, location,
                    20, 0.25, 0.5, 0.25, 0.05, Material.OAK_PLANKS.createBlockData());
            entity.getWorld().playSound(location, "block.wood.break", 1.0f, 1.0f);
        }
        entity.remove();
        entityIds.remove(entity.getUniqueId());
        ownerByEntity.remove(entity.getUniqueId());
    }

    public void removeAll() {
        for (UUID entityId : new ArrayList<>(entityIds)) {
            Entity entity = Bukkit.getEntity(entityId);
            if (entity != null) {
                entity.remove();
            }
        }
        entityIds.clear();
        ownerByEntity.clear();
        plugin.getCleanupManager().removeMarkedArmorStands();
    }

    public void reset() {
        removeAll();
    }

    /**
     * Called when a chunk loads. Removes expired decoys and decoys left over
     * from a finished round. Entities in unloaded chunks cannot be accessed
     * while the chunk is unloaded, so this is the recovery path.
     */
    public void handleChunkLoad(Entity entity) {
        if (!(entity instanceof ArmorStand stand)) {
            return;
        }
        if (!stand.getPersistentDataContainer().has(decoyKey, PersistentDataType.STRING)) {
            return;
        }
        Long created = stand.getPersistentDataContainer().get(createdKey, PersistentDataType.LONG);
        boolean expired = created != null
                && System.currentTimeMillis() - created >= plugin.getConfigManager()
                .getDecoyLifetimeSeconds() * 1000L;
        if (!gameManager.isGameRunning() || expired) {
            removeDecoy(stand, false);
        }
    }

    private void tick() {
        if (!gameManager.isGameRunning()) {
            return;
        }
        long lifetimeMillis = plugin.getConfigManager().getDecoyLifetimeSeconds() * 1000L;
        long now = System.currentTimeMillis();
        for (UUID entityId : new ArrayList<>(entityIds)) {
            Entity entity = Bukkit.getEntity(entityId);
            if (entity == null) {
                // Unloaded chunk: the chunk-load listener will remove expired decoys.
                continue;
            }
            if (!entity.isValid() || entity.isDead()) {
                entityIds.remove(entityId);
                ownerByEntity.remove(entityId);
                continue;
            }
            Long created = entity.getPersistentDataContainer()
                    .get(createdKey, PersistentDataType.LONG);
            if (created != null && now - created >= lifetimeMillis) {
                removeDecoy(entity, false);
            }
        }
    }
}
