package mca.village;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;

/**
 * 建筑内部分割出的房间：记录所在楼层、范围与用途分类。
 */
public class Room {
    private final String type;
    private final int floor;
    private final int topFloor;
    private final BlockPos min;
    private final BlockPos max;

    public Room(String type, int floor, BlockPos min, BlockPos max) {
        this(type, floor, floor, min, max);
    }

    public Room(String type, int floor, int topFloor, BlockPos min, BlockPos max) {
        this.type = type == null ? "room" : type;
        this.floor = floor;
        this.topFloor = Math.max(floor, topFloor);
        this.min = min;
        this.max = max;
    }

    public static Room fromNbt(NBTTagCompound nbt) {
        int floor = nbt.getInteger("floor");
        return new Room(
                nbt.getString("type"),
                floor,
                nbt.hasKey("topFloor") ? nbt.getInteger("topFloor") : floor,
                new BlockPos(nbt.getInteger("minX"), nbt.getInteger("minY"), nbt.getInteger("minZ")),
                new BlockPos(nbt.getInteger("maxX"), nbt.getInteger("maxY"), nbt.getInteger("maxZ"))
        );
    }

    public NBTTagCompound writeToNbt() {
        NBTTagCompound nbt = new NBTTagCompound();
        nbt.setString("type", type);
        nbt.setInteger("floor", floor);
        nbt.setInteger("topFloor", topFloor);
        nbt.setInteger("minX", min.getX());
        nbt.setInteger("minY", min.getY());
        nbt.setInteger("minZ", min.getZ());
        nbt.setInteger("maxX", max.getX());
        nbt.setInteger("maxY", max.getY());
        nbt.setInteger("maxZ", max.getZ());
        return nbt;
    }

    public String getType() {
        return type;
    }

    public int getFloor() {
        return floor;
    }

    public int getTopFloor() {
        return topFloor;
    }

    public int getFloorCount() {
        return Math.max(1, topFloor - floor + 1);
    }

    public boolean isMultiFloor() {
        return topFloor > floor;
    }

    public BlockPos getMin() {
        return min;
    }

    public BlockPos getMax() {
        return max;
    }

    public boolean contains(BlockPos pos) {
        return pos.getX() >= min.getX() && pos.getX() <= max.getX()
                && pos.getY() >= min.getY() && pos.getY() <= max.getY()
                && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
    }

    public double distanceSqTo(BlockPos pos) {
        double cx = (min.getX() + max.getX()) * 0.5D;
        double cy = (min.getY() + max.getY()) * 0.5D;
        double cz = (min.getZ() + max.getZ()) * 0.5D;
        return pos.distanceSq(cx, cy, cz);
    }
}
