package ru.server.hunterandhider.ability;

import org.bukkit.Location;

import java.util.UUID;

/**
 * Immutable placement data plus mutable lifecycle fields for a detection trap.
 */
public final class TrapData {

    private final UUID creatorId;
    private final Location location;
    private final double radius;
    private final long placementTime;
    private long removalTime;
    private boolean active;

    public TrapData(UUID creatorId, Location location, double radius,
                    long placementTime, long removalTime, boolean active) {
        this.creatorId = creatorId;
        this.location = location.clone();
        this.radius = radius;
        this.placementTime = placementTime;
        this.removalTime = removalTime;
        this.active = active;
    }

    public UUID getCreatorId() {
        return creatorId;
    }

    public Location getLocation() {
        return location.clone();
    }

    public double getRadius() {
        return radius;
    }

    public long getPlacementTime() {
        return placementTime;
    }

    public long getRemovalTime() {
        return removalTime;
    }

    public void setRemovalTime(long removalTime) {
        this.removalTime = removalTime;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
