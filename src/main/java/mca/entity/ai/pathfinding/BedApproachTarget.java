package mca.entity.ai.pathfinding;

import net.minecraft.block.BlockBed;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/**
 * 26.2 BedApproachTarget 的 1.12.2 移植：把床视为语义目标，寻路可选择床侧任意安全落脚点。
 */
public final class BedApproachTarget implements MultiTargetPositionTracker {
    private final BlockPos bedHead;

    private BedApproachTarget(BlockPos bedHead) {
        this.bedHead = bedHead.toImmutable();
    }

    public static Optional<BedApproachTarget> create(net.minecraft.world.World world, BlockPos bedPos) {
        if (world == null || bedPos == null || !world.isBlockLoaded(bedPos)) {
            return Optional.empty();
        }
        IBlockState state = world.getBlockState(bedPos);
        if (!(state.getBlock() instanceof BlockBed)) {
            return Optional.empty();
        }
        EnumFacing facing = state.getValue(BlockHorizontal.FACING);
        BlockPos head = state.getValue(BlockBed.PART) == BlockBed.EnumPartType.HEAD
                ? bedPos : bedPos.offset(facing);
        if (!world.isBlockLoaded(head)) {
            return Optional.empty();
        }
        IBlockState headState = world.getBlockState(head);
        if (!(headState.getBlock() instanceof BlockBed)
                || headState.getValue(BlockBed.PART) != BlockBed.EnumPartType.HEAD
                || headState.getValue(BlockHorizontal.FACING) != facing) {
            return Optional.empty();
        }
        return Optional.of(new BedApproachTarget(head));
    }

    public BlockPos getBedHead() {
        return bedHead;
    }

    @Override
    public Set<BlockPos> getPathTargets(EntityLiving mob) {
        Set<BlockPos> targets = new HashSet<>();
        if (mob == null || mob.world == null) {
            return targets;
        }
        IBlockState state = getBedHeadState(mob);
        if (state == null) {
            return targets;
        }
        for (BlockPos approach : getApproachPositions(state)) {
            BlockPos target = resolvePathTarget(mob, approach);
            if (target != null) {
                targets.add(target);
            }
        }
        return targets;
    }

    @Override
    public boolean isReached(EntityLiving mob, int closeEnoughDistance) {
        if (mob == null || mob.world == null) {
            return false;
        }
        IBlockState state = getBedHeadState(mob);
        if (state == null) {
            return false;
        }
        BlockPos navPos = navigationPosition(mob);
        BlockPos behindFoot = behindFootPosition(state);
        for (BlockPos approach : getApproachPositions(state)) {
            BlockPos target = resolvePathTarget(mob, approach);
            if (target == null) {
                continue;
            }
            int horizontalDistance = Math.abs(approach.getX() - navPos.getX())
                    + Math.abs(approach.getZ() - navPos.getZ());
            boolean within = horizontalDistance <= closeEnoughDistance
                    && Math.abs(target.getX() - navPos.getX()) + Math.abs(target.getZ() - navPos.getZ()) <= closeEnoughDistance;
            if (within && (approach.equals(behindFoot)
                    || bedHead.distanceSq(mob.posX, mob.posY, mob.posZ) <= 4.0D)
                    && mob.world.getCollisionBoxes(mob, mob.getEntityBoundingBox()).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    private IBlockState getBedHeadState(EntityLiving mob) {
        if (!mob.world.isBlockLoaded(bedHead)) {
            return null;
        }
        IBlockState state = mob.world.getBlockState(bedHead);
        return state.getBlock() instanceof BlockBed && state.getValue(BlockBed.PART) == BlockBed.EnumPartType.HEAD
                ? state : null;
    }

    private java.util.List<BlockPos> getApproachPositions(IBlockState bedState) {
        EnumFacing facing = bedState.getValue(BlockHorizontal.FACING);
        BlockPos foot = bedHead.offset(facing.getOpposite());
        java.util.List<BlockPos> positions = new java.util.ArrayList<>();
        positions.add(bedHead.offset(facing));
        positions.add(bedHead.offset(facing.rotateY()));
        positions.add(bedHead.offset(facing.rotateYCCW()));
        positions.add(foot.offset(facing.rotateY()));
        positions.add(foot.offset(facing.rotateYCCW()));
        positions.add(behindFootPosition(bedState));
        return positions;
    }

    private BlockPos behindFootPosition(IBlockState bedState) {
        return bedHead.offset(bedState.getValue(BlockHorizontal.FACING).getOpposite(), 2);
    }

    @Nullable
    private static BlockPos resolvePathTarget(EntityLiving mob, BlockPos approach) {
        double standY = findSafeApproachY(mob, approach);
        if (Double.isNaN(standY)) {
            IBlockState state = mob.world.isBlockLoaded(approach) ? mob.world.getBlockState(approach) : null;
            if (state == null) {
                return null;
            }
            AxisAlignedBB collision = state.getCollisionBoundingBox(mob.world, approach);
            if (collision == null || !state.isOpaqueCube()) {
                standY = findSafeApproachY(mob, approach.up());
            }
        }
        if (Double.isNaN(standY)) {
            return null;
        }
        BlockPos pathTarget = new BlockPos(approach.getX(), (int) Math.floor(standY + 0.5D), approach.getZ());
        net.minecraft.pathfinding.PathNodeType pathType =
                PathNavigateGroundMCA.getLivePathType(mob, pathTarget);
        return pathType != net.minecraft.pathfinding.PathNodeType.OPEN
                && mob.getPathPriority(pathType) >= 0.0F ? pathTarget : null;
    }

    private static double findSafeApproachY(EntityLiving mob, BlockPos approach) {
        if (!mob.world.isBlockLoaded(approach) || !mob.world.isBlockLoaded(approach.down())) {
            return Double.NaN;
        }
        IBlockState below = mob.world.getBlockState(approach.down());
        AxisAlignedBB belowCollision = below.getCollisionBoundingBox(mob.world, approach.down());
        if (belowCollision == null || belowCollision.maxY <= 0.0D || belowCollision.maxY > 1.0D) {
            return Double.NaN;
        }
        double floor = approach.down().getY() + belowCollision.maxY;
        net.minecraft.util.math.Vec3d candidate = new net.minecraft.util.math.Vec3d(
                approach.getX() + 0.5D, floor, approach.getZ() + 0.5D);
        AxisAlignedBB body = PathNodeGeometry.bodyAt(mob, candidate);
        if (!mob.world.getCollisionBoxes(mob, body).isEmpty()) {
            return Double.NaN;
        }
        return floor;
    }

    private static BlockPos navigationPosition(EntityLiving mob) {
        return new BlockPos(Math.floor(mob.posX), Math.floor(mob.posY + 0.5D), Math.floor(mob.posZ));
    }
}
