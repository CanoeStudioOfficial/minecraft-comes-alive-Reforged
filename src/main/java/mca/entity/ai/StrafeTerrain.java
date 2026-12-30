package mca.entity.ai;

import mca.entity.ai.pathfinding.PathNodeGeometry;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 26.2 StrafeTerrain 的 1.12.2 移植：远程单位横移前检查落脚点与头顶净空。
 */
public final class StrafeTerrain {
    private static final double EPSILON = 1.0E-5D;
    private static final double MAX_DROP = 1.0D;
    private static final double AIRBORNE_FLOOR_SEARCH = 2.5D;

    private StrafeTerrain() {
    }

    @Nullable
    public static Vec3d findLanding(EntityLiving mob, Vec3d offset) {
        if (mob == null || mob.world == null || offset == null) {
            return null;
        }
        return findLanding(mob, offset, findCurrentSupport(mob));
    }

    public static double findCurrentSupport(EntityLiving mob) {
        if (mob == null || mob.world == null) {
            return Double.NaN;
        }
        return findSupport(mob, mob.getEntityBoundingBox(), mob.posY - AIRBORNE_FLOOR_SEARCH, mob.posY + EPSILON);
    }

    @Nullable
    public static Vec3d findLanding(EntityLiving mob, Vec3d offset, double floor) {
        if (!isFinite(floor) || offset == null) {
            return null;
        }
        AxisAlignedBB body = mob.getEntityBoundingBox();
        AxisAlignedBB destination = body.offset(offset.x, 0.0D, offset.z);
        double height = findSupport(mob, destination, floor - MAX_DROP - EPSILON,
                floor + PathNodeGeometry.jumpHeight(mob) + EPSILON);
        if (!isFinite(height)) {
            return null;
        }
        // 检查目的地方块基本面是否可站立。
        BlockPos supportPos = new BlockPos(Math.floor(mob.posX + offset.x), Math.floor(height - EPSILON), Math.floor(mob.posZ + offset.z));
        if (!mob.world.isBlockLoaded(supportPos)) {
            return null;
        }
        net.minecraft.block.state.IBlockState state = mob.world.getBlockState(supportPos);
        if (state.getBlock().isAir(state, mob.world, supportPos)
                && height <= supportPos.getY() + EPSILON) {
            return null;
        }

        double rise = Math.max(0.0D, height - mob.posY);
        if (hasCollision(mob, body.offset(0.0D, rise, 0.0D))
                || hasCollision(mob, body.offset(0.0D, rise, 0.0D).offset(offset.x, 0.0D, offset.z))
                || hasCollision(mob, destination.offset(0.0D, height - mob.posY, 0.0D))) {
            return null;
        }
        return new Vec3d(mob.posX + offset.x, height, mob.posZ + offset.z);
    }

    private static boolean hasCollision(EntityLiving mob, AxisAlignedBB box) {
        return !mob.world.getCollisionBoxes(mob, box).isEmpty();
    }

    private static double findSupport(EntityLiving mob, AxisAlignedBB footprint, double minY, double maxY) {
        AxisAlignedBB search = new AxisAlignedBB(
                footprint.minX + EPSILON, minY - EPSILON, footprint.minZ + EPSILON,
                footprint.maxX - EPSILON, maxY + EPSILON, footprint.maxZ - EPSILON);
        List<AxisAlignedBB> collisions = mob.world.getCollisionBoxes(mob, search);
        double highest = Double.NEGATIVE_INFINITY;
        for (AxisAlignedBB box : collisions) {
            if (box.maxY >= minY - EPSILON && box.maxY <= maxY + EPSILON
                    && box.maxY > highest
                    && box.maxX > search.minX && box.minX < search.maxX
                    && box.maxZ > search.minZ && box.minZ < search.maxZ) {
                highest = box.maxY;
            }
        }
        return highest;
    }

    private static boolean isFinite(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }
}
