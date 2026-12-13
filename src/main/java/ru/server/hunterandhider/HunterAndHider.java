package ru.server.hunterandhider;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;
import ru.server.hunterandhider.ability.AbilityManager;
import ru.server.hunterandhider.ability.BlindnessService;
import ru.server.hunterandhider.ability.DamageBoostService;
import ru.server.hunterandhider.ability.DecoyService;
import ru.server.hunterandhider.ability.TrapService;
import ru.server.hunterandhider.command.MainCommand;
import ru.server.hunterandhider.config.ConfigManager;
import ru.server.hunterandhider.config.MessageManager;
import ru.server.hunterandhider.effects.EffectManager;
import ru.server.hunterandhider.effects.FreezeStressService;
import ru.server.hunterandhider.effects.HeartbeatService;
import ru.server.hunterandhider.game.GameManager;
import ru.server.hunterandhider.game.PlayerStateManager;
import ru.server.hunterandhider.game.RoundManager;
import ru.server.hunterandhider.hunter.HunterSpeedService;
import ru.server.hunterandhider.item.CustomItemFactory;
import ru.server.hunterandhider.item.ItemListener;
import ru.server.hunterandhider.listener.DamageListener;
import ru.server.hunterandhider.listener.EntityListener;
import ru.server.hunterandhider.listener.InventoryListener;
import ru.server.hunterandhider.listener.PlayerListener;
import ru.server.hunterandhider.team.TeamManager;
import ru.server.hunterandhider.team.TeamMenu;
import ru.server.hunterandhider.util.CleanupManager;
import ru.server.hunterandhider.util.CooldownManager;

/**
 * Plugin entry point. Initializes managers, registers listeners and commands
 * and shuts everything down cleanly.
 */
public final class HunterAndHider extends JavaPlugin {

    private ConfigManager configManager;
    private MessageManager messageManager;
    private TeamManager teamManager;
    private GameManager gameManager;
    private PlayerStateManager playerStateManager;
    private CustomItemFactory itemFactory;
    private CooldownManager cooldownManager;
    private HunterSpeedService hunterSpeedService;
    private DecoyService decoyService;
    private TrapService trapService;
    private BlindnessService blindnessService;
    private DamageBoostService damageBoostService;
    private HeartbeatService heartbeatService;
    private FreezeStressService freezeStressService;
    private EffectManager effectManager;
    private AbilityManager abilityManager;
    private RoundManager roundManager;
    private CleanupManager cleanupManager;
    private TeamMenu teamMenu;
    private MainCommand mainCommand;

    @Override
    public void onEnable() {
        configManager = new ConfigManager(this);
        configManager.load();

        messageManager = new MessageManager(this);
        messageManager.load();

        teamManager = new TeamManager(this);
        gameManager = new GameManager(this, teamManager);

        playerStateManager = new PlayerStateManager(this);
        itemFactory = new CustomItemFactory(this);
        cooldownManager = new CooldownManager();

        hunterSpeedService = new HunterSpeedService(this, gameManager);
        decoyService = new DecoyService(this, gameManager, cooldownManager);
        trapService = new TrapService(this, gameManager);
        blindnessService = new BlindnessService(this, gameManager);
        damageBoostService = new DamageBoostService(this, gameManager);
        heartbeatService = new HeartbeatService(this, gameManager);
        freezeStressService = new FreezeStressService(this, gameManager);
        effectManager = new EffectManager(this, heartbeatService, freezeStressService);
        abilityManager = new AbilityManager(decoyService, trapService,
                blindnessService, damageBoostService);

        roundManager = new RoundManager(this, gameManager, teamManager,
                playerStateManager, itemFactory, abilityManager,
                hunterSpeedService, effectManager);
        gameManager.setRoundManager(roundManager);

        cleanupManager = new CleanupManager(this);
        teamMenu = new TeamMenu(this, teamManager);
        mainCommand = new MainCommand(this);

        registerListeners();
        registerCommands();

        getLogger().info("HunterAndHider enabled. Waiting for a round to be started.");
    }

    @Override
    public void onDisable() {
        if (abilityManager != null) {
            abilityManager.stopTasks();
        }
        if (effectManager != null) {
            effectManager.stop();
        }
        if (hunterSpeedService != null) {
            hunterSpeedService.stop();
        }
        if (gameManager != null && gameManager.isGameRunning()
                && playerStateManager != null) {
            playerStateManager.restoreAllOnline();
        }
        if (cleanupManager != null) {
            cleanupManager.cleanupAll();
        }
        if (cooldownManager != null) {
            cooldownManager.clearAll();
        }
        getLogger().info("HunterAndHider disabled.");
    }

    private void registerListeners() {
        PluginManager pluginManager = getServer().getPluginManager();
        pluginManager.registerEvents(teamMenu, this);
        pluginManager.registerEvents(new PlayerListener(this), this);
        pluginManager.registerEvents(new DamageListener(this), this);
        pluginManager.registerEvents(new InventoryListener(this), this);
        pluginManager.registerEvents(new EntityListener(this), this);
        pluginManager.registerEvents(new ItemListener(this), this);
        // TEMP DEBUG (remove after P18 diagnosis): log every PlayerInteractEvent
        pluginManager.registerEvents(new org.bukkit.event.Listener() {
            @org.bukkit.event.EventHandler(priority = org.bukkit.event.EventPriority.LOWEST, ignoreCancelled = false)
            public void onAnyInteract(org.bukkit.event.player.PlayerInteractEvent e) {
                getLogger().info("[DEBUG-PIE] player=" + e.getPlayer().getName()
                        + " hand=" + e.getHand() + " action=" + e.getAction()
                        + " item=" + (e.getItem() != null ? e.getItem().getType() : "null")
                        + " block=" + (e.getClickedBlock() != null ? e.getClickedBlock().getType() : "null")
                        + " cancelled=" + e.isCancelled());
            }
        }, this);
    }

    private void registerCommands() {
        PluginCommand command = getCommand("hs");
        if (command != null) {
            command.setExecutor(mainCommand);
            command.setTabCompleter(mainCommand);
        }
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public MessageManager getMessageManager() {
        return messageManager;
    }

    public TeamManager getTeamManager() {
        return teamManager;
    }

    public GameManager getGameManager() {
        return gameManager;
    }

    public PlayerStateManager getPlayerStateManager() {
        return playerStateManager;
    }

    public CustomItemFactory getItemFactory() {
        return itemFactory;
    }

    public CooldownManager getCooldownManager() {
        return cooldownManager;
    }

    public HunterSpeedService getHunterSpeedService() {
        return hunterSpeedService;
    }

    public DecoyService getDecoyService() {
        return decoyService;
    }

    public TrapService getTrapService() {
        return trapService;
    }

    public BlindnessService getBlindnessService() {
        return blindnessService;
    }

    public DamageBoostService getDamageBoostService() {
        return damageBoostService;
    }

    public HeartbeatService getHeartbeatService() {
        return heartbeatService;
    }

    public FreezeStressService getFreezeStressService() {
        return freezeStressService;
    }

    public EffectManager getEffectManager() {
        return effectManager;
    }

    public AbilityManager getAbilityManager() {
        return abilityManager;
    }

    public RoundManager getRoundManager() {
        return roundManager;
    }

    public CleanupManager getCleanupManager() {
        return cleanupManager;
    }

    public TeamMenu getTeamMenu() {
        return teamMenu;
    }
}
