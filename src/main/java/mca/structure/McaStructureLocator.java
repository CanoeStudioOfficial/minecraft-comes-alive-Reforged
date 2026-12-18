package mca.structure;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/**
 * 结构定位器：优先返回蓝图放置器记录的结构坐标，否则在已加载区块中按模板签名
 * 自动扫描附近天然/残留结构。用于冒险者侦察任务选取真实目标。
 */
public final class McaStructureLocator {
    private McaStructureLocator() {
    }

    public static McaStructureLocations.Entry findNearby(World world, BlockPos origin, double maxDistance) {
        if (world == null || origin == null) {
            return null;
        }
        McaStructureLocations.Entry recorded = McaStructureLocations.findNearest(world, origin, maxDistance);
        if (recorded != null) {
            return recorded;
        }
        List<McaStructure> structures = new ArrayList<>(McaStructureRegistry.all());
        if (structures.isEmpty()) {
            return null;
        }
        int radius = (int) Math.min(96.0D, Math.max(32.0D, maxDistance));
        int step = 12;
        for (int dx = -radius; dx <= radius; dx += step) {
            for (int dz = -radius; dz <= radius; dz += step) {
                int x = origin.getX() + dx;
                int z = origin.getZ() + dz;
                BlockPos column = new BlockPos(x, 64, z);
                if (!world.isBlockLoaded(column)) {
                    continue;
                }
                int surfaceY = world.getHeight(x, z);
                for (McaStructure structure : structures) {
                    for (int dy = -8; dy <= 8; dy += 8) {
                        BlockPos candidate = new BlockPos(x, surfaceY + dy, z);
                        if (!world.isBlockLoaded(candidate) || !signatureMatches(world, structure, candidate)) {
                            continue;
                        }
                        McaBlueprintAssembler.MatchResult result = McaBlueprintAssembler.match(world, structure, candidate, 8);
                        if (result != null && result.isMultiLayerMatch()) {
                            return new McaStructureLocations.Entry(structure.getId(), candidate);
                        }
                    }
                }
            }
        }
        return null;
    }

    /** 先比对模板底层少量特征方块，避免对每个候选点完整逐层匹配。 */
    private static boolean signatureMatches(World world, McaStructure structure, BlockPos anchor) {
        List<Integer> layers = structure.getLayers();
        if (layers.isEmpty()) {
            return false;
        }
        List<McaStructure.ResolvedBlock> base = structure.getResolvedBlocksInLayer(layers.get(0));
        if (base.isEmpty()) {
            return false;
        }
        int checks = Math.min(3, base.size());
        for (int i = 0; i < checks; i++) {
            McaStructure.ResolvedBlock block = base.get(i % base.size());
            BlockPos pos = anchor.add(block.getX(), block.getY(), block.getZ());
            if (!world.isBlockLoaded(pos)) {
                return false;
            }
            IBlockState state = world.getBlockState(pos);
            if (!block.matches(state)) {
                return false;
            }
        }
        return true;
    }
}
