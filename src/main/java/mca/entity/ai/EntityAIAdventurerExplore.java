package mca.entity.ai;

import mca.adventurer.AdventurerQuestManager;
import mca.entity.EntityBanditMCA;
import mca.entity.EntityVillagerMCA;
import mca.enums.EnumMoveState;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;

import java.util.List;

/**
 * 冒险者探索 AI：有任务时前往任务目标，空闲时自主向远处探索。
 */
public class EntityAIAdventurerExplore extends EntityAIBase {
    private static final double SPEED = 0.62D;
    private final EntityVillagerMCA villager;
    private BlockPos target;
    private int repathCooldown;
    private int timeout;

    public EntityAIAdventurerExplore(EntityVillagerMCA villager) {
        this.villager = villager;
        setMutexBits(1 | 4);
    }

    @Override
    public boolean shouldExecute() {
        if (!AdventurerQuestManager.isAdventurer(villager)) {
            return false;
        }
        EnumMoveState moveState = EnumMoveState.byId(villager.get(EntityVillagerMCA.MOVE_STATE));
        return moveState == EnumMoveState.MOVE;
    }

    @Override
    public void startExecuting() {
        target = AdventurerQuestManager.getTarget(villager);
        if (target == null) {
            target = pickExplorationPoint();
        }
        repathCooldown = 0;
        timeout = 600;
        pathToTarget();
    }

    @Override
    public boolean shouldContinueExecuting() {
        if (target == null || timeout-- <= 0) {
            return false;
        }
        BlockPos questTarget = AdventurerQuestManager.getTarget(villager);
        if (questTarget != null && !questTarget.equals(target)) {
            target = questTarget;
            repathCooldown = 0;
        }
        return EnumMoveState.byId(villager.get(EntityVillagerMCA.MOVE_STATE)) == EnumMoveState.MOVE;
    }

    @Override
    public void updateTask() {
        // 小队协同：跟随队长、共享目标并按分工保持编队站位
        mca.entity.EntityVillagerMCA squadLeader = mca.adventurer.AdventurerSquadManager.getLeader(villager);
        if (squadLeader != null) {
            if (villager.getAttackTarget() == null && squadLeader.getAttackTarget() != null) {
                villager.setAttackTarget(squadLeader.getAttackTarget());
            }
            if (villager.getAttackTarget() != null) {
                target = villager.getAttackTarget().getPosition();
                repathCooldown--;
                if (repathCooldown <= 0 || villager.getNavigator().noPath()) {
                    repathCooldown = 20;
                    villager.getNavigator().tryMoveToEntityLiving(villager.getAttackTarget(), currentSpeed());
                }
                return;
            }
            BlockPos slot = mca.adventurer.AdventurerSquadManager.formationPosition(squadLeader, villager);
            if (villager.getDistanceSq(slot.getX() + 0.5D, slot.getY() + 0.5D, slot.getZ() + 0.5D) > 4.0D) {
                target = slot;
                repathCooldown--;
                if (repathCooldown <= 0 || villager.getNavigator().noPath()) {
                    repathCooldown = 30;
                    pathToTarget();
                }
                return;
            }
        }
        // 追捕/剧情任务阶段：主动锁定并接近附近强盗，配合攻击 AI 完成协同作战
        if (AdventurerQuestManager.isHunting(villager)) {
            EntityBanditMCA bandit = findNearbyBandit();
            if (bandit != null) {
                villager.setAttackTarget(bandit);
                target = bandit.getPosition();
                // 呼叫附近冒险者/守卫支援并分配分工
                if (villager.getRNG().nextInt(40) == 0) {
                    mca.adventurer.AdventurerSquadManager.coordinate(villager, bandit);
                }
                repathCooldown--;
                if (repathCooldown <= 0 || villager.getNavigator().noPath()) {
                    repathCooldown = 20;
                    villager.getNavigator().tryMoveToEntityLiving(bandit, currentSpeed());
                }
                return;
            }
        }
        if (target == null) {
            return;
        }
        double distance = villager.getDistanceSq(target.getX() + 0.5D, target.getY() + 0.5D, target.getZ() + 0.5D);
        if (distance <= 9.0D) {
            if (AdventurerQuestManager.getTarget(villager) != null) {
                AdventurerQuestManager.onArrive(villager);
                target = AdventurerQuestManager.getTarget(villager);
            } else {
                target = pickExplorationPoint();
            }
            repathCooldown = 0;
            pathToTarget();
            return;
        }
        if (--repathCooldown <= 0 || villager.getNavigator().noPath()) {
            repathCooldown = 40;
            pathToTarget();
        }
    }

    @Override
    public void resetTask() {
        target = null;
        villager.getNavigator().clearPath();
    }

    private void pathToTarget() {
        if (target != null) {
            villager.getNavigator().tryMoveToXYZ(target.getX() + 0.5D, target.getY(), target.getZ() + 0.5D, currentSpeed());
        }
    }

    /** 分工速度：猎手追得更快，护卫/侦察保持队形。 */
    private double currentSpeed() {
        String role = mca.adventurer.AdventurerSquadManager.roleOf(villager);
        if ("hunter".equals(role)) {
            return SPEED * 1.08D;
        }
        if ("guardian".equals(role)) {
            return SPEED * 0.9D;
        }
        return SPEED;
    }

    private EntityBanditMCA findNearbyBandit() {
        AxisAlignedBB area = new AxisAlignedBB(
                villager.posX - 48.0D, villager.posY - 16.0D, villager.posZ - 48.0D,
                villager.posX + 48.0D, villager.posY + 16.0D, villager.posZ + 48.0D);
        List<EntityBanditMCA> bandits = villager.world.getEntitiesWithinAABB(EntityBanditMCA.class, area);
        EntityBanditMCA nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (EntityBanditMCA bandit : bandits) {
            if (!bandit.isEntityAlive()) {
                continue;
            }
            double distance = villager.getDistanceSq(bandit);
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = bandit;
            }
        }
        return nearest;
    }

    private BlockPos pickExplorationPoint() {
        int radius = 24 + villager.getRNG().nextInt(48);
        double angle = villager.getRNG().nextDouble() * Math.PI * 2.0D;
        int x = (int) Math.round(villager.posX + Math.cos(angle) * radius);
        int z = (int) Math.round(villager.posZ + Math.sin(angle) * radius);
        int y = Math.max(1, villager.world.getHeight(x, z));
        return new BlockPos(x, y, z);
    }
}
