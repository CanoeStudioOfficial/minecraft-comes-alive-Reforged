package mca.client.render;

import mca.client.gui.GuiBlueprint;
import mca.client.gui.GuiBuildingPolymorph;
import mca.items.ItemBlueprint;
import mca.structure.McaBlueprintPlacer;
import mca.structure.McaStructure;
import mca.structure.McaStructureRegistry;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;

/**
 * 蓝图放置预览覆盖层：手持已选结构的蓝图物品时在世界中渲染半透明方块预览与包围盒边界。
 */
public class BlueprintPreviewRenderer {
    private static final int MAX_PREVIEW_BLOCKS = 1200;

    @SubscribeEvent
    public void onRenderWorldLast(RenderWorldLastEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayer player = mc.player;
        if (player == null || mc.world == null) {
            return;
        }
        if (mc.currentScreen instanceof GuiBlueprint || mc.currentScreen instanceof GuiBuildingPolymorph) {
            return;
        }
        ItemStack stack = findBlueprintStack(player);
        if (stack == null) {
            return;
        }
        NBTTagCompound tag = stack.getTagCompound();
        String structureId = tag == null ? null : tag.getString(ItemBlueprint.TAG_STRUCTURE);
        if (structureId == null || structureId.isEmpty()) {
            return;
        }
        McaStructure structure = McaStructureRegistry.get(structureId);
        if (structure == null) {
            return;
        }
        BlockPos anchor = computeAnchor(mc, player, event.getPartialTicks());
        McaBlueprintPlacer.Rotation rotation = rotationFor(player.getHorizontalFacing());
        boolean mirror = player.isSneaking();

        double cameraX = mc.getRenderManager().viewerPosX;
        double cameraY = mc.getRenderManager().viewerPosY;
        double cameraZ = mc.getRenderManager().viewerPosZ;

        GlStateManager.pushMatrix();
        GlStateManager.translate(-cameraX, -cameraY, -cameraZ);
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableDepth();
        GlStateManager.disableCull();

        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(7, DefaultVertexFormats.POSITION_COLOR);
        int drawn = 0;
        for (McaStructure.ResolvedBlock block : structure.getResolvedBlocks()) {
            int tx = McaBlueprintPlacer.transformX(structure, block.getX(), block.getZ(), rotation, mirror);
            int tz = McaBlueprintPlacer.transformZ(structure, block.getX(), block.getZ(), rotation, mirror);
            int x = anchor.getX() + tx;
            int y = anchor.getY() + block.getY();
            int z = anchor.getZ() + tz;
            minX = Math.min(minX, x);
            minY = Math.min(minY, y);
            minZ = Math.min(minZ, z);
            maxX = Math.max(maxX, x + 1);
            maxY = Math.max(maxY, y + 1);
            maxZ = Math.max(maxZ, z + 1);
            if (drawn < MAX_PREVIEW_BLOCKS) {
                IBlockState state = block.getState();
                if (state.getMaterial() != net.minecraft.block.material.Material.AIR && !state.getMaterial().isLiquid()) {
                    emitCube(buffer, x, y, z, x + 1, y + 1, z + 1, 0x5533CCFF, 0x7744DDFF);
                    drawn++;
                }
            }
        }
        tessellator.draw();

        if (minX != Integer.MAX_VALUE) {
            GlStateManager.tryBlendFuncSeparate(770, 1, 1, 0);
            GL11.glLineWidth(2.0F);
            buffer.begin(1, DefaultVertexFormats.POSITION_COLOR);
            emitBoxLines(buffer, minX - 0.01D, minY - 0.01D, minZ - 0.01D, maxX + 0.01D, maxY + 0.01D, maxZ + 0.01D,
                    0xFF66E0FF);
            emitBoxLines(buffer, anchor.getX(), anchor.getY(), anchor.getZ(),
                    anchor.getX() + 1, anchor.getY() + 1, anchor.getZ() + 1, 0xFFFFCC33);
            tessellator.draw();
            GL11.glLineWidth(1.0F);
        }

        GlStateManager.enableCull();
        GlStateManager.enableDepth();
        GlStateManager.disableBlend();
        GlStateManager.enableTexture2D();
        GlStateManager.popMatrix();
    }

    private static ItemStack findBlueprintStack(EntityPlayer player) {
        ItemStack main = player.getHeldItemMainhand();
        if (main.getItem() instanceof ItemBlueprint) {
            return main;
        }
        ItemStack off = player.getHeldItemOffhand();
        if (off.getItem() instanceof ItemBlueprint) {
            return off;
        }
        return null;
    }

    private static McaBlueprintPlacer.Rotation rotationFor(EnumFacing facing) {
        if (facing == EnumFacing.EAST) {
            return McaBlueprintPlacer.Rotation.CLOCKWISE;
        }
        if (facing == EnumFacing.SOUTH) {
            return McaBlueprintPlacer.Rotation.UPSIDE_DOWN;
        }
        if (facing == EnumFacing.WEST) {
            return McaBlueprintPlacer.Rotation.COUNTERCLOCKWISE;
        }
        return McaBlueprintPlacer.Rotation.NONE;
    }

    private static BlockPos computeAnchor(Minecraft mc, EntityPlayer player, float partialTicks) {
        Vec3d eyes = player.getPositionEyes(partialTicks);
        Vec3d look = player.getLook(partialTicks);
        Vec3d end = new Vec3d(eyes.x + look.x * 8.0D, eyes.y + look.y * 8.0D, eyes.z + look.z * 8.0D);
        RayTraceResult trace = mc.world.rayTraceBlocks(eyes, end, false, true, false);
        if (trace != null && trace.typeOfHit == RayTraceResult.Type.BLOCK) {
            return trace.getBlockPos().offset(trace.sideHit);
        }
        return new BlockPos(Math.floor(player.posX + look.x * 4.0D),
                Math.floor(player.posY + look.y * 4.0D),
                Math.floor(player.posZ + look.z * 4.0D));
    }

    private static void emitCube(BufferBuilder buffer, double x0, double y0, double z0,
                                 double x1, double y1, double z1, int sideColor, int topColor) {
        // bottom/top
        emitQuad(buffer, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, topColor);
        emitQuad(buffer, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, sideColor);
        // north/south
        emitQuad(buffer, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, sideColor);
        emitQuad(buffer, x1, y0, z1, x1, y1, z1, x0, y1, z1, x0, y0, z1, sideColor);
        // west/east
        emitQuad(buffer, x0, y0, z1, x0, y1, z1, x0, y1, z0, x0, y0, z0, sideColor);
        emitQuad(buffer, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, sideColor);
    }

    private static void emitQuad(BufferBuilder buffer, double x0, double y0, double z0,
                                 double x1, double y1, double z1, double x2, double y2, double z2,
                                 double x3, double y3, double z3, int color) {
        float a = ((color >> 24) & 0xFF) / 255.0F;
        float r = ((color >> 16) & 0xFF) / 255.0F;
        float g = ((color >> 8) & 0xFF) / 255.0F;
        float b = (color & 0xFF) / 255.0F;
        buffer.pos(x0, y0, z0).color(r, g, b, a).endVertex();
        buffer.pos(x1, y1, z1).color(r, g, b, a).endVertex();
        buffer.pos(x2, y2, z2).color(r, g, b, a).endVertex();
        buffer.pos(x3, y3, z3).color(r, g, b, a).endVertex();
    }

    private static void emitBoxLines(BufferBuilder buffer, double x0, double y0, double z0,
                                     double x1, double y1, double z1, int color) {
        float a = ((color >> 24) & 0xFF) / 255.0F;
        float r = ((color >> 16) & 0xFF) / 255.0F;
        float g = ((color >> 8) & 0xFF) / 255.0F;
        float b = (color & 0xFF) / 255.0F;
        // 底边
        line(buffer, x0, y0, z0, x1, y0, z0, r, g, b, a);
        line(buffer, x1, y0, z0, x1, y0, z1, r, g, b, a);
        line(buffer, x1, y0, z1, x0, y0, z1, r, g, b, a);
        line(buffer, x0, y0, z1, x0, y0, z0, r, g, b, a);
        // 顶边
        line(buffer, x0, y1, z0, x1, y1, z0, r, g, b, a);
        line(buffer, x1, y1, z0, x1, y1, z1, r, g, b, a);
        line(buffer, x1, y1, z1, x0, y1, z1, r, g, b, a);
        line(buffer, x0, y1, z1, x0, y1, z0, r, g, b, a);
        // 竖边
        line(buffer, x0, y0, z0, x0, y1, z0, r, g, b, a);
        line(buffer, x1, y0, z0, x1, y1, z0, r, g, b, a);
        line(buffer, x1, y0, z1, x1, y1, z1, r, g, b, a);
        line(buffer, x0, y0, z1, x0, y1, z1, r, g, b, a);
    }

    private static void line(BufferBuilder buffer, double x0, double y0, double z0,
                             double x1, double y1, double z1, float r, float g, float b, float a) {
        buffer.pos(x0, y0, z0).color(r, g, b, a).endVertex();
        buffer.pos(x1, y1, z1).color(r, g, b, a).endVertex();
    }
}
