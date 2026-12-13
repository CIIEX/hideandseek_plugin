package ru.server.hunterandhider.game;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;

import java.util.List;

/**
 * Immutable snapshot of a player's state taken when a round starts.
 */
public record PlayerSnapshot(
        ItemStack[] contents,
        ItemStack[] armor,
        ItemStack offhand,
        float exp,
        int level,
        GameMode gameMode,
        boolean allowFlight,
        boolean flying,
        double health,
        int foodLevel,
        float saturation,
        List<PotionEffect> effects,
        int freezeTicks,
        Location location) {

    public PlayerSnapshot {
        contents = contents == null ? new ItemStack[0] : contents.clone();
        armor = armor == null ? new ItemStack[0] : armor.clone();
        offhand = offhand == null ? null : offhand.clone();
        effects = effects == null ? List.of() : List.copyOf(effects);
        location = location == null ? null : location.clone();
    }

    @Override
    public ItemStack[] contents() {
        return contents.clone();
    }

    @Override
    public ItemStack[] armor() {
        return armor.clone();
    }

    @Override
    public ItemStack offhand() {
        return offhand == null ? null : offhand.clone();
    }

    @Override
    public Location location() {
        return location == null ? null : location.clone();
    }
}
