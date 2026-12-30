package mca.entity.ai.pathfinding;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;

import javax.annotation.Nullable;
import java.util.Map;

/**
 * 26.2 ProjectedPathNavigationRegion 的 1.12.2 移植：同步寻路查询时把拟修改方块投影为已修改状态。
 */
public final class ProjectedPathNavigationRegion implements IBlockAccess {
    private final World world;
    private final Map<BlockPos, IBlockState> proposedStates;

    public ProjectedPathNavigationRegion(World world, Map<BlockPos, IBlockState> proposedStates) {
        this.world = world;
        this.proposedStates = proposedStates;
    }

    @Override
    public IBlockState getBlockState(BlockPos pos) {
        IBlockState replacement = proposedStates == null ? null : proposedStates.get(pos);
        if (replacement != null) {
            return replacement;
        }
        if (!world.isBlockLoaded(pos)) {
            return Blocks.AIR.getDefaultState();
        }
        return world.getBlockState(pos);
    }

    @Override
    @Nullable
    public TileEntity getTileEntity(BlockPos pos) {
        IBlockState replacement = proposedStates == null ? null : proposedStates.get(pos);
        if (replacement != null) {
            return null;
        }
        return world.getTileEntity(pos);
    }

    @Override
    public int getCombinedLight(BlockPos pos, int lightValue) {
        return world.getCombinedLight(pos, lightValue);
    }

    @Override
    public boolean isAirBlock(BlockPos pos) {
        IBlockState state = getBlockState(pos);
        return state.getBlock().isAir(state, this, pos);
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
        return getBlockState(pos).isSideSolid(this, pos, side);
    }
}
