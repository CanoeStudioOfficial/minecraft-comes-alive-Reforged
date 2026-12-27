package mca.client.gui;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 蓝图地图地形渲染：按列采样客户端世界顶层方块颜色并缓存 32x32 地块。
 * 1.12 没有现代 GUI 管线，这里使用 Tessellator 批量绘制彩色方块带。
 */
public final class BlueprintTerrainRenderer {
    private static final int TILE_SIZE = 32;
    private static final int SAMPLES_PER_FRAME = 2 * TILE_SIZE * TILE_SIZE;

    private final Map<Long, TerrainTile> tiles = new HashMap<>();
    private final Set<Long> pending = new HashSet<>();
    private World cachedWorld;

    public void invalidate() {
        tiles.clear();
        pending.clear();
        cachedWorld = null;
    }

    public void tickCache(World world) {
        if (world != cachedWorld) {
            invalidate();
            cachedWorld = world;
        }
    }

    public void render(World world, BlueprintMapViewport viewport, int minX, int maxX, int minZ, int maxZ) {
        if (world == null) {
            return;
        }
        tickCache(world);
        double step = viewport.scale < 0.55D ? 2.0D : 1.0D;
        double half = viewport.size / 2.0D / viewport.scale + 2.0D;
        int viewMinX = (int) Math.floor(viewport.worldCenterX - half);
        int viewMaxX = (int) Math.ceil(viewport.worldCenterX + half);
        int viewMinZ = (int) Math.floor(viewport.worldCenterZ - half);
        int viewMaxZ = (int) Math.ceil(viewport.worldCenterZ + half);
        int drawMinX = Math.max(minX - 4, viewMinX);
        int drawMaxX = Math.min(maxX + 4, viewMaxX);
        int drawMinZ = Math.max(minZ - 4, viewMinZ);
        int drawMaxZ = Math.min(maxZ + 4, viewMaxZ);
        // 防止极端缩小产生过多列采样
        if ((drawMaxX - drawMinX) > 360) {
            drawMinX = (int) Math.floor(viewport.worldCenterX - 180);
            drawMaxX = (int) Math.ceil(viewport.worldCenterX + 180);
        }
        if ((drawMaxZ - drawMinZ) > 360) {
            drawMinZ = (int) Math.floor(viewport.worldCenterZ - 180);
            drawMaxZ = (int) Math.ceil(viewport.worldCenterZ + 180);
        }

        int budget = SAMPLES_PER_FRAME;
        int startTx = Math.floorDiv(drawMinX, TILE_SIZE);
        int endTx = Math.floorDiv(drawMaxX, TILE_SIZE);
        int startTz = Math.floorDiv(drawMinZ, TILE_SIZE);
        int endTz = Math.floorDiv(drawMaxZ, TILE_SIZE);
        List<long[]> orderedTiles = new ArrayList<>();
        for (int tx = startTx; tx <= endTx; tx++) {
            for (int tz = startTz; tz <= endTz; tz++) {
                TerrainTile tile = tiles.get(tileKey(tx, tz));
                if (tile == null || !tile.sampled) {
                    double cx = (tx + 0.5D) * TILE_SIZE;
                    double cz = (tz + 0.5D) * TILE_SIZE;
                    double dx = cx - viewport.worldCenterX;
                    double dz = cz - viewport.worldCenterZ;
                    orderedTiles.add(new long[]{tileKey(tx, tz), tx, tz, (long) (dx * dx + dz * dz)});
                }
            }
        }
        orderedTiles.sort(new Comparator<long[]>() {
            @Override
            public int compare(long[] a, long[] b) {
                return Long.compare(a[3], b[3]);
            }
        });
        for (long[] info : orderedTiles) {
            long key = info[0];
            int tx = (int) info[1];
            int tz = (int) info[2];
            TerrainTile tile = tiles.get(key);
            if (tile == null) {
                tile = new TerrainTile(tx, tz);
                tiles.put(key, tile);
            }
            if (!tile.sampled) {
                if (budget <= 0) {
                    continue;
                }
                budget -= sampleTile(world, tile, budget);
            }
        }

        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 0, 1);
        buffer.begin(7, DefaultVertexFormats.POSITION_COLOR);

        for (int z = drawMinZ; z <= drawMaxZ; z += step) {
            int sampleZ = (int) Math.floor(z);
            int tx = Math.floorDiv((int) Math.floor(drawMinX), TILE_SIZE);
            TerrainTile tile = null;
            long currentTileKey = Long.MIN_VALUE;
            int runStart = Integer.MIN_VALUE;
            int runColor = 0;
            for (int x = drawMinX; x <= drawMaxX; x += step) {
                int sampleX = (int) Math.floor(x);
                int tileX = Math.floorDiv(sampleX, TILE_SIZE);
                int tileZ = Math.floorDiv(sampleZ, TILE_SIZE);
                long key = tileKey(tileX, tileZ);
                if (key != currentTileKey) {
                    if (runStart != Integer.MIN_VALUE) {
                        emitQuad(buffer, runStart, sampleZ, x, sampleZ + step, runColor);
                        runStart = Integer.MIN_VALUE;
                    }
                    currentTileKey = key;
                    tile = tiles.get(key);
                }
                int color = 0xFF20262B;
                if (tile != null && tile.sampled) {
                    color = tile.colorAt(Math.floorMod(sampleX, TILE_SIZE), Math.floorMod(sampleZ, TILE_SIZE));
                }
                if (runStart == Integer.MIN_VALUE) {
                    runStart = x;
                    runColor = color;
                } else if (color != runColor) {
                    emitQuad(buffer, runStart, sampleZ, x, sampleZ + step, runColor);
                    runStart = x;
                    runColor = color;
                }
            }
            if (runStart != Integer.MIN_VALUE) {
                emitQuad(buffer, runStart, sampleZ, drawMaxX + step, sampleZ + step, runColor);
            }
        }
        tessellator.draw();
        GlStateManager.disableBlend();
        GlStateManager.enableTexture2D();
    }

    private static void emitQuad(BufferBuilder buffer, double x0, double z0, double x1, double z1, int color) {
        float a = ((color >> 24) & 0xFF) / 255.0F;
        float r = ((color >> 16) & 0xFF) / 255.0F;
        float g = ((color >> 8) & 0xFF) / 255.0F;
        float b = (color & 0xFF) / 255.0F;
        buffer.pos(x0, z0, 0.0D).color(r, g, b, a).endVertex();
        buffer.pos(x0, z1, 0.0D).color(r, g, b, a).endVertex();
        buffer.pos(x1, z1, 0.0D).color(r, g, b, a).endVertex();
        buffer.pos(x1, z0, 0.0D).color(r, g, b, a).endVertex();
    }

    private int sampleTile(World world, TerrainTile tile, int budget) {
        int baseX = tile.tx * TILE_SIZE;
        int baseZ = tile.tz * TILE_SIZE;
        int limit = Math.min(budget, TILE_SIZE * TILE_SIZE);
        if (tile.nextIndex >= TILE_SIZE * TILE_SIZE) {
            tile.sampled = true;
            return 0;
        }
        int end = Math.min(TILE_SIZE * TILE_SIZE, tile.nextIndex + limit);
        for (int i = tile.nextIndex; i < end; i++) {
            int lx = i % TILE_SIZE;
            int lz = i / TILE_SIZE;
            tile.colors[i] = sampleColumn(world, baseX + lx, baseZ + lz);
        }
        int used = end - tile.nextIndex;
        tile.nextIndex = end;
        if (tile.nextIndex >= TILE_SIZE * TILE_SIZE) {
            tile.sampled = true;
        }
        return used;
    }

    private static int sampleColumn(World world, int x, int z) {
        BlockPos probe = new BlockPos(x, 0, z);
        if (!world.isBlockLoaded(probe)) {
            return 0xFF1C2329;
        }
        ChunkPos chunkPos = new ChunkPos(x >> 4, z >> 4);
        Chunk chunk = world.getChunkProvider().getLoadedChunk(chunkPos.x, chunkPos.z);
        if (chunk == null) {
            return 0xFF1C2329;
        }
        int localX = x & 15;
        int localZ = z & 15;
        int height = chunk.getHeightValue(localX, localZ);
        int y = Math.min(255, height - 1);
        IBlockState state = chunk.getBlockState(localX, y, localZ);
        while (y > 0 && state.getMaterial() == Material.AIR) {
            y--;
            state = chunk.getBlockState(localX, y, localZ);
        }
        int color;
        if (state.getMaterial().isLiquid()) {
            color = 0x3F76E4;
            if (state.getMaterial() == Material.LAVA) {
                color = 0xD45A12;
            }
        } else {
            net.minecraft.block.material.MapColor mapColor = state.getMapColor(world, new BlockPos(x, y, z));
            color = mapColor.colorValue;
        }
        int eastY = y;
        Chunk east = world.getChunkProvider().getLoadedChunk((x + 1) >> 4, z >> 4);
        if (east != null) {
            eastY = east.getHeightValue((x + 1) & 15, localZ) - 1;
        }
        int southY = y;
        Chunk south = world.getChunkProvider().getLoadedChunk(x >> 4, (z + 1) >> 4);
        if (south != null) {
            southY = south.getHeightValue(localX, (z + 1) & 15) - 1;
        }
        int shade = 255 + (y - eastY) * 8 + (y - southY) * 4;
        shade = Math.max(130, Math.min(255, shade));
        int r = ((color >> 16) & 0xFF) * shade / 255;
        int g = ((color >> 8) & 0xFF) * shade / 255;
        int b = (color & 0xFF) * shade / 255;
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static long tileKey(int tx, int tz) {
        return ((long) tx << 32) | (tz & 0xFFFFFFFFL);
    }

    private static final class TerrainTile {
        final int tx;
        final int tz;
        final int[] colors = new int[TILE_SIZE * TILE_SIZE];
        int nextIndex;
        boolean sampled;

        TerrainTile(int tx, int tz) {
            this.tx = tx;
            this.tz = tz;
        }

        int colorAt(int x, int z) {
            return colors[z * TILE_SIZE + x];
        }
    }
}
