package ru.server.hunterandhider.hunter;

/**
 * Per-hunter state for the speed accumulation mechanic.
 */
public final class HunterSpeedState {

    private long speedStartTime;
    private long lastHitTime;
    private boolean waitingAfterHit;
    private int appliedAmplifier = -1;
    private int appliedLevel;

    public HunterSpeedState(long now, long initialDelayMillis) {
        this.speedStartTime = now + Math.max(0L, initialDelayMillis);
        this.lastHitTime = now;
    }

    public long getSpeedStartTime() {
        return speedStartTime;
    }

    public void setSpeedStartTime(long speedStartTime) {
        this.speedStartTime = speedStartTime;
    }

    public long getLastHitTime() {
        return lastHitTime;
    }

    public void setLastHitTime(long lastHitTime) {
        this.lastHitTime = lastHitTime;
    }

    public boolean isWaitingAfterHit() {
        return waitingAfterHit;
    }

    public void setWaitingAfterHit(boolean waitingAfterHit) {
        this.waitingAfterHit = waitingAfterHit;
    }

    public int getAppliedAmplifier() {
        return appliedAmplifier;
    }

    public void setAppliedAmplifier(int appliedAmplifier) {
        this.appliedAmplifier = appliedAmplifier;
    }

    public int getAppliedLevel() {
        return appliedLevel;
    }

    public void setAppliedLevel(int appliedLevel) {
        this.appliedLevel = appliedLevel;
    }
}
