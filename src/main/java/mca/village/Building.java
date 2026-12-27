package mca.village;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * One detected building inside a village.
 */
public class Building {
    private final int id;
    private String type;
    private boolean typeOverridden;
    private final BlockPos anchor;
    private final BlockPos min;
    private final BlockPos max;
    private int beds;
    private final List<Room> rooms;

    public Building(int id, String type, BlockPos anchor, BlockPos min, BlockPos max, int beds) {
        this(id, type, anchor, min, max, beds, Collections.emptyList());
    }

    public Building(int id, String type, BlockPos anchor, BlockPos min, BlockPos max, int beds, List<Room> rooms) {
        this.id = id;
        this.type = type;
        this.anchor = anchor;
        this.min = min;
        this.max = max;
        this.beds = beds;
        this.rooms = rooms == null ? Collections.emptyList() : new ArrayList<>(rooms);
    }

    public static Building fromNbt(NBTTagCompound nbt) {
        List<Room> rooms = new ArrayList<>();
        NBTTagList roomList = nbt.getTagList("rooms", 10);
        for (int i = 0; i < roomList.tagCount(); i++) {
            rooms.add(Room.fromNbt(roomList.getCompoundTagAt(i)));
        }
        Building building = new Building(
                nbt.getInteger("id"),
                nbt.getString("type"),
                new BlockPos(nbt.getInteger("anchorX"), nbt.getInteger("anchorY"), nbt.getInteger("anchorZ")),
                new BlockPos(nbt.getInteger("minX"), nbt.getInteger("minY"), nbt.getInteger("minZ")),
                new BlockPos(nbt.getInteger("maxX"), nbt.getInteger("maxY"), nbt.getInteger("maxZ")),
                nbt.getInteger("beds"),
                rooms
        );
        building.typeOverridden = nbt.getBoolean("typeOverridden");
        return building;
    }

    public NBTTagCompound writeToNbt() {
        NBTTagCompound nbt = new NBTTagCompound();
        nbt.setInteger("id", id);
        nbt.setString("type", type);
        nbt.setInteger("anchorX", anchor.getX());
        nbt.setInteger("anchorY", anchor.getY());
        nbt.setInteger("anchorZ", anchor.getZ());
        nbt.setInteger("minX", min.getX());
        nbt.setInteger("minY", min.getY());
        nbt.setInteger("minZ", min.getZ());
        nbt.setInteger("maxX", max.getX());
        nbt.setInteger("maxY", max.getY());
        nbt.setInteger("maxZ", max.getZ());
        nbt.setInteger("beds", beds);
        nbt.setBoolean("typeOverridden", typeOverridden);
        NBTTagList roomList = new NBTTagList();
        for (Room room : rooms) {
            roomList.appendTag(room.writeToNbt());
        }
        nbt.setTag("rooms", roomList);
        return nbt;
    }

    public int getId() {
        return id;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public boolean isTypeOverridden() {
        return typeOverridden;
    }

    public void setTypeOverridden(boolean typeOverridden) {
        this.typeOverridden = typeOverridden;
    }

    public BuildingType getTypeDefinition() {
        return BuildingTypes.getByName(type);
    }

    public BlockPos getAnchor() {
        return anchor;
    }

    public BlockPos getMin() {
        return min;
    }

    public BlockPos getMax() {
        return max;
    }

    public int getBeds() {
        return beds;
    }

    public void setBeds(int beds) {
        this.beds = Math.max(0, beds);
    }

    public void setRooms(List<Room> newRooms) {
        rooms.clear();
        if (newRooms != null) {
            rooms.addAll(newRooms);
        }
    }

    public boolean removeRoom(int index) {
        if (index < 0 || index >= rooms.size() || rooms.size() <= 1) {
            return false;
        }
        rooms.remove(index);
        return true;
    }

    public void addRoom(Room room) {
        if (room != null) {
            rooms.add(room);
        }
    }

    public boolean isHome() {
        return beds > 0 || "house".equals(type) || "big_house".equals(type) || "inn".equals(type);
    }

    public boolean contains(BlockPos pos) {
        return pos.getX() >= min.getX() && pos.getX() <= max.getX()
                && pos.getY() >= min.getY() && pos.getY() <= max.getY()
                && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
    }

    public double distanceSqTo(BlockPos pos) {
        return anchor.distanceSq(pos);
    }

    public List<Room> getRooms() {
        return Collections.unmodifiableList(rooms);
    }

    public List<Room> getRoomsOfType(String roomType) {
        List<Room> result = new ArrayList<>();
        for (Room room : rooms) {
            if (room.getType().equals(roomType)) {
                result.add(room);
            }
        }
        return result;
    }

    public boolean hasRoom(String roomType) {
        return !getRoomsOfType(roomType).isEmpty();
    }

    public int getFloorCount() {
        return getFloors().size();
    }

    public Map<Integer, List<Room>> getFloors() {
        Map<Integer, List<Room>> floors = new TreeMap<>();
        for (Room room : rooms) {
            floors.computeIfAbsent(room.getFloor(), key -> new ArrayList<>()).add(room);
        }
        return floors;
    }

    public Room findRoomAt(BlockPos pos) {
        for (Room room : rooms) {
            if (room.contains(pos)) {
                return room;
            }
        }
        return null;
    }
}
