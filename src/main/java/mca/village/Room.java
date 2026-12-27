package mca.village;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 建筑内部划分出的完整房间模型：范围、用途、精确地板单元、天花板高度、
 * 楼梯/门/梯子连接体以及房间 POI 证据。
 */
public class Room {
    private final String type;
    private final int floor;
    private final int topFloor;
    private final BlockPos min;
    private final BlockPos max;
    private final List<Cell> cells;
    private final List<Connector> connectors;
    private final Map<String, Integer> poiCounts;
    private final Map<String, Integer> blockCounts;

    public static final class Cell {
        private final BlockPos feet;
        private final int ceilingY;

        public Cell(BlockPos feet, int ceilingY) {
            this.feet = feet.toImmutable();
            this.ceilingY = ceilingY;
        }

        public BlockPos getFeet() {
            return feet;
        }

        public int getCeilingY() {
            return ceilingY;
        }

        public int getHeight() {
            return Math.max(1, ceilingY - feet.getY());
        }
    }

    public static final class Connector {
        private final BlockPos pos;
        private final String type;

        public Connector(BlockPos pos, String type) {
            this.pos = pos.toImmutable();
            this.type = type == null ? "opening" : type;
        }

        public BlockPos getPos() {
            return pos;
        }

        public String getType() {
            return type;
        }
    }

    public Room(String type, int floor, BlockPos min, BlockPos max) {
        this(type, floor, floor, min, max, Collections.emptyList(), Collections.emptyList(),
                Collections.emptyMap(), Collections.emptyMap());
    }

    public Room(String type, int floor, int topFloor, BlockPos min, BlockPos max) {
        this(type, floor, topFloor, min, max, Collections.emptyList(), Collections.emptyList(),
                Collections.emptyMap(), Collections.emptyMap());
    }

    public Room(String type, int floor, int topFloor, BlockPos min, BlockPos max,
                List<Cell> cells, List<Connector> connectors,
                Map<String, Integer> poiCounts, Map<String, Integer> blockCounts) {
        this.type = type == null ? "room" : type;
        this.floor = floor;
        this.topFloor = Math.max(floor, topFloor);
        this.min = min;
        this.max = max;
        this.cells = cells == null ? new ArrayList<>() : new ArrayList<>(cells);
        this.connectors = connectors == null ? new ArrayList<>() : new ArrayList<>(connectors);
        this.poiCounts = new LinkedHashMap<>();
        if (poiCounts != null) {
            this.poiCounts.putAll(poiCounts);
        }
        this.blockCounts = new LinkedHashMap<>();
        if (blockCounts != null) {
            this.blockCounts.putAll(blockCounts);
        }
    }

    public static Room fromNbt(NBTTagCompound nbt) {
        int floor = nbt.getInteger("floor");
        List<Cell> cells = new ArrayList<>();
        if (nbt.hasKey("cellData")) {
            int[] data = nbt.getIntArray("cellData");
            for (int i = 0; i + 3 < data.length; i += 4) {
                cells.add(new Cell(new BlockPos(data[i], data[i + 1], data[i + 2]), data[i + 3]));
            }
        }
        List<Connector> connectors = new ArrayList<>();
        if (nbt.hasKey("connectorData", 9)) {
            NBTTagList connectorList = nbt.getTagList("connectorData", 10);
            for (int i = 0; i < connectorList.tagCount(); i++) {
                NBTTagCompound connectorTag = connectorList.getCompoundTagAt(i);
                connectors.add(new Connector(
                        new BlockPos(connectorTag.getInteger("x"), connectorTag.getInteger("y"), connectorTag.getInteger("z")),
                        connectorTag.getString("type")));
            }
        }
        Map<String, Integer> poiCounts = new LinkedHashMap<>();
        if (nbt.hasKey("poiCounts", 10)) {
            NBTTagCompound poiTag = nbt.getCompoundTag("poiCounts");
            for (String key : poiTag.getKeySet()) {
                poiCounts.put(key, poiTag.getInteger(key));
            }
        }
        Map<String, Integer> blockCounts = new LinkedHashMap<>();
        if (nbt.hasKey("blockCounts", 10)) {
            NBTTagCompound blockTag = nbt.getCompoundTag("blockCounts");
            for (String key : blockTag.getKeySet()) {
                blockCounts.put(key, blockTag.getInteger(key));
            }
        }
        return new Room(
                nbt.getString("type"),
                floor,
                nbt.hasKey("topFloor") ? nbt.getInteger("topFloor") : floor,
                new BlockPos(nbt.getInteger("minX"), nbt.getInteger("minY"), nbt.getInteger("minZ")),
                new BlockPos(nbt.getInteger("maxX"), nbt.getInteger("maxY"), nbt.getInteger("maxZ")),
                cells, connectors, poiCounts, blockCounts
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
        if (!cells.isEmpty()) {
            int[] cellData = new int[cells.size() * 4];
            for (int i = 0; i < cells.size(); i++) {
                Cell cell = cells.get(i);
                cellData[i * 4] = cell.feet.getX();
                cellData[i * 4 + 1] = cell.feet.getY();
                cellData[i * 4 + 2] = cell.feet.getZ();
                cellData[i * 4 + 3] = cell.ceilingY;
            }
            nbt.setIntArray("cellData", cellData);
        }
        if (!connectors.isEmpty()) {
            NBTTagList connectorList = new NBTTagList();
            for (Connector connector : connectors) {
                NBTTagCompound connectorTag = new NBTTagCompound();
                connectorTag.setInteger("x", connector.pos.getX());
                connectorTag.setInteger("y", connector.pos.getY());
                connectorTag.setInteger("z", connector.pos.getZ());
                connectorTag.setString("type", connector.type);
                connectorList.appendTag(connectorTag);
            }
            nbt.setTag("connectorData", connectorList);
        }
        if (!poiCounts.isEmpty()) {
            NBTTagCompound poiTag = new NBTTagCompound();
            for (Map.Entry<String, Integer> entry : poiCounts.entrySet()) {
                poiTag.setInteger(entry.getKey(), entry.getValue());
            }
            nbt.setTag("poiCounts", poiTag);
        }
        if (!blockCounts.isEmpty()) {
            NBTTagCompound blockTag = new NBTTagCompound();
            for (Map.Entry<String, Integer> entry : blockCounts.entrySet()) {
                blockTag.setInteger(entry.getKey(), entry.getValue());
            }
            nbt.setTag("blockCounts", blockTag);
        }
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

    public List<Cell> getCells() {
        return Collections.unmodifiableList(cells);
    }

    public List<Connector> getConnectors() {
        return Collections.unmodifiableList(connectors);
    }

    public Map<String, Integer> getPoiCounts() {
        return Collections.unmodifiableMap(poiCounts);
    }

    public Map<String, Integer> getBlockCounts() {
        return Collections.unmodifiableMap(blockCounts);
    }

    public int getCellArea() {
        return cells.size();
    }

    public int getMaxCeilingY() {
        int maxCeiling = max.getY();
        for (Cell cell : cells) {
            if (cell.ceilingY > maxCeiling) {
                maxCeiling = cell.ceilingY;
            }
        }
        return maxCeiling;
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
