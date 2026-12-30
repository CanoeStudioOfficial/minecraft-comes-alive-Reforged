package mca.entity.ai.pathfinding;

import mca.core.MCA;
import net.minecraft.block.Block;
import net.minecraft.block.BlockFence;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockLadder;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.BlockVine;
import net.minecraft.block.BlockWall;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;

/**
 * 26.2 TeleportBlockBlacklist 的 1.12.2 移植：禁止村民传送落到危险/卡住的方块。
 */
public final class TeleportBlockBlacklist {
    private static volatile String[] cachedConfigured;
    private static volatile List<String> cachedMatchers;

    private TeleportBlockBlacklist() {
    }

    public static boolean isBlocked(IBlockState state) {
        if (state == null) {
            return true;
        }
        refreshCacheIfNeeded();
        List<String> matchers = cachedMatchers;
        if (matchers == null) {
            return false;
        }
        for (String entry : matchers) {
            if (matches(state, entry)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isBlocked(World world, BlockPos pos) {
        if (world == null || pos == null || !world.isBlockLoaded(pos)) {
            return true;
        }
        return isBlocked(world.getBlockState(pos));
    }

    public static boolean isBlocked(World world, double x, double y, double z) {
        int ix = (int) Math.floor(x);
        int iy = (int) Math.floor(y);
        int iz = (int) Math.floor(z);
        BlockPos pos = new BlockPos(ix, iy, iz);
        if (world == null || !world.isBlockLoaded(pos)) {
            return true;
        }
        IBlockState below = world.getBlockState(pos.down());
        return isBlocked(world.getBlockState(pos)) || isBlocked(below);
    }

    private static void refreshCacheIfNeeded() {
        String[] configured = MCA.getConfig() == null ? null : MCA.getConfig().unsafeBlocksToTeleportOn;
        if (configured == cachedConfigured) {
            return;
        }
        List<String> matchers = new ArrayList<>();
        if (configured != null) {
            for (String entry : configured) {
                if (entry == null || entry.trim().isEmpty()) {
                    continue;
                }
                matchers.add(entry.trim().toLowerCase(java.util.Locale.ENGLISH));
            }
        }
        cachedMatchers = matchers;
        cachedConfigured = configured;
    }

    private static boolean matches(IBlockState state, String entry) {
        Block block = state.getBlock();
        if (entry.startsWith("#")) {
            String tag = entry.substring(1);
            if (tag.contains("climbable")) return block instanceof BlockLadder || block instanceof BlockVine;
            if (tag.contains("fence_gates")) return block instanceof BlockFenceGate;
            if (tag.contains("fences")) return block instanceof BlockFence || block instanceof BlockWall;
            if (tag.contains("fire")) return state.getMaterial() == Material.FIRE || block == Blocks.FIRE;
            if (tag.contains("portals")) return state.getMaterial() == Material.PORTAL;
            if (tag.contains("slabs")) return block instanceof BlockSlab;
            if (tag.contains("stairs")) return block instanceof BlockStairs;
            if (tag.contains("trapdoors")) return block instanceof BlockTrapDoor;
            if (tag.contains("walls")) return block instanceof BlockWall;
            return false;
        }
        if ("minecraft:air".equals(entry) || "air".equals(entry)) {
            return block == Blocks.AIR;
        }
        if ("minecraft:water".equals(entry) || "water".equals(entry)) {
            return block instanceof BlockLiquid;
        }
        if ("minecraft:lava".equals(entry) || "lava".equals(entry)) {
            return block == Blocks.LAVA || block == Blocks.FLOWING_LAVA;
        }
        String id = entry.indexOf(':') >= 0 ? entry : "minecraft:" + entry;
        Block resolved = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(id));
        return resolved != null && resolved == block;
    }
}
