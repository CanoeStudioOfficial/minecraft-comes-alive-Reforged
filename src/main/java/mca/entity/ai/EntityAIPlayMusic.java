package mca.entity.ai;

import mca.entity.EntityVillagerMCA;
import mca.enums.EnumChore;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;

/**
 * 26.2 PlayImmersiveMelodyTask 的 1.12.2 无外部乐器依赖版本：
 * 村民在闲暇/聚会时段会演奏一段竖琴旋律，附近村民会转头聆听。
 */
public class EntityAIPlayMusic extends EntityAIBase {
    private static final int PERFORMANCE_DURATION = 900;
    private static final int RETRY_COOLDOWN = 2400;
    private static final int[] MELODY = {0, 2, 4, 7, 9, 7, 4, 2, 0, 4, 7, 12, 11, 9, 7, 4, 2, 0};

    private final EntityVillagerMCA villager;
    private int remainingTicks;
    private long nextAttemptTime;
    private int noteTimer;
    private int noteIndex;

    public EntityAIPlayMusic(EntityVillagerMCA villager) {
        this.villager = villager;
        this.setMutexBits(1);
    }

    @Override
    public boolean shouldExecute() {
        if (villager.world.isRemote || villager.isChild() || villager.isSleeping()) {
            return false;
        }
        if (villager.getAttackTarget() != null || villager.getCustomer() != null) {
            return false;
        }
        if (EnumChore.byId(villager.get(EntityVillagerMCA.ACTIVE_CHORE)) != EnumChore.NONE) {
            return false;
        }
        if (!VillagerSchedule.isIdleOrMeetTime(villager) || villager.world.isRaining()) {
            return false;
        }
        long now = villager.world.getTotalWorldTime();
        if (now < nextAttemptTime) {
            return false;
        }
        nextAttemptTime = now + RETRY_COOLDOWN;
        if (villager.world.rand.nextFloat() >= 0.25F) {
            return false;
        }
        remainingTicks = PERFORMANCE_DURATION;
        noteTimer = 0;
        noteIndex = 0;
        return true;
    }

    @Override
    public boolean shouldContinueExecuting() {
        return remainingTicks > 0
                && !villager.isSleeping()
                && !villager.isChild()
                && villager.getAttackTarget() == null
                && villager.getCustomer() == null
                && VillagerSchedule.isIdleOrMeetTime(villager);
    }

    @Override
    public void startExecuting() {
        villager.getNavigator().clearPath();
        villager.getLookHelper().setLookPosition(villager.posX, villager.posY + 1.6D, villager.posZ, 30.0F, 30.0F);
    }

    @Override
    public void updateTask() {
        remainingTicks--;
        if (remainingTicks % 40 == 0) {
            villager.getNavigator().clearPath();
            lookAtNearbyVillagers();
        }
        if (--noteTimer <= 0) {
            noteTimer = 6;
            int note = MELODY[noteIndex++ % MELODY.length];
            float pitch = (float) Math.pow(2.0D, (note - 12) / 12.0D);
            villager.world.playSound(null, villager.posX, villager.posY + 1.4D, villager.posZ,
                    SoundEvents.BLOCK_NOTE_HARP, SoundCategory.NEUTRAL, 0.7F, pitch);
            villager.world.spawnParticle(EnumParticleTypes.NOTE, villager.posX, villager.posY + 1.8D, villager.posZ,
                    0.0D, 0.0D, 0.0D, note);
        }
    }

    @Override
    public void resetTask() {
        remainingTicks = 0;
        villager.getNavigator().clearPath();
    }

    private void lookAtNearbyVillagers() {
        for (EntityVillagerMCA other : villager.world.getEntitiesWithinAABB(EntityVillagerMCA.class, villager.getEntityBoundingBox().grow(8.0D))) {
            if (other != villager && !other.isChild()) {
                other.getLookHelper().setLookPositionWithEntity(villager, 30.0F, 30.0F);
            }
        }
    }
}
