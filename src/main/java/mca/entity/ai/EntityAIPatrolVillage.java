package mca.entity.ai;

import mca.entity.EntityVillagerMCA;
import mca.enums.EnumChore;
import mca.village.Village;
import mca.village.VillageManager;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.util.math.BlockPos;

/**
 * 26.2 PatrolVillageTask 的 1.12.2 等价实现：
 * 守卫/强盗在所属 MCA 村庄范围内随机选择巡逻点并往返，替代原版只识别原版村庄门的 MoveThroughVillage。
 */
public class EntityAIPatrolVillage extends EntityAIBase {
    private static final double PATROL_SPEED = 0.4D;
    private static final int REPATH_INTERVAL = 100;
    private static final double ARRIVE_DISTANCE_SQ = 9.0D;
    private static final int MAX_PATROL_RADIUS = 48;

    private final EntityVillagerMCA villager;
    private Village village;
    private BlockPos target;
    private int retryCooldown;
    private int repathCooldown;

    public EntityAIPatrolVillage(EntityVillagerMCA villager) {
        this.villager = villager;
        this.setMutexBits(1);
    }

    @Override
    public boolean shouldExecute() {
        if (retryCooldown > 0) {
            retryCooldown--;
            return false;
        }
        if (villager.world == null || villager.world.isRemote || villager.isChild() || villager.isSleeping()) {
            return false;
        }
        if (villager.getAttackTarget() != null || villager.getCustomer() != null) {
            return false;
        }
        if (EnumChore.byId(villager.get(EntityVillagerMCA.ACTIVE_CHORE)) != EnumChore.NONE) {
            return false;
        }
        village = VillageManager.get(villager.world).getVillageForVillager(villager);
        if (village == null) {
            return false;
        }
        target = pickPatrolPoint();
        if (target == null || villager.getDistanceSq(target) <= ARRIVE_DISTANCE_SQ) {
            retryCooldown = 40;
            return false;
        }
        return true;
    }

    @Override
    public boolean shouldContinueExecuting() {
        return target != null
                && !villager.isSleeping()
                && villager.getAttackTarget() == null
                && villager.getCustomer() == null
                && !villager.getNavigator().noPath();
    }

    @Override
    public void startExecuting() {
        repathCooldown = 0;
        moveToTarget();
    }

    @Override
    public void updateTask() {
        if (villager.getDistanceSq(target) <= ARRIVE_DISTANCE_SQ) {
            target = pickPatrolPoint();
            repathCooldown = 0;
        }
        if (repathCooldown > 0) {
            repathCooldown--;
        }
        if (repathCooldown <= 0 && villager.getNavigator().noPath()) {
            repathCooldown = REPATH_INTERVAL;
            moveToTarget();
        }
    }

    @Override
    public void resetTask() {
        target = null;
        village = null;
        villager.getNavigator().clearPath();
    }

    private void moveToTarget() {
        if (target == null) {
            return;
        }
        if (!villager.moveTowardsBlock(target, PATROL_SPEED)) {
            target = pickPatrolPoint();
            retryCooldown = 60;
        }
    }

    private BlockPos pickPatrolPoint() {
        if (village == null || village.getCenter() == null) {
            return null;
        }
        int radius = Math.max(8, Math.min(village.getRadius(), MAX_PATROL_RADIUS));
        double angle = villager.getRNG().nextDouble() * Math.PI * 2.0D;
        double distance = Math.sqrt(villager.getRNG().nextDouble()) * radius;
        int x = village.getCenter().getX() + (int) Math.round(Math.cos(angle) * distance);
        int z = village.getCenter().getZ() + (int) Math.round(Math.sin(angle) * distance);
        int y = Math.max(1, villager.world.getHeight(x, z));
        return new BlockPos(x, y, z);
    }
}
