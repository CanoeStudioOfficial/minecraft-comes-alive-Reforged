package mca.entity.ai.pathfinding;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLadder;
import net.minecraft.block.BlockVine;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * 26.2 ClimbTraversal 的 1.12.2 移植：梯子/藤蔓垂直攀爬判定与运动辅助。
 */
public final class ClimbTraversal {
    private static final double CLIMB_UP_SPEED = 0.16D;
    private static final double CLIMB_DOWN_SPEED = -0.12D;
    private static final double CLIMB_HORIZONTAL_PULL = 0.1D;

    private ClimbTraversal() {
    }

    public static boolean isClimbable(World world, BlockPos pos) {
        if (world == null || pos == null || !world.isBlockLoaded(pos)) {
            return false;
        }
        IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        return block instanceof BlockLadder || block instanceof BlockVine
                || block.isLadder(state, world, pos, null);
    }

    public static boolean hasClimbableAt(World world, EntityLiving entity) {
        if (world == null || entity == null) {
            return false;
        }
        BlockPos feet = new BlockPos(entity);
        return isClimbable(world, feet) || isClimbable(world, feet.up());
    }

    public static boolean canTraverseVertically(World world, EntityLiving entity, BlockPos target) {
        if (world == null || entity == null || target == null) {
            return false;
        }
        BlockPos origin = new BlockPos(entity);
        if (Math.abs(origin.getX() - target.getX()) > 1 || Math.abs(origin.getZ() - target.getZ()) > 1) {
            return false;
        }
        return isClimbable(world, target) || isClimbable(world, target.up())
                || isClimbable(world, origin) || isClimbable(world, origin.up());
    }

    /**
     * 在导航层接管攀爬时的速度设置，调用方负责设置 controlling 标志。
     */
    public static boolean applyClimbMovement(World world, EntityLiving entity, BlockPos target) {
        if (!canTraverseVertically(world, entity, target)) {
            return false;
        }
        double verticalDelta = target.getY() - entity.posY;
        double dx = target.getX() + 0.5D - entity.posX;
        double dz = target.getZ() + 0.5D - entity.posZ;
        if (verticalDelta > 0.25D) {
            entity.motionY = CLIMB_UP_SPEED;
            entity.motionX = Math.abs(dx) < 0.08D ? 0.0D : entity.motionX * 0.6D + dx * CLIMB_HORIZONTAL_PULL;
            entity.motionZ = Math.abs(dz) < 0.08D ? 0.0D : entity.motionZ * 0.6D + dz * CLIMB_HORIZONTAL_PULL;
        } else if (verticalDelta < -0.25D && hasClimbableAt(world, entity)) {
            entity.motionY = CLIMB_DOWN_SPEED;
            entity.motionX = Math.abs(dx) < 0.08D ? 0.0D : entity.motionX * 0.6D + dx * CLIMB_HORIZONTAL_PULL;
            entity.motionZ = Math.abs(dz) < 0.08D ? 0.0D : entity.motionZ * 0.6D + dz * CLIMB_HORIZONTAL_PULL;
        } else {
            return false;
        }
        entity.fallDistance = 0.0F;
        return true;
    }

    public static double horizontalDistanceToCenter(EntityLiving entity, BlockPos target) {
        return Math.abs(entity.posX - (target.getX() + 0.5D)) + Math.abs(entity.posZ - (target.getZ() + 0.5D));
    }

    public static int floor(double value) {
        return MathHelper.floor(value);
    }
}
