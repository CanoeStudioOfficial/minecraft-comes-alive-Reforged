package mca.structure;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.storage.WorldSavedData;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * 记录通过蓝图放置器重建到世界中的 MCA 结构坐标，供冒险者侦察任务定位真实结构。
 */
public class McaStructureLocations extends WorldSavedData {
    public static final String DATA_NAME = "MCA-StructureLocations-V1";

    public static final class Entry {
        private final String structureId;
        private final BlockPos pos;

        public Entry(String structureId, BlockPos pos) {
            this.structureId = structureId;
            this.pos = pos;
        }

        public String getStructureId() {
            return structureId;
        }

        public BlockPos getPos() {
            return pos;
        }
    }

    private final List<Entry> entries = new ArrayList<>();

    public McaStructureLocations(String name) {
        super(name);
    }

    public static McaStructureLocations get(World world) {
        if (world == null || world.isRemote) {
            return new McaStructureLocations(DATA_NAME);
        }
        McaStructureLocations data = (McaStructureLocations) world.loadData(McaStructureLocations.class, DATA_NAME);
        if (data == null) {
            data = new McaStructureLocations(DATA_NAME);
            world.setData(DATA_NAME, data);
        }
        return data;
    }

    public static void record(World world, String structureId, BlockPos pos) {
        if (world == null || world.isRemote || structureId == null || pos == null) {
            return;
        }
        McaStructureLocations data = get(world);
        data.entries.add(new Entry(structureId, pos));
        data.markDirty();
    }

    @Nullable
    public static Entry findNearest(World world, BlockPos origin, double maxDistance) {
        if (world == null || origin == null) {
            return null;
        }
        McaStructureLocations data = get(world);
        Entry best = null;
        double bestDistanceSq = maxDistance * maxDistance;
        for (Entry entry : data.entries) {
            double distanceSq = entry.pos.distanceSq(origin);
            if (distanceSq <= bestDistanceSq) {
                bestDistanceSq = distanceSq;
                best = entry;
            }
        }
        return best;
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        entries.clear();
        if (nbt.hasKey("entries", 9)) {
            NBTTagList list = nbt.getTagList("entries", 10);
            for (int i = 0; i < list.tagCount(); i++) {
                NBTTagCompound tag = list.getCompoundTagAt(i);
                String id = tag.getString("id");
                BlockPos pos = new BlockPos(tag.getInteger("x"), tag.getInteger("y"), tag.getInteger("z"));
                if (!id.isEmpty()) {
                    entries.add(new Entry(id, pos));
                }
            }
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        NBTTagList list = new NBTTagList();
        for (Entry entry : entries) {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setString("id", entry.structureId);
            tag.setInteger("x", entry.pos.getX());
            tag.setInteger("y", entry.pos.getY());
            tag.setInteger("z", entry.pos.getZ());
            list.appendTag(tag);
        }
        nbt.setTag("entries", list);
        return nbt;
    }
}
