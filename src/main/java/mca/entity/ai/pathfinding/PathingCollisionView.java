package mca.entity.ai.pathfinding;

import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLiving;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;

import javax.annotation.Nullable;

/**
 * 26.2 PathingCollisionView 的 1.12.2 移植：对寻路碰撞检查投影可开合门/活板门的开启状态，
 * 不实际修改世界方块。
 */
public final class PathingCollisionView implements IBlockAccess {
    private final World world;
    private final BlockPos first;
    private final BlockPos second;
    private final int bodyHeight;

    public PathingCollisionView(World world, BlockPos first, BlockPos second, EntityLiving mob) {
        this.world = world;
        this.first = first;
        this.second = second;
        this.bodyHeight = Math.max(1, (int) Math.ceil(mob != null ? mob.height : 2.0F));
    }

    public PathingCollisionView(World world, BlockPos node, EntityLiving mob) {
        this(world, node, node, mob);
    }

    @Override
    public IBlockState getBlockState(BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        if (state.getBlock() instanceof BlockTrapDoor) {
            boolean verticalHatch = first.getX() == second.getX() && first.getZ() == second.getZ()
                    && first.getY() != second.getY()
                    && pos.getX() == first.getX() && pos.getZ() == first.getZ()
                    && pos.getY() > Math.min(first.getY(), second.getY())
                    && pos.getY() < Math.max(first.getY(), second.getY());
            if (verticalHatch && BlockTrapDoor.OPEN != null) {
                return state.withProperty(BlockTrapDoor.OPEN, true);
            }
            return state;
        }
        if (state.getBlock() instanceof BlockFenceGate) {
            boolean inBody = isInBodyColumn(pos, first) || isInBodyColumn(pos, second);
            if (inBody && BlockFenceGate.OPEN != null) {
                return state.withProperty(BlockFenceGate.OPEN, true);
            }
        }
        if (state.getBlock() instanceof BlockDoor && BlockDoor.OPEN != null) {
            boolean doorColumn = sameDoorColumn(pos, first) || sameDoorColumn(pos, second);
            if (doorColumn) {
                return state.withProperty(BlockDoor.OPEN, true);
            }
        }
        return state;
    }

    private static boolean sameDoorColumn(BlockPos pos, BlockPos node) {
        return pos.getX() == node.getX() && pos.getZ() == node.getZ();
    }

    private boolean isInBodyColumn(BlockPos pos, BlockPos node) {
        return pos.getX() == node.getX() && pos.getZ() == node.getZ()
                && pos.getY() >= node.getY() && pos.getY() - node.getY() < bodyHeight;
    }

    @Override
    @Nullable
    public TileEntity getTileEntity(BlockPos pos) {
        return world.getTileEntity(pos);
    }

    @Override
    public int getCombinedLight(BlockPos pos, int lightValue) {
        return world.getCombinedLight(pos, lightValue);
    }

    @Override
    public boolean isAirBlock(BlockPos pos) {
        return getBlockState(pos).getBlock().isAir(getBlockState(pos), world, pos);
    }

    @Override
    public Biome getBiome(BlockPos pos) {
        return world.getBiome(pos);
    }

    @Override
    public int getStrongPower(BlockPos pos, EnumFacing direction) {
        return world.getStrongPower(pos, direction);
    }

    @Override
    public WorldType getWorldType() {
        return world.getWorldType();
    }

    @Override
    public boolean isSideSolid(BlockPos pos, EnumFacing side, boolean _default) {
        return getBlockState(pos).isSideSolid(world, pos, side);
    }
}
