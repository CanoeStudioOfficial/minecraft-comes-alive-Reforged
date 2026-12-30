package mca.entity.ai;

import mca.entity.EntityVillagerMCA;
import net.minecraft.entity.ai.EntityAIBase;

/**
 * 26.2 GrieveTask 的 1.12.2 移植：在重试冷却结束且墓地可用时恢复哀悼流程。
 */
public class EntityAIGrieve extends EntityAIBase {
    private final EntityVillagerMCA villager;

    public EntityAIGrieve(EntityVillagerMCA villager) {
        this.villager = villager;
        this.setMutexBits(0);
    }

    @Override
    public boolean shouldExecute() {
        return Mourning.canResumeScheduled(villager);
    }

    @Override
    public boolean shouldContinueExecuting() {
        return false;
    }

    @Override
    public void startExecuting() {
        Mourning.resumeScheduled(villager);
    }
}
