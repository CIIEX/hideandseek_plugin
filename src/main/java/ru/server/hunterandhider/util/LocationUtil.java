package ru.server.hunterandhider.util;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;

import java.util.Locale;

/**
 * Location serialization helpers.
 * Format: world;x;y;z;yaw;pitch
 */
public final class LocationUtil {

    private LocationUtil() {
    }

    public static String serialize(Location location) {
        if (location == null || location.getWorld() == null) {
            return null;
        }
        return String.format(Locale.US, "%s;%.3f;%.3f;%.3f;%.3f;%.3f",
                location.getWorld().getName(),
                location.getX(), location.getY(), location.getZ(),
                location.getYaw(), location.getPitch());
    }

    public static Location deserialize(String raw) {
        if (raw == null || raw.isBlank() || "null".equalsIgnoreCase(raw.trim())) {
            return null;
        }
        String[] parts = raw.split(";");
        if (parts.length < 4) {
            return null;
        }
        World world = Bukkit.getWorld(parts[0]);
        if (world == null) {
            return null;
        }
        try {
            double x = Double.parseDouble(parts[1]);
            double y = Double.parseDouble(parts[2]);
            double z = Double.parseDouble(parts[3]);
            float yaw = parts.length > 4 ? Float.parseFloat(parts[4]) : 0.0f;
            float pitch = parts.length > 5 ? Float.parseFloat(parts[5]) : 0.0f;
            return new Location(world, x, y, z, yaw, pitch);
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    public static boolean isSameWorld(Location first, Location second) {
        if (first == null || second == null || first.getWorld() == null || second.getWorld() == null) {
            return false;
        }
        return first.getWorld().equals(second.getWorld());
    }

    /**
     * Centers the location on the block grid (x/z center, y bottom).
     */
    public static Location center(Location location) {
        Location copy = location.clone();
        copy.setX(Math.floor(copy.getX()) + 0.5);
        copy.setZ(Math.floor(copy.getZ()) + 0.5);
        return copy;
    }
}
