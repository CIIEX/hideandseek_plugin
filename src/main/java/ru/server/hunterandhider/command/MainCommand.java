package ru.server.hunterandhider.command;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import ru.server.hunterandhider.HunterAndHider;
import ru.server.hunterandhider.game.GameState;
import ru.server.hunterandhider.game.RoundManager;
import ru.server.hunterandhider.item.ItemType;
import ru.server.hunterandhider.team.TeamManager;
import ru.server.hunterandhider.team.TeamType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Main command: /hs (alias /hideandseek).
 */
public final class MainCommand implements CommandExecutor, TabCompleter {

    private final HunterAndHider plugin;

    public MainCommand(HunterAndHider plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            openMenu(sender);
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "join" -> openMenu(sender);
            case "team" -> handleTeam(sender, args);
            case "teams" -> handleTeams(sender);
            case "start" -> handleStart(sender);
            case "end" -> handleEnd(sender);
            case "setspawn" -> handleSetSpawn(sender, args);
            case "status" -> handleStatus(sender);
            case "reload" -> handleReload(sender);
            case "give" -> handleGive(sender, args);
            case "cleanup" -> handleCleanup(sender);
            default -> plugin.getMessageManager().send(sender, "general.usage");
        }
        return true;
    }

    private void openMenu(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            plugin.getMessageManager().send(sender, "general.player-only");
            return;
        }
        plugin.getTeamMenu().openMenu(player);
    }

    private void handleTeam(CommandSender sender, String[] args) {
        if (!requireAdmin(sender)) {
            return;
        }
        if (args.length < 2) {
            plugin.getMessageManager().send(sender, "general.usage");
            return;
        }
        String action = args[1].toLowerCase(Locale.ROOT);
        if ("set".equals(action)) {
            if (args.length < 4) {
                plugin.getMessageManager().send(sender, "general.usage");
                return;
            }
            Player target = Bukkit.getPlayerExact(args[2]);
            if (target == null) {
                plugin.getMessageManager().send(sender, "general.player-not-found");
                return;
            }
            TeamType team = TeamType.fromString(args[3]);
            if (team == null) {
                plugin.getMessageManager().send(sender, "team.unknown-team", "%team%", args[3]);
                return;
            }
            plugin.getTeamManager().assignPlayer(target.getUniqueId(), team, true);
            plugin.getMessageManager().send(sender, "team.admin-assigned",
                    "%player%", target.getName(),
                    "%team%", plugin.getMessageManager().plain(team.getNameKey()));
            plugin.getMessageManager().send(target, "team.assigned",
                    "%team%", plugin.getMessageManager().plain(team.getNameKey()));
            return;
        }
        if ("remove".equals(action)) {
            if (args.length < 3) {
                plugin.getMessageManager().send(sender, "general.usage");
                return;
            }
            Player target = Bukkit.getPlayerExact(args[2]);
            if (target == null) {
                plugin.getMessageManager().send(sender, "general.player-not-found");
                return;
            }
            TeamType current = plugin.getTeamManager().getPlayerTeam(target.getUniqueId());
            if (current == null) {
                plugin.getMessageManager().send(sender, "team.not-in-team",
                        "%player%", target.getName());
                return;
            }
            plugin.getTeamManager().removePlayer(target.getUniqueId());
            plugin.getMessageManager().send(sender, "team.admin-removed",
                    "%player%", target.getName());
            return;
        }
        plugin.getMessageManager().send(sender, "general.usage");
    }

    private void handleTeams(CommandSender sender) {
        TeamManager teamManager = plugin.getTeamManager();
        plugin.getMessageManager().send(sender, "team.roster-header");
        for (TeamType team : TeamType.values()) {
            List<String> names = new ArrayList<>();
            for (var playerId : teamManager.getTeamPlayers(team)) {
                Player player = Bukkit.getPlayer(playerId);
                names.add(player != null ? player.getName() : playerId.toString().substring(0, 8));
            }
            String teamName = plugin.getMessageManager().plain(team.getNameKey());
            if (names.isEmpty()) {
                plugin.getMessageManager().send(sender, "team.roster-empty", "%team%", teamName);
            } else {
                plugin.getMessageManager().send(sender, "team.roster-entry",
                        "%team%", teamName,
                        "%players%", String.join(", ", names));
            }
        }
    }

    private void handleStart(CommandSender sender) {
        if (!requireAdmin(sender)) {
            return;
        }
        RoundManager.StartResult result = plugin.getRoundManager().startRound();
        switch (result) {
            case SUCCESS -> plugin.getMessageManager().send(sender, "game.start-success");
            case ALREADY_RUNNING -> plugin.getMessageManager().send(sender, "game.start-already-running");
            case NO_HUNTERS -> plugin.getMessageManager().send(sender, "game.start-no-hunters");
            case NO_HIDERS -> plugin.getMessageManager().send(sender, "game.start-no-hiders");
            case MISSING_SPAWNS -> plugin.getMessageManager().send(sender, "game.start-no-spawns");
        }
    }

    private void handleEnd(CommandSender sender) {
        if (!requireAdmin(sender)) {
            return;
        }
        if (plugin.getGameManager().stopGame()) {
            plugin.getMessageManager().send(sender, "game.end-success");
        } else {
            plugin.getMessageManager().send(sender, "general.game-not-running");
        }
    }

    private void handleSetSpawn(CommandSender sender, String[] args) {
        if (!requireAdmin(sender)) {
            return;
        }
        if (!(sender instanceof Player player)) {
            plugin.getMessageManager().send(sender, "general.player-only");
            return;
        }
        if (args.length < 2) {
            plugin.getMessageManager().send(sender, "general.usage");
            return;
        }
        String key = args[1].toLowerCase(Locale.ROOT);
        if (!key.equals("lobby") && !key.equals("hunter") && !key.equals("hider")) {
            plugin.getMessageManager().send(sender, "command.unknown-spawn", "%spawn%", args[1]);
            return;
        }
        plugin.getConfigManager().setSpawn(key, player.getLocation());
        plugin.getMessageManager().send(sender, "command.setspawn-set", "%spawn%", key);
    }

    private void handleStatus(CommandSender sender) {
        GameState state = plugin.getGameManager().getGameState();
        String stateKey = switch (state) {
            case RUNNING -> "game.state-running";
            case STOPPED -> "game.state-stopped";
            default -> "game.state-waiting";
        };
        plugin.getMessageManager().send(sender, "game.status-header");
        plugin.getMessageManager().send(sender, "game.status-state",
                "%state%", plugin.getMessageManager().plain(stateKey));
        plugin.getMessageManager().send(sender, "game.status-hunters",
                "%count%", String.valueOf(plugin.getGameManager().getActiveHunters().size()));
        plugin.getMessageManager().send(sender, "game.status-hiders",
                "%count%", String.valueOf(plugin.getGameManager().getActiveHiders().size()));
        plugin.getMessageManager().send(sender, "game.status-spawns",
                "%lobby%", spawnFlag(plugin.getConfigManager().getLobbySpawn()),
                "%hunter%", spawnFlag(plugin.getConfigManager().getHunterSpawn()),
                "%hider%", spawnFlag(plugin.getConfigManager().getHiderSpawn()));
        if (state == GameState.RUNNING) {
            long seconds = Math.max(0L,
                    (System.currentTimeMillis() - plugin.getGameManager().getRoundStartTime()) / 1000L);
            plugin.getMessageManager().send(sender, "game.status-time",
                    "%time%", seconds + "s");
        }
    }

    private String spawnFlag(org.bukkit.Location location) {
        return location != null ? "&a✔" : "&c✘";
    }

    private void handleReload(CommandSender sender) {
        if (!requireAdmin(sender)) {
            return;
        }
        plugin.getConfigManager().reload();
        plugin.getMessageManager().load();
        plugin.getMessageManager().send(sender, "general.reload");
    }

    private void handleGive(CommandSender sender, String[] args) {
        if (!requireAdmin(sender)) {
            return;
        }
        if (args.length < 3) {
            plugin.getMessageManager().send(sender, "general.usage");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            plugin.getMessageManager().send(sender, "general.player-not-found");
            return;
        }
        ItemType type = ItemType.fromString(args[2]);
        if (type == null) {
            plugin.getMessageManager().send(sender, "item.unknown", "%item%", args[3]);
            return;
        }
        target.getInventory().addItem(plugin.getItemFactory().create(type));
        plugin.getMessageManager().send(sender, "item.given",
                "%item%", type.name().toLowerCase(Locale.ROOT),
                "%player%", target.getName());
    }

    private void handleCleanup(CommandSender sender) {
        if (!requireAdmin(sender)) {
            return;
        }
        plugin.getRoundManager().removeTemporaryObjects();
        plugin.getMessageManager().send(sender, "general.cleanup");
    }

    private boolean requireAdmin(CommandSender sender) {
        if (sender.hasPermission("hunterandhider.admin")) {
            return true;
        }
        plugin.getMessageManager().send(sender, "general.no-permission");
        return false;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return filter(List.of("join", "team", "teams", "start", "end",
                    "setspawn", "status", "reload", "give", "cleanup"), args[0]);
        }
        if (args.length == 2) {
            switch (args[0].toLowerCase(Locale.ROOT)) {
                case "team" -> {
                    return filter(List.of("set", "remove"), args[1]);
                }
                case "setspawn" -> {
                    return filter(List.of("lobby", "hunter", "hider"), args[1]);
                }
                case "give" -> {
                    return filter(onlineNames(), args[1]);
                }
                default -> {
                    return List.of();
                }
            }
        }
        if (args.length == 3) {
            switch (args[0].toLowerCase(Locale.ROOT)) {
                case "team" -> {
                    return filter(onlineNames(), args[2]);
                }
                case "give" -> {
                    return filter(List.of("decoy", "trap", "blindness"), args[2]);
                }
                default -> {
                    return List.of();
                }
            }
        }
        if (args.length == 4 && "team".equalsIgnoreCase(args[0])) {
            return filter(List.of("hunters", "hiders"), args[3]);
        }
        return List.of();
    }

    private List<String> onlineNames() {
        List<String> names = new ArrayList<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            names.add(player.getName());
        }
        return names;
    }

    private List<String> filter(List<String> options, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        List<String> result = new ArrayList<>();
        for (String option : options) {
            if (option.toLowerCase(Locale.ROOT).startsWith(lower)) {
                result.add(option);
            }
        }
        return result;
    }
}
