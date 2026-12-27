package mca.structure;

import mca.compat.RetroFutureCompat;
import mca.core.MCA;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** A compact, runtime-ready building definition exported from an old MCEdit schematic. */
public final class McaStructure {
    private String id;
    private int width;
    private int height;
    private int length;
    private String anchor;
    private List<String> palette = new ArrayList<>();
    private List<List<Integer>> blocks = new ArrayList<>();

    private transient List<ResolvedBlock> resolvedBlocks;

    public String getId() {
        return id;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public int getLength() {
        return length;
    }

    public int getBlockCount() {
        return blocks == null ? 0 : blocks.size();
    }

    public List<String> getPalette() {
        return palette == null ? Collections.emptyList() : Collections.unmodifiableList(palette);
    }

    public List<ResolvedBlock> getResolvedBlocksInLayer(int layerY) {
        List<ResolvedBlock> result = new ArrayList<>();
        for (ResolvedBlock block : getResolvedBlocks()) {
            if (block.getY() == layerY) {
                result.add(block);
            }
        }
        return result;
    }

    public List<Integer> getLayers() {
        List<Integer> layers = new ArrayList<>();
        for (ResolvedBlock block : getResolvedBlocks()) {
            if (!layers.contains(block.getY())) {
                layers.add(block.getY());
            }
        }
        Collections.sort(layers);
        return layers;
    }

    public List<ResolvedBlock> getResolvedBlocks() {
        if (resolvedBlocks == null) {
            resolvedBlocks = new ArrayList<>();
            if (blocks == null || palette == null) {
                return resolvedBlocks;
            }

            Set<String> unresolved = new HashSet<>();
            for (List<Integer> entry : blocks) {
                if (entry == null || entry.size() < 5) {
                    continue;
                }

                int paletteIndex = entry.get(3);
                if (paletteIndex < 0 || paletteIndex >= palette.size()) {
                    if (unresolved.add("#" + paletteIndex)) {
                        MCA.getLog().warn("Skipping invalid palette index {} in structure {}", paletteIndex, id);
                    }
                    continue;
                }

                String paletteEntry = palette.get(paletteIndex);
                int legacyMeta = entry.get(4) == null ? 0 : entry.get(4);
                IBlockState state = RetroFutureCompat.resolveBlockState(paletteEntry, legacyMeta);
                if (state == null) {
                    if (unresolved.add(paletteEntry)) {
                        MCA.getLog().warn("Skipping unresolved block '{}' in structure {}", paletteEntry, id);
                    }
                    continue;
                }

                resolvedBlocks.add(new ResolvedBlock(entry.get(0), entry.get(1), entry.get(2), state));
            }
        }
        return resolvedBlocks;
    }

    public static final class ResolvedBlock {
        private final int x;
        private final int y;
        private final int z;
        private final IBlockState state;
        private final Block block;
        private final int meta;

        private ResolvedBlock(int x, int y, int z, IBlockState state) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.state = state;
            this.block = state.getBlock();
            this.meta = block.getMetaFromState(state);
        }

        public int getX() {
            return x;
        }

        public int getY() {
            return y;
        }

        public int getZ() {
            return z;
        }

        public Block getBlock() {
            return block;
        }

        public IBlockState getState() {
            return state;
        }

        public boolean matches(IBlockState actual) {
            return actual != null && actual.getBlock() == block && block.getMetaFromState(actual) == meta;
        }
    }
}
