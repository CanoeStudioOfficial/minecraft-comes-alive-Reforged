package mca.entity.ai;

import mca.entity.EntityVillagerMCA;
import mca.enums.EnumMoveState;
import net.minecraft.entity.ai.EntityAIBase;

/**
 * 26.2 StayTask 的 1.12.2 移植：Staying 状态下持续停止寻路（恐慌时释放）。
 */
public class EntityAIStay extends EntityAIBase {
    private final EntityVillagerMCA villager;

    public EntityAIStay(EntityVillagerMCA villager) {
        this.villager = villager;
        this.setMutexBits(1);
    }

    private boolean isStaying() {
        return EnumMoveState.byId(villager.get(EntityVillagerMCA.MOVE_STATE)) == EnumMoveState.STAY
                && villager.get(EntityVillagerMCA.PANIC_TIMER) <= 0
                && villager.getAttackTarget() == null;
    }

    @Override
    public boolean shouldExecute() {
        return isStaying();
    }

    @Override
    public boolean shouldContinueExecuting() {
        return isStaying();
    }

    @Override
    public void startExecuting() {
        villager.getNavigator().clearPath();
        villager.motionX = 0.0D;
        villager.motionZ = 0.0D;
    }

    @Override
    public void updateTask() {
        villager.getNavigator().clearPath();
        villager.setMoveForward(0.0F);
        villager.setMoveStrafing(0.0F);
    }
}
