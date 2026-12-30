package mca.entity.ai;

import mca.entity.EntityVillagerMCA;
import mca.entity.ai.pathfinding.PathNavigateGroundMCA;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 26.2 EnterGraveyardTask 的 1.12.2 移植：选择墓地旁安全站位，考虑其他哀悼者的占位与可到达性。
 */
public final class EnterGraveyardTask {
    private static final int[][] HORIZONTAL_OFFSETS = {
            {1, 0}, {-1, 0}, {0, 1}, {0, -1},
            {1, 1}, {1, -1}, {-1, 1}, {-1, -1}
    };
    private static final int[] VERTICAL_OFFSETS = {0, 1, -1};
    private static final double RESERVATION_FALLBACK_RADIUS = 256.0D;

    private EnterGraveyardTask() {
    }

    public static boolean isAtMourningSite(EntityVillagerMCA villager) {
        if (!isWithinMourningArea(villager)) {
            return false;
        }
        BlockPos position = villager.getMourningPosition();
        return position != null && villager.getPosition().equals(position);
    }

    public static boolean isWithinMourningArea(EntityVillagerMCA villager) {
        if (villager == null || villager.world == null) {
            return false;
        }
        BlockPos grave = villager.getMourningSite();
        return grave != null && villager.world.isBlockLoaded(grave)
                && Mourning.isMournableTombstone(villager.world, grave)
                && Mourning.isWithinMourningArea(villager, grave);
    }

    @Nullable
    public static BlockPos findStandingPosition(World world, EntityVillagerMCA villager, BlockPos grave) {
        if (world == null || villager == null || grave == null) {
            return null;
        }
        Map<BlockPos, Integer> reservations = getMourningReservations(world, villager, grave);
        BlockPos origin = villager.getPosition();
        int villagerHash = villager.getUniqueID() == null ? 0 : villager.getUniqueID().hashCode();
        Set<BlockPos> positions = new HashSet<>();
        List<BlockPos> sorted = new ArrayList<>();
        for (int[] offset : HORIZONTAL_OFFSETS) {
            for (int dy : VERTICAL_OFFSETS) {
                BlockPos candidate = grave.add(offset[0], dy, offset[1]);
                if (candidate.getX() == grave.getX() && candidate.getZ() == grave.getZ()) {
                    continue;
                }
                if (isGoodStandingPosition(world, villager, candidate) && positions.add(candidate)) {
                    sorted.add(candidate);
                }
            }
        }
        if (sorted.isEmpty()) {
            return null;
        }
        final BlockPos finalOrigin = origin;
        sorted.sort(Comparator
                .comparingInt((BlockPos position) -> isOppositeSide(finalOrigin, grave, position) ? 1 : 0)
                .thenComparingInt(position -> Math.abs(position.getY() - grave.getY()))
                .thenComparingInt(position -> reservations.containsKey(position) ? reservations.get(position) : 0)
                .thenComparingInt(position -> Math.abs(position.getX() - origin.getX())
                        + Math.abs(position.getY() - origin.getY())
                        + Math.abs(position.getZ() - origin.getZ()))
                .thenComparingInt(position -> position.hashCode() ^ villagerHash));
        BlockPos preferred = sorted.get(0);
        if (preferred.equals(origin)) {
            return preferred;
        }
        if (villager.getNavigator() instanceof PathNavigateGroundMCA) {
            PathNavigateGroundMCA navigation = (PathNavigateGroundMCA) villager.getNavigator();
            if (PathNavigateGroundMCA.requiresExtendedPath(villager, preferred)) {
                return preferred;
            }
            Set<BlockPos> candidates = new HashSet<>(sorted);
            if (navigation.probePath(preferred, 0) != null) {
                return preferred;
            }
            candidates.remove(preferred);
            net.minecraft.pathfinding.Path alternativePath = navigation.probePath(candidates, 0);
            if (alternativePath == null || alternativePath.getFinalPathPoint() == null) {
                return preferred;
            }
            net.minecraft.pathfinding.PathPoint end = alternativePath.getFinalPathPoint();
            return new BlockPos(end.x, end.y, end.z);
        }
        return preferred;
    }

    private static boolean isOppositeSide(BlockPos origin, BlockPos grave, BlockPos position) {
        long approachX = (long) origin.getX() - grave.getX();
        long approachZ = (long) origin.getZ() - grave.getZ();
        long standingX = (long) position.getX() - grave.getX();
        long standingZ = (long) position.getZ() - grave.getZ();
        return approachX * standingX + approachZ * standingZ < 0L;
    }

    private static Map<BlockPos, Integer> getMourningReservations(World world, EntityVillagerMCA villager, BlockPos grave) {
        Map<BlockPos, Integer> reservations = new HashMap<>();
        net.minecraft.util.math.AxisAlignedBB area = new net.minecraft.util.math.AxisAlignedBB(grave)
                .grow(RESERVATION_FALLBACK_RADIUS);
        for (Entity entity : world.getEntitiesWithinAABB(EntityVillagerMCA.class, area)) {
            if (!(entity instanceof EntityVillagerMCA) || entity == villager) {
                continue;
            }
            EntityVillagerMCA other = (EntityVillagerMCA) entity;
            if (grave.equals(other.getMourningSite())) {
                BlockPos ownStanding = other.getMourningPosition();
                if (ownStanding != null) {
                    Integer count = reservations.get(ownStanding);
                    reservations.put(ownStanding, count == null ? 1 : count + 1);
                }
            }
        }
        return reservations;
    }

    private static boolean isGoodStandingPosition(World world, EntityVillagerMCA villager, BlockPos pos) {
        if (!world.isBlockLoaded(pos) || pos.getY() <= 0 || pos.getY() >= world.getHeight()) {
            return false;
        }
        if (!Mourning.isSafeToMourn(world, pos)) {
            return false;
        }
        return villager.getNavigator().canEntityStandOnPos(pos)
                && !Mourning.hasCollision(world, pos)
                && !Mourning.hasCollision(world, pos.up())
                && Mourning.hasCollision(world, pos.down());
    }
}
