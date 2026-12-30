package mca.entity.ai.pathfinding;

import net.minecraft.entity.EntityLiving;
import net.minecraft.pathfinding.Path;
import net.minecraft.util.math.BlockPos;

import javax.annotation.Nullable;
import java.util.Set;

/**
 * 26.2 MultiTargetPositionTracker 的 1.12.2 移植：一个语义目标可由多个等价物理终点到达。
 */
public interface MultiTargetPositionTracker {
    Set<BlockPos> getPathTargets(EntityLiving mob);

    boolean isReached(EntityLiving mob, int closeEnoughDistance);

    /**
     * 共享多目标寻路入口。
     */
    @Nullable
    default Path createPath(PathNavigateGroundMCA navigation, EntityLiving mob, int reachRange) {
        Set<BlockPos> targets = getPathTargets(mob);
        return targets.isEmpty() ? null : navigation.probePath(targets, reachRange);
    }

    static boolean isReached(EntityLiving mob, BlockPos target, int closeEnoughDistance) {
        if (mob == null || target == null) {
            return false;
        }
        BlockPos current = new BlockPos(mob.posX, mob.posY + 0.5D, mob.posZ);
        return Math.abs(target.getX() - current.getX()) + Math.abs(target.getY() - current.getY())
                + Math.abs(target.getZ() - current.getZ()) <= closeEnoughDistance;
    }
}
