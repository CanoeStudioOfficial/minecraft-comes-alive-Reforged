package mca.entity.ai;

import com.google.common.base.Optional;
import mca.blocks.BlockHeadstone;
import mca.blocks.BlockTombstone;
import mca.core.Constants;
import mca.core.MCA;
import mca.core.minecraft.ProfessionsMCA;
import mca.entity.EntityVillagerMCA;
import mca.entity.data.ParentData;
import mca.enums.EnumChore;
import mca.enums.EnumMoveState;
import mca.tile.TileTombstone;
import net.minecraft.block.Block;
import net.minecraft.block.BlockFlower;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Port of the high-version mourning flow: family members and nearby witnesses walk to a filled grave,
 * hold a flower, look at the tombstone and speak grieving lines before returning to their routine.
 */
public final class Mourning {
    public static final int DIALOGUE_COUNT = 3;
    public static final int MIN_DIALOGUE_DELAY = 100;
    public static final int MAX_DIALOGUE_DELAY = 300;
    private static final int RETRY_DELAY = 1_200;
    private static final long FAILED_PATH_RETRY_DELAY = 4_800L;
    private static final long SAFETY_RETRY_DELAY = 200L;
    private static final double MONSTER_HORIZONTAL_RANGE = 8.0D;
    private static final double MONSTER_VERTICAL_RANGE = 5.0D;
    private static final double MOURNING_GRAVE_DISTANCE_SQ = 9.0D;
    private static final int WITNESS_MOURNER_LIMIT = 2;
    private static final int AMBIENT_MIN_INTERVAL = 4_000;
    private static final int AMBIENT_MAX_INTERVAL = 9_000;
    private static final long AMBIENT_RETRY = 4_800L;
    private static final int AMBIENT_MIN_BURST = 2;
    private static final int AMBIENT_MAX_BURST = 4;
    private static final long AMBIENT_DAY_START = 1_000L;
    private static final long AMBIENT_DAY_END = 11_000L;
    private static final int AMBIENT_GRAVE_RADIUS = 48;

    private static final int[][] HORIZONTAL_OFFSETS = {
            {1, 0}, {-1, 0}, {0, 1}, {0, -1},
            {1, 1}, {1, -1}, {-1, 1}, {-1, -1}
    };
    private static final int[] VERTICAL_OFFSETS = {0, 1, -1};

    private static long nextAmbientMourningTime;

    private Mourning() {
    }

    public static void start(EntityVillagerMCA villager, BlockPos grave) {
        if (villager == null || grave == null) {
            return;
        }
        restorePreviousHand(villager);
        clearMovement(villager);
        villager.setMourningAmbient(false);
        villager.setMourningRetryAt(0L);
        villager.setMourningSite(grave);
    }

    public static void startAmbient(EntityVillagerMCA villager, BlockPos grave) {
        if (villager == null || grave == null) {
            return;
        }
        restorePreviousHand(villager);
        clearMovement(villager);
        villager.setMourningAmbient(true);
        villager.setMourningRetryAt(0L);
        villager.setMourningSite(grave);
    }

    public static boolean canResumeScheduled(EntityVillagerMCA villager) {
        if (villager == null || villager.world == null || villager.world.isRemote) {
            return false;
        }
        if (!MCA.getConfig().enableMourning) {
            pause(villager);
            return false;
        }
        BlockPos site = villager.getMourningSite();
        if (site == null) {
            return false;
        }
        long now = villager.world.getTotalWorldTime();
        if (villager.getMourningRetryAt() > now) {
            return false;
        }
        if (isTemporarilyBlocked(villager)) {
            return false;
        }
        if (!villager.world.isBlockLoaded(site) || !isMournableTombstone(villager.world, site)) {
            finish(villager);
            return false;
        }
        if (isAssignedGraveUnsafe(villager)) {
            deferUnsafe(villager);
            return false;
        }
        return true;
    }

    public static void resumeScheduled(EntityVillagerMCA villager) {
        if (villager == null) {
            return;
        }
        clearMovement(villager);
        villager.setMourningRetryAt(0L);
        lookAtGrave(villager);
    }

    public static void finish(EntityVillagerMCA villager) {
        if (villager == null) {
            return;
        }
        restorePreviousHand(villager);
        clearMovement(villager);
        villager.setMourningSite(null);
        villager.setMourningAmbient(false);
        villager.setMourningRetryAt(0L);
        villager.setMourningPosition(null);
    }

    public static void pause(EntityVillagerMCA villager) {
        if (villager == null) {
            return;
        }
        restorePreviousHand(villager);
        clearMovement(villager);
    }

    public static void retry(EntityVillagerMCA villager) {
        retry(villager, RETRY_DELAY);
    }

    public static void retry(EntityVillagerMCA villager, long delay) {
        if (villager == null) {
            return;
        }
        restorePreviousHand(villager);
        clearMovement(villager);
        long now = villager.world == null ? 0L : villager.world.getTotalWorldTime();
        villager.setMourningRetryAt(now + delay);
    }

    public static void deferUnsafe(EntityVillagerMCA villager) {
        retry(villager, SAFETY_RETRY_DELAY);
    }

    public static void noStandingPosition(EntityVillagerMCA villager) {
        if (isAmbient(villager)) {
            finish(villager);
        } else {
            retry(villager);
        }
    }

    public static void unreachable(EntityVillagerMCA villager) {
        if (isAmbient(villager)) {
            finish(villager);
        } else {
            retry(villager, FAILED_PATH_RETRY_DELAY);
        }
    }

    public static boolean isAmbient(EntityVillagerMCA villager) {
        return villager != null && villager.isMourningAmbient();
    }

    private static void clearMovement(EntityVillagerMCA villager) {
        if (villager.getNavigator() != null) {
            villager.getNavigator().clearPath();
        }
    }

    public static boolean isInterrupted(EntityVillagerMCA villager) {
        return villager.getAttackTarget() != null;
    }

    public static boolean isTemporarilyBlocked(EntityVillagerMCA villager) {
        if (villager == null || villager.world == null) {
            return true;
        }
        if (!MCA.getConfig().enableMourning) {
            return true;
        }
        if (!villager.isEntityAlive()) {
            return true;
        }
        if (villager.get(EntityVillagerMCA.IS_INFECTED)) {
            return true;
        }
        if (villager.isSleeping()) {
            return true;
        }
        if (isInterrupted(villager)) {
            return true;
        }
        if (EnumMoveState.byId(villager.get(EntityVillagerMCA.MOVE_STATE)) != EnumMoveState.MOVE) {
            return true;
        }
        long time = Math.floorMod(villager.world.getWorldTime(), 24_000L);
        return time >= 12_000L && time < 23_000L;
    }

    public static boolean isAssignedGraveUnsafe(EntityVillagerMCA villager) {
        if (villager == null || villager.world == null) {
            return false;
        }
        BlockPos site = villager.getMourningSite();
        return site != null
                && villager.world.isBlockLoaded(site)
                && !isSafeToMourn(villager.world, site);
    }

    public static boolean isSafeToMourn(World world, BlockPos grave) {
        if (world == null || grave == null || !world.isBlockLoaded(grave)) {
            return true;
        }
        AxisAlignedBB dangerZone = new AxisAlignedBB(
                grave.getX() + 0.5D - MONSTER_HORIZONTAL_RANGE,
                grave.getY() - MONSTER_VERTICAL_RANGE,
                grave.getZ() + 0.5D - MONSTER_HORIZONTAL_RANGE,
                grave.getX() + 0.5D + MONSTER_HORIZONTAL_RANGE,
                grave.getY() + MONSTER_VERTICAL_RANGE,
                grave.getZ() + 0.5D + MONSTER_HORIZONTAL_RANGE);
        for (EntityMob mob : world.getEntitiesWithinAABB(EntityMob.class, dangerZone)) {
            if (mob.isEntityAlive()) {
                return false;
            }
        }
        return true;
    }

    public static boolean isMournableTombstone(World world, BlockPos position) {
        if (world == null || position == null || !world.isBlockLoaded(position)) {
            return false;
        }
        Block block = world.getBlockState(position).getBlock();
        if (!(block instanceof BlockHeadstone) && !(block instanceof BlockTombstone)) {
            return false;
        }
        TileEntity tile = world.getTileEntity(position);
        if (!(tile instanceof TileTombstone)) {
            return false;
        }
        TileTombstone tombstone = (TileTombstone) tile;
        return tombstone.hasEntity() && !tombstone.isResurrecting();
    }

    public static boolean isWithinMourningArea(EntityVillagerMCA villager, BlockPos grave) {
        if (villager == null || grave == null || villager.world == null) {
            return false;
        }
        if (!villager.world.isBlockLoaded(grave) || !isMournableTombstone(villager.world, grave)) {
            return false;
        }
        double dx = grave.getX() + 0.5D - villager.posX;
        double dy = grave.getY() + 0.5D - villager.posY;
        double dz = grave.getZ() + 0.5D - villager.posZ;
        if (dx * dx + dy * dy + dz * dz >= MOURNING_GRAVE_DISTANCE_SQ) {
            return false;
        }
        int vx = MathHelper.floor(villager.posX);
        int vz = MathHelper.floor(villager.posZ);
        return vx != grave.getX() || vz != grave.getZ();
    }

    public static boolean canMournAmbiently(EntityVillagerMCA villager) {
        if (villager == null || villager.world == null) {
            return false;
        }
        if (villager.getProfessionForge() == ProfessionsMCA.bandit) {
            return false;
        }
        if (villager.getMourningSite() != null) {
            return false;
        }
        if (EnumChore.byId(villager.get(EntityVillagerMCA.ACTIVE_CHORE)) != EnumChore.NONE) {
            return false;
        }
        return !isTemporarilyBlocked(villager);
    }

    public static void lookAtGrave(EntityVillagerMCA villager) {
        if (villager == null || villager.world == null) {
            return;
        }
        BlockPos site = villager.getMourningSite();
        if (site == null) {
            return;
        }
        villager.getLookHelper().setLookPosition(
                site.getX() + 0.5D, site.getY() + 0.5D, site.getZ() + 0.5D,
                10.0F, (float) villager.getVerticalFaceSpeed());
    }

    public static void equipFlower(EntityVillagerMCA villager) {
        if (villager == null || villager.world == null) {
            return;
        }
        if (!villager.getMourningFlower().isEmpty()) {
            // World reloads can lose the temporary equipment while the mourning state is retained.
            if (!ItemStack.areItemStacksEqual(villager.getHeldItemMainhand(), villager.getMourningFlower())) {
                villager.setHeldItem(EnumHand.MAIN_HAND, villager.getMourningFlower().copy());
            }
            return;
        }
        BlockFlower.EnumFlowerType[] flowers = {
                BlockFlower.EnumFlowerType.WHITE_TULIP,
                BlockFlower.EnumFlowerType.RED_TULIP,
                BlockFlower.EnumFlowerType.ORANGE_TULIP,
                BlockFlower.EnumFlowerType.PINK_TULIP
        };
        BlockFlower.EnumFlowerType flowerType = flowers[villager.world.rand.nextInt(flowers.length)];
        ItemStack flower = new ItemStack(Blocks.RED_FLOWER, 1, flowerType.getMeta());
        ItemStack previous = villager.getRawMainHandStack();
        previous = previous == null ? ItemStack.EMPTY : previous.copy();
        villager.setMourningPreviousHand(previous);
        villager.setMourningFlower(flower.copy());
        villager.setHeldItem(EnumHand.MAIN_HAND, flower);
    }

    public static void restorePreviousHand(EntityVillagerMCA villager) {
        if (villager == null) {
            return;
        }
        ItemStack flower = villager.getMourningFlower();
        if (!flower.isEmpty() && ItemStack.areItemStacksEqual(villager.getHeldItemMainhand(), flower)) {
            ItemStack previous = villager.getMourningPreviousHand();
            villager.setHeldItem(EnumHand.MAIN_HAND, previous == null ? ItemStack.EMPTY : previous.copy());
        }
        villager.setMourningPreviousHand(ItemStack.EMPTY);
        villager.setMourningFlower(ItemStack.EMPTY);
    }

    public static void sendGriefChat(EntityVillagerMCA villager) {
        if (villager == null || villager.world == null) {
            return;
        }
        AxisAlignedBB area = villager.getEntityBoundingBox().grow(32.0D);
        for (EntityPlayer player : villager.world.getEntitiesWithinAABB(EntityPlayer.class, area)) {
            if (player != null && player.isEntityAlive() && player.getDistanceSq(villager) <= 32.0D * 32.0D) {
                villager.say(Optional.of(player), "villager.grieving");
            }
        }
    }

    @Nullable
    public static BlockPos findStandingPosition(World world, EntityVillagerMCA villager, BlockPos grave) {
        if (world == null || villager == null || grave == null) {
            return null;
        }
        BlockPos preferred = EnterGraveyardTask.findStandingPosition(world, villager, grave);
        if (preferred != null) {
            return preferred;
        }
        BlockPos origin = new BlockPos(villager);
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        for (int[] offset : HORIZONTAL_OFFSETS) {
            for (int dy : VERTICAL_OFFSETS) {
                BlockPos candidate = grave.add(offset[0], dy, offset[1]);
                if (candidate.getX() == grave.getX() && candidate.getZ() == grave.getZ()) {
                    continue;
                }
                if (!isGoodStandingPosition(world, candidate)) {
                    continue;
                }
                double score = origin.distanceSq(candidate) + Math.abs(dy) * 4.0D;
                if (score < bestScore) {
                    bestScore = score;
                    best = candidate;
                }
            }
        }
        return best;
    }

    private static boolean isGoodStandingPosition(World world, BlockPos pos) {
        if (!world.isBlockLoaded(pos) || pos.getY() <= 0 || pos.getY() >= world.getHeight()) {
            return false;
        }
        return !hasCollision(world, pos)
                && !hasCollision(world, pos.up())
                && hasCollision(world, pos.down());
    }

    public static boolean hasCollision(World world, BlockPos pos) {
        if (!world.isBlockLoaded(pos)) {
            return true;
        }
        IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        return state.getCollisionBoundingBox(world, pos) != null;
    }

    @Nullable
    public static BlockPos findNearestMournableGrave(World world, EntityVillagerMCA villager, double maxDistance) {
        if (world == null || villager == null) {
            return null;
        }
        BlockPos origin = new BlockPos(villager);
        int chunkRadius = MathHelper.ceil(maxDistance / 16.0D);
        int centerChunkX = origin.getX() >> 4;
        int centerChunkZ = origin.getZ() >> 4;
        double maxDistanceSq = maxDistance * maxDistance;
        BlockPos best = null;
        double bestDistanceSq = Double.MAX_VALUE;
        for (int dx = -chunkRadius; dx <= chunkRadius; dx++) {
            for (int dz = -chunkRadius; dz <= chunkRadius; dz++) {
                Chunk chunk = world.getChunkProvider().getLoadedChunk(centerChunkX + dx, centerChunkZ + dz);
                if (chunk == null) {
                    continue;
                }
                for (TileEntity tile : new ArrayList<>(chunk.getTileEntityMap().values())) {
                    if (!(tile instanceof TileTombstone) || tile.isInvalid()) {
                        continue;
                    }
                    BlockPos pos = tile.getPos();
                    double distanceSq = pos.distanceSq(origin);
                    if (distanceSq > maxDistanceSq || distanceSq >= bestDistanceSq) {
                        continue;
                    }
                    if (isMournableTombstone(world, pos)) {
                        best = pos;
                        bestDistanceSq = distanceSq;
                    }
                }
            }
        }
        return best;
    }

    public static void onTragedy(EntityVillagerMCA dead, @Nullable DamageSource cause,
                                 @Nullable BlockPos burialSite, @Nullable EntityVillagerMCA spouse) {
        if (dead == null || dead.world == null || dead.world.isRemote) {
            return;
        }
        World world = dead.world;
        boolean doMourning = MCA.getConfig().enableMourning && burialSite != null;
        boolean applyMood = cause == null || !isVoidDamage(cause);
        EntityPlayer killer = cause != null && cause.getTrueSource() instanceof EntityPlayer
                ? (EntityPlayer) cause.getTrueSource() : null;

        UUID deadId = dead.getUniqueID();
        ParentData deadParents = ParentData.fromNBT(dead.get(EntityVillagerMCA.PARENTS));
        Set<UUID> parentIds = new HashSet<>();
        addValidUuid(parentIds, deadParents.getParent1UUID());
        addValidUuid(parentIds, deadParents.getParent2UUID());
        UUID deadSpouseId = dead.get(EntityVillagerMCA.SPOUSE_UUID).or(Constants.ZERO_UUID);

        List<EntityVillagerMCA> loadedVillagers = new ArrayList<>();
        for (Entity entity : world.loadedEntityList) {
            if (!(entity instanceof EntityVillagerMCA) || entity == dead) {
                continue;
            }
            EntityVillagerMCA villager = (EntityVillagerMCA) entity;
            if (!villager.isEntityAlive() || villager.get(EntityVillagerMCA.IS_INFECTED)) {
                continue;
            }
            loadedVillagers.add(villager);
        }

        // The death of a non-hostile villager negatively modifies the mood of nearby strangers.
        List<EntityVillagerMCA> nearbyWitnesses = new ArrayList<>();
        if (!dead.get(EntityVillagerMCA.IS_INFECTED)) {
            for (EntityVillagerMCA villager : loadedVillagers) {
                if (villager.getDistanceSq(dead) <= 32.0D * 32.0D) {
                    nearbyWitnesses.add(villager);
                }
            }
            if (applyMood) {
                for (EntityVillagerMCA witness : nearbyWitnesses) {
                    applyTragedyMood(witness, killer, 1);
                    witness.getLongTermMemory().remember("mourned." + deadId, 24_000L * 7L);
                }
            }
        }

        // Family members mourn the deceased regardless of distance, as long as they are loaded.
        for (EntityVillagerMCA villager : loadedVillagers) {
            UUID villagerId = villager.getUniqueID();
            int proximity = 0;
            if (villager == spouse || (!Constants.ZERO_UUID.equals(deadSpouseId) && deadSpouseId.equals(villagerId))) {
                proximity = 3; // spouse
            }
            if (parentIds.contains(villagerId)) {
                proximity = Math.max(proximity, 4); // parent of the deceased
            }
            ParentData villagerParents = ParentData.fromNBT(villager.get(EntityVillagerMCA.PARENTS));
            if (deadId.equals(villagerParents.getParent1UUID()) || deadId.equals(villagerParents.getParent2UUID())) {
                proximity = Math.max(proximity, 3); // child of the deceased
            }
            if (sharesParent(parentIds, villagerParents)) {
                proximity = Math.max(proximity, 2); // sibling of the deceased
            }
            if (proximity > 0) {
                if (applyMood) {
                    applyTragedyMood(villager, killer, proximity);
                    villager.getLongTermMemory().remember("mourned." + deadId, 24_000L * 7L);
                }
                if (doMourning) {
                    start(villager, burialSite);
                }
            }
        }

        if (!doMourning) {
            return;
        }

        // Nearby non-family witnesses may also pay their respects, up to the configured limit.
        List<EntityVillagerMCA> witnesses = new ArrayList<>(nearbyWitnesses);
        witnesses.removeIf(villager -> villager.getMourningSite() != null
                || villager.getProfessionForge() == ProfessionsMCA.bandit
                || isTemporarilyBlocked(villager));
        witnesses.sort(Comparator.comparingDouble(dead::getDistanceSq));
        int assigned = 0;
        for (EntityVillagerMCA villager : witnesses) {
            if (assigned >= WITNESS_MOURNER_LIMIT) {
                break;
            }
            start(villager, burialSite);
            assigned++;
        }
    }

    private static boolean isVoidDamage(DamageSource cause) {
        return cause == DamageSource.OUT_OF_WORLD || "outOfWorld".equals(cause.getDamageType());
    }

    private static void applyTragedyMood(EntityVillagerMCA villager, @Nullable EntityPlayer killer, int proximity) {
        villager.modifyMoodValue(-5 * proximity);
        if (killer != null) {
            villager.getPlayerHistoryFor(killer.getUniqueID()).changeHearts(-20);
        }
    }

    private static void addValidUuid(Set<UUID> ids, UUID id) {
        if (id != null && !Constants.ZERO_UUID.equals(id)) {
            ids.add(id);
        }
    }

    private static boolean sharesParent(Set<UUID> parentIds, ParentData parents) {
        if (parentIds.isEmpty()) {
            return false;
        }
        return (parents.getParent1UUID() != null && !Constants.ZERO_UUID.equals(parents.getParent1UUID()) && parentIds.contains(parents.getParent1UUID()))
                || (parents.getParent2UUID() != null && !Constants.ZERO_UUID.equals(parents.getParent2UUID()) && parentIds.contains(parents.getParent2UUID()));
    }

    public static void tickAmbientMourning(@Nullable MinecraftServer server) {
        if (server == null || server.worlds == null) {
            return;
        }
        WorldServer world = null;
        for (WorldServer candidate : server.worlds) {
            if (candidate != null && candidate.provider.getDimension() == 0) {
                world = candidate;
                break;
            }
        }
        if (world == null) {
            return;
        }
        if (!MCA.getConfig().enableMourning) {
            nextAmbientMourningTime = 0L;
            return;
        }
        long time = world.getTotalWorldTime();
        if (nextAmbientMourningTime == 0L || nextAmbientMourningTime > time + 20_000L) {
            nextAmbientMourningTime = time + nextAmbientInterval(world);
            return;
        }
        if (time < nextAmbientMourningTime) {
            return;
        }
        if (!isAmbientMourningTime(world.getWorldTime() % 24_000L)) {
            return;
        }
        AmbientResult result = releaseAmbientMourningBurst(world, time);
        long delay = result == AmbientResult.DEFERRED ? AMBIENT_RETRY : nextAmbientInterval(world);
        nextAmbientMourningTime = time + delay;
    }

    private static long nextAmbientInterval(World world) {
        return AMBIENT_MIN_INTERVAL + world.rand.nextInt(AMBIENT_MAX_INTERVAL - AMBIENT_MIN_INTERVAL + 1);
    }

    private static boolean isAmbientMourningTime(long dayTime) {
        return dayTime >= AMBIENT_DAY_START && dayTime <= AMBIENT_DAY_END;
    }

    private static AmbientResult releaseAmbientMourningBurst(World world, long time) {
        Map<EntityVillagerMCA, BlockPos> graveByVillager = new HashMap<>();
        boolean anyGrave = false;
        for (Entity entity : world.loadedEntityList) {
            if (!(entity instanceof EntityVillagerMCA)) {
                continue;
            }
            EntityVillagerMCA villager = (EntityVillagerMCA) entity;
            if (!canMournAmbiently(villager)) {
                continue;
            }
            BlockPos grave = findNearestMournableGrave(world, villager, AMBIENT_GRAVE_RADIUS);
            if (grave == null) {
                continue;
            }
            anyGrave = true;
            if (isSafeToMourn(world, grave)) {
                graveByVillager.put(villager, grave);
            }
        }
        if (!anyGrave) {
            return AmbientResult.NO_GRAVES;
        }
        if (graveByVillager.isEmpty()) {
            return AmbientResult.DEFERRED;
        }
        List<EntityVillagerMCA> candidates = new ArrayList<>(graveByVillager.keySet());
        Collections.shuffle(candidates, world.rand);
        candidates.sort(Comparator.comparingLong(EntityVillagerMCA::getLastAmbientMourning));
        int count = AMBIENT_MIN_BURST + world.rand.nextInt(AMBIENT_MAX_BURST - AMBIENT_MIN_BURST + 1);
        count = Math.min(count, candidates.size());
        for (int i = 0; i < count; i++) {
            EntityVillagerMCA villager = candidates.get(i);
            villager.setLastAmbientMourning(time);
            startAmbient(villager, graveByVillager.get(villager));
        }
        return AmbientResult.STARTED;
    }

    private enum AmbientResult {
        NO_GRAVES,
        DEFERRED,
        STARTED
    }
}
