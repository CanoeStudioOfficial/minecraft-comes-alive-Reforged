package mca.entity.ai;

import mca.entity.EntityVillagerMCA;
import mca.village.Building;
import mca.village.Village;
import mca.village.VillageManager;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.util.math.BlockPos;

/**
 * 26.2 SeekIndoorShelterTask：下雨/雷暴或休息时间时，村民优先前往村庄住宅/旅馆避雨或休息。
 */
public class EntityAISeekIndoorShelter extends EntityAIBase {
    private final EntityVillagerMCA villager;
    private Building target;
    private int retryCooldown;
    private int repathCooldown;

    public EntityAISeekIndoorShelter(EntityVillagerMCA villager) {
        this.villager = villager;
        this.setMutexBits(1);
    }

    @Override
    public boolean shouldExecute() {
        if (retryCooldown > 0) {
            retryCooldown--;
            return false;
        }
        if (villager.isSleeping() || villager.isChild() || villager.getAttackTarget() != null) {
            return false;
        }
        if (!villager.world.isRaining() && !VillagerSchedule.isRestTime(villager)) {
            return false;
        }
        Village village = getHomeVillage();
        if (village == null) {
            return false;
        }
        if (isInsideAnyBuilding(village, villager.getPosition())) {
            return false;
        }
        target = findNearestShelter(village, villager.getPosition());
        return target != null && villager.getDistanceSq(target.getAnchor()) > 9.0D;
    }

    @Override
    public boolean shouldContinueExecuting() {
        return target != null
                && (villager.world.isRaining() || VillagerSchedule.isRestTime(villager))
                && !villager.isSleeping()
                && villager.getAttackTarget() == null
                && !target.contains(villager.getPosition())
                && !villager.getNavigator().noPath();
    }

    @Override
    public void startExecuting() {
        repathCooldown = 0;
        moveToTarget();
    }

    @Override
    public void updateTask() {
        if (--repathCooldown <= 0) {
            repathCooldown = 40;
            if (!villager.getNavigator().noPath()) {
                return;
            }
            moveToTarget();
        }
    }

    @Override
    public void resetTask() {
        target = null;
        villager.getNavigator().clearPath();
    }

    private void moveToTarget() {
        if (target != null && !villager.moveTowardsBlock(target.getAnchor(), 0.65D)) {
            retryCooldown = 100;
        }
    }

    private Village getHomeVillage() {
        VillageManager manager = VillageManager.get(villager.world);
        if (manager == null) {
            return null;
        }
        Village village = villager.getVillageId() > 0 ? manager.getVillage(villager.getVillageId()) : null;
        if (village == null) {
            village = manager.findNearestVillage(villager.getPosition(), 64);
        }
        return village;
    }

    private Building findNearestShelter(Village village, BlockPos origin) {
        Building best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Building building : village.getBuildings().values()) {
            if (!building.isHome() || building.contains(origin)) {
                continue;
            }
            double distance = building.getAnchor().distanceSq(origin);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = building;
            }
        }
        return best;
    }

    private boolean isInsideAnyBuilding(Village village, BlockPos pos) {
        for (Building building : village.getBuildings().values()) {
            if (building.contains(pos)) {
                return true;
            }
        }
        return false;
    }
}
