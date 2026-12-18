package mca.entity.data;

import mca.blocks.BlockHeadstone;
import mca.blocks.BlockTombstone;
import mca.core.MCA;
import mca.core.minecraft.BlocksMCA;
import mca.entity.EntityVillagerMCA;
import mca.tile.TileTombstone;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import javax.annotation.Nullable;

/**
 * Port of the high-version graveyard flow: dead villagers are buried in the nearest empty gravestone.
 * Villagers with close ties get a configured headstone placed near them when no grave is available.
 */
public final class GraveyardManager {
    private static final int SEARCH_RADIUS_CHUNKS = 10;
    private static final int AUTO_PLACE_RANGE = 3;

    private GraveyardManager() {
    }

    /**
     * Buries the dead villager in the nearest empty grave and returns the grave position, or null if not buried.
     */
    @Nullable
    public static BlockPos bury(World world, EntityVillagerMCA villager) {
        if (world == null || world.isRemote || villager == null) {
            return null;
        }
        if (villager.get(EntityVillagerMCA.IS_INFECTED)) {
            return null;
        }
        BlockPos origin = new BlockPos(villager.posX, villager.posY, villager.posZ);
        BlockPos grave = findNearestEmptyGrave(world, origin);
        if (grave == null && shouldAutoPlace(villager)) {
            grave = placeHeadstone(world, origin);
        }
        if (grave == null) {
            return null;
        }
        TileEntity tile = world.getTileEntity(grave);
        if (!(tile instanceof TileTombstone)) {
            return null;
        }
        TileTombstone tombstone = (TileTombstone) tile;
        if (tombstone.hasEntity() || tombstone.isResurrecting()) {
            return null;
        }
        tombstone.buryVillager(villager);
        return grave;
    }

    private static boolean shouldAutoPlace(EntityVillagerMCA villager) {
        if (villager.isMarried()) {
            return true;
        }
        NBTTagCompound parents = villager.get(EntityVillagerMCA.PARENTS);
        return parents != null && !parents.getKeySet().isEmpty();
    }

    @Nullable
    private static BlockPos findNearestEmptyGrave(World world, BlockPos origin) {
        int originChunkX = origin.getX() >> 4;
        int originChunkZ = origin.getZ() >> 4;
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int dx = -SEARCH_RADIUS_CHUNKS; dx <= SEARCH_RADIUS_CHUNKS; dx++) {
            for (int dz = -SEARCH_RADIUS_CHUNKS; dz <= SEARCH_RADIUS_CHUNKS; dz++) {
                Chunk chunk = world.getChunkProvider().getLoadedChunk(originChunkX + dx, originChunkZ + dz);
                if (chunk == null) {
                    continue;
                }
                for (TileEntity tile : chunk.getTileEntityMap().values()) {
                    if (!(tile instanceof TileTombstone) || tile.isInvalid()) {
                        continue;
                    }
                    TileTombstone tombstone = (TileTombstone) tile;
                    if (tombstone.hasEntity() || tombstone.isResurrecting()) {
                        continue;
                    }
                    BlockPos pos = tile.getPos();
                    IBlockState state = world.getBlockState(pos);
                    if (!(state.getBlock() instanceof BlockHeadstone) && !(state.getBlock() instanceof BlockTombstone)) {
                        continue;
                    }
                    double distance = pos.distanceSq(origin);
                    if (distance < bestDistance) {
                        bestDistance = distance;
                        best = pos;
                    }
                }
            }
        }
        return best;
    }

    @Nullable
    private static BlockPos placeHeadstone(World world, BlockPos origin) {
        BlockHeadstone block = resolveHeadstone(MCA.getConfig().defaultHeadstoneType);
        for (int y = -AUTO_PLACE_RANGE; y <= AUTO_PLACE_RANGE; y++) {
            BlockPos center = origin.add(0, y, 0);
            if (tryPlace(world, center, block)) {
                return center;
            }
            for (int x = -AUTO_PLACE_RANGE; x <= AUTO_PLACE_RANGE; x++) {
                for (int z = -AUTO_PLACE_RANGE; z <= AUTO_PLACE_RANGE; z++) {
                    if (x == 0 && z == 0) {
                        continue;
                    }
                    BlockPos pos = origin.add(x, y, z);
                    if (tryPlace(world, pos, block)) {
                        return pos;
                    }
                }
            }
        }
        return null;
    }

    private static boolean tryPlace(World world, BlockPos pos, BlockHeadstone block) {
        if (pos.getY() < 0 || pos.getY() >= world.getHeight()) {
            return false;
        }
        if (!world.isAirBlock(pos) || !block.canPlaceBlockAt(world, pos)) {
            return false;
        }
        if (!world.setBlockState(pos, block.getDefaultState(), 3)) {
            return false;
        }
        return world.getTileEntity(pos) instanceof TileTombstone;
    }

    public static BlockHeadstone resolveHeadstone(@Nullable String configuredName) {
        BlockHeadstone fallback = BlocksMCA.CROSS_HEADSTONE;
        if (configuredName == null || configuredName.isEmpty()) {
            return fallback;
        }
        String name = configuredName;
        int colon = name.indexOf(':');
        if (colon >= 0) {
            name = name.substring(colon + 1);
        }
        BlockHeadstone resolved = BlocksMCA.getHeadstones().get(name);
        return resolved == null ? fallback : resolved;
    }
}
