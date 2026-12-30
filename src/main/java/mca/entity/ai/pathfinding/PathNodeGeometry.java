package mca.entity.ai.pathfinding;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import javax.annotation.Nullable;

/**
 * 26.2 PathNodeGeometry 的 1.12.2 移植：节点行走高度、身体盒子与支撑判定。
 */
public final class PathNodeGeometry {
    static final double FLOOR_EPSILON = 1.0E-3D;

    private PathNodeGeometry() {
    }

    public static double jumpHeight(EntityLiving mob) {
        return Math.max(1.125D, mob.stepHeight);
    }

    public static Vec3d walkingPosition(World world, BlockPos node, EntityLiving mob) {
        return walkingPosition(world, node, mob, fallbackFloorY(world, node, mob));
    }

    public static Vec3d walkingPosition(World world, BlockPos node, EntityLiving mob, double fallbackFloorY) {
        return new Vec3d(node.getX() + 0.5D, walkingFloorY(world, node, mob, fallbackFloorY), node.getZ() + 0.5D);
    }

    public static Vec3d climbingPosition(BlockPos node) {
        return new Vec3d(node.getX() + 0.5D, node.getY(), node.getZ() + 0.5D);
    }

    public static AxisAlignedBB bodyAt(EntityLiving mob, Vec3d feet) {
        AxisAlignedBB box = mob.getEntityBoundingBox();
        return box.offset(
                feet.x - (box.minX + box.maxX) * 0.5D,
                feet.y - box.minY,
                feet.z - (box.minZ + box.maxZ) * 0.5D);
    }

    public static boolean hasStandingSupport(World world, EntityLiving mob, AxisAlignedBB body) {
        AxisAlignedBB footSlice = new AxisAlignedBB(body.minX, body.minY - FLOOR_EPSILON, body.minZ,
                body.maxX, body.minY, body.maxZ);
        return hasCollision(world, mob, footSlice);
    }

    public static double walkingFloorY(World world, BlockPos pos, EntityLiving mob, double floorY) {
        IBlockState state = world.getBlockState(pos);
        if (state.getBlock().isAir(state, world, pos)) {
            return floorY;
        }
        AxisAlignedBB collision = state.getCollisionBoundingBox(world, pos);
        if (collision == null || collision.maxY <= 0.0D || collision.maxY > 1.0D) {
            return floorY;
        }
        AxisAlignedBB mobBox = mob.getEntityBoundingBox();
        double halfWidth = (mobBox.maxX - mobBox.minX) * 0.5D;
        double halfDepth = (mobBox.maxZ - mobBox.minZ) * 0.5D;
        double minX = 0.5D - halfWidth;
        double maxX = 0.5D + halfWidth;
        double minZ = 0.5D - halfDepth;
        double maxZ = 0.5D + halfDepth;
        double footY = collision.maxY - FLOOR_EPSILON;
        boolean overlapsX = collision.maxX > minX && collision.minX < maxX;
        boolean overlapsZ = collision.maxZ > minZ && collision.minZ < maxZ;
        boolean overlapsY = collision.maxY >= footY && collision.minY <= collision.maxY;
        return overlapsX && overlapsZ && overlapsY
                ? Math.max(floorY, pos.getY() + collision.maxY) : floorY;
    }

    public static double fallbackFloorY(World world, BlockPos pos, EntityLiving mob) {
        double floor = pos.getY();
        AxisAlignedBB collision = world.getBlockState(pos).getCollisionBoundingBox(world, pos);
        if (collision != null && collision.maxY > 0.0D && collision.maxY <= 1.0D) {
            floor = pos.getY() + collision.maxY;
        }
        return floor;
    }

    public static boolean hasCollision(World world, EntityLiving mob, AxisAlignedBB box) {
        return !world.getCollisionBoxes(mob, box).isEmpty();
    }

    @Nullable
    public static BlockPos floorPos(World world, BlockPos pos) {
        for (int i = 0; i < 3; i++) {
            BlockPos candidate = pos.down(i);
            if (world.getBlockState(candidate).isFullBlock()) {
                return candidate.up();
            }
        }
        return null;
    }

    public static int compactFloor(double value) {
        return MathHelper.floor(value);
    }
}
