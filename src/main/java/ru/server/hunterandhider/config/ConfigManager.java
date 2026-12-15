package ru.server.hunterandhider.config;

import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.configuration.file.FileConfiguration;
import ru.server.hunterandhider.HunterAndHider;
import ru.server.hunterandhider.util.LocationUtil;

import java.util.Locale;

/**
 * Loads, validates and caches all values from config.yml.
 * Invalid values are replaced by safe defaults and a warning is logged.
 */
public final class ConfigManager {

    private final HunterAndHider plugin;
    private FileConfiguration config;

    private String language;
    private boolean debug;

    private int maxHunters;
    private int maxHiders;
    private boolean allowPlayerSelection;
    private boolean allowTeamSwitchDuringRound;
    private boolean friendlyFire;

    private boolean manualStart;
    private boolean manualEnd;
    private Location lobbySpawn;
    private Location hunterSpawn;
    private Location hiderSpawn;

    private boolean decoyEnabled;
    private int decoyMaxActivePerPlayer;
    private int decoyLifetimeSeconds;
    private int decoyCooldownSeconds;
    private boolean decoyDisappearOnHit;

    private boolean trapEnabled;
    private int trapStartingAmount;
    private double trapDetectionRadius;
    private int trapGlowDurationSeconds;
    private int trapLifetimeSeconds;
    private int trapCheckIntervalTicks;
    private boolean trapOneTimeUse;

    private boolean hunterSpeedEnabled;
    private boolean requiresExactlyOneHunter;
    private int initialDelaySeconds;
    private int afterHitDelaySeconds;
    private int increaseIntervalSeconds;
    private int maxSpeedLevel;

    private boolean heartbeatEnabled;
    private double heartbeatDetectionRadius;
    private double heartbeatMaxIntensityDistance;
    private long heartbeatMaxIntervalMs;
    private long heartbeatMinIntervalMs;
    private double heartbeatMinVolume;
    private double heartbeatMaxVolume;
    private String heartbeatSound;

    private boolean stressEnabled;
    private double stressDetectionRadius;
    private double stressMaxIntensityDistance;
    private int maxFreezeTicks;
    private int transitionSpeed;
    private boolean preventFreezingDamage;

    private boolean damageBoostEnabled;
    private int damageBoostAmplifier;
    private int damageBoostDurationSeconds;
    private boolean damageBoostShowParticles;
    private boolean damageBoostShowIcon;

    private boolean blindnessEnabled;
    private double blindnessRadius;
    private int blindnessDurationSeconds;
    private int blindnessUsesPerRound;

    public ConfigManager(HunterAndHider plugin) {
        this.plugin = plugin;
    }

    public void load() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        config = plugin.getConfig();
        readAll();
        plugin.getLogger().info("Configuration loaded (language: " + language + ").");
    }

    public void reload() {
        load();
    }

    private void readAll() {
        language = readString("settings.language", "ru");
        if (!"ru".equalsIgnoreCase(language) && !"en".equalsIgnoreCase(language)) {
            warn("settings.language", language, "ru");
            language = "ru";
        }
        debug = readBoolean("settings.debug", false);

        maxHunters = readInt("teams.max-hunters", 10, 1, 100);
        maxHiders = readInt("teams.max-hiders", 30, 1, 100);
        allowPlayerSelection = readBoolean("teams.allow-player-selection", true);
        allowTeamSwitchDuringRound = readBoolean("teams.allow-team-switch-during-round", false);
        friendlyFire = readBoolean("teams.friendly-fire", false);

        manualStart = readBoolean("round.manual-start", true);
        manualEnd = readBoolean("round.manual-end", true);
        lobbySpawn = readLocation("round.lobby-spawn");
        hunterSpawn = readLocation("round.hunter-spawn");
        hiderSpawn = readLocation("round.hider-spawn");

        decoyEnabled = readBoolean("decoy.enabled", true);
        decoyMaxActivePerPlayer = readInt("decoy.max-active-per-player", 1, 1, 10);
        decoyLifetimeSeconds = readInt("decoy.lifetime-seconds", 30, 1, 3600);
        decoyCooldownSeconds = readInt("decoy.cooldown-seconds", 60, 0, 3600);
        decoyDisappearOnHit = readBoolean("decoy.disappear-on-hit", true);

        trapEnabled = readBoolean("trap.enabled", true);
        trapStartingAmount = readInt("trap.starting-amount", 2, 1, 64);
        trapDetectionRadius = readDouble("trap.detection-radius", 4.0, 0.5, 32.0);
        trapGlowDurationSeconds = readInt("trap.glow-duration-seconds", 5, 1, 120);
        trapLifetimeSeconds = readInt("trap.lifetime-seconds", 120, 1, 3600);
        trapCheckIntervalTicks = readInt("trap.check-interval-ticks", 5, 1, 200);
        trapOneTimeUse = readBoolean("trap.one-time-use", true);

        hunterSpeedEnabled = readBoolean("hunter-speed.enabled", true);
        requiresExactlyOneHunter = readBoolean("hunter-speed.requires-exactly-one-hunter", true);
        initialDelaySeconds = readInt("hunter-speed.initial-delay-seconds", 60, 1, 3600);
        afterHitDelaySeconds = readInt("hunter-speed.after-hit-delay-seconds", 300, 1, 3600);
        increaseIntervalSeconds = readInt("hunter-speed.increase-interval-seconds", 60, 1, 3600);
        maxSpeedLevel = readInt("hunter-speed.max-level", 5, 1, 10);

        heartbeatEnabled = readBoolean("heartbeat.enabled", true);
        heartbeatDetectionRadius = readDouble("heartbeat.detection-radius", 20.0, 1.0, 64.0);
        heartbeatMaxIntensityDistance = readDouble("heartbeat.max-intensity-distance", 3.0, 0.5, 64.0);
        heartbeatMaxIntervalMs = readLong("heartbeat.max-interval-ms", 1200L, 50L, 10000L);
        heartbeatMinIntervalMs = readLong("heartbeat.min-interval-ms", 350L, 50L, 10000L);
        if (heartbeatMinIntervalMs > heartbeatMaxIntervalMs) {
            warn("heartbeat.min-interval-ms", heartbeatMinIntervalMs, "max-interval-ms");
            heartbeatMinIntervalMs = heartbeatMaxIntervalMs;
        }
        heartbeatMinVolume = readDouble("heartbeat.min-volume", 0.15, 0.0, 10.0);
        heartbeatMaxVolume = readDouble("heartbeat.max-volume", 1.0, 0.0, 10.0);
        heartbeatSound = normalizeSound(readString("heartbeat.sound", "entity.warden.heartbeat"));

        stressEnabled = readBoolean("stress.enabled", true);
        stressDetectionRadius = readDouble("stress.detection-radius", 20.0, 1.0, 64.0);
        stressMaxIntensityDistance = readDouble("stress.max-intensity-distance", 3.0, 0.5, 64.0);
        maxFreezeTicks = readInt("stress.max-freeze-ticks", 120, 1, 140);
        transitionSpeed = readInt("stress.transition-speed", 4, 1, 40);
        preventFreezingDamage = readBoolean("stress.prevent-freezing-damage", true);

        damageBoostEnabled = readBoolean("hider-damage-boost.enabled", true);
        damageBoostAmplifier = readInt("hider-damage-boost.amplifier", 0, 0, 10);
        damageBoostDurationSeconds = readInt("hider-damage-boost.duration-seconds", 3, 1, 120);
        damageBoostShowParticles = readBoolean("hider-damage-boost.show-particles", false);
        damageBoostShowIcon = readBoolean("hider-damage-boost.show-icon", true);

        blindnessEnabled = readBoolean("blindness.enabled", true);
        blindnessRadius = readDouble("blindness.radius", 5.0, 0.5, 32.0);
        blindnessDurationSeconds = readInt("blindness.duration-seconds", 10, 1, 300);
        blindnessUsesPerRound = readInt("blindness.uses-per-round", 1, 1, 10);
    }

    private int readInt(String path, int defaultValue, int min, int max) {
        if (!config.isSet(path)) {
            return defaultValue;
        }
        if (!config.isInt(path)) {
            warn(path, config.get(path), defaultValue);
            return defaultValue;
        }
        int value = config.getInt(path);
        if (value < min || value > max) {
            warn(path, value, defaultValue);
            return defaultValue;
        }
        return value;
    }

    private long readLong(String path, long defaultValue, long min, long max) {
        if (!config.isSet(path)) {
            return defaultValue;
        }
        if (!config.isLong(path) && !config.isInt(path)) {
            warn(path, config.get(path), defaultValue);
            return defaultValue;
        }
        long value = config.getLong(path);
        if (value < min || value > max) {
            warn(path, value, defaultValue);
            return defaultValue;
        }
        return value;
    }

    private double readDouble(String path, double defaultValue, double min, double max) {
        if (!config.isSet(path)) {
            return defaultValue;
        }
        if (!config.isDouble(path) && !config.isInt(path)) {
            warn(path, config.get(path), defaultValue);
            return defaultValue;
        }
        double value = config.getDouble(path);
        if (value < min || value > max) {
            warn(path, value, defaultValue);
            return defaultValue;
        }
        return value;
    }

    private boolean readBoolean(String path, boolean defaultValue) {
        if (!config.isSet(path)) {
            return defaultValue;
        }
        if (!config.isBoolean(path)) {
            warn(path, config.get(path), defaultValue);
            return defaultValue;
        }
        return config.getBoolean(path);
    }

    private String readString(String path, String defaultValue) {
        if (!config.isSet(path)) {
            return defaultValue;
        }
        String value = config.getString(path);
        if (value == null || value.isBlank()) {
            warn(path, value, defaultValue);
            return defaultValue;
        }
        return value;
    }

    private Location readLocation(String path) {
        String raw = config.getString(path);
        if (raw == null || raw.isBlank() || "null".equalsIgnoreCase(raw.trim())) {
            return null;
        }
        Location location = LocationUtil.deserialize(raw);
        if (location == null) {
            warn(path, raw, "null (not set)");
        }
        return location;
    }

    private void warn(String path, Object value, Object fallback) {
        plugin.getLogger().warning("Config: invalid value '" + value + "' at '" + path
                + "'. Using safe default: " + fallback);
    }

    /**
     * Resolves the heartbeat sound to a vanilla sound key. Accepts both a
     * namespaced key ({@code entity.warden.heartbeat}) and the enum-style
     * constant name documented in the specification
     * ({@code ENTITY_WARDEN_HEARTBEAT}). Unresolvable values fall back to the
     * vanilla Warden heartbeat with a warning.
     */
    private String normalizeSound(String raw) {
        String value = raw.trim();
        NamespacedKey direct = NamespacedKey.fromString(value.toLowerCase(Locale.ROOT));
        if (direct != null && Registry.SOUNDS.get(direct) != null) {
            return direct.toString();
        }
        String upper = value.toUpperCase(Locale.ROOT);
        for (Sound sound : Registry.SOUNDS) {
            NamespacedKey key = sound.getKey();
            if (key.getKey().replace('.', '_').toUpperCase(Locale.ROOT).equals(upper)) {
                return key.toString();
            }
        }
        warn("heartbeat.sound", raw, "entity.warden.heartbeat");
        return "entity.warden.heartbeat";
    }

    public void setSpawn(String key, Location location) {
        config.set("round." + key + "-spawn", LocationUtil.serialize(location));
        plugin.saveConfig();
        switch (key.toLowerCase(Locale.ROOT)) {
            case "lobby" -> lobbySpawn = location;
            case "hunter" -> hunterSpawn = location;
            case "hider" -> hiderSpawn = location;
            default -> {
            }
        }
    }

    public boolean isDebug() {
        return debug;
    }

    public String getLanguage() {
        return language;
    }

    public int getMaxHunters() {
        return maxHunters;
    }

    public int getMaxHiders() {
        return maxHiders;
    }

    public boolean allowPlayerSelection() {
        return allowPlayerSelection;
    }

    public boolean allowTeamSwitchDuringRound() {
        return allowTeamSwitchDuringRound;
    }

    public boolean isFriendlyFire() {
        return friendlyFire;
    }

    public boolean isManualStart() {
        return manualStart;
    }

    public boolean isManualEnd() {
        return manualEnd;
    }

    public Location getLobbySpawn() {
        return lobbySpawn;
    }

    public Location getHunterSpawn() {
        return hunterSpawn;
    }

    public Location getHiderSpawn() {
        return hiderSpawn;
    }

    public boolean isDecoyEnabled() {
        return decoyEnabled;
    }

    public int getDecoyMaxActivePerPlayer() {
        return decoyMaxActivePerPlayer;
    }

    public int getDecoyLifetimeSeconds() {
        return decoyLifetimeSeconds;
    }

    public int getDecoyCooldownSeconds() {
        return decoyCooldownSeconds;
    }

    public boolean isDecoyDisappearOnHit() {
        return decoyDisappearOnHit;
    }

    public boolean isTrapEnabled() {
        return trapEnabled;
    }

    public int getTrapStartingAmount() {
        return trapStartingAmount;
    }

    public double getTrapDetectionRadius() {
        return trapDetectionRadius;
    }

    public int getTrapGlowDurationSeconds() {
        return trapGlowDurationSeconds;
    }

    public int getTrapLifetimeSeconds() {
        return trapLifetimeSeconds;
    }

    public int getTrapCheckIntervalTicks() {
        return trapCheckIntervalTicks;
    }

    public boolean isTrapOneTimeUse() {
        return trapOneTimeUse;
    }

    public boolean isHunterSpeedEnabled() {
        return hunterSpeedEnabled;
    }

    public boolean requiresExactlyOneHunter() {
        return requiresExactlyOneHunter;
    }

    public int getInitialDelaySeconds() {
        return initialDelaySeconds;
    }

    public int getAfterHitDelaySeconds() {
        return afterHitDelaySeconds;
    }

    public int getIncreaseIntervalSeconds() {
        return increaseIntervalSeconds;
    }

    public int getMaxSpeedLevel() {
        return maxSpeedLevel;
    }

    public boolean isHeartbeatEnabled() {
        return heartbeatEnabled;
    }

    public double getHeartbeatDetectionRadius() {
        return heartbeatDetectionRadius;
    }

    public double getHeartbeatMaxIntensityDistance() {
        return heartbeatMaxIntensityDistance;
    }

    public long getHeartbeatMaxIntervalMs() {
        return heartbeatMaxIntervalMs;
    }

    public long getHeartbeatMinIntervalMs() {
        return heartbeatMinIntervalMs;
    }

    public double getHeartbeatMinVolume() {
        return heartbeatMinVolume;
    }

    public double getHeartbeatMaxVolume() {
        return heartbeatMaxVolume;
    }

    public String getHeartbeatSound() {
        return heartbeatSound;
    }

    public boolean isStressEnabled() {
        return stressEnabled;
    }

    public double getStressDetectionRadius() {
        return stressDetectionRadius;
    }

    public double getStressMaxIntensityDistance() {
        return stressMaxIntensityDistance;
    }

    public int getMaxFreezeTicks() {
        return maxFreezeTicks;
    }

    public int getTransitionSpeed() {
        return transitionSpeed;
    }

    public boolean isPreventFreezingDamage() {
        return preventFreezingDamage;
    }

    public boolean isDamageBoostEnabled() {
        return damageBoostEnabled;
    }

    public int getDamageBoostAmplifier() {
        return damageBoostAmplifier;
    }

    public int getDamageBoostDurationSeconds() {
        return damageBoostDurationSeconds;
    }

    public boolean isDamageBoostShowParticles() {
        return damageBoostShowParticles;
    }

    public boolean isDamageBoostShowIcon() {
        return damageBoostShowIcon;
    }

    public boolean isBlindnessEnabled() {
        return blindnessEnabled;
    }

    public double getBlindnessRadius() {
        return blindnessRadius;
    }

    public int getBlindnessDurationSeconds() {
        return blindnessDurationSeconds;
    }

    public int getBlindnessUsesPerRound() {
        return blindnessUsesPerRound;
    }
}
