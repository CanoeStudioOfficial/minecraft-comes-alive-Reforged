package mca.structure;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/**
 * 多层蓝图匹配器：按楼层逐层比对结构模板与实际建筑，输出每层匹配情况。
 */
public final class McaBlueprintAssembler {
    private McaBlueprintAssembler() {
    }

    public static MatchResult match(World world, McaStructure structure, BlockPos anchor, int samplePerLayer) {
        List<Integer> layers = structure.getLayers();
        List<LayerMatch> layerMatches = new ArrayList<>();
        int total = 0;
        int matchedLayers = 0;
        for (Integer layerY : layers) {
            List<McaStructure.ResolvedBlock> layerBlocks = structure.getResolvedBlocksInLayer(layerY);
            if (layerBlocks.isEmpty()) {
                continue;
            }
            int sampleSize = Math.min(Math.max(1, samplePerLayer), layerBlocks.size());
            int stride = Math.max(1, layerBlocks.size() / sampleSize);
            int matches = 0;
            int checked = 0;
            for (int i = 0; i < layerBlocks.size() && checked < sampleSize; i += stride) {
                McaStructure.ResolvedBlock expected = layerBlocks.get(i);
                BlockPos target = anchorFor(anchor, structure, expected);
                if (expected.matches(world.getBlockState(target))) {
                    matches++;
                }
                checked++;
            }
            boolean layerMatched = checked > 0 && matches * 100 / checked >= 55;
            if (layerMatched) {
                matchedLayers++;
            }
            total += matches;
            layerMatches.add(new LayerMatch(layerY, matches, checked, layerMatched));
        }
        return new MatchResult(total, matchedLayers, layers.size(), layerMatches);
    }

    public static BlockPos anchorFor(BlockPos anchor, McaStructure structure, McaStructure.ResolvedBlock expected) {
        return new BlockPos(
                anchor.getX() - structure.getWidth() / 2 + expected.getX(),
                anchor.getY() - 1 + expected.getY(),
                anchor.getZ() - structure.getLength() / 2 + expected.getZ());
    }

    public static final class MatchResult {
        private final int totalMatches;
        private final int matchedLayers;
        private final int totalLayers;
        private final List<LayerMatch> layers;

        private MatchResult(int totalMatches, int matchedLayers, int totalLayers, List<LayerMatch> layers) {
            this.totalMatches = totalMatches;
            this.matchedLayers = matchedLayers;
            this.totalLayers = totalLayers;
            this.layers = layers;
        }

        public int getTotalMatches() {
            return totalMatches;
        }

        public int getMatchedLayers() {
            return matchedLayers;
        }

        public int getTotalLayers() {
            return totalLayers;
        }

        public List<LayerMatch> getLayers() {
            return layers;
        }

        public boolean isMultiLayerMatch() {
            return matchedLayers >= 2;
        }
    }

    public static final class LayerMatch {
        private final int layerY;
        private final int matches;
        private final int checked;
        private final boolean matched;

        private LayerMatch(int layerY, int matches, int checked, boolean matched) {
            this.layerY = layerY;
            this.matches = matches;
            this.checked = checked;
            this.matched = matched;
        }

        public int getLayerY() {
            return layerY;
        }

        public int getMatches() {
            return matches;
        }

        public int getChecked() {
            return checked;
        }

        public boolean isMatched() {
            return matched;
        }
    }
}
