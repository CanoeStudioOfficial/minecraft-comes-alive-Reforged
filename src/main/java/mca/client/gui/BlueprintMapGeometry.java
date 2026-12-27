package mca.client.gui;

import mca.village.Building;
import mca.village.BuildingType;
import mca.village.BuildingTypes;
import mca.village.Room;
import mca.village.Village;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * 从村庄快照计算蓝图地图所需的房间/建筑足迹、外壳、边界和图标几何。
 */
public final class BlueprintMapGeometry {
    public static final int ALL_FLOORS = -1;

    public static final class Footprint {
        public final Building building;
        public final Room room;
        public final BuildingType type;
        public final int floorOrdinal;
        public final Set<Long> cells = new HashSet<>();
        public int minX;
        public int minZ;
        public int maxX;
        public int maxZ;
        public int area;
        public final List<int[]> spans = new ArrayList<>();
        public final List<int[]> borderEdges = new ArrayList<>();
        public final Set<Long> cellsSet;

        public Footprint(Building building, Room room, BuildingType type, int floorOrdinal, Set<Long> cells) {
            this.building = building;
            this.room = room;
            this.type = type;
            this.floorOrdinal = floorOrdinal;
            this.cellsSet = cells;
            this.cells.addAll(cells);
        }
    }

    public static final class Structure {
        public final Building building;
        public final BuildingType type;
        public int minFloorOrdinal;
        public int maxFloorOrdinal;
        public final Map<Integer, Set<Long>> floorInterior = new HashMap<>();
        public final Map<Integer, Set<Long>> floorShell = new HashMap<>();
        public final Map<Integer, Set<Long>> floorOutline = new HashMap<>();
        public final Map<Integer, List<int[]>> floorSpans = new HashMap<>();
        public final Map<Integer, List<int[]>> floorShellSpans = new HashMap<>();
        public final List<int[]> borderEdges = new ArrayList<>();
        public int minX;
        public int minZ;
        public int maxX;
        public int maxZ;

        public Structure(Building building, BuildingType type, int minFloorOrdinal, int maxFloorOrdinal) {
            this.building = building;
            this.type = type;
            this.minFloorOrdinal = minFloorOrdinal;
            this.maxFloorOrdinal = maxFloorOrdinal;
        }

        public boolean hasFloor(int floorOrdinal) {
            return floorOrdinal == ALL_FLOORS
                    ? !floorInterior.isEmpty()
                    : floorInterior.containsKey(floorOrdinal);
        }

        public Set<Long> interiorOrCreate(int floorOrdinal) {
            Set<Long> set = floorInterior.get(floorOrdinal);
            if (set == null) {
                set = new HashSet<>();
                floorInterior.put(floorOrdinal, set);
            }
            return set;
        }

        public Set<Long> interiorAt(int floorOrdinal) {
            if (floorOrdinal == ALL_FLOORS) {
                Set<Long> all = new HashSet<>();
                for (Set<Long> set : floorInterior.values()) {
                    all.addAll(set);
                }
                return all;
            }
            Set<Long> set = floorInterior.get(floorOrdinal);
            return set == null ? Collections.<Long>emptySet() : set;
        }

        public Set<Long> outlineAt(int floorOrdinal) {
            if (floorOrdinal == ALL_FLOORS) {
                Set<Long> all = new HashSet<>();
                for (Set<Long> set : floorOutline.values()) {
                    all.addAll(set);
                }
                return all;
            }
            Set<Long> set = floorOutline.get(floorOrdinal);
            return set == null ? Collections.<Long>emptySet() : set;
        }
    }

    public static final class Icon {
        public final Building building;
        public final BuildingType type;
        public final int floorOrdinal;
        public final double x;
        public final double z;
        public final float scale;

        public Icon(Building building, BuildingType type, int floorOrdinal, double x, double z, float scale) {
            this.building = building;
            this.type = type;
            this.floorOrdinal = floorOrdinal;
            this.x = x;
            this.z = z;
            this.scale = scale;
        }
    }

    public static final class ConnectorMarker {
        public final Building building;
        public final Room room;
        public final Room.Connector connector;
        public final int floorOrdinal;

        public ConnectorMarker(Building building, Room room, Room.Connector connector, int floorOrdinal) {
            this.building = building;
            this.room = room;
            this.connector = connector;
            this.floorOrdinal = floorOrdinal;
        }
    }

    public final Village village;
    public final List<Footprint> footprints = new ArrayList<>();
    public final List<Structure> structures = new ArrayList<>();
    public final List<Icon> icons = new ArrayList<>();
    public final List<ConnectorMarker> connectors = new ArrayList<>();
    public final List<Integer> floorOrdinals = new ArrayList<>();
    public int minFloorY;
    public int minX;
    public int minZ;
    public int maxX;
    public int maxZ;

    private final Map<Integer, Map<Long, Footprint>> footprintIndex = new HashMap<>();
    private final Map<Long, List<Structure>> structureIndex = new HashMap<>();
    private final Map<Integer, Map<Long, Icon>> iconIndex = new HashMap<>();

    private BlueprintMapGeometry(Village village) {
        this.village = village;
    }

    public static BlueprintMapGeometry build(Village village) {
        BlueprintMapGeometry geometry = new BlueprintMapGeometry(village);
        if (village == null) {
            geometry.minX = -32;
            geometry.maxX = 32;
            geometry.minZ = -32;
            geometry.maxZ = 32;
            return geometry;
        }
        geometry.compute();
        return geometry;
    }

    private void compute() {
        int lowest = Integer.MAX_VALUE;
        for (Building building : village.getBuildings().values()) {
            for (Room room : building.getRooms()) {
                lowest = Math.min(lowest, room.getFloor());
                for (Room.Cell cell : room.getCells()) {
                    lowest = Math.min(lowest, cell.getFeet().getY());
                }
            }
            lowest = Math.min(lowest, building.getMin().getY());
        }
        if (lowest == Integer.MAX_VALUE) {
            lowest = village.getCenter().getY();
        }
        minFloorY = lowest;

        Set<Integer> floors = new TreeSet<>();
        int gMinX = Integer.MAX_VALUE;
        int gMinZ = Integer.MAX_VALUE;
        int gMaxX = Integer.MIN_VALUE;
        int gMaxZ = Integer.MIN_VALUE;

        for (Building building : village.getBuildings().values()) {
            BuildingType buildingType = building.getTypeDefinition();
            if (buildingType == null) {
                buildingType = BuildingTypes.getByName("building");
            }
            if (buildingType == null) {
                buildingType = BuildingTypes.getByName("house");
            }
            Structure structure = new Structure(building, buildingType, Integer.MAX_VALUE, Integer.MIN_VALUE);
            int structureMinX = Integer.MAX_VALUE;
            int structureMinZ = Integer.MAX_VALUE;
            int structureMaxX = Integer.MIN_VALUE;
            int structureMaxZ = Integer.MIN_VALUE;

            for (Room room : building.getRooms()) {
                BuildingType roomType = BuildingTypes.getByName(room.getType());
                if (roomType == null) {
                    roomType = buildingType;
                }
                Map<Integer, Set<Long>> roomCellsByFloor = new HashMap<>();
                for (Room.Cell cell : room.getCells()) {
                    int floorOrdinal = cell.getFeet().getY() - minFloorY;
                    Set<Long> cells = roomCellsByFloor.get(floorOrdinal);
                    if (cells == null) {
                        cells = new LinkedHashSet<>();
                        roomCellsByFloor.put(floorOrdinal, cells);
                    }
                    cells.add(pack(cell.getFeet().getX(), cell.getFeet().getZ()));
                }
                if (roomCellsByFloor.isEmpty()) {
                    int floorOrdinal = room.getFloor() - minFloorY;
                    Set<Long> cells = new LinkedHashSet<>();
                    for (int x = room.getMin().getX(); x <= room.getMax().getX(); x++) {
                        for (int z = room.getMin().getZ(); z <= room.getMax().getZ(); z++) {
                            cells.add(pack(x, z));
                        }
                    }
                    roomCellsByFloor.put(floorOrdinal, cells);
                }
                for (Map.Entry<Integer, Set<Long>> entry : roomCellsByFloor.entrySet()) {
                    int floorOrdinal = entry.getKey();
                    floors.add(floorOrdinal);
                    Footprint footprint = buildFootprint(building, room, roomType, floorOrdinal, entry.getValue());
                    footprints.add(footprint);
                    structure.interiorOrCreate(floorOrdinal).addAll(entry.getValue());
                    structure.minFloorOrdinal = Math.min(structure.minFloorOrdinal, floorOrdinal);
                    structure.maxFloorOrdinal = Math.max(structure.maxFloorOrdinal, floorOrdinal);
                    structureMinX = Math.min(structureMinX, footprint.minX);
                    structureMinZ = Math.min(structureMinZ, footprint.minZ);
                    structureMaxX = Math.max(structureMaxX, footprint.maxX);
                    structureMaxZ = Math.max(structureMaxZ, footprint.maxZ);
                    gMinX = Math.min(gMinX, footprint.minX);
                    gMinZ = Math.min(gMinZ, footprint.minZ);
                    gMaxX = Math.max(gMaxX, footprint.maxX);
                    gMaxZ = Math.max(gMaxZ, footprint.maxZ);
                }
                for (Room.Connector connector : room.getConnectors()) {
                    int floorOrdinal = connector.getPos().getY() - minFloorY;
                    // 连接体跟随所在房间地板层
                    if (floorOrdinal < structure.minFloorOrdinal || floorOrdinal > structure.maxFloorOrdinal) {
                        floorOrdinal = room.getFloor() - minFloorY;
                    }
                    connectors.add(new ConnectorMarker(building, room, connector, floorOrdinal));
                }
            }

            if (structure.minFloorOrdinal == Integer.MAX_VALUE) {
                structure.minFloorOrdinal = 0;
                structure.maxFloorOrdinal = 0;
            }
            if (structureMinX == Integer.MAX_VALUE) {
                structureMinX = building.getMin().getX();
                structureMinZ = building.getMin().getZ();
                structureMaxX = building.getMax().getX();
                structureMaxZ = building.getMax().getZ();
                structure.interiorOrCreate(0).addAll(rectangle(structureMinX, structureMinZ, structureMaxX, structureMaxZ));
                structure.minFloorOrdinal = building.getMin().getY() - minFloorY;
                structure.maxFloorOrdinal = structure.minFloorOrdinal;
                gMinX = Math.min(gMinX, structureMinX);
                gMinZ = Math.min(gMinZ, structureMinZ);
                gMaxX = Math.max(gMaxX, structureMaxX);
                gMaxZ = Math.max(gMaxZ, structureMaxZ);
                floors.add(structure.minFloorOrdinal);
            }
            structure.minX = structureMinX;
            structure.minZ = structureMinZ;
            structure.maxX = structureMaxX;
            structure.maxZ = structureMaxZ;
            finalizeStructure(structure);
            structures.add(structure);

            int iconFloor = Math.max(structure.minFloorOrdinal,
                    Math.min(structure.maxFloorOrdinal, building.getAnchor().getY() - minFloorY));
            Set<Long> interior = structure.interiorAt(iconFloor);
            if (interior.isEmpty()) {
                iconFloor = structure.minFloorOrdinal;
                interior = structure.interiorAt(iconFloor);
            }
            double centerX = 0;
            double centerZ = 0;
            int count = 0;
            for (Long packed : interior) {
                centerX += unpackX(packed) + 0.5D;
                centerZ += unpackZ(packed) + 0.5D;
                count++;
            }
            if (count > 0) {
                centerX /= count;
                centerZ /= count;
                float scale = (float) Math.max(0.9D, Math.min(1.35D, 0.9D + Math.sqrt(count) * 0.04D));
                Icon icon = new Icon(building, buildingType, iconFloor, centerX, centerZ, scale);
                icons.add(icon);
                Map<Long, Icon> floorIcons = iconIndex.get(iconFloor);
                if (floorIcons == null) {
                    floorIcons = new HashMap<>();
                    iconIndex.put(iconFloor, floorIcons);
                }
                floorIcons.put(pack((int) Math.floor(centerX), (int) Math.floor(centerZ)), icon);
            }
            for (Map.Entry<Integer, Set<Long>> entry : structure.floorInterior.entrySet()) {
                for (Long cell : entry.getValue()) {
                    List<Structure> list = structureIndex.get(cell);
                    if (list == null) {
                        list = new ArrayList<>();
                        structureIndex.put(cell, list);
                    }
                    if (!list.contains(structure)) {
                        list.add(structure);
                    }
                }
            }
        }

        floorOrdinals.addAll(floors);
        if (floorOrdinals.isEmpty()) {
            floorOrdinals.add(0);
        }
        if (gMinX == Integer.MAX_VALUE) {
            BlockPos center = village.getCenter();
            int radius = Math.max(24, village.getRadius());
            gMinX = center.getX() - radius;
            gMaxX = center.getX() + radius;
            gMinZ = center.getZ() - radius;
            gMaxZ = center.getZ() + radius;
        }
        int padding = 6;
        minX = gMinX - padding;
        minZ = gMinZ - padding;
        maxX = gMaxX + padding;
        maxZ = gMaxZ + padding;
    }

    private Footprint buildFootprint(Building building, Room room, BuildingType type, int floorOrdinal,
                                     Set<Long> cells) {
        Footprint footprint = new Footprint(building, room, type, floorOrdinal, cells);
        int minX = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (Long packed : cells) {
            int x = unpackX(packed);
            int z = unpackZ(packed);
            minX = Math.min(minX, x);
            minZ = Math.min(minZ, z);
            maxX = Math.max(maxX, x);
            maxZ = Math.max(maxZ, z);
        }
        footprint.minX = minX;
        footprint.minZ = minZ;
        footprint.maxX = maxX;
        footprint.maxZ = maxZ;
        footprint.area = cells.size();
        footprint.spans.addAll(buildSpans(cells));
        footprint.borderEdges.addAll(buildBorderEdges(cells));
        Map<Long, Footprint> floorIndex = footprintIndex.get(floorOrdinal);
        if (floorIndex == null) {
            floorIndex = new HashMap<>();
            footprintIndex.put(floorOrdinal, floorIndex);
        }
        for (Long packed : cells) {
            floorIndex.put(packed, footprint);
        }
        return footprint;
    }

    private void finalizeStructure(Structure structure) {
        for (Map.Entry<Integer, Set<Long>> entry : structure.floorInterior.entrySet()) {
            int floorOrdinal = entry.getKey();
            Set<Long> interior = entry.getValue();
            Set<Long> outline = expand(interior);
            Set<Long> shell = new LinkedHashSet<>(outline);
            shell.removeAll(interior);
            structure.floorOutline.put(floorOrdinal, outline);
            structure.floorShell.put(floorOrdinal, shell);
            structure.floorSpans.put(floorOrdinal, buildSpans(interior));
            structure.floorShellSpans.put(floorOrdinal, buildSpans(shell));
            List<int[]> edges = buildBorderEdges(outline);
            structure.borderEdges.addAll(edges);
        }
    }

    public Footprint footprintAt(int floorOrdinal, int x, int z) {
        Map<Long, Footprint> index = footprintIndex.get(floorOrdinal);
        if (index == null) {
            return null;
        }
        return index.get(pack(x, z));
    }

    public Footprint footprintAtAnyFloor(int x, int z) {
        for (Map<Long, Footprint> index : footprintIndex.values()) {
            Footprint footprint = index.get(pack(x, z));
            if (footprint != null) {
                return footprint;
            }
        }
        return null;
    }

    public Structure structureAt(int floorOrdinal, int x, int z) {
        long key = pack(x, z);
        List<Structure> candidates = structureIndex.get(key);
        if (candidates == null || candidates.isEmpty()) {
            return null;
        }
        if (floorOrdinal != ALL_FLOORS) {
            for (Structure structure : candidates) {
                if (structure.interiorAt(floorOrdinal).contains(key)) {
                    return structure;
                }
                if (structure.outlineAt(floorOrdinal).contains(key)) {
                    return structure;
                }
            }
        }
        return candidates.get(0);
    }

    public Icon iconAt(int floorOrdinal, int x, int z) {
        Map<Long, Icon> index = iconIndex.get(floorOrdinal);
        if (index == null) {
            return null;
        }
        return index.get(pack(x, z));
    }

    public Icon iconNear(double worldX, double worldZ, int floorOrdinal) {
        Icon best = null;
        double bestDistance = 1.0D;
        for (Icon icon : icons) {
            if (floorOrdinal != ALL_FLOORS && icon.floorOrdinal != floorOrdinal) {
                continue;
            }
            double dx = icon.x - worldX;
            double dz = icon.z - worldZ;
            double distance = Math.sqrt(dx * dx + dz * dz);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = icon;
            }
        }
        return best;
    }

    public int minFloorOrdinal() {
        return floorOrdinals.isEmpty() ? 0 : floorOrdinals.get(0);
    }

    public int maxFloorOrdinal() {
        return floorOrdinals.isEmpty() ? 0 : floorOrdinals.get(floorOrdinals.size() - 1);
    }

    public int width() {
        return maxX - minX + 1;
    }

    public int depth() {
        return maxZ - minZ + 1;
    }

    public int span() {
        return Math.max(width(), depth());
    }

    public static long pack(int x, int z) {
        return ((long) x << 32) | (z & 0xFFFFFFFFL);
    }

    public static int unpackX(long packed) {
        return (int) (packed >> 32);
    }

    public static int unpackZ(long packed) {
        return (int) packed;
    }

    private static Set<Long> expand(Set<Long> cells) {
        Set<Long> result = new LinkedHashSet<>();
        for (Long packed : cells) {
            int x = unpackX(packed);
            int z = unpackZ(packed);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    result.add(pack(x + dx, z + dz));
                }
            }
        }
        return result;
    }

    private static Set<Long> rectangle(int minX, int minZ, int maxX, int maxZ) {
        Set<Long> cells = new LinkedHashSet<>();
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                cells.add(pack(x, z));
            }
        }
        return cells;
    }

    private static List<int[]> buildSpans(Set<Long> cells) {
        List<int[]> spans = new ArrayList<>();
        Map<Integer, List<Integer>> rows = new HashMap<>();
        for (Long packed : cells) {
            int x = unpackX(packed);
            int z = unpackZ(packed);
            List<Integer> row = rows.get(z);
            if (row == null) {
                row = new ArrayList<>();
                rows.put(z, row);
            }
            row.add(x);
        }
        for (Map.Entry<Integer, List<Integer>> entry : rows.entrySet()) {
            List<Integer> xs = entry.getValue();
            Collections.sort(xs);
            int start = xs.get(0);
            int prev = start;
            for (int i = 1; i < xs.size(); i++) {
                int x = xs.get(i);
                if (x == prev + 1) {
                    prev = x;
                } else {
                    spans.add(new int[]{start, entry.getKey(), prev + 1, entry.getKey() + 1});
                    start = x;
                    prev = x;
                }
            }
            spans.add(new int[]{start, entry.getKey(), prev + 1, entry.getKey() + 1});
        }
        return spans;
    }

    private static List<int[]> buildBorderEdges(Set<Long> cells) {
        List<int[]> edges = new ArrayList<>();
        for (Long packed : cells) {
            int x = unpackX(packed);
            int z = unpackZ(packed);
            if (!cells.contains(pack(x, z - 1))) {
                edges.add(new int[]{x, z, x + 1, z});
            }
            if (!cells.contains(pack(x, z + 1))) {
                edges.add(new int[]{x, z + 1, x + 1, z + 1});
            }
            if (!cells.contains(pack(x - 1, z))) {
                edges.add(new int[]{x, z, x, z + 1});
            }
            if (!cells.contains(pack(x + 1, z))) {
                edges.add(new int[]{x + 1, z, x + 1, z + 1});
            }
        }
        return edges;
    }
}
