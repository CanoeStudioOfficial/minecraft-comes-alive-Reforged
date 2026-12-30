package mca.entity.ai;

import mca.entity.EntityVillagerMCA;

/**
 * 26.2 RangedCombatState 的 1.12.2 移植。
 */
public enum RangedCombatState {
    HOLD,
    STRAFE,
    APPROACH,
    REPOSITION,
    RECOVER,
    KITE,
    EMERGENCY_FLEE;

    public boolean suppressesRangedAttack() {
        return !permitsDrawing();
    }

    public boolean permitsDrawing() {
        return this != EMERGENCY_FLEE && this != REPOSITION && this != RECOVER;
    }

    public boolean permitsBowDrawContinuation() {
        return this != RECOVER;
    }

    public boolean permitsAiming(EntityVillagerMCA entity) {
        return this != EMERGENCY_FLEE && permitsBowDrawContinuation()
                && entity != null && entity.getRangedCombatState() == this
                && entity.getAttackTarget() != null;
    }

    public static RangedCombatState current(EntityVillagerMCA entity) {
        if (entity == null || entity.getRangedCombatState() == null) {
            return HOLD;
        }
        return entity.getRangedCombatState();
    }
}
