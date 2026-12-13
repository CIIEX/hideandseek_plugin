package ru.server.hunterandhider.team;

import ru.server.hunterandhider.HunterAndHider;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Stores team assignments by player UUID.
 */
public final class TeamManager {

    private final HunterAndHider plugin;
    private final Map<UUID, TeamType> teams = new HashMap<>();

    public TeamManager(HunterAndHider plugin) {
        this.plugin = plugin;
    }

    /**
     * Assigns a player to a team if capacity and round rules allow it.
     */
    public boolean assignPlayer(UUID playerId, TeamType team) {
        return assignPlayer(playerId, team, false);
    }

    /**
     * Assigns a player to a team. Administrators may bypass capacity and
     * round restrictions by using force=true.
     */
    public boolean assignPlayer(UUID playerId, TeamType team, boolean force) {
        if (playerId == null || team == null) {
            return false;
        }
        if (!force && !canPlayerJoinTeam(playerId, team)) {
            return false;
        }
        teams.put(playerId, team);
        return true;
    }

    public void removePlayer(UUID playerId) {
        teams.remove(playerId);
    }

    public TeamType getPlayerTeam(UUID playerId) {
        if (playerId == null) {
            return null;
        }
        return teams.get(playerId);
    }

    public Set<UUID> getTeamPlayers(TeamType team) {
        if (team == null) {
            return Collections.emptySet();
        }
        Set<UUID> result = new HashSet<>();
        for (Map.Entry<UUID, TeamType> entry : teams.entrySet()) {
            if (entry.getValue() == team) {
                result.add(entry.getKey());
            }
        }
        return result;
    }

    public int getTeamSize(TeamType team) {
        return getTeamPlayers(team).size();
    }

    public boolean isPlayerInTeam(UUID playerId, TeamType team) {
        return getPlayerTeam(playerId) == team;
    }

    /**
     * Checks capacity, round state and team-switch rules.
     */
    public boolean canPlayerJoinTeam(UUID playerId, TeamType team) {
        if (playerId == null || team == null) {
            return false;
        }
        if (plugin.getGameManager() != null
                && plugin.getGameManager().isGameRunning()
                && !plugin.getConfigManager().allowTeamSwitchDuringRound()) {
            return false;
        }
        TeamType current = teams.get(playerId);
        if (current == team) {
            return true;
        }
        int capacity = team == TeamType.HUNTERS
                ? plugin.getConfigManager().getMaxHunters()
                : plugin.getConfigManager().getMaxHiders();
        return getTeamPlayers(team).size() < capacity;
    }

    public Map<UUID, TeamType> getAll() {
        return Collections.unmodifiableMap(teams);
    }

    public void clear() {
        teams.clear();
    }
}
