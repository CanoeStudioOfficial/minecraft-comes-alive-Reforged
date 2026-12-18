package mca.client.render;

import mca.client.model.ModelTombstone;
import mca.tile.TileTombstone;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.util.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** Renders the 5.3.1 stone model and the TileTombstone inscription on its face. */
public class RenderTombstone extends TileEntitySpecialRenderer<TileTombstone> {
    private static final ResourceLocation TEXTURE = new ResourceLocation("mca:textures/blocks/tombstone.png");
    private final ModelTombstone model = new ModelTombstone();

    @Override
    public void render(TileTombstone tile, double x, double y, double z, float partialTicks,
                       int destroyStage, float alpha) {
        if (tile.getBlockType() instanceof mca.blocks.BlockHeadstone) {
            renderHeadstone(tile, (mca.blocks.BlockHeadstone) tile.getBlockType(), x, y, z);
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(x + 0.5F, y + 1.59F, z + 0.53F);
        GlStateManager.rotate(-rotationForMeta(tile.getBlockMetadata()), 0.0F, 1.0F, 0.0F);
        GlStateManager.translate(0.0F, 0.5F, 0.0F);
        GlStateManager.scale(1.4F, 1.4F, 1.4F);

        bindTexture(TEXTURE);
        GlStateManager.pushMatrix();
        GlStateManager.scale(1.0F, -1.0F, -1.0F);
        model.renderTombstone(0.0625F);
        GlStateManager.popMatrix();

        FontRenderer font = getFontRenderer();
        GlStateManager.translate(0.0F, -1.15F, 0.07F);
        GlStateManager.scale(0.017F / 2.0F, -0.017F / 2.0F, 0.017F / 2.0F);
        GlStateManager.glNormal3f(0.0F, 0.0F, -0.017F);
        GlStateManager.depthMask(false);
        drawInscription(tile, font, 80, 80);
        GlStateManager.depthMask(true);
        GlStateManager.popMatrix();
    }

    private void renderHeadstone(TileTombstone tile, mca.blocks.BlockHeadstone block, double x, double y, double z) {
        net.minecraft.util.EnumFacing facing = net.minecraft.util.EnumFacing.NORTH;
        if (tile.getWorld() != null) {
            try {
                facing = tile.getWorld().getBlockState(tile.getPos()).getValue(mca.blocks.BlockHeadstone.FACING);
            } catch (Exception ignored) {
            }
        }
        float rotation;
        switch (facing) {
            case EAST:
                rotation = 90.0F;
                break;
            case SOUTH:
                rotation = 180.0F;
                break;
            case WEST:
                rotation = 270.0F;
                break;
            case NORTH:
            default:
                rotation = 0.0F;
                break;
        }

        GlStateManager.pushMatrix();
        GlStateManager.translate(x + 0.5D, y + block.getTextY(), z + 0.5D);
        GlStateManager.rotate(rotation, 0.0F, 1.0F, 0.0F);
        GlStateManager.translate(0.0D, 0.0D, -block.getTextZ());
        GlStateManager.scale(1.0F / 96.0F, -1.0F / 96.0F, 1.0F / 96.0F);
        GlStateManager.depthMask(false);

        FontRenderer font = getFontRenderer();
        drawInscription(tile, font, block.getLineWidth(), block.getMaxTextHeight());

        GlStateManager.depthMask(true);
        GlStateManager.popMatrix();
    }

    private void drawInscription(TileTombstone tile, FontRenderer font, int lineWidth, int maxTextHeight) {
        String display = tile.getDisplayText();
        if (display == null || display.isEmpty()) {
            return;
        }
        int maxLines = Math.max(1, maxTextHeight / 10);
        List<String> lines = wrapLines(font, display, Math.max(10, lineWidth));
        if (lines.size() > maxLines) {
            lines = lines.subList(0, maxLines);
        }
        int startY = -(lines.size() * 10) / 2;
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            font.drawString(line, -font.getStringWidth(line) / 2, startY + i * 10, 0x000000);
        }
    }

    private static List<String> wrapLines(FontRenderer font, String text, int maxWidth) {
        List<String> lines = new ArrayList<>();
        for (String paragraph : text.split("\n", -1)) {
            if (paragraph.isEmpty()) {
                lines.add("");
            } else {
                lines.addAll(font.listFormattedStringToWidth(paragraph, maxWidth));
            }
        }
        return lines;
    }

    private float rotationForMeta(int meta) {
        return meta * 360.0F / 16.0F;
    }
}
