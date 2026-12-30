package mca.entity.ai.pathfinding;

import mca.core.minecraft.ProfessionsMCA;
import mca.entity.EntityVillagerMCA;
import mca.util.MCACollisionUtil;
import net.minecraft.block.Block;
import net.minecraft.block.BlockFence;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockLadder;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.BlockVine;
import net.minecraft.block.state.IBlockState;
import net.minecraft.pathfinding.PathNodeType;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.pathfinding.WalkNodeProcessor;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

public class WalkNodeProcessorMCA extends WalkNodeProcessor {
    @Override
    protected PathNodeType getPathNodeTypeRaw(IBlockAccess blockAccess, int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        IBlockState state = blockAccess.getBlockState(pos);
        Block block = state.getBlock();
        if (block instanceof BlockFenceGate) {
            return state.getValue(BlockFenceGate.OPEN) ? PathNodeType.DOOR_OPEN : PathNodeType.DOOR_WOOD_CLOSED;
        }
        if (block instanceof BlockLadder || block instanceof BlockVine) {
            // 26.2 MCAWalkNodeEvaluator 的攀爬节点：梯子/藤蔓作为可通行节点，由 PathNavigateGroundMCA 接管垂直移动。
            return PathNodeType.WALKABLE;
        }
        if (block instanceof BlockTrapDoor) {
            if (state.getValue(BlockTrapDoor.OPEN)) {
                return PathNodeType.OPEN;
            }
            return PathNodeType.TRAPDOOR;
        }

        if (MCACollisionUtil.isPassableCarpet(blockAccess, pos)) {
            return PathNodeType.OPEN;
        }

        return super.getPathNodeTypeRaw(blockAccess, x, y, z);
    }

    @Override
    public PathNodeType getPathNodeType(IBlockAccess blockAccess, int x, int y, int z) {
        PathNodeType type = super.getPathNodeType(blockAccess, x, y, z);
        if (this.isOrdinaryVillager() && y > 0 && this.isFence(blockAccess, x, y - 1, z)) {
            return PathNodeType.FENCE;
        }

        if (type == PathNodeType.OPEN && y >= 1 && MCACollisionUtil.isPassableCarpet(blockAccess, new BlockPos(x, y - 1, z))) {
            return PathNodeType.WALKABLE;
        }

        return type;
    }

    @Override
    public int findPathOptions(PathPoint[] pathOptions, PathPoint currentPoint, PathPoint targetPoint, float maxDistance) {
        int count = super.findPathOptions(pathOptions, currentPoint, targetPoint, maxDistance);
        if (count >= pathOptions.length - 1 || this.blockaccess == null || this.entity == null) {
            return count;
        }

        int x = currentPoint.x;
        int y = currentPoint.y;
        int z = currentPoint.z;
        if (!isClimbable(x, y, z) && !isClimbable(x, y + 1, z) && !isClimbable(x, y - 1, z)) {
            return count;
        }

        count = addClimbOption(pathOptions, count, x, y + 1, z, targetPoint, maxDistance);
        if (isClimbable(x, y - 1, z) || isClimbable(x, y, z)) {
            count = addClimbOption(pathOptions, count, x, y - 1, z, targetPoint, maxDistance);
        }
        return count;
    }

    private int addClimbOption(PathPoint[] pathOptions, int count, int x, int y, int z,
                               PathPoint targetPoint, float maxDistance) {
        if (count >= pathOptions.length || y <= 0 || y >= 256) {
            return count;
        }
        PathPoint point = this.openPoint(x, y, z);
        if (point.visited || point.distanceTo(targetPoint) >= maxDistance) {
            return count;
        }
        PathNodeType type = getPathNodeType(this.blockaccess, x, y, z);
        if (type == PathNodeType.BLOCKED || type == PathNodeType.LAVA
                || type == PathNodeType.DAMAGE_FIRE || type == PathNodeType.DAMAGE_OTHER) {
            return count;
        }
        point.nodeType = type == PathNodeType.WALKABLE ? PathNodeType.WALKABLE : type;
        point.costMalus = Math.max(0.0F, this.entity.getPathPriority(point.nodeType));
        pathOptions[count++] = point;
        return count;
    }

    private boolean isClimbable(int x, int y, int z) {
        if (this.blockaccess == null) {
            return false;
        }
        Block block = this.blockaccess.getBlockState(new BlockPos(x, y, z)).getBlock();
        return block instanceof BlockLadder || block instanceof BlockVine;
    }

    private boolean isOrdinaryVillager() {
        if (!(this.entity instanceof EntityVillagerMCA)) {
            return false;
        }

        EntityVillagerMCA villager = (EntityVillagerMCA) this.entity;
        return villager.getProfessionForge() != ProfessionsMCA.guard
                && villager.getProfessionForge() != ProfessionsMCA.bandit;
    }

    private boolean isFence(IBlockAccess blockAccess, int x, int y, int z) {
        Block block = blockAccess.getBlockState(new BlockPos(x, y, z)).getBlock();
        return block instanceof BlockFence;
    }
}
