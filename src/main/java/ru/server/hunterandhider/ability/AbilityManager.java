package ru.server.hunterandhider.ability;

/**
 * Aggregates the ability services and controls their scheduler tasks.
 */
public final class AbilityManager {

    private final DecoyService decoyService;
    private final TrapService trapService;
    private final BlindnessService blindnessService;
    private final DamageBoostService damageBoostService;

    public AbilityManager(DecoyService decoyService, TrapService trapService,
                          BlindnessService blindnessService, DamageBoostService damageBoostService) {
        this.decoyService = decoyService;
        this.trapService = trapService;
        this.blindnessService = blindnessService;
        this.damageBoostService = damageBoostService;
    }

    public void startTasks() {
        decoyService.start();
        trapService.start();
    }

    public void stopTasks() {
        decoyService.stop();
        trapService.stop();
    }

    /**
     * Clears per-round ability state (decoys, traps, blindness uses).
     */
    public void resetRound() {
        decoyService.reset();
        trapService.reset();
        blindnessService.reset();
        damageBoostService.reset();
    }

    /**
     * Removes temporary objects and effects at the end of a round.
     */
    public void cleanupRound() {
        decoyService.removeAll();
        trapService.removeAll();
        blindnessService.reset();
        damageBoostService.reset();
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
}
