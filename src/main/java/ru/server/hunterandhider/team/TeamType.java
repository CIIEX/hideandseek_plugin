package ru.server.hunterandhider.team;

import org.bukkit.ChatColor;

/**
 * The two teams of the game.
 */
public enum TeamType {

    HUNTERS("hunters", ChatColor.RED, "team.hunters-name"),
    HIDERS("hiders", ChatColor.GREEN, "team.hiders-name");

    private final String key;
    private final ChatColor color;
    private final String nameKey;

    TeamType(String key, ChatColor color, String nameKey) {
        this.key = key;
        this.color = color;
        this.nameKey = nameKey;
    }

    public String getKey() {
        return key;
    }

    public ChatColor getColor() {
        return color;
    }

    public String getNameKey() {
        return nameKey;
    }

    /**
     * Parses English and Russian team names.
     */
    public static TeamType fromString(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim().toLowerCase(java.util.Locale.ROOT);
        for (TeamType team : values()) {
            if (team.key.equals(normalized) || team.name().toLowerCase(java.util.Locale.ROOT).equals(normalized)) {
                return team;
            }
        }
        switch (normalized) {
            case "hunter":
            case "h":
            case "охотник":
            case "охотники":
                return HUNTERS;
            case "hider":
            case "прячущийся":
            case "прячущиеся":
                return HIDERS;
            default:
                return null;
        }
    }
}
