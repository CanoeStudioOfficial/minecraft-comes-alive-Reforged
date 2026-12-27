package mca.village;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.List;

/**
 * 对外入口保持兼容，实际房间扫描由完整版 RoomScanner 完成。
 */
public final class RoomDetector {
    private RoomDetector() {
    }

    public static List<Room> detect(World world, BlockPos min, BlockPos max, BlockPos anchor) {
        return RoomScanner.scan(world, min, max, anchor);
    }

    public static RoomScanner.ScanResult scan(World world, BlockPos min, BlockPos max, BlockPos anchor) {
        return RoomScanner.scanDetailed(world, min, max, anchor);
    }
}
