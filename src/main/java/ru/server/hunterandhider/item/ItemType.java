package ru.server.hunterandhider.item;

import org.bukkit.Material;

/**
 * Types of custom ability items.
 * Items are identified through PersistentDataContainer, never by name or lore.
 */
public enum ItemType {

    DECOY(Material.ARMOR_STAND, "items.decoy.name", "items.decoy.lore"),
    TRAP(Material.TRIPWIRE_HOOK, "items.trap.name", "items.trap.lore"),
    BLINDNESS(Material.INK_SAC, "items.blindness.name", "items.blindness.lore");

    private final Material material;
    private final String nameKey;
    private final String loreKey;

    ItemType(Material material, String nameKey, String loreKey) {
        this.material = material;
        this.nameKey = nameKey;
        this.loreKey = loreKey;
    }

    public Material getMaterial() {
        return material;
    }

    public String getNameKey() {
        return nameKey;
    }

    public String getLoreKey() {
        return loreKey;
    }

    public static ItemType fromString(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim().toLowerCase(java.util.Locale.ROOT);
        for (ItemType type : values()) {
            if (type.name().toLowerCase(java.util.Locale.ROOT).equals(normalized)) {
                return type;
            }
        }
        switch (normalized) {
            case "приманка":
                return DECOY;
            case "ловушка":
                return TRAP;
            case "слепота":
                return BLINDNESS;
            default:
                return null;
        }
    }
}
