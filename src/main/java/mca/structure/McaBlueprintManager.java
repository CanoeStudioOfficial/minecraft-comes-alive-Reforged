package mca.structure;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import mca.core.minecraft.ItemsMCA;

/** Performs lightweight, server-side recognition for the blueprint catalog. */
public final class McaBlueprintManager {
    private McaBlueprintManager() {
    }

    public static void scan(EntityPlayerMP player) {
        if (!isHoldingBlueprint(player)) {
            return;
        }

        BlockPos playerPos = player.getPosition();
        McaStructure best = null;
        BlockPos bestAnchor = null;
        McaBlueprintAssembler.MatchResult bestResult = null;
        int bestScore = 0;

        for (McaStructure structure : McaStructureRegistry.all()) {
            for (int dx = -8; dx <= 8; dx += 4) {
                for (int dz = -8; dz <= 8; dz += 4) {
                    BlockPos anchor = playerPos.add(dx, 0, dz);
                    McaBlueprintAssembler.MatchResult result = McaBlueprintAssembler.match(player.world, structure, anchor, 8);
                    int score = result.getTotalMatches() + result.getMatchedLayers() * 4;
                    if (result.isMultiLayerMatch() && score > bestScore) {
                        bestScore = score;
                        bestResult = result;
                        best = structure;
                        bestAnchor = anchor;
                    }
                }
            }
        }

        if (best == null || bestResult == null || bestResult.getTotalMatches() < 8) {
            player.sendMessage(new TextComponentTranslation("blueprint.scan.none"));
        } else {
            player.sendMessage(new TextComponentTranslation("blueprint.scan.found", best.getId(), best.getWidth(), best.getHeight(), best.getLength(), bestResult.getTotalMatches()));
            player.sendMessage(new TextComponentTranslation("blueprint.scan.layers",
                    bestResult.getMatchedLayers(), bestResult.getTotalLayers()));
        }
    }

    private static boolean isHoldingBlueprint(EntityPlayerMP player) {
        return player.getHeldItemMainhand().getItem() == ItemsMCA.BLUEPRINT
                || player.getHeldItemMainhand().getItem() == ItemsMCA.BOOK_BLUEPRINT
                || player.getHeldItemOffhand().getItem() == ItemsMCA.BLUEPRINT
                || player.getHeldItemOffhand().getItem() == ItemsMCA.BOOK_BLUEPRINT;
    }

}
