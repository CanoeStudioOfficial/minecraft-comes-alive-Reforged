package mca.entity.ai;

import mca.core.minecraft.ProfessionsMCA;
import mca.entity.EntityVillagerMCA;
import mca.enums.EnumChore;
import mca.village.Building;
import mca.village.Village;
import mca.village.VillageManager;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.util.math.BlockPos;

/**
 * 26.2 EnterFavoredBuildingTask：图书管理员/制图师/牧师前往图书馆，守卫/弓箭手前往旅馆。
 */
public class EntityAIEnterFavoredBuilding extends EntityAIBase {
    private final EntityVillagerMCA villager;
    private Building target;
    private int retryCooldown;
    private int repathCooldown;

    public EntityAIEnterFavoredBuilding(EntityVillagerMCA villager) {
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
        if (!VillagerSchedule.isIdleOrMeetTime(villager)) {
            return false;
        }
        if (EnumChore.byId(villager.get(EntityVillagerMCA.ACTIVE_CHORE)) != EnumChore.NONE) {
            return false;
        }
        String favored = getFavoredBuilding(villager);
        if (favored == null) {
            return false;
        }
        Village village = getHomeVillage();
        if (village == null) {
            return false;
        }
        target = findNearestBuilding(village, favored, villager.getPosition());
        if (target == null || target.contains(villager.getPosition())) {
            return false;
        }
        return villager.getDistanceSq(target.getAnchor()) > 9.0D;
    }

    @Override
    public boolean shouldContinueExecuting() {
        return target != null
                && villager.getAttackTarget() == null
                && !villager.isSleeping()
                && VillagerSchedule.isIdleOrMeetTime(villager)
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
            repathCooldown = 60;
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
        if (target != null && !villager.moveTowardsBlock(target.getAnchor(), 0.55D)) {
            retryCooldown = 100;
        }
    }

    private String getFavoredBuilding(EntityVillagerMCA villager) {
        if (villager.getProfessionForge() == null || villager.getProfessionForge().getRegistryName() == null) {
            return null;
        }
        String path = villager.getProfessionForge().getRegistryName().getPath();
        if ("librarian".equals(path) || "cartographer".equals(path) || "cleric".equals(path)) {
            return "library";
        }
        if (ProfessionsMCA.isMilitaryProfession(villager.getProfessionForge())
                || "adventurer".equals(path) || "mercenary".equals(path)) {
            return "inn";
        }
        if ("baker".equals(path)) {
            return "bakery";
        }
        return null;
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

    private Building findNearestBuilding(Village village, String type, BlockPos origin) {
        Building best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Building building : village.getBuildings().values()) {
            if (!type.equals(building.getType())) {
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
}
