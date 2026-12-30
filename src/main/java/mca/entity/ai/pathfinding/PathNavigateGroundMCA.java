package mca.entity.ai.pathfinding;

import mca.core.MCA;
import mca.util.MCACollisionUtil;
import mca.core.minecraft.ProfessionsMCA;
import mca.entity.EntityVillagerMCA;
import net.minecraft.block.Block;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockFence;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockLadder;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.BlockVine;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLiving;
import net.minecraft.pathfinding.NodeProcessor;
import net.minecraft.pathfinding.Path;
import net.minecraft.pathfinding.PathFinder;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.pathfinding.PathNavigateGround;
import net.minecraft.pathfinding.PathNodeType;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.Collections;
import java.util.Set;

public class PathNavigateGroundMCA extends PathNavigateGround {
    private static final int CLIMB_CONTROL_TOLERANCE_TICKS = 2;
    private final StairSpinDiagnostics stairSpinDiagnostics = new StairSpinDiagnostics();
    private int climbControlTick = Integer.MIN_VALUE;
    private boolean controllingClimbableMovement;
    private BlockPos failedTarget;
    private long failedTargetUntil;

    public PathNavigateGroundMCA(EntityLiving entity, World world) {
        super(entity, world);
    }

    public boolean hasClimbablePathContext() {
        return controllingClimbableMovement
                || this.totalTicks - climbControlTick <= CLIMB_CONTROL_TOLERANCE_TICKS;
    }

    public boolean isControllingClimbableMovement() {
        return this.totalTicks - climbControlTick <= CLIMB_CONTROL_TOLERANCE_TICKS;
    }

    public void holdClimbablePosition() {
        if (this.entity == null || !isEntityOnClimbable()) {
            return;
        }
        this.climbControlTick = this.totalTicks;
        this.controllingClimbableMovement = false;
        if (this.entity.motionY > 0.0D) {
            this.entity.motionY = 0.0D;
        }
    }

    public Vec3d adjustClimbableTravelMovement(Vec3d movement) {
        if (!isControllingClimbableMovement() || movement == null) {
            return movement;
        }
        return new Vec3d(movement.x, this.entity.motionY, movement.z);
    }

    @Override
    protected PathFinder getPathFinder() {
        boolean canEnterDoors = this.nodeProcessor == null || this.nodeProcessor.getCanEnterDoors();
        this.nodeProcessor = new WalkNodeProcessorMCA();
        this.nodeProcessor.setCanEnterDoors(canEnterDoors);
        return new PathFinder(this.nodeProcessor);
    }

    @Override
    public Path getPathToPos(BlockPos pos) {
        if (pos == null) {
            return null;
        }
        if (this.isOrdinaryVillager() && this.isFence(pos)) {
            return null;
        }
        if (failedTarget != null && failedTarget.equals(pos)
                && world.getTotalWorldTime() < failedTargetUntil) {
            PathRequestDiagnostics.recordSuppressedExtendedSearch(entity);
            return null;
        }
        long started = System.nanoTime();
        Path path = super.getPathToPos(pos);
        PathRequestDiagnostics.recordNavigationRequest(entity);
        PathRequestDiagnostics.recordSearch(entity, System.nanoTime() - started, false,
                path == null ? 0 : path.getCurrentPathLength());
        if (!this.isOrdinaryVillager() || path == null || path.isFinished()) {
            if (!this.isOrdinaryVillager() && path == null) {
                path = tryExtendedPath(pos);
            }
            if (path == null) {
                failedTarget = pos;
                failedTargetUntil = world.getTotalWorldTime() + 20L;
            }
            return path;
        }

        BlockPos resolvedTarget = this.resolvePathTarget(pos);
        PathPoint finalPoint = path.getFinalPathPoint();
        if (finalPoint == null || finalPoint.x != resolvedTarget.getX()
                || finalPoint.y != resolvedTarget.getY() || finalPoint.z != resolvedTarget.getZ()) {
            failedTarget = pos;
            failedTargetUntil = world.getTotalWorldTime() + 20L;
            return null;
        }

        failedTarget = null;
        return path;
    }

    /**
     * 普通 A* 200 节点限制下失败时，尝试相邻可站立目标作为绕行/卡界恢复。
     */
    private Path tryExtendedPath(BlockPos target) {
        if (entity == null || world == null) {
            return null;
        }
        long started = System.nanoTime();
        WalkNodeProcessorMCA processor = createProbeProcessor();
        PathFinder finder = new PathFinder(processor);
        float range = Math.max(16.0F, getPathSearchRange());
        Path best = null;
        double bestDistance = Double.MAX_VALUE;
        BlockPos.MutableBlockPos candidate = new BlockPos.MutableBlockPos();
        for (int radius = 1; radius <= 2; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    for (int dy = -1; dy <= 1; dy++) {
                        candidate.setPos(target.getX() + dx, target.getY() + dy, target.getZ() + dz);
                        if (!world.isBlockLoaded(candidate)) {
                            continue;
                        }
                        Path path = finder.findPath(world, entity, candidate, range);
                        if (path == null || path.getFinalPathPoint() == null) {
                            continue;
                        }
                        PathPoint end = path.getFinalPathPoint();
                        double distance = end.distanceToSquared(new PathPoint(target.getX(), target.getY(), target.getZ()));
                        if (distance < bestDistance) {
                            best = path;
                            bestDistance = distance;
                        }
                    }
                }
            }
            if (best != null) {
                break;
            }
        }
        PathRequestDiagnostics.recordSearch(entity, System.nanoTime() - started, true,
                best == null ? 0 : best.getCurrentPathLength());
        return best;
    }

    /**
     * 26.2 MCAGroundPathNavigation.probePath 的 1.12.2 移植：不改变当前路径，探测目标或备用目标是否可达。
     */
    public Path probePath(Set<BlockPos> targets, int reachRange) {
        if (targets == null || targets.isEmpty() || entity == null || world == null) {
            return null;
        }
        WalkNodeProcessorMCA processor = createProbeProcessor();
        PathFinder finder = new PathFinder(processor);
        float range = Math.max(16.0F, getPathSearchRange());
        for (BlockPos target : targets) {
            if (target == null || !world.isBlockLoaded(target)) {
                continue;
            }
            Path path = finder.findPath(world, entity, target, range);
            if (path != null && path.getFinalPathPoint() != null
                    && path.getFinalPathPoint().x == target.getX()
                    && path.getFinalPathPoint().z == target.getZ()
                    && Math.abs(path.getFinalPathPoint().y - target.getY()) <= 1) {
                return new ProbePath(path, reachRange);
            }
        }
        return null;
    }

    public Path probePath(BlockPos target, int reachRange) {
        return probePath(Collections.singleton(target), reachRange);
    }

    public static Path probePath(PathNavigate navigation, Set<BlockPos> targets, int reachRange) {
        if (navigation instanceof PathNavigateGroundMCA) {
            return ((PathNavigateGroundMCA) navigation).probePath(targets, reachRange);
        }
        if (navigation == null || targets == null || targets.isEmpty()) {
            return null;
        }
        for (BlockPos target : targets) {
            if (target == null) continue;
            Path path = navigation.getPathToPos(target);
            if (path != null) {
                return path;
            }
        }
        return null;
    }

    public static Path probePath(PathNavigate navigation, BlockPos target, int reachRange) {
        return probePath(navigation, Collections.singleton(target), reachRange);
    }

    private WalkNodeProcessorMCA createProbeProcessor() {
        WalkNodeProcessorMCA processor = new WalkNodeProcessorMCA();
        if (nodeProcessor != null) {
            processor.setCanEnterDoors(nodeProcessor.getCanEnterDoors());
            processor.setCanOpenDoors(nodeProcessor.getCanOpenDoors());
            processor.setCanSwim(nodeProcessor.getCanSwim());
        }
        return processor;
    }

    public static boolean requiresExtendedPath(EntityLiving entity, BlockPos target) {
        if (entity == null || target == null) {
            return false;
        }
        double horizontal = Math.pow(entity.posX - (target.getX() + 0.5D), 2.0D)
                + Math.pow(entity.posZ - (target.getZ() + 0.5D), 2.0D);
        return horizontal > 48.0D * 48.0D || Math.abs(entity.posY - target.getY()) > 2.5D;
    }

    public static float getOrdinaryPathLength(EntityLiving entity) {
        if (entity == null || entity.getNavigator() == null) {
            return 16.0F;
        }
        return entity.getNavigator().getPathSearchRange();
    }

    public static boolean isUsefulPartialPath(Path path, BlockPos destination) {
        if (path == null || destination == null || path.getFinalPathPoint() == null) {
            return false;
        }
        PathPoint end = path.getFinalPathPoint();
        double dx = end.x - destination.getX();
        double dz = end.z - destination.getZ();
        return dx * dx + dz * dz <= 9.0D;
    }

    public boolean canCutCorner(PathNodeType type) {
        return type != null && type != PathNodeType.FENCE && type != PathNodeType.TRAPDOOR
                && type != PathNodeType.DOOR_WOOD_CLOSED && type != PathNodeType.DOOR_IRON_CLOSED
                && type != PathNodeType.LAVA && type != PathNodeType.DAMAGE_FIRE
                && type != PathNodeType.DAMAGE_OTHER && type != PathNodeType.DAMAGE_CACTUS;
    }

    public static PathNodeType getLivePathType(EntityLiving entity, BlockPos pos) {
        if (entity == null || pos == null || entity.world == null) {
            return PathNodeType.BLOCKED;
        }
        WalkNodeProcessorMCA processor = new WalkNodeProcessorMCA();
        processor.init(entity.world, entity);
        return processor.getPathNodeType(entity.world, pos.getX(), pos.getY(), pos.getZ(),
                entity, 1, 1, 1, true, true);
    }

    @Override
    public void onUpdateNavigation() {
        super.onUpdateNavigation();
        tickClimbableTraversal();
        checkStairSpin();
    }

    private void checkStairSpin() {
        if (entity == null || world == null) {
            return;
        }
        boolean onStairs = isStairsNearby();
        StairSpinDiagnostics.SpinEvent event = stairSpinDiagnostics.sample(
                world.getTotalWorldTime(), onStairs,
                entity.posX, entity.posZ, entity.rotationYaw, entity.renderYawOffset);
        if (event != null) {
            MCA.getLog().debug("MCA navigation stair spin detected source={} degrees={} ticks={} pos={},{}",
                    event.source, Math.round(event.rotationDegrees), event.ticks, event.anchorX, event.anchorZ);
            clearPath();
            entity.motionX *= 0.1D;
            entity.motionZ *= 0.1D;
        }
    }

    private boolean isStairsNearby() {
        BlockPos origin = new BlockPos(entity);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = -1; dy <= 0; dy++) {
                    Block block = world.getBlockState(origin.add(dx, dy, dz)).getBlock();
                    if (block instanceof BlockStairs) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private void tickClimbableTraversal() {
        controllingClimbableMovement = false;
        if (entity == null || world == null || this.currentPath == null || this.currentPath.isFinished()) {
            return;
        }
        PathPoint next = this.currentPath.getPathPointFromIndex(
                Math.min(this.currentPath.getCurrentPathIndex(), this.currentPath.getCurrentPathLength() - 1));
        BlockPos nodePos = new BlockPos(next.x, next.y, next.z);
        if (!ClimbTraversal.canTraverseVertically(world, entity, nodePos)
                || ClimbTraversal.horizontalDistanceToCenter(entity, nodePos) > 1.2D) {
            return;
        }
        if (ClimbTraversal.applyClimbMovement(world, entity, nodePos)) {
            controllingClimbableMovement = true;
            climbControlTick = this.totalTicks;
            if (next.y - entity.posY > 0.25D && next.y - entity.posY < 0.55D) {
                this.currentPath.incrementPathIndex();
            }
        }
    }

    private boolean isEntityOnClimbable() {
        if (entity == null || world == null) {
            return false;
        }
        BlockPos feet = new BlockPos(entity);
        return isClimbable(feet) || isClimbable(feet.up());
    }

    private boolean isClimbable(BlockPos pos) {
        if (world == null || pos == null || !world.isBlockLoaded(pos)) {
            return false;
        }
        IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        return block instanceof BlockLadder || block instanceof BlockVine
                || block == net.minecraft.init.Blocks.LADDER || block == net.minecraft.init.Blocks.VINE
                || block.isLadder(state, world, pos, entity);
    }

    @Override
    protected void checkForStuck(Vec3d positionVec3) {
        super.checkForStuck(positionVec3);
        if (this.currentPath != null && this.currentPath.isFinished()) {
            this.failedTarget = null;
        }
    }

    @Override
    public boolean canEntityStandOnPos(BlockPos pos) {
        if (!super.canEntityStandOnPos(pos)) {
            return false;
        }

        return !this.isOrdinaryVillager() || !this.isFence(pos);
    }

    @Override
    protected boolean isDirectPathBetweenPoints(Vec3d start, Vec3d end, int sizeX, int sizeY, int sizeZ) {
        int x = MathHelper.floor(start.x);
        int z = MathHelper.floor(start.z);
        double deltaX = end.x - start.x;
        double deltaZ = end.z - start.z;
        double distanceSq = deltaX * deltaX + deltaZ * deltaZ;

        if (distanceSq < 1.0E-8D) {
            return false;
        }

        double distance = 1.0D / Math.sqrt(distanceSq);
        deltaX *= distance;
        deltaZ *= distance;
        sizeX += 2;
        sizeZ += 2;

        if (!this.isSafeToStandAt(x, (int) start.y, z, sizeX, sizeY, sizeZ, start, deltaX, deltaZ)) {
            return false;
        }

        sizeX -= 2;
        sizeZ -= 2;
        double stepX = 1.0D / Math.abs(deltaX);
        double stepZ = 1.0D / Math.abs(deltaZ);
        double offsetX = (double) x - start.x;
        double offsetZ = (double) z - start.z;

        if (deltaX >= 0.0D) {
            offsetX++;
        }

        if (deltaZ >= 0.0D) {
            offsetZ++;
        }

        offsetX /= deltaX;
        offsetZ /= deltaZ;
        int signX = deltaX < 0.0D ? -1 : 1;
        int signZ = deltaZ < 0.0D ? -1 : 1;
        int targetX = MathHelper.floor(end.x);
        int targetZ = MathHelper.floor(end.z);
        int remainingX = targetX - x;
        int remainingZ = targetZ - z;

        while (remainingX * signX > 0 || remainingZ * signZ > 0) {
            if (offsetX < offsetZ) {
                offsetX += stepX;
                x += signX;
                remainingX = targetX - x;
            } else {
                offsetZ += stepZ;
                z += signZ;
                remainingZ = targetZ - z;
            }

            if (!this.isSafeToStandAt(x, (int) start.y, z, sizeX, sizeY, sizeZ, start, deltaX, deltaZ)) {
                return false;
            }
        }

        return true;
    }

    private boolean isSafeToStandAt(int x, int y, int z, int sizeX, int sizeY, int sizeZ, Vec3d start, double deltaX, double deltaZ) {
        int minX = x - sizeX / 2;
        int minZ = z - sizeZ / 2;

        if (!this.isPositionClear(minX, y, minZ, sizeX, sizeY, sizeZ, start, deltaX, deltaZ)) {
            return false;
        }

        for (int checkX = minX; checkX < minX + sizeX; ++checkX) {
            for (int checkZ = minZ; checkZ < minZ + sizeZ; ++checkZ) {
                double offsetX = (double) checkX + 0.5D - start.x;
                double offsetZ = (double) checkZ + 0.5D - start.z;

                if (offsetX * deltaX + offsetZ * deltaZ >= 0.0D) {
                    PathNodeType nodeBelow = this.nodeProcessor.getPathNodeType(this.world, checkX, y - 1, checkZ, this.entity, sizeX, sizeY, sizeZ, true, true);

                    if (nodeBelow == PathNodeType.WATER || nodeBelow == PathNodeType.LAVA || nodeBelow == PathNodeType.OPEN) {
                        return false;
                    }

                    PathNodeType node = this.nodeProcessor.getPathNodeType(this.world, checkX, y, checkZ, this.entity, sizeX, sizeY, sizeZ, true, true);
                    float priority = this.entity.getPathPriority(node);

                    if (priority < 0.0F || priority >= 8.0F) {
                        return false;
                    }

                    if (node == PathNodeType.DAMAGE_FIRE || node == PathNodeType.DANGER_FIRE || node == PathNodeType.DAMAGE_OTHER) {
                        return false;
                    }
                }
            }
        }

        return true;
    }

    private boolean isPositionClear(int x, int y, int z, int sizeX, int sizeY, int sizeZ, Vec3d start, double deltaX, double deltaZ) {
        for (BlockPos pos : BlockPos.getAllInBox(new BlockPos(x, y, z), new BlockPos(x + sizeX - 1, y + sizeY - 1, z + sizeZ - 1))) {
            double offsetX = (double) pos.getX() + 0.5D - start.x;
            double offsetZ = (double) pos.getZ() + 0.5D - start.z;

            if (offsetX * deltaX + offsetZ * deltaZ >= 0.0D) {
                IBlockState state = this.world.getBlockState(pos);

                if (!isPassableForVillager(state, pos)) {
                    return false;
                }
            }
        }

        return true;
    }

    private boolean isPassableForVillager(IBlockState state, BlockPos pos) {
        Block block = state.getBlock();
        if (block instanceof BlockFenceGate) {
            return true;
        }

        if (block instanceof BlockDoor && state.getMaterial() == Material.WOOD) {
            return true;
        }

        return block.isPassable(this.world, pos) || MCACollisionUtil.isPassableCarpet(this.world, pos);
    }

    private boolean isOrdinaryVillager() {
        if (!(this.entity instanceof EntityVillagerMCA)) {
            return false;
        }

        EntityVillagerMCA villager = (EntityVillagerMCA) this.entity;
        return villager.getProfessionForge() != ProfessionsMCA.guard
                && villager.getProfessionForge() != ProfessionsMCA.bandit;
    }

    private boolean isFence(BlockPos pos) {
        Block block = this.world.getBlockState(pos).getBlock();
        return block instanceof BlockFence;
    }

    private BlockPos resolvePathTarget(BlockPos pos) {
        IBlockState state = this.world.getBlockState(pos);
        if (state.getMaterial() == Material.AIR) {
            BlockPos blockPos;
            for (blockPos = pos.down(); blockPos.getY() > 0
                    && this.world.getBlockState(blockPos).getMaterial() == Material.AIR; blockPos = blockPos.down()) {
                // Find the block supporting the destination.
            }

            if (blockPos.getY() > 0) {
                return blockPos.up();
            }

            while (blockPos.getY() < this.world.getHeight()
                    && this.world.getBlockState(blockPos).getMaterial() == Material.AIR) {
                blockPos = blockPos.up();
            }
            pos = blockPos;
        }

        if (!this.world.getBlockState(pos).getMaterial().isSolid()) {
            return pos;
        }

        BlockPos blockPos;
        for (blockPos = pos.up(); blockPos.getY() < this.world.getHeight()
                && this.world.getBlockState(blockPos).getMaterial().isSolid(); blockPos = blockPos.up()) {
            // Find the first open block above a solid destination.
        }
        return blockPos;
    }
}
