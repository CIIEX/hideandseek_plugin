package ru.server.hunterandhider.game;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import ru.server.hunterandhider.HunterAndHider;
import ru.server.hunterandhider.team.TeamManager;
import ru.server.hunterandhider.team.TeamType;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Central game-mode manager: current state, rosters and round timestamps.
 */
public final class GameManager {

    private final HunterAndHider plugin;
    private final TeamManager teamManager;

    private RoundManager roundManager;
    private GameState state = GameState.WAITING;
    private long roundStartTime;

    public GameManager(HunterAndHider plugin, TeamManager teamManager) {
        this.plugin = plugin;
        this.teamManager = teamManager;
    }

    public void setRoundManager(RoundManager roundManager) {
        this.roundManager = roundManager;
    }

    /**
     * Starts a round through the round manager.
     */
    public boolean startGame() {
        if (state == GameState.RUNNING || roundManager == null) {
            return false;
        }
        return roundManager.startRound() == RoundManager.StartResult.SUCCESS;
    }

    /**
     * Ends the current round through the round manager.
     */
    public boolean stopGame() {
        if (state != GameState.RUNNING || roundManager == null) {
            return false;
        }
        roundManager.endRound();
        return true;
    }

    public boolean isGameRunning() {
        return state == GameState.RUNNING;
    }

    public GameState getGameState() {
        return state;
    }

    public void setGameState(GameState state) {
        this.state = state == null ? GameState.WAITING : state;
    }

    public long getRoundStartTime() {
        return roundStartTime;
    }

    public void setRoundStartTime(long roundStartTime) {
        this.roundStartTime = roundStartTime;
    }

    /**
     * @return online players assigned to the Hunters team.
     */
    public List<Player> getActiveHunters() {
        return getActiveByTeam(TeamType.HUNTERS);
    }

    /**
     * @return online players assigned to the Hiders team.
     */
    public List<Player> getActiveHiders() {
        return getActiveByTeam(TeamType.HIDERS);
    }

    public List<Player> getActiveByTeam(TeamType team) {
        List<Player> result = new ArrayList<>();
        if (team == null) {
            return result;
        }
        for (UUID playerId : teamManager.getTeamPlayers(team)) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) {
                result.add(player);
            }
        }
        return result;
    }

    public Map<TeamType, List<Player>> getPlayersByTeam() {
        Map<TeamType, List<Player>> result = new EnumMap<>(TeamType.class);
        for (TeamType team : TeamType.values()) {
            result.put(team, getActiveByTeam(team));
        }
        return result;
    }

    public boolean isParticipant(Player player) {
        return player != null && teamManager.getPlayerTeam(player.getUniqueId()) != null;
    }

    public boolean isActiveHunter(Player player) {
        return player != null && teamManager.getPlayerTeam(player.getUniqueId()) == TeamType.HUNTERS;
    }

    public boolean isActiveHider(Player player) {
        return player != null && teamManager.getPlayerTeam(player.getUniqueId()) == TeamType.HIDERS;
    }
}
