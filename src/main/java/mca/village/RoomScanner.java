package mca.village;

import net.minecraft.block.Block;
import net.minecraft.block.BlockBed;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 完整版房间扫描模型（对应 26.2 SelectedFloorScanner / RoomPartitioner / RoomPoiEvidence / RoomTypeResolver 的 1.12.2 适配）：
 * 1. 室外泛洪求真实封闭室内空间，支持无门/开放建筑回退；
 * 2. 逐列计算地板支撑与真实天花板高度，生成精确 Floor Cell；
 * 3. 门、开放门洞、楼梯、梯子/藤蔓作为房间边界连接体；
 * 4. 同一结构层内按边界分割房间，支持错层平台合并与跨层楼梯井/梯子井；
 * 5. 扫描房间与邻接墙/地板/天花板的 POI 并归属到唯一房间；
 * 6. 基于完整 POI 继承解析建筑类型。
 */
public final class RoomScanner {
    private static final int MAX_SCAN_VOLUME = 180000;
    private static final int MAX_SURFACE_CELLS = 6000;
    private static final int MAX_ROOMS = 80;
    private static final int MIN_HEADROOM = 2;
    private static final int[] DX = {1, -1, 0, 0};
    private static final int[] DZ = {0, 0, 1, -1};

    private RoomScanner() {
    }

    public static final class ScanResult {
        private final List<Room> rooms;
        private final int floorCount;
        private final boolean enclosed;
        private final int surfaceCells;

        public ScanResult(List<Room> rooms, int floorCount, boolean enclosed, int surfaceCells) {
            this.rooms = rooms;
            this.floorCount = floorCount;
            this.enclosed = enclosed;
            this.surfaceCells = surfaceCells;
        }

        public List<Room> getRooms() {
            return rooms;
        }

        public int getFloorCount() {
            return floorCount;
        }

        public boolean isEnclosed() {
            return enclosed;
        }

        public int getSurfaceCells() {
            return surfaceCells;
        }
    }

    public static List<Room> scan(World world, BlockPos min, BlockPos max, BlockPos anchor) {
        return scanDetailed(world, min, max, anchor).getRooms();
    }

    public static ScanResult scanDetailed(World world, BlockPos min, BlockPos max, BlockPos anchor) {
        int minX = Math.min(min.getX(), max.getX());
        int maxX = Math.max(min.getX(), max.getX());
        int minY = Math.max(1, Math.min(min.getY(), max.getY()));
        int maxY = Math.min(254, Math.max(min.getY(), max.getY()));
        int minZ = Math.min(min.getZ(), max.getZ());
        int maxZ = Math.max(min.getZ(), max.getZ());

        if (maxX - minX + 1 < 3 || maxZ - minZ + 1 < 3 || maxY < minY) {
            return fallbackRectangle(anchor, min, max);
        }

        Map<Long, SurfaceCell> cells = collectEnclosedSurfaceCells(world, minX, minY, minZ, maxX, maxY, maxZ);
        boolean enclosed = cells.size() >= 2;
        if (!enclosed) {
            cells = collectOpenSurfaceCells(world, minX, minY, minZ, maxX, maxY, maxZ);
        }
        if (cells.size() < 2) {
            return fallbackRectangle(anchor, min, max);
        }

        List<Room> rooms = partitionAndBuild(world, cells, minX, minY, minZ, maxX, maxY, maxZ);
        if (rooms.isEmpty()) {
            return fallbackRectangle(anchor, min, max);
        }
        int floorCount = 0;
        Set<Integer> floors = new HashSet<>();
        for (Room room : rooms) {
            floors.add(room.getFloor());
        }
        floorCount = floors.size();
        return new ScanResult(rooms, floorCount, enclosed, cells.size());
    }

    private static ScanResult fallbackRectangle(BlockPos anchor, BlockPos min, BlockPos max) {
        List<Room> rooms = new ArrayList<>();
        rooms.add(new Room("room", anchor.getY(), min, max));
        return new ScanResult(rooms, 1, false, 0);
    }

    private static final class SurfaceCell {
        private final BlockPos feet;
        private final int ceilingY;
        private String boundary;
        private int floorId = -1;
        private int roomId = -1;

        private SurfaceCell(BlockPos feet, int ceilingY) {
            this.feet = feet;
            this.ceilingY = ceilingY;
        }
    }

    private static Map<Long, SurfaceCell> collectEnclosedSurfaceCells(World world, int minX, int minY, int minZ,
                                                                      int maxX, int maxY, int maxZ) {
        int padXZ = 2;
        int bx0 = minX - padXZ;
        int bx1 = maxX + padXZ;
        int bz0 = minZ - padXZ;
        int bz1 = maxZ + padXZ;
        int by0 = Math.max(0, minY - 1);
        int by1 = Math.min(world.getHeight() - 1, maxY + 2);
        int sx = bx1 - bx0 + 1;
        int sy = by1 - by0 + 1;
        int sz = bz1 - bz0 + 1;
        long volume = (long) sx * sy * sz;
        if (volume > MAX_SCAN_VOLUME) {
            return new LinkedHashMap<>();
        }

        boolean[] passExt = new boolean[(int) volume];
        boolean[] passInt = new boolean[(int) volume];
        for (int x = bx0; x <= bx1; x++) {
            for (int z = bz0; z <= bz1; z++) {
                for (int y = by0; y <= by1; y++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    IBlockState state = world.getBlockState(pos);
                    int idx = index(x - bx0, z - bz0, y - by0, sy, sz);
                    boolean ext = isExteriorPassable(state);
                    if (ext && x >= minX && x <= maxX && z >= minZ && z <= maxZ && y >= minY && y <= maxY
                            && isOpenDoorwayBarrier(world, pos)) {
                        ext = false;
                    }
                    passExt[idx] = ext;
                    passInt[idx] = isInteriorPassable(state);
                }
            }
        }

        boolean[] outside = new boolean[(int) volume];
        int[] queue = new int[(int) volume];
        int head = 0;
        int tail = 0;
        for (int x = 0; x < sx; x++) {
            for (int z = 0; z < sz; z++) {
                for (int y = 0; y < sy; y++) {
                    if (x != 0 && x != sx - 1 && z != 0 && z != sz - 1 && y != 0 && y != sy - 1) {
                        continue;
                    }
                    int idx = index(x, z, y, sy, sz);
                    if (passExt[idx] && !outside[idx]) {
                        outside[idx] = true;
                        queue[tail++] = idx;
                    }
                }
            }
        }
        while (head < tail) {
            int idx = queue[head++];
            int localY = idx % sy;
            int rest = idx / sy;
            int localZ = rest % sz;
            int localX = rest / sz;
            for (int dir = 0; dir < 4; dir++) {
                int nx = localX + DX[dir];
                int nz = localZ + DZ[dir];
                if (nx < 0 || nx >= sx || nz < 0 || nz >= sz) {
                    continue;
                }
                int nidx = index(nx, nz, localY, sy, sz);
                if (passExt[nidx] && !outside[nidx]) {
                    outside[nidx] = true;
                    queue[tail++] = nidx;
                }
            }
            if (localY > 0) {
                int nidx = index(localX, localZ, localY - 1, sy, sz);
                if (passExt[nidx] && !outside[nidx]) {
                    outside[nidx] = true;
                    queue[tail++] = nidx;
                }
            }
            if (localY < sy - 1) {
                int nidx = index(localX, localZ, localY + 1, sy, sz);
                if (passExt[nidx] && !outside[nidx]) {
                    outside[nidx] = true;
                    queue[tail++] = nidx;
                }
            }
        }

        Map<Long, SurfaceCell> cells = new LinkedHashMap<>();
        for (int x = minX; x <= maxX && cells.size() < MAX_SURFACE_CELLS; x++) {
            for (int z = minZ; z <= maxZ && cells.size() < MAX_SURFACE_CELLS; z++) {
                for (int y = Math.max(1, minY); y <= maxY && cells.size() < MAX_SURFACE_CELLS; y++) {
                    if (!isInteriorCell(passInt, outside, x - bx0, z - bz0, y - by0, sy, sz)) {
                        continue;
                    }
                    if (y + 1 > by1 || !isInteriorCell(passInt, outside, x - bx0, z - bz0, y + 1 - by0, sy, sz)) {
                        continue;
                    }
                    BlockPos feet = new BlockPos(x, y, z);
                    IBlockState below = world.getBlockState(feet.down());
                    if (!isFloorSupport(below)) {
                        continue;
                    }
                    int ceilingY = findCeilingY(world, feet, by1);
                    if (ceilingY - y < MIN_HEADROOM) {
                        continue;
                    }
                    cells.put(pack(x, y, z), new SurfaceCell(feet, ceilingY));
                }
            }
        }
        return cells;
    }

    private static Map<Long, SurfaceCell> collectOpenSurfaceCells(World world, int minX, int minY, int minZ,
                                                                 int maxX, int maxY, int maxZ) {
        Map<Long, SurfaceCell> cells = new LinkedHashMap<>();
        int area = (maxX - minX + 1) * (maxZ - minZ + 1);
        int required = Math.max(4, area / 8);
        for (int y = Math.max(1, minY); y <= maxY && cells.size() < MAX_SURFACE_CELLS; y++) {
            List<BlockPos> levelCells = new ArrayList<>();
            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockPos feet = new BlockPos(x, y, z);
                    IBlockState stateFeet = world.getBlockState(feet);
                    IBlockState stateHead = world.getBlockState(feet.up());
                    if (!isInteriorPassable(stateFeet) || !isInteriorPassable(stateHead)) {
                        continue;
                    }
                    if (!isFloorSupport(world.getBlockState(feet.down()))) {
                        continue;
                    }
                    levelCells.add(feet);
                }
            }
            if (levelCells.size() < required) {
                continue;
            }
            for (BlockPos feet : levelCells) {
                if (cells.size() >= MAX_SURFACE_CELLS) {
                    break;
                }
                int ceilingY = findCeilingY(world, feet, Math.min(255, maxY + 3));
                if (ceilingY - feet.getY() < MIN_HEADROOM) {
                    ceilingY = Math.min(255, feet.getY() + 4);
                }
                cells.put(pack(feet.getX(), feet.getY(), feet.getZ()), new SurfaceCell(feet, ceilingY));
            }
        }
        return cells;
    }

    private static int findCeilingY(World world, BlockPos feet, int maxSearchY) {
        for (int y = feet.getY() + 1; y <= maxSearchY + 1; y++) {
            BlockPos pos = new BlockPos(feet.getX(), y, feet.getZ());
            if (y > 255) {
                return 256;
            }
            IBlockState state = world.getBlockState(pos);
            if (!isInteriorPassable(state)) {
                return y;
            }
        }
        return Math.min(256, maxSearchY + 2);
    }

    private static boolean isInteriorCell(boolean[] passInt, boolean[] outside, int lx, int lz, int ly, int sy, int sz) {
        if (lx < 0 || lz < 0 || ly < 0) {
            return false;
        }
        int idx = index(lx, lz, ly, sy, sz);
        return idx >= 0 && idx < passInt.length && passInt[idx] && !outside[idx];
    }

    private static int index(int lx, int lz, int ly, int sy, int sz) {
        return ((lx * sz) + lz) * sy + ly;
    }

    private static boolean isExteriorPassable(IBlockState state) {
        if (isLiquid(state)) {
            return false;
        }
        Block block = state.getBlock();
        if (block == Blocks.AIR) {
            return true;
        }
        if (isDoorLike(block)) {
            return false;
        }
        if (isLadderLike(block)) {
            return true;
        }
        return state.getMaterial() != null && !state.getMaterial().blocksMovement();
    }

    private static boolean isInteriorPassable(IBlockState state) {
        if (isLiquid(state)) {
            return false;
        }
        Block block = state.getBlock();
        if (block == Blocks.AIR) {
            return true;
        }
        if (isDoorLike(block) || isLadderLike(block)) {
            return true;
        }
        return state.getMaterial() != null && !state.getMaterial().blocksMovement();
    }

    private static boolean isLiquid(IBlockState state) {
        return state != null && state.getMaterial() != null && state.getMaterial().isLiquid();
    }

    private static boolean isDoorLike(Block block) {
        if (block == null) {
            return false;
        }
        if (block instanceof BlockDoor || block instanceof BlockFenceGate) {
            return true;
        }
        String name = registryPath(block);
        return name.contains("door") || name.contains("gate") || name.contains("trapdoor");
    }

    private static boolean isLadderLike(Block block) {
        String name = registryPath(block);
        return block == Blocks.LADDER || block == Blocks.VINE || name.contains("ladder") || name.contains("vine")
                || name.contains("scaffolding");
    }

    private static boolean isStairLike(Block block) {
        if (block == null) {
            return false;
        }
        return block instanceof BlockStairs || registryPath(block).contains("stairs");
    }

    private static boolean isFloorSupport(IBlockState state) {
        if (state == null || state.getBlock() == Blocks.AIR || isLiquid(state)) {
            return false;
        }
        Block block = state.getBlock();
        if (block instanceof BlockBed) {
            return false;
        }
        return block.isFullCube(state) || block.isTopSolid(state)
                || block instanceof BlockStairs || registryPath(block).contains("slab")
                || registryPath(block).contains("carpet") || registryPath(block).contains("path")
                || registryPath(block).contains("planks");
    }

    /**
     * 无门板的 2 格高门洞也会阻挡室外泛洪，避免开放式入口导致整栋建筑被判为室外。
     */
    private static boolean isOpenDoorwayBarrier(World world, BlockPos feet) {
        IBlockState stateFeet = world.getBlockState(feet);
        IBlockState stateHead = world.getBlockState(feet.up());
        if (!isInteriorPassable(stateFeet) || !isInteriorPassable(stateHead)) {
            return false;
        }
        if (isDoorLike(stateFeet.getBlock()) || isLadderLike(stateFeet.getBlock())) {
            return false;
        }
        if (!isFloorSupport(world.getBlockState(feet.down()))) {
            return false;
        }
        BlockPos head = feet.up();
        // 沿 X 通行、Z 两侧有实心门框
        boolean xOpening = isSolidSide(world, feet.add(0, 0, 1)) && isSolidSide(world, feet.add(0, 0, -1))
                && isSolidSide(world, head.add(0, 0, 1)) && isSolidSide(world, head.add(0, 0, -1));
        // 沿 Z 通行、X 两侧有实心门框
        boolean zOpening = isSolidSide(world, feet.add(1, 0, 0)) && isSolidSide(world, feet.add(-1, 0, 0))
                && isSolidSide(world, head.add(1, 0, 0)) && isSolidSide(world, head.add(-1, 0, 0));
        return xOpening || zOpening;
    }

    private static boolean isSolidSide(World world, BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        if (block == Blocks.AIR || isLiquid(state) || isDoorLike(block) || isLadderLike(block)) {
            return false;
        }
        return block.isFullCube(state) || block.isTopSolid(state) || block.isOpaqueCube(state);
    }

    private static List<Room> partitionAndBuild(World world, Map<Long, SurfaceCell> cellMap,
                                                int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        List<SurfaceCell> cellList = new ArrayList<>(cellMap.values());
        markConnectors(world, cellMap, cellList, minX, minY, minZ, maxX, maxY, maxZ);

        // 1. 同高度连通分量，并合并相邻高度的错层平台（如台阶/半砖平台）
        Map<SurfaceCell, Integer> cellIndices = new java.util.IdentityHashMap<>();
        for (int i = 0; i < cellList.size(); i++) {
            cellIndices.put(cellList.get(i), i);
        }
        int[] flatGroup = new int[cellList.size()];
        java.util.Arrays.fill(flatGroup, -1);
        List<List<Integer>> flatComponents = new ArrayList<>();
        for (int i = 0; i < cellList.size(); i++) {
            if (flatGroup[i] >= 0) {
                continue;
            }
            int groupId = flatComponents.size();
            List<Integer> component = new ArrayList<>();
            ArrayDeque<Integer> queue = new ArrayDeque<>();
            queue.add(i);
            flatGroup[i] = groupId;
            while (!queue.isEmpty()) {
                int currentIndex = queue.poll();
                component.add(currentIndex);
                SurfaceCell current = cellList.get(currentIndex);
                for (int dir = 0; dir < 4; dir++) {
                    long neighborKey = pack(current.feet.getX() + DX[dir], current.feet.getY(), current.feet.getZ() + DZ[dir]);
                    SurfaceCell neighbor = cellMap.get(neighborKey);
                    if (neighbor == null) {
                        continue;
                    }
                    Integer neighborIndex = cellIndices.get(neighbor);
                    if (neighborIndex != null && flatGroup[neighborIndex] < 0) {
                        flatGroup[neighborIndex] = groupId;
                        queue.add(neighborIndex);
                    }
                }
            }
            flatComponents.add(component);
        }
        int[] parent = new int[flatComponents.size()];
        for (int i = 0; i < parent.length; i++) {
            parent[i] = i;
        }
        for (int i = 0; i < flatComponents.size(); i++) {
            int anchorI = anchorYOf(cellList, flatComponents.get(i));
            for (int j = i + 1; j < flatComponents.size(); j++) {
                int anchorJ = anchorYOf(cellList, flatComponents.get(j));
                if (Math.abs(anchorI - anchorJ) > 1) {
                    continue;
                }
                if (footprintsTouch(cellList, flatComponents.get(i), flatComponents.get(j))) {
                    union(parent, i, j);
                }
            }
        }
        Map<Integer, List<Integer>> floorMap = new LinkedHashMap<>();
        for (int i = 0; i < cellList.size(); i++) {
            int root = find(parent, flatGroup[i]);
            List<Integer> floorCells = floorMap.get(root);
            if (floorCells == null) {
                floorCells = new ArrayList<>();
                floorMap.put(root, floorCells);
            }
            floorCells.add(i);
        }
        List<FloorGroup> floors = new ArrayList<>();
        for (List<Integer> floorCells : floorMap.values()) {
            FloorGroup group = new FloorGroup(floorCells, anchorYOf(cellList, floorCells), cellList);
            floors.add(group);
        }
        Collections.sort(floors, new Comparator<FloorGroup>() {
            @Override
            public int compare(FloorGroup a, FloorGroup b) {
                if (a.anchorY != b.anchorY) return Integer.compare(a.anchorY, b.anchorY);
                return Integer.compare(a.minX, b.minX);
            }
        });
        for (int i = 0; i < floors.size(); i++) {
            floors.get(i).index = i;
            for (int cellIndex : floors.get(i).cells) {
                cellList.get(cellIndex).floorId = i;
            }
        }

        List<RawRoom> rawRooms = new ArrayList<>();
        int[] roomOfCell = new int[cellList.size()];
        java.util.Arrays.fill(roomOfCell, -1);

        // 2. 每个结构层按边界（门/门洞/楼梯/梯子）分割房间
        for (FloorGroup floor : floors) {
            Map<Long, Integer> columnIndex = new HashMap<>();
            for (int cellIndex : floor.cells) {
                SurfaceCell cell = cellList.get(cellIndex);
                columnIndex.put(pack(cell.feet.getX(), 0, cell.feet.getZ()), cellIndex);
            }
            for (int cellIndex : floor.cells) {
                SurfaceCell cell = cellList.get(cellIndex);
                if (cell.boundary != null || roomOfCell[cellIndex] >= 0) {
                    continue;
                }
                int rawIndex = rawRooms.size();
                RawRoom raw = new RawRoom();
                ArrayDeque<Integer> queue = new ArrayDeque<>();
                queue.add(cellIndex);
                roomOfCell[cellIndex] = rawIndex;
                while (!queue.isEmpty()) {
                    int current = queue.poll();
                    raw.cells.add(current);
                    SurfaceCell currentCell = cellList.get(current);
                    for (int dir = 0; dir < 4; dir++) {
                        int nx = currentCell.feet.getX() + DX[dir];
                        int nz = currentCell.feet.getZ() + DZ[dir];
                        for (int ny = currentCell.feet.getY() - 1; ny <= currentCell.feet.getY() + 1; ny++) {
                            Integer neighborIndex = columnIndex.get(pack(nx, 0, nz));
                            if (neighborIndex == null) {
                                continue;
                            }
                            SurfaceCell neighbor = cellList.get(neighborIndex);
                            if (neighbor.floorId != floor.index || neighbor.feet.getY() != ny
                                    || neighbor.boundary != null || roomOfCell[neighborIndex] >= 0) {
                                continue;
                            }
                            if (Math.abs(neighbor.feet.getY() - currentCell.feet.getY()) > 1) {
                                continue;
                            }
                            roomOfCell[neighborIndex] = rawIndex;
                            queue.add(neighborIndex);
                        }
                    }
                }
                if (!raw.cells.isEmpty()) {
                    rawRooms.add(raw);
                }
            }
            // 边界单元归属：有相邻房间则作为房间连接体，否则形成楼梯井/走廊房间
            List<Integer> orphanBoundary = new ArrayList<>();
            for (int cellIndex : floor.cells) {
                SurfaceCell boundaryCell = cellList.get(cellIndex);
                if (boundaryCell.boundary == null) {
                    continue;
                }
                Set<Integer> neighbors = new LinkedHashSet<>();
                for (int dir = 0; dir < 4; dir++) {
                    for (int ny = boundaryCell.feet.getY() - 1; ny <= boundaryCell.feet.getY() + 1; ny++) {
                        Integer neighborIndex = columnIndex.get(pack(boundaryCell.feet.getX() + DX[dir], 0, boundaryCell.feet.getZ() + DZ[dir]));
                        if (neighborIndex == null) {
                            continue;
                        }
                        SurfaceCell neighbor = cellList.get(neighborIndex);
                        if (neighbor.floorId == floor.index && neighbor.boundary == null
                                && neighbor.feet.getY() == ny && Math.abs(ny - boundaryCell.feet.getY()) <= 1
                                && roomOfCell[neighborIndex] >= 0) {
                            neighbors.add(roomOfCell[neighborIndex]);
                        }
                    }
                }
                if (!neighbors.isEmpty()) {
                    for (int rawIndex : neighbors) {
                        if (rawIndex < rawRooms.size()) {
                            rawRooms.get(rawIndex).connectors.add(new Room.Connector(boundaryCell.feet, boundaryCell.boundary));
                        }
                    }
                } else {
                    orphanBoundary.add(cellIndex);
                }
            }
            // 孤立边界单元按连通性组成楼梯井/走廊
            for (int cellIndex : orphanBoundary) {
                SurfaceCell start = cellList.get(cellIndex);
                if (start.roomId >= 0) {
                    continue;
                }
                int rawIndex = rawRooms.size();
                RawRoom raw = new RawRoom();
                raw.circulation = true;
                ArrayDeque<Integer> queue = new ArrayDeque<>();
                queue.add(cellIndex);
                start.roomId = rawIndex;
                while (!queue.isEmpty()) {
                    int current = queue.poll();
                    raw.cells.add(current);
                    SurfaceCell currentCell = cellList.get(current);
                    raw.connectors.add(new Room.Connector(currentCell.feet, currentCell.boundary));
                    for (int dir = 0; dir < 4; dir++) {
                        Integer neighborIndex = columnIndex.get(pack(currentCell.feet.getX() + DX[dir], 0, currentCell.feet.getZ() + DZ[dir]));
                        if (neighborIndex == null) {
                            continue;
                        }
                        SurfaceCell neighbor = cellList.get(neighborIndex);
                        if (neighbor.floorId == floor.index && neighbor.boundary != null
                                && neighbor.roomId < 0 && Math.abs(neighbor.feet.getY() - currentCell.feet.getY()) <= 1) {
                            neighbor.roomId = rawIndex;
                            queue.add(neighborIndex);
                        }
                    }
                }
                rawRooms.add(raw);
            }
        }

        // 3. 合并跨层相连的孤立楼梯/梯子井
        unionVerticalCirculation(cellList, rawRooms);

        if (rawRooms.size() > MAX_ROOMS) {
            rawRooms = new ArrayList<>(rawRooms.subList(0, MAX_ROOMS));
        }

        // 4. POI 证据扫描：墙面/地板/天花板/室内家具均归属到唯一房间
        Set<RawRoom> mergedRooms = new LinkedHashSet<>();
        for (RawRoom raw : rawRooms) {
            mergedRooms.add(raw.rootRoom(rawRooms));
        }
        List<RawRoom> activeRooms = new ArrayList<>(mergedRooms);
        assignPoiEvidence(world, cellList, activeRooms);

        // 5. 生成最终 Room 模型
        List<Room> result = new ArrayList<>();
        for (RawRoom raw : activeRooms) {
            if (raw.cells.isEmpty()) {
                continue;
            }
            List<Room.Cell> roomCells = new ArrayList<>();
            List<Room.Connector> connectors = new ArrayList<>(raw.connectors);
            int rMinX = Integer.MAX_VALUE;
            int rMinY = Integer.MAX_VALUE;
            int rMinZ = Integer.MAX_VALUE;
            int rMaxX = Integer.MIN_VALUE;
            int rMaxY = Integer.MIN_VALUE;
            int rMaxZ = Integer.MIN_VALUE;
            int floorMin = Integer.MAX_VALUE;
            int floorMax = Integer.MIN_VALUE;
            for (int cellIndex : raw.cells) {
                SurfaceCell cell = cellList.get(cellIndex);
                roomCells.add(new Room.Cell(cell.feet, cell.ceilingY));
                rMinX = Math.min(rMinX, cell.feet.getX());
                rMinZ = Math.min(rMinZ, cell.feet.getZ());
                rMaxX = Math.max(rMaxX, cell.feet.getX());
                rMaxZ = Math.max(rMaxZ, cell.feet.getZ());
                rMinY = Math.min(rMinY, cell.feet.getY());
                rMaxY = Math.max(rMaxY, cell.ceilingY - 1);
                floorMin = Math.min(floorMin, cell.feet.getY());
                floorMax = Math.max(floorMax, cell.feet.getY());
            }
            if (roomCells.isEmpty()) {
                continue;
            }
            List<Room.Connector> deduplicated = dedupeConnectors(connectors);
            String type = raw.circulation ? classifyCirculation(raw, cellList) : classifyRoom(raw.poiCounts, raw.blockCounts);
            result.add(new Room(type, floorMin, Math.max(floorMin, floorMax),
                    new BlockPos(rMinX, rMinY, rMinZ), new BlockPos(rMaxX, Math.max(rMinY, rMaxY), rMaxZ),
                    roomCells, deduplicated, raw.poiCounts, raw.blockCounts));
        }
        return result;
    }

    private static final class FloorGroup {
        private final List<Integer> cells;
        private final int anchorY;
        private final int minX;
        private int index;

        private FloorGroup(List<Integer> cells, int anchorY, List<SurfaceCell> cellList) {
            this.cells = cells;
            this.anchorY = anchorY;
            int min = Integer.MAX_VALUE;
            for (int cellIndex : cells) {
                min = Math.min(min, cellList.get(cellIndex).feet.getX());
            }
            this.minX = min == Integer.MAX_VALUE ? 0 : min;
        }
    }

    private static final class RawRoom {
        private final List<Integer> cells = new ArrayList<>();
        private final List<Room.Connector> connectors = new ArrayList<>();
        private final Map<String, Integer> poiCounts = new LinkedHashMap<>();
        private final Map<String, Integer> blockCounts = new LinkedHashMap<>();
        private boolean circulation;
        private RawRoom verticalParent;

        private RawRoom rootRoom(List<RawRoom> all) {
            RawRoom root = this;
            while (root.verticalParent != null) {
                root = root.verticalParent;
            }
            return root;
        }
    }

    private static void unionVerticalCirculation(List<SurfaceCell> cellList, List<RawRoom> rawRooms) {
        for (int i = 0; i < rawRooms.size(); i++) {
            RawRoom a = rawRooms.get(i);
            if (!a.circulation) {
                continue;
            }
            for (int j = i + 1; j < rawRooms.size(); j++) {
                RawRoom b = rawRooms.get(j);
                if (!b.circulation || a.rootRoom(rawRooms) == b.rootRoom(rawRooms)) {
                    continue;
                }
                if (circulationTouchesVertically(cellList, a, b)) {
                    RawRoom rootA = a.rootRoom(rawRooms);
                    RawRoom rootB = b.rootRoom(rawRooms);
                    rootB.verticalParent = rootA;
                    rootA.cells.addAll(rootB.cells);
                    rootA.connectors.addAll(rootB.connectors);
                    rootB.cells.clear();
                    rootB.connectors.clear();
                }
            }
        }
    }

    private static boolean circulationTouchesVertically(List<SurfaceCell> cellList, RawRoom a, RawRoom b) {
        Set<Long> columns = new HashSet<>();
        for (int cellIndex : a.cells) {
            SurfaceCell cell = cellList.get(cellIndex);
            columns.add(pack(cell.feet.getX(), 0, cell.feet.getZ()));
        }
        for (int cellIndex : b.cells) {
            SurfaceCell cell = cellList.get(cellIndex);
            if (columns.contains(pack(cell.feet.getX(), 0, cell.feet.getZ()))) {
                return true;
            }
            for (int dir = 0; dir < 4; dir++) {
                if (columns.contains(pack(cell.feet.getX() + DX[dir], 0, cell.feet.getZ() + DZ[dir]))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void markConnectors(World world, Map<Long, SurfaceCell> cellMap, List<SurfaceCell> cellList,
                                       int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        // 方块级连接体：门、楼梯、梯子/藤蔓
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = Math.max(1, minY); y <= maxY; y++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    IBlockState state = world.getBlockState(pos);
                    Block block = state.getBlock();
                    if (block == Blocks.AIR) {
                        continue;
                    }
                    if (isDoorLike(block)) {
                        BlockPos canonical = pos;
                        if (block instanceof BlockDoor && state.getValue(BlockDoor.HALF) == net.minecraft.block.BlockDoor.EnumDoorHalf.UPPER) {
                            canonical = pos.down();
                        }
                        SurfaceCell doorCell = cellMap.get(pack(canonical.getX(), canonical.getY(), canonical.getZ()));
                        if (doorCell == null) {
                            doorCell = nearestSurfaceCell(cellMap, canonical, 2);
                        }
                        if (doorCell != null) {
                            markBoundary(doorCell, "door");
                            addConnectorAt(cellMap, doorCell, canonical, "door");
                        }
                    } else if (isStairLike(block)) {
                        SurfaceCell stairCell = cellMap.get(pack(pos.getX(), pos.getY() + 1, pos.getZ()));
                        if (stairCell == null) {
                            stairCell = nearestSurfaceCell(cellMap, pos, 2);
                        }
                        if (stairCell != null) {
                            markBoundary(stairCell, "stairs");
                            addConnectorAt(cellMap, stairCell, pos, "stairs");
                        }
                    } else if (isLadderLike(block)) {
                        SurfaceCell ladderCell = cellMap.get(pack(pos.getX(), pos.getY(), pos.getZ()));
                        if (ladderCell == null) {
                            ladderCell = nearestSurfaceCell(cellMap, pos, 2);
                        }
                        if (ladderCell != null) {
                            markBoundary(ladderCell, "ladder");
                            addConnectorAt(cellMap, ladderCell, pos, "ladder");
                        }
                    }
                }
            }
        }

        // 2 格高开放门洞：两侧实心门框，沿一个轴连通且两侧都进入更宽房间
        for (SurfaceCell cell : cellList) {
            if (cell.boundary != null) {
                continue;
            }
            if (isOpenDoorway(world, cellMap, cell.feet, 1, 0) || isOpenDoorway(world, cellMap, cell.feet, 0, 1)) {
                cell.boundary = "opening";
            }
        }
    }

    private static void addConnectorAt(Map<Long, SurfaceCell> cellMap, SurfaceCell ownerCell, BlockPos connectorPos, String type) {
        // connector 的归属在房间分割阶段通过边界单元格重新建立；这里只需保证边界单元格存在
    }

    private static void markBoundary(SurfaceCell cell, String type) {
        if (cell.boundary == null || "door".equals(type)) {
            cell.boundary = type;
        }
    }

    private static SurfaceCell nearestSurfaceCell(Map<Long, SurfaceCell> cellMap, BlockPos pos, int radius) {
        SurfaceCell best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dy = -radius; dy <= radius; dy++) {
                    SurfaceCell candidate = cellMap.get(pack(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz));
                    if (candidate == null) {
                        continue;
                    }
                    double distance = candidate.feet.distanceSq(pos);
                    if (distance < bestDistance) {
                        bestDistance = distance;
                        best = candidate;
                    }
                }
            }
        }
        return best;
    }

    private static boolean isOpenDoorway(World world, Map<Long, SurfaceCell> cellMap, BlockPos feet, int axisX, int axisZ) {
        BlockPos head = feet.up();
        if (!isInteriorPassable(world.getBlockState(feet)) || !isInteriorPassable(world.getBlockState(head))) {
            return false;
        }
        // 垂直于通行方向两侧为实心门框
        int sideX = axisX == 1 ? 0 : 1;
        int sideZ = axisX == 1 ? 1 : 0;
        if (!isSolidSide(world, feet.add(sideX, 0, sideZ)) || !isSolidSide(world, feet.add(-sideX, 0, -sideZ))
                || !isSolidSide(world, head.add(sideX, 0, sideZ)) || !isSolidSide(world, head.add(-sideX, 0, -sideZ))) {
            return false;
        }
        int stepX = axisX;
        int stepZ = axisZ;
        return hasWideRoomBeyond(cellMap, feet, -stepX, -stepZ, sideX, sideZ)
                && hasWideRoomBeyond(cellMap, feet, stepX, stepZ, sideX, sideZ);
    }

    private static boolean hasWideRoomBeyond(Map<Long, SurfaceCell> cellMap, BlockPos feet, int stepX, int stepZ,
                                             int sideX, int sideZ) {
        for (int distance = 1; distance <= 2; distance++) {
            int x = feet.getX() + stepX * distance;
            int z = feet.getZ() + stepZ * distance;
            SurfaceCell ahead = findSurfaceNear(cellMap, x, feet.getY(), z);
            if (ahead == null) {
                continue;
            }
            if (findSurfaceNear(cellMap, x + sideX, ahead.feet.getY(), z + sideZ) != null
                    || findSurfaceNear(cellMap, x - sideX, ahead.feet.getY(), z - sideZ) != null) {
                return true;
            }
        }
        return false;
    }

    private static SurfaceCell findSurfaceNear(Map<Long, SurfaceCell> cellMap, int x, int y, int z) {
        for (int dy = -1; dy <= 1; dy++) {
            SurfaceCell cell = cellMap.get(pack(x, y + dy, z));
            if (cell != null) {
                return cell;
            }
        }
        return null;
    }

    private static void assignPoiEvidence(World world, List<SurfaceCell> cellList, List<RawRoom> rooms) {
        Map<Long, Integer> owners = new HashMap<>();
        Map<Long, BlockPos> positions = new HashMap<>();
        for (int roomIndex = 0; roomIndex < rooms.size(); roomIndex++) {
            RawRoom room = rooms.get(roomIndex);
            int roomSize = Math.max(1, room.cells.size());
            for (int cellIndex : room.cells) {
                SurfaceCell cell = cellList.get(cellIndex);
                int minDy = -1;
                int maxDy = Math.max(1, cell.ceilingY - cell.feet.getY());
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        for (int dy = minDy; dy <= maxDy; dy++) {
                            BlockPos pos = new BlockPos(cell.feet.getX() + dx, cell.feet.getY() + dy, cell.feet.getZ() + dz);
                            long key = pack(pos.getX(), pos.getY(), pos.getZ());
                            Integer previous = owners.get(key);
                            if (previous == null || rooms.get(previous).cells.size() < roomSize) {
                                owners.put(key, roomIndex);
                                positions.put(key, pos);
                            }
                        }
                    }
                }
            }
        }

        for (Map.Entry<Long, Integer> entry : owners.entrySet()) {
            int roomIndex = entry.getValue();
            if (roomIndex < 0 || roomIndex >= rooms.size()) {
                continue;
            }
            BlockPos pos = positions.get(entry.getKey());
            IBlockState state = world.getBlockState(pos);
            Block block = state.getBlock();
            if (block == Blocks.AIR || isLiquid(state)) {
                continue;
            }
            Set<String> requirements = BuildingTypes.getRequirementKeys(block);
            RawRoom room = rooms.get(roomIndex);
            for (String requirement : requirements) {
                Integer current = room.poiCounts.get(requirement);
                room.poiCounts.put(requirement, current == null ? 1 : current + 1);
            }
            String rawName = registryPath(block);
            if (!requirements.isEmpty() || isRoomRelevantBlock(block, rawName)) {
                Integer current = room.blockCounts.get(rawName);
                room.blockCounts.put(rawName, current == null ? 1 : current + 1);
            }
        }
    }

    private static boolean isRoomRelevantBlock(Block block, String rawName) {
        if (block instanceof BlockBed) {
            return true;
        }
        return rawName.contains("bed") || rawName.contains("furnace") || rawName.contains("crafting")
                || rawName.contains("smoker") || rawName.contains("campfire") || rawName.contains("barrel")
                || rawName.contains("chest") || rawName.contains("anvil") || rawName.contains("grindstone")
                || rawName.contains("smithing") || rawName.contains("stonecutter") || rawName.contains("loom")
                || rawName.contains("cartography") || rawName.contains("bookshelf") || rawName.contains("lectern")
                || rawName.contains("brewing") || rawName.contains("cauldron") || rawName.contains("flower_pot")
                || rawName.contains("jukebox") || rawName.contains("note_block") || rawName.contains("farmland")
                || rawName.contains("wheat") || rawName.contains("carrots") || rawName.contains("potatoes")
                || rawName.contains("beetroots") || rawName.contains("composter") || rawName.contains("tombstone")
                || rawName.contains("gravestone") || rawName.contains("coffin") || rawName.contains("bell")
                || rawName.contains("emerald_block");
    }

    private static String classifyRoom(Map<String, Integer> poiCounts, Map<String, Integer> blockCounts) {
        int graveyard = poi(poiCounts, "#mca:tombstones") + rawSum(blockCounts, "tombstone", "gravestone", "coffin");
        int townCenter = poi(poiCounts, "#mca:town_center") + rawSum(blockCounts, "emerald_block", "bell");
        int library = poi(poiCounts, "minecraft:bookshelf") * 4 + poi(poiCounts, "minecraft:lectern") * 15
                + rawSum(blockCounts, "bookshelf") * 4 + rawSum(blockCounts, "lectern") * 15;
        int workshop = poi(poiCounts, "#mca:anvils") * 12 + poi(poiCounts, "minecraft:grindstone") * 12
                + poi(poiCounts, "minecraft:smithing_table") * 15 + poi(poiCounts, "minecraft:stonecutter") * 10
                + poi(poiCounts, "minecraft:loom") * 10 + poi(poiCounts, "minecraft:cartography_table") * 10
                + rawSum(blockCounts, "anvil", "grindstone", "smithing_table", "stonecutter", "loom", "cartography_table") * 10;
        int kitchen = poi(poiCounts, "minecraft:smoker") * 12 + rawSum(blockCounts, "smoker") * 12
                + rawSum(blockCounts, "campfire") * 10 + rawSum(blockCounts, "crafting_table") * 8
                + rawSum(blockCounts, "furnace") * 3;
        int storage = poi(poiCounts, "#mca:chests") * 5 + poi(poiCounts, "minecraft:barrel") * 8
                + rawSum(blockCounts, "chest", "barrel", "shulker_box") * 5 + rawSum(blockCounts, "trapped_chest") * 5;
        int farm = rawSum(blockCounts, "farmland") * 5 + rawSum(blockCounts, "wheat", "carrots", "potatoes", "beetroots") * 2
                + rawSum(blockCounts, "composter") * 8;
        int infirmary = poi(poiCounts, "minecraft:brewing_stand") * 10
                + poi(poiCounts, "#minecraft:cauldrons") * 8 + poi(poiCounts, "#minecraft:flower_pots") * 2
                + rawSum(blockCounts, "brewing_stand", "cauldron", "flower_pot") * 6;
        int bedroom = Math.max(poi(poiCounts, "#minecraft:beds"), rawSum(blockCounts, "bed")) * 25;
        int music = poi(poiCounts, "minecraft:jukebox") * 15 + rawSum(blockCounts, "jukebox", "note_block") * 10;

        String bestType = "room";
        int bestScore = 0;
        // 顺序即平局优先级
        String[] names = {"graveyard", "town_center", "library", "workshop", "infirmary", "kitchen", "farm", "storage", "bedroom", "music"};
        int[] scores = {graveyard * 10, townCenter * 10, library, workshop, infirmary, kitchen, farm, storage, bedroom, music};
        for (int i = 0; i < scores.length; i++) {
            if (scores[i] > bestScore) {
                bestScore = scores[i];
                bestType = names[i];
            }
        }
        return bestType;
    }

    private static String classifyCirculation(RawRoom raw, List<SurfaceCell> cellList) {
        boolean stairs = false;
        boolean ladder = false;
        for (Room.Connector connector : raw.connectors) {
            if ("stairs".equals(connector.getType())) stairs = true;
            if ("ladder".equals(connector.getType())) ladder = true;
        }
        if (stairs || ladder) {
            return "stairwell";
        }
        return "corridor";
    }

    private static int poi(Map<String, Integer> counts, String key) {
        Integer value = counts.get(key);
        return value == null ? 0 : value;
    }

    private static int rawSum(Map<String, Integer> counts, String... fragments) {
        int total = 0;
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            for (String fragment : fragments) {
                if (entry.getKey().contains(fragment)) {
                    total += entry.getValue();
                    break;
                }
            }
        }
        return total;
    }

    private static List<Room.Connector> dedupeConnectors(List<Room.Connector> connectors) {
        Map<String, Room.Connector> unique = new LinkedHashMap<>();
        for (Room.Connector connector : connectors) {
            String key = pack(connector.getPos().getX(), connector.getPos().getY(), connector.getPos().getZ()) + ":" + connector.getType();
            if (!unique.containsKey(key)) {
                unique.put(key, connector);
            }
        }
        return new ArrayList<>(unique.values());
    }

    private static boolean footprintsTouch(List<SurfaceCell> cellList, List<Integer> first, List<Integer> second) {
        int aMinX = Integer.MAX_VALUE, aMaxX = Integer.MIN_VALUE, aMinZ = Integer.MAX_VALUE, aMaxZ = Integer.MIN_VALUE;
        int bMinX = Integer.MAX_VALUE, bMaxX = Integer.MIN_VALUE, bMinZ = Integer.MAX_VALUE, bMaxZ = Integer.MIN_VALUE;
        for (int index : first) {
            BlockPos pos = cellList.get(index).feet;
            aMinX = Math.min(aMinX, pos.getX());
            aMaxX = Math.max(aMaxX, pos.getX());
            aMinZ = Math.min(aMinZ, pos.getZ());
            aMaxZ = Math.max(aMaxZ, pos.getZ());
        }
        for (int index : second) {
            BlockPos pos = cellList.get(index).feet;
            bMinX = Math.min(bMinX, pos.getX());
            bMaxX = Math.max(bMaxX, pos.getX());
            bMinZ = Math.min(bMinZ, pos.getZ());
            bMaxZ = Math.max(bMaxZ, pos.getZ());
        }
        return aMinX <= bMaxX + 1 && aMaxX >= bMinX - 1 && aMinZ <= bMaxZ + 1 && aMaxZ >= bMinZ - 1;
    }

    private static int anchorYOf(List<SurfaceCell> cellList, List<Integer> cells) {
        Map<Integer, Integer> counts = new HashMap<>();
        for (int index : cells) {
            int y = cellList.get(index).feet.getY();
            Integer current = counts.get(y);
            counts.put(y, current == null ? 1 : current + 1);
        }
        int bestY = 0;
        int bestCount = -1;
        for (Map.Entry<Integer, Integer> entry : counts.entrySet()) {
            if (entry.getValue() > bestCount || (entry.getValue() == bestCount && entry.getKey() < bestY)) {
                bestCount = entry.getValue();
                bestY = entry.getKey();
            }
        }
        return bestY;
    }

    private static int find(int[] parent, int index) {
        if (index < 0) {
            return -1;
        }
        while (parent[index] != index) {
            parent[index] = parent[parent[index]];
            index = parent[index];
        }
        return index;
    }

    private static void union(int[] parent, int a, int b) {
        int rootA = find(parent, a);
        int rootB = find(parent, b);
        if (rootA != rootB) {
            parent[rootB] = rootA;
        }
    }

    private static String registryPath(Block block) {
        if (block == null || block.getRegistryName() == null) {
            return "";
        }
        return block.getRegistryName().getPath().toLowerCase(java.util.Locale.ROOT);
    }

    private static long pack(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFFL);
    }
}
