package mca.entity.ai;

import mca.entity.EntityVillagerMCA;
import mca.entity.ai.pathfinding.BedApproachTarget;
import mca.entity.ai.pathfinding.PathNavigateGroundMCA;
import net.minecraft.block.state.IBlockState;
import net.minecraft.pathfinding.Path;
import net.minecraft.util.math.BlockPos;

import javax.annotation.Nullable;
import java.util.Set;

public class EntityAISleeping extends AbstractEntityAIChore {
    private int retryCooldown;
    @Nullable
    private BedApproachTarget bedTarget;
    @Nullable
    private BlockPos targetPosition;

    public EntityAISleeping(EntityVillagerMCA villagerIn) {
        super(villagerIn);
        this.setMutexBits(1);
    }

    public boolean shouldExecute() {
        if (retryCooldown > 0) {
            retryCooldown--;
            return false;
        }

        //let the avoid tasks work
        if (villager.getHealth() < villager.getMaxHealth()) {
            return false;
        }

        long time = villager.world.getWorldTime() % 24000L;
        if (BlockPos.ORIGIN.equals(villager.get(EntityVillagerMCA.BED_POS)) && time < 16000) { //at tick 18000 villagers without bed are allowed to automatically choose one
            //wake up if still sleeping
            if (villager.isSleeping()) {
                villager.stopSleeping();
            }
            return false;
        }

        if (villager.getAttackTarget() != null) {
            //wake up, this is a emergency!
            if (villager.isSleeping()) {
                villager.stopSleeping();
            }
            return false;
        }

        if (VillagerSchedule.isRestTime(villager)) {
            return true;
        } else {
            //wake up if still sleeping
            if (villager.isSleeping()) {
                villager.stopSleeping();
            }
            return false;
        }
    }

    public boolean shouldContinueExecuting() {
        return shouldExecute() && (!villager.getNavigator().noPath() || villager.isSleeping());
    }

    public void startExecuting() {
        if (villager.isSleeping()) {
            return;
        }

        BlockPos rememberedBed = villager.get(EntityVillagerMCA.BED_POS);
        boolean needsBedSearch = BlockPos.ORIGIN.equals(rememberedBed)
                || villager.getDistanceSq(rememberedBed) < 4.0
                || !isValidBed(rememberedBed);
        if (needsBedSearch) {
            //search for the nearest bed, might be different than before
            BlockPos pos = villager.searchBed();

            if (pos == null) {
                //no bed found, let's forget about the remembered bed
                //TODO: notify the player?
                villager.set(EntityVillagerMCA.BED_POS, BlockPos.ORIGIN);
                retryCooldown = 100;
                return;
            } else {
                villager.set(EntityVillagerMCA.BED_POS, pos);
                rememberedBed = pos;
            }
        }

        bedTarget = BedApproachTarget.create(villager.world, rememberedBed).orElse(null);
        if (bedTarget != null) {
            if (bedTarget.isReached(villager, 2)) {
                villager.startSleeping();
                return;
            }
            targetPosition = chooseBedApproachTarget();
            if (targetPosition == null) {
                retryCooldown = 100;
                return;
            }
            if (!moveToBedApproach(targetPosition)) {
                retryCooldown = 100;
            }
        } else if (!villager.moveTowardsBlock(rememberedBed, 0.75)) {
            retryCooldown = 100;
        }
    }

    @Nullable
    private BlockPos chooseBedApproachTarget() {
        if (bedTarget == null || villager.world == null) {
            return null;
        }
        Set<BlockPos> targets = bedTarget.getPathTargets(villager);
        if (targets.isEmpty()) {
            return null;
        }
        BlockPos nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (BlockPos target : targets) {
            double distance = villager.getDistanceSq(target);
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = target;
            }
        }
        if (nearest == null) {
            return null;
        }
        if (villager.getNavigator() instanceof PathNavigateGroundMCA) {
            Path probe = ((PathNavigateGroundMCA) villager.getNavigator()).probePath(targets, 0);
            if (probe != null && probe.getFinalPathPoint() != null) {
                return new BlockPos(probe.getFinalPathPoint().x, probe.getFinalPathPoint().y,
                        probe.getFinalPathPoint().z);
            }
        }
        return nearest;
    }

    private boolean moveToBedApproach(BlockPos target) {
        if (target == null) {
            return false;
        }
        Path path = villager.getNavigator().getPathToPos(target);
        if (path != null && villager.getNavigator().setPath(path, 0.75D)) {
            return true;
        }
        return villager.moveTowardsBlock(target, 0.75D);
    }

    @Override
    public void resetTask() {
        super.resetTask();
        bedTarget = null;
        targetPosition = null;
        if (villager.isSleeping()) {
            villager.stopSleeping();
        }
    }

    public void updateTask() {
        if (villager.isSleeping()) {
            villager.setRotationYawHead(0.0f);
            villager.rotationYaw = 0.0f;
            return;
        }
        if (bedTarget != null && bedTarget.isReached(villager, 2)) {
            villager.startSleeping();
            return;
        }
        if (villager.getNavigator().noPath() && targetPosition != null) {
            if (bedTarget != null && bedTarget.isReached(villager, 3)) {
                villager.startSleeping();
            } else if (!moveToBedApproach(targetPosition)) {
                retryCooldown = 100;
            }
        }
    }

    private boolean isValidBed(BlockPos pos) {
        if (BlockPos.ORIGIN.equals(pos) || !villager.world.isBlockLoaded(pos)) {
            return false;
        }

        IBlockState state = villager.world.getBlockState(pos);
        return state.getBlock().isBed(state, villager.world, pos, villager);
    }
}
