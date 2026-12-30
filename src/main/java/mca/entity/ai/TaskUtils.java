package mca.entity.ai;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 26.2 TaskUtils 的 1.12.2 移植。
 */
public final class TaskUtils {
    private TaskUtils() {
    }

    public static int getSpawnSafeTopLevel(World world, int x, int y, int z) {
        int level = Math.min(y, world.getHeight());
        while (level > 0 && world.isAirBlock(new BlockPos(x, level - 1, z))) {
            level--;
        }
        return level + 1;
    }

    public static List<BlockPos> getNearbyBlocks(BlockPos origin, World world, @Nullable Predicate<IBlockState> filter,
                                                  int xzDist, int yDist) {
        List<BlockPos> result = new ArrayList<>();
        for (int dx = -xzDist; dx <= xzDist; dx++) {
            for (int dz = -xzDist; dz <= xzDist; dz++) {
                int remaining = xzDist - Math.abs(dx) - Math.abs(dz);
                if (remaining < 0) {
                    continue;
                }
                int yRadius = Math.min(yDist, remaining);
                for (int dy = -yRadius; dy <= yRadius; dy++) {
                    BlockPos pos = origin.add(dx, dy, dz);
                    if (origin.equals(pos)) {
                        continue;
                    }
                    if (filter == null || filter.test(world.getBlockState(pos))) {
                        result.add(pos);
                    }
                }
            }
        }
        return result;
    }

    @Nullable
    public static BlockPos getNearestPoint(BlockPos origin, List<BlockPos> blocks) {
        if (blocks == null || blocks.isEmpty()) {
            return null;
        }
        BlockPos result = null;
        double best = Double.MAX_VALUE;
        for (BlockPos pos : blocks) {
            if (pos == null) {
                continue;
            }
            double distance = origin.distanceSq(pos);
            if (distance < best) {
                best = distance;
                result = pos;
            }
        }
        return result;
    }

    public interface Predicate<T> {
        boolean test(T value);
    }
}
