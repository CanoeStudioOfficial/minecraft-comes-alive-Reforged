package mca.village;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 将建筑体块按楼层与封闭空间拆分房间，并按室内家具/方块判定房间用途。
 * 在逐层 2D 泛洪的基础上，通过楼梯/梯子等垂直连接体把上下层房间合并为 3D 跨层房间或楼梯井。
 */
public final class RoomDetector {
    private static final int MAX_ROOMS_PER_FLOOR = 16;
    private static final int MAX_FLOOD_CELLS = 400;

    private RoomDetector() {
    }

    public static List<Room> detect(World world, BlockPos min, BlockPos max, BlockPos anchor) {
        List<FloorRoom> detected = new ArrayList<>();
        int minY = Math.max(0, min.getY());
        int maxY = Math.min(world.getHeight() - 2, max.getY());
        int width = max.getX() - min.getX() + 1;
        int depth = max.getZ() - min.getZ() + 1;
        if (width < 3 || depth < 3 || width * depth > 1600) {
            List<Room> fallback = new ArrayList<>();
            fallback.add(new Room("room", anchor.getY(), min, max));
            return fallback;
        }

        for (int floorY = minY; floorY <= maxY; floorY++) {
            if (!hasWalkableFloor(world, min, max, floorY)) {
                continue;
            }
            detected.addAll(detectFloor(world, min, max, floorY));
            if (detected.size() >= MAX_ROOMS_PER_FLOOR * 4) {
                break;
            }
        }

        if (detected.isEmpty()) {
            List<Room> fallback = new ArrayList<>();
            fallback.add(new Room("room", anchor.getY(), min, max));
            return fallback;
        }
        return mergeVertical(world, detected);
    }

    private static boolean hasWalkableFloor(World world, BlockPos min, BlockPos max, int floorY) {
        if (floorY <= 0) {
            return false;
        }
        int walkable = 0;
        int area = (max.getX() - min.getX() + 1) * (max.getZ() - min.getZ() + 1);
        // 要求最低覆盖率，避免把屋顶、窗台或单块平台误判为完整楼层
        int required = Math.max(4, area / 8);
        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int z = min.getZ(); z <= max.getZ(); z++) {
                IBlockState below = world.getBlockState(new BlockPos(x, floorY - 1, z));
                Block block = below.getBlock();
                if (block != Blocks.AIR && (block.isFullBlock(below) || block.isFullCube(below))) {
                    IBlockState at = world.getBlockState(new BlockPos(x, floorY, z));
                    if (at.getBlock() == Blocks.AIR) {
                        walkable++;
                        if (walkable >= required) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    private static List<FloorRoom> detectFloor(World world, BlockPos min, BlockPos max, int floorY) {
        List<FloorRoom> rooms = new ArrayList<>();
        Set<Long> visited = new HashSet<>();
        for (int x = min.getX(); x <= max.getX() && rooms.size() < MAX_ROOMS_PER_FLOOR; x++) {
            for (int z = min.getZ(); z <= max.getZ() && rooms.size() < MAX_ROOMS_PER_FLOOR; z++) {
                BlockPos start = new BlockPos(x, floorY, z);
                if (!isInterior(world, start) || visited.contains(key(x, z))) {
                    continue;
                }
                List<BlockPos> cells = floodFill(world, min, max, floorY, start, visited);
                if (cells.size() < 4) {
                    continue;
                }
                int minX = Integer.MAX_VALUE;
                int minZ = Integer.MAX_VALUE;
                int maxX = Integer.MIN_VALUE;
                int maxZ = Integer.MIN_VALUE;
                for (BlockPos cell : cells) {
                    minX = Math.min(minX, cell.getX());
                    minZ = Math.min(minZ, cell.getZ());
                    maxX = Math.max(maxX, cell.getX());
                    maxZ = Math.max(maxZ, cell.getZ());
                }
                BlockPos roomMin = new BlockPos(minX, floorY, minZ);
                BlockPos roomMax = new BlockPos(maxX, floorY + 1, maxZ);
                String type = classifyCells(world, cells, floorY);
                rooms.add(new FloorRoom(new Room(type, floorY, roomMin, roomMax), cells));
            }
        }
        return rooms;
    }

    private static List<BlockPos> floodFill(World world, BlockPos min, BlockPos max, int floorY, BlockPos start, Set<Long> visited) {
        List<BlockPos> cells = new ArrayList<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start);
        visited.add(key(start.getX(), start.getZ()));
        while (!queue.isEmpty() && cells.size() < MAX_FLOOD_CELLS) {
            BlockPos current = queue.poll();
            cells.add(current);
            int[][] offsets = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int[] offset : offsets) {
                int nx = current.getX() + offset[0];
                int nz = current.getZ() + offset[1];
                if (nx < min.getX() || nx > max.getX() || nz < min.getZ() || nz > max.getZ()) {
                    continue;
                }
                long cellKey = key(nx, nz);
                if (visited.contains(cellKey)) {
                    continue;
                }
                BlockPos next = new BlockPos(nx, floorY, nz);
                if (!isInterior(world, next)) {
                    continue;
                }
                visited.add(cellKey);
                queue.add(next);
            }
        }
        return cells;
    }

    private static boolean isInterior(World world, BlockPos pos) {
        if (!isPassableSpace(world, pos)) {
            return false;
        }
        return isPassableSpace(world, pos.up());
    }

    private static boolean isPassableSpace(World world, BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        return block == Blocks.AIR || block.isPassable(world, pos);
    }

    /** 将存在楼梯/梯子/藤蔓等垂直连接的上下层房间合并为多楼层房间。 */
    private static List<Room> mergeVertical(World world, List<FloorRoom> detected) {
        int size = detected.size();
        int[] parent = new int[size];
        for (int i = 0; i < size; i++) {
            parent[i] = i;
        }
        for (int i = 0; i < size; i++) {
            FloorRoom lower = detected.get(i);
            for (int j = 0; j < size; j++) {
                if (i == j) {
                    continue;
                }
                FloorRoom upper = detected.get(j);
                int floorDelta = upper.room.getFloor() - lower.room.getFloor();
                if (floorDelta <= 0 || floorDelta > 3) {
                    continue;
                }
                if (!overlapsHorizontally(lower.room, upper.room)) {
                    continue;
                }
                if (hasVerticalConnector(world, lower.room, upper.room)) {
                    union(parent, i, j);
                }
            }
        }

        List<Room> result = new ArrayList<>();
        Set<Integer> emitted = new HashSet<>();
        for (int i = 0; i < size; i++) {
            int root = find(parent, i);
            if (!emitted.add(root)) {
                continue;
            }
            List<FloorRoom> group = new ArrayList<>();
            for (int j = 0; j < size; j++) {
                if (find(parent, j) == root) {
                    group.add(detected.get(j));
                }
            }
            if (group.size() == 1) {
                result.add(group.get(0).room);
                continue;
            }
            int minX = Integer.MAX_VALUE;
            int minY = Integer.MAX_VALUE;
            int minZ = Integer.MAX_VALUE;
            int maxX = Integer.MIN_VALUE;
            int maxY = Integer.MIN_VALUE;
            int maxZ = Integer.MIN_VALUE;
            int floor = Integer.MAX_VALUE;
            int topFloor = Integer.MIN_VALUE;
            for (FloorRoom part : group) {
                Room room = part.room;
                minX = Math.min(minX, room.getMin().getX());
                minY = Math.min(minY, room.getMin().getY());
                minZ = Math.min(minZ, room.getMin().getZ());
                maxX = Math.max(maxX, room.getMax().getX());
                maxY = Math.max(maxY, room.getMax().getY());
                maxZ = Math.max(maxZ, room.getMax().getZ());
                floor = Math.min(floor, room.getFloor());
                topFloor = Math.max(topFloor, room.getTopFloor());
            }
            // 跨层连通房间归类为楼梯井/中庭
            String type = topFloor > floor ? "stairwell" : group.get(0).room.getType();
            result.add(new Room(type, floor, topFloor,
                    new BlockPos(minX, minY, minZ), new BlockPos(maxX, maxY, maxZ)));
        }
        return result;
    }

    private static boolean overlapsHorizontally(Room a, Room b) {
        return a.getMin().getX() <= b.getMax().getX() && a.getMax().getX() >= b.getMin().getX()
                && a.getMin().getZ() <= b.getMax().getZ() && a.getMax().getZ() >= b.getMin().getZ();
    }

    private static boolean hasVerticalConnector(World world, Room lower, Room upper) {
        int minX = Math.max(lower.getMin().getX(), upper.getMin().getX());
        int maxX = Math.min(lower.getMax().getX(), upper.getMax().getX());
        int minZ = Math.max(lower.getMin().getZ(), upper.getMin().getZ());
        int maxZ = Math.min(lower.getMax().getZ(), upper.getMax().getZ());
        int fromY = lower.getFloor() + 1;
        int toY = upper.getFloor() - 1;
        if (minX > maxX || minZ > maxZ || fromY > toY) {
            return false;
        }
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = fromY; y <= toY; y++) {
                    Block block = world.getBlockState(new BlockPos(x, y, z)).getBlock();
                    if (isVerticalConnector(block)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean isVerticalConnector(Block block) {
        if (block == Blocks.LADDER || block == Blocks.VINE) {
            return true;
        }
        if (block.getRegistryName() != null) {
            String name = block.getRegistryName().getPath();
            return name.contains("ladder") || name.contains("stairs") || name.contains("scaffolding");
        }
        return false;
    }

    private static String classifyCells(World world, List<BlockPos> cells, int floorY) {
        int beds = 0;
        int furnace = 0;
        int workshop = 0;
        int storage = 0;
        int library = 0;
        int farm = 0;
        int grave = 0;
        int center = 0;
        Set<Long> scanned = new HashSet<>();
        for (BlockPos cell : cells) {
            // 扫描室内格及其相邻的墙面/地面家具（房间内家具会占据泛洪空气格）
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    for (int dy = 0; dy <= 1; dy++) {
                        int x = cell.getX() + dx;
                        int y = floorY + dy;
                        int z = cell.getZ() + dz;
                        long packed = ((long) x << 40) ^ ((long) y << 20) ^ (z & 0xFFFFFL);
                        if (!scanned.add(packed)) {
                            continue;
                        }
                        IBlockState state = world.getBlockState(new BlockPos(x, y, z));
                        Block block = state.getBlock();
                        if (block == Blocks.BED) {
                            beds++;
                        } else if (block == Blocks.FURNACE || block == Blocks.LIT_FURNACE) {
                            furnace++;
                        } else if (block.getRegistryName() != null) {
                            String name = block.getRegistryName().getPath();
                            if (name.contains("smoker") || name.contains("campfire") || name.contains("crafting_table") || block == Blocks.CRAFTING_TABLE) {
                                furnace++;
                            } else if (name.contains("anvil") || name.contains("grindstone") || name.contains("smithing")
                                    || name.contains("stonecutter") || name.contains("loom") || name.contains("cartography")) {
                                workshop++;
                            } else if (block == Blocks.CHEST || block == Blocks.TRAPPED_CHEST || name.contains("barrel")
                                    || name.contains("shulker_box")) {
                                storage++;
                            } else if (block == Blocks.BOOKSHELF || name.contains("lectern") || name.contains("chiseled_bookshelf")) {
                                library++;
                            } else if (block == Blocks.FARMLAND || block == Blocks.WHEAT || block == Blocks.CARROTS
                                    || block == Blocks.POTATOES || block == Blocks.BEETROOTS || name.contains("composter")) {
                                farm++;
                            } else if (name.contains("tombstone") || name.contains("gravestone") || name.contains("coffin")) {
                                grave++;
                            } else if (block == Blocks.EMERALD_BLOCK || name.contains("bell")) {
                                center++;
                            }
                        }
                    }
                }
            }
        }
        int best = Math.max(Math.max(beds, furnace), Math.max(Math.max(workshop, storage), Math.max(library, Math.max(farm, Math.max(grave, center)))));
        if (best <= 0) {
            return "room";
        }
        if (best == beds) return "bedroom";
        if (best == furnace) return "kitchen";
        if (best == workshop) return "workshop";
        if (best == storage) return "storage";
        if (best == library) return "library";
        if (best == farm) return "farm";
        if (best == grave) return "graveyard";
        return "town_center";
    }

    private static int find(int[] parent, int index) {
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

    private static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
    }

    private static final class FloorRoom {
        private final Room room;
        private final List<BlockPos> cells;

        private FloorRoom(Room room, List<BlockPos> cells) {
            this.room = room;
            this.cells = cells;
        }
    }
}
