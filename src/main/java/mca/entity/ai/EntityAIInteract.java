package mca.entity.ai;

import mca.entity.EntityVillagerMCA;
import mca.enums.EnumChore;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.player.EntityPlayer;

/**
 * 26.2 InteractTask 的 1.12.2 移植：村民与正在交互的玩家保持面向并走近。
 * 交互对象由 EventHooks 在打开交互界面时写入，超时自动失效。
 */
public class EntityAIInteract extends EntityAIBase {
    private static final long FAILED_PATH_RETRY_TICKS = 20L;
    private final float speedModifier;
    private final EntityVillagerMCA villager;
    private EntityPlayer actingPlayer;
    private long nextWalkAttemptTime;

    public EntityAIInteract(EntityVillagerMCA villager, float speedModifier) {
        this.villager = villager;
        this.speedModifier = speedModifier;
        this.setMutexBits(3);
    }

    public static boolean shouldRun(EntityVillagerMCA villager) {
        if (villager == null || villager.world == null || villager.world.isRemote) {
            return false;
        }
        if (!villager.isEntityAlive() || villager.getAttackTarget() != null
                || villager.isInWater() || villager.hurtTime > 0) {
            return false;
        }
        if (EnumChore.byId(villager.get(EntityVillagerMCA.ACTIVE_CHORE)) != EnumChore.NONE) {
            return false;
        }
        EntityPlayer player = villager.getInteractingPlayer();
        return player != null && player.isEntityAlive() && villager.getDistanceSq(player) <= 25.0D;
    }

    @Override
    public boolean shouldExecute() {
        if (!shouldRun(villager)) {
            return false;
        }
        actingPlayer = villager.getInteractingPlayer();
        return actingPlayer != null;
    }

    @Override
    public boolean shouldContinueExecuting() {
        return shouldRun(villager) && villager.getInteractingPlayer() == actingPlayer;
    }

    @Override
    public void startExecuting() {
        actingPlayer = villager.getInteractingPlayer();
        nextWalkAttemptTime = 0L;
        followPlayer(false);
    }

    @Override
    public void resetTask() {
        actingPlayer = null;
        villager.getNavigator().clearPath();
    }

    @Override
    public void updateTask() {
        followPlayer(true);
    }

    private void followPlayer(boolean move) {
        EntityPlayer player = villager.getInteractingPlayer();
        if (player == null) {
            actingPlayer = null;
            villager.getNavigator().clearPath();
            return;
        }
        actingPlayer = player;
        villager.getLookHelper().setLookPositionWithEntity(player, 30.0F, 30.0F);
        if (!move) {
            return;
        }
        long now = villager.world.getTotalWorldTime();
        if (villager.getNavigator().noPath() && now < nextWalkAttemptTime) {
            return;
        }
        if (villager.getDistanceSq(player) > 4.0D) {
            villager.getNavigator().tryMoveToEntityLiving(player, speedModifier);
        } else {
            villager.getNavigator().clearPath();
        }
        nextWalkAttemptTime = now + FAILED_PATH_RETRY_TICKS;
    }
}
