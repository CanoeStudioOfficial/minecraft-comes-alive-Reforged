package mca.structure;

import mca.compat.RetroFutureCompat;
import mca.core.MCA;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 多层蓝图拼装器：支持按层放置、旋转、镜像、放置前粒子预览、撤销，
 * 并把结构坐标记录到世界存档供冒险者侦察任务使用（用户已确认授权）。
 */
public final class McaBlueprintPlacer {
    public enum Rotation {
        NONE, CLOCKWISE, UPSIDE_DOWN, COUNTERCLOCKWISE;

        public static Rotation parse(String value) {
            if (value == null || value.isEmpty()) {
                return NONE;
            }
            String normalized = value.toLowerCase(Locale.ENGLISH);
            if (normalized.equals("90") || normalized.equals("cw") || normalized.equals("clockwise")) {
                return CLOCKWISE;
            }
            if (normalized.equals("180") || normalized.equals("flip") || normalized.equals("upside_down")) {
                return UPSIDE_DOWN;
            }
            if (normalized.equals("270") || normalized.equals("ccw") || normalized.equals("counterclockwise")) {
                return COUNTERCLOCKWISE;
            }
            return NONE;
        }
    }

    public static final class UndoBlock {
        private final BlockPos pos;
        private final IBlockState state;

        public UndoBlock(BlockPos pos, IBlockState state) {
            this.pos = pos;
            this.state = state;
        }

        public BlockPos getPos() {
            return pos;
        }

        public IBlockState getState() {
            return state;
        }
    }

    public static final class PlaceResult {
        private final int placed;
        private final List<UndoBlock> undoBlocks;

        private PlaceResult(int placed, List<UndoBlock> undoBlocks) {
            this.placed = placed;
            this.undoBlocks = undoBlocks;
        }

        public int getPlaced() {
            return placed;
        }

        public List<UndoBlock> getUndoBlocks() {
            return undoBlocks;
        }
    }

    private McaBlueprintPlacer() {
    }

    public static int place(World world, McaStructure structure, BlockPos anchor) {
        return place(world, structure, anchor, Rotation.NONE, false, false).getPlaced();
    }

    public static int placeById(World world, String structureId, BlockPos anchor) {
        McaStructure structure = McaStructureRegistry.get(structureId);
        if (structure == null) {
            return -1;
        }
        return place(world, structure, anchor);
    }

    public static PlaceResult place(World world, McaStructure structure, BlockPos anchor,
                                    Rotation rotation, boolean mirror, boolean recordUndo) {
        if (world == null || world.isRemote || structure == null || anchor == null) {
            return new PlaceResult(0, new ArrayList<>());
        }
        int placed = 0;
        List<UndoBlock> undo = new ArrayList<>();
        List<Integer> layers = structure.getLayers();
        for (int layer : layers) {
            for (McaStructure.ResolvedBlock block : structure.getResolvedBlocksInLayer(layer)) {
                BlockPos pos = anchor.add(transformX(structure, block.getX(), block.getZ(), rotation, mirror),
                        block.getY(), transformZ(structure, block.getX(), block.getZ(), rotation, mirror));
                if (pos.getY() <= 0 || pos.getY() >= world.getHeight()) {
                    continue;
                }
                IBlockState current = world.getBlockState(pos);
                Block currentBlock = current.getBlock();
                if (currentBlock == Blocks.BEDROCK || currentBlock == Blocks.END_PORTAL_FRAME
                        || currentBlock == Blocks.END_PORTAL) {
                    continue;
                }
                IBlockState target = block.getState();
                if (current.getBlock() == target.getBlock()
                        && current.getBlock().getMetaFromState(current) == target.getBlock().getMetaFromState(target)) {
                    continue;
                }
                if (recordUndo) {
                    undo.add(new UndoBlock(pos, current));
                }
                world.setBlockState(pos, target, 2);
                placed++;
            }
        }
        McaStructureLocations.record(world, structure.getId(), anchor);
        MCA.getLog().debug("Placed MCA blueprint '{}' at {} ({} blocks, {} layers, rot={}, mirror={})",
                structure.getId(), anchor, placed, layers.size(), rotation, mirror);
        return new PlaceResult(placed, undo);
    }

    /** 放置前预览：在世界中生成粒子轮廓，不修改任何方块。 */
    public static int preview(World world, McaStructure structure, BlockPos anchor,
                              Rotation rotation, boolean mirror) {
        if (world == null || structure == null || anchor == null || !(world instanceof WorldServer)) {
            return 0;
        }
        WorldServer server = (WorldServer) world;
        int count = 0;
        for (McaStructure.ResolvedBlock block : structure.getResolvedBlocks()) {
            int x = transformX(structure, block.getX(), block.getZ(), rotation, mirror);
            int z = transformZ(structure, block.getX(), block.getZ(), rotation, mirror);
            BlockPos pos = anchor.add(x, block.getY(), z);
            if (pos.getY() <= 0 || pos.getY() >= world.getHeight()) {
                continue;
            }
            server.spawnParticle(EnumParticleTypes.CRIT_MAGIC,
                    pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            count++;
        }
        return count;
    }

    public static NBTTagCompound writeUndo(PlaceResult result) {
        NBTTagCompound tag = new NBTTagCompound();
        NBTTagList list = new NBTTagList();
        if (result != null) {
            for (UndoBlock block : result.getUndoBlocks()) {
                NBTTagCompound entry = new NBTTagCompound();
                entry.setInteger("x", block.pos.getX());
                entry.setInteger("y", block.pos.getY());
                entry.setInteger("z", block.pos.getZ());
                if (block.state != null) {
                    entry.setTag("state", NBTUtil.writeBlockState(new NBTTagCompound(), block.state));
                    net.minecraft.util.ResourceLocation name = block.state.getBlock().getRegistryName();
                    if (name != null) {
                        entry.setString("block", name.toString());
                    }
                    entry.setInteger("meta", block.state.getBlock().getMetaFromState(block.state));
                }
                list.appendTag(entry);
            }
        }
        tag.setTag("blocks", list);
        return tag;
    }

    public static int undo(World world, NBTTagCompound tag) {
        if (world == null || world.isRemote || tag == null || !tag.hasKey("blocks", 9)) {
            return 0;
        }
        int restored = 0;
        NBTTagList list = tag.getTagList("blocks", 10);
        for (int i = list.tagCount() - 1; i >= 0; i--) {
            NBTTagCompound entry = list.getCompoundTagAt(i);
            IBlockState restoredState = null;
            if (entry.hasKey("state", 10)) {
                restoredState = NBTUtil.readBlockState(entry.getCompoundTag("state"));
            }
            if (restoredState == null) {
                restoredState = RetroFutureCompat.resolveBlockState(entry.getString("block"), entry.getInteger("meta"));
            }
            if (restoredState == null) {
                continue;
            }
            BlockPos pos = new BlockPos(entry.getInteger("x"), entry.getInteger("y"), entry.getInteger("z"));
            if (pos.getY() <= 0 || pos.getY() >= world.getHeight()) {
                continue;
            }
            world.setBlockState(pos, restoredState, 3);
            restored++;
        }
        return restored;
    }

    public static int transformX(McaStructure structure, int x, int z, Rotation rotation, boolean mirror) {
        int width = structure.getWidth();
        int length = structure.getLength();
        int mx = mirror ? width - 1 - x : x;
        switch (rotation) {
            case CLOCKWISE:
                return z;
            case UPSIDE_DOWN:
                return width - 1 - mx;
            case COUNTERCLOCKWISE:
                return length - 1 - z;
            case NONE:
            default:
                return mx;
        }
    }

    public static int transformZ(McaStructure structure, int x, int z, Rotation rotation, boolean mirror) {
        int width = structure.getWidth();
        int length = structure.getLength();
        int mx = mirror ? width - 1 - x : x;
        switch (rotation) {
            case CLOCKWISE:
                return width - 1 - mx;
            case UPSIDE_DOWN:
                return length - 1 - z;
            case COUNTERCLOCKWISE:
                return mx;
            case NONE:
            default:
                return z;
        }
    }

    public static boolean isRotated(Rotation rotation) {
        return rotation == Rotation.CLOCKWISE || rotation == Rotation.COUNTERCLOCKWISE;
    }

    public static int transformedWidth(McaStructure structure, Rotation rotation) {
        return isRotated(rotation) ? structure.getLength() : structure.getWidth();
    }

    public static int transformedLength(McaStructure structure, Rotation rotation) {
        return isRotated(rotation) ? structure.getWidth() : structure.getLength();
    }

    public static BlockPos centerOf(McaStructure structure, BlockPos anchor) {
        return anchor.add(Math.max(0, structure.getWidth() / 2), 0, Math.max(0, structure.getLength() / 2));
    }
}
