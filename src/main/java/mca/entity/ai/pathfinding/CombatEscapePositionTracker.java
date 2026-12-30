package mca.entity.ai.pathfinding;

import net.minecraft.entity.EntityLiving;
import net.minecraft.pathfinding.Path;
import net.minecraft.util.math.BlockPos;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * 26.2 CombatEscapePositionTracker 的 1.12.2 移植：战斗紧急撤退可接受降级路径。
 */
public interface CombatEscapePositionTracker extends MultiTargetPositionTracker {
    @Override
    @Nullable
    default Path createPath(PathNavigateGroundMCA navigation, EntityLiving mob, int reachRange) {
        Path partial = null;
        Path emergency = null;
        int attempts = 0;
        for (Set<BlockPos> tier : getRankedPathTargets(mob)) {
            if (tier == null || tier.isEmpty() || attempts >= 12) {
                continue;
            }
            attempts++;
            Path candidate = navigation.probePath(tier, reachRange);
            if (candidate == null) {
                continue;
            }
            if (!isPathSafe(mob, candidate)) {
                if (emergency == null && isDegradedEmergencyPathSafe(mob, candidate)) {
                    emergency = candidate;
                }
                continue;
            }
            if (isUseful(candidate)) {
                return candidate;
            }
            if (partial == null && PathNavigateGroundMCA.isUsefulPartialPath(candidate, finalPos(candidate))) {
                partial = candidate;
            }
        }
        return emergency != null ? emergency : partial;
    }

    default List<Set<BlockPos>> getRankedPathTargets(EntityLiving mob) {
        return Collections.singletonList(getPathTargets(mob));
    }

    default boolean isPathSafe(EntityLiving mob, Path path) {
        return true;
    }

    default boolean isDegradedEmergencyPathSafe(EntityLiving mob, Path path) {
        return false;
    }

    static boolean isUseful(Path path) {
        return path != null && path.getFinalPathPoint() != null;
    }

    static BlockPos finalPos(Path path) {
        if (path == null || path.getFinalPathPoint() == null) {
            return null;
        }
        net.minecraft.pathfinding.PathPoint point = path.getFinalPathPoint();
        return new BlockPos(point.x, point.y, point.z);
    }
}
