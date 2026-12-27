package mca.client.gui;

import mca.village.BuildingType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/**
 * 1.12 版 BlueprintMapRenderer：绘制地形、房间填充、建筑外壳/边界、图标、连接体与玩家指针，
 * 并返回鼠标悬停目标。
 */
public final class BlueprintMapRenderer {
    public static final class Hover {
        public BlueprintMapGeometry.Footprint footprint;
        public BlueprintMapGeometry.Structure structure;
        public BlueprintMapGeometry.Icon icon;
        public BlockPos cell;
        public int floorOrdinal;

        public boolean hasBuilding() {
            return structure != null || footprint != null || icon != null;
        }
    }

    public Hover render(Minecraft mc, World world, BlueprintMapViewport viewport, BlueprintMapGeometry geometry,
                        int floorOrdinal, boolean showTerrain, boolean showIcons, boolean showPlayerHead,
                        EntityPlayer player, BlueprintTerrainRenderer terrainRenderer, double mouseX, double mouseY) {
        Hover hover = findHover(viewport, geometry, floorOrdinal, showIcons, mouseX, mouseY);
        int mapLeft = (int) Math.ceil(viewport.screenCenterX - viewport.size / 2.0D);
        int mapTop = (int) Math.ceil(viewport.screenCenterY - viewport.size / 2.0D);
        int mapRight = (int) Math.floor(viewport.screenCenterX + viewport.size / 2.0D);
        int mapBottom = (int) Math.floor(viewport.screenCenterY + viewport.size / 2.0D);

        // 地图底色
        Gui.drawRect(mapLeft, mapTop, mapRight, mapBottom, 0xFF101820);

        enableScissor(mc, mapLeft, mapTop, mapRight, mapBottom);
        GlStateManager.pushMatrix();
        GlStateManager.translate(viewport.screenCenterX, viewport.screenCenterY, 0.0D);
        GlStateManager.scale(viewport.scale, viewport.scale, 1.0D);
        GlStateManager.translate(-viewport.worldCenterX, -viewport.worldCenterZ, 0.0D);

        if (showTerrain) {
            terrainRenderer.render(world, viewport, geometry.minX, geometry.maxX, geometry.minZ, geometry.maxZ);
        }

        // 建筑外壳
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 0, 1);
        buffer.begin(7, DefaultVertexFormats.POSITION_COLOR);
        for (BlueprintMapGeometry.Structure structure : geometry.structures) {
            boolean selected = hover.structure == structure || (hover.footprint != null && hover.footprint.building == structure.building)
                    || (hover.icon != null && hover.icon.building == structure.building);
            int shellColor = selected ? 0x66FFFFFF : 0x44000000;
            if (floorOrdinal == BlueprintMapGeometry.ALL_FLOORS) {
                for (List<int[]> spans : structure.floorShellSpans.values()) {
                    emitSpans(buffer, spans, shellColor);
                }
            } else {
                List<int[]> spans = structure.floorShellSpans.get(floorOrdinal);
                if (spans != null) {
                    emitSpans(buffer, spans, shellColor);
                }
            }
        }
        tessellator.draw();

        // 房间足迹填充
        buffer.begin(7, DefaultVertexFormats.POSITION_COLOR);
        for (BlueprintMapGeometry.Footprint footprint : geometry.footprints) {
            if (floorOrdinal != BlueprintMapGeometry.ALL_FLOORS && footprint.floorOrdinal != floorOrdinal) {
                continue;
            }
            int base = footprint.type == null ? 0xFFFFFFFF : footprint.type.getColorInt();
            int alpha = hover.footprint == footprint ? 0xB8 : 0x66;
            int color = (alpha << 24) | (base & 0x00FFFFFF);
            emitSpans(buffer, footprint.spans, color);
        }
        tessellator.draw();

        // 房间边界与建筑外壳边界
        buffer.begin(7, DefaultVertexFormats.POSITION_COLOR);
        double thickness = Math.max(0.04D, 1.0D / Math.max(0.25D, viewport.scale));
        for (BlueprintMapGeometry.Footprint footprint : geometry.footprints) {
            if (floorOrdinal != BlueprintMapGeometry.ALL_FLOORS && footprint.floorOrdinal != floorOrdinal) {
                continue;
            }
            boolean selected = hover.footprint == footprint;
            int color = selected ? 0xFFFFFFFF : 0xC0101010;
            emitEdges(buffer, footprint.borderEdges, color, thickness * (selected ? 1.5D : 0.75D));
        }
        for (BlueprintMapGeometry.Structure structure : geometry.structures) {
            boolean selected = hover.structure == structure;
            int color = selected ? 0xFFFFFFFF : 0xAA151515;
            emitEdges(buffer, structure.borderEdges, color, thickness * (selected ? 1.4D : 0.9D));
        }
        tessellator.draw();

        // 悬停格子高亮
        if (hover.cell != null && viewport.containsInner(mouseX, mouseY)) {
            int x = hover.cell.getX();
            int z = hover.cell.getZ();
            buffer.begin(7, DefaultVertexFormats.POSITION_COLOR);
            emitRect(buffer, x, z, x + 1, z + 1, 0x55FFFFFF);
            emitEdges(buffer, java.util.Collections.singletonList(new int[]{x, z, x + 1, z}), 0xFFFFFFFF, thickness * 1.3D);
            emitEdges(buffer, java.util.Collections.singletonList(new int[]{x, z + 1, x + 1, z + 1}), 0xFFFFFFFF, thickness * 1.3D);
            emitEdges(buffer, java.util.Collections.singletonList(new int[]{x, z, x, z + 1}), 0xFFFFFFFF, thickness * 1.3D);
            emitEdges(buffer, java.util.Collections.singletonList(new int[]{x + 1, z, x + 1, z + 1}), 0xFFFFFFFF, thickness * 1.3D);
            tessellator.draw();
        }
        GlStateManager.disableBlend();
        GlStateManager.enableTexture2D();
        GlStateManager.popMatrix();

        // 图标（屏幕空间保持恒定大小）
        if (showIcons) {
            for (BlueprintMapGeometry.Icon icon : geometry.icons) {
                if (floorOrdinal != BlueprintMapGeometry.ALL_FLOORS && icon.floorOrdinal != floorOrdinal) {
                    continue;
                }
                double sx = viewport.screenX(icon.x);
                double sy = viewport.screenY(icon.z);
                if (sx < mapLeft - 12 || sx > mapRight + 12 || sy < mapTop - 12 || sy > mapBottom + 12) {
                    continue;
                }
                double size = 13.6D * icon.scale * (hover.icon == icon ? 1.15D : 1.0D);
                BlueprintIcons.drawBuildingIcon(mc, sx - size / 2.0D, sy - size / 2.0D, icon.type, size);
            }
        }

        // 连接体标记
        if (floorOrdinal != BlueprintMapGeometry.ALL_FLOORS) {
            for (BlueprintMapGeometry.ConnectorMarker marker : geometry.connectors) {
                if (marker.floorOrdinal != floorOrdinal) {
                    continue;
                }
                double sx = viewport.screenX(marker.connector.getPos().getX() + 0.5D);
                double sy = viewport.screenY(marker.connector.getPos().getZ() + 0.5D);
                String symbol = connectorSymbol(marker.connector.getType());
                int color = connectorColor(marker.connector.getType());
                mc.fontRenderer.drawStringWithShadow(symbol, (float) (sx - mc.fontRenderer.getStringWidth(symbol) / 2.0F),
                        (float) (sy - 4.0D), color);
            }
        }

        // 玩家指针/头像
        if (player != null) {
            double px = viewport.clampMarkerX(viewport.screenX(player.posX));
            double py = viewport.clampMarkerY(viewport.screenY(player.posZ));
            if (showPlayerHead && player instanceof net.minecraft.client.entity.AbstractClientPlayer) {
                mc.getTextureManager().bindTexture(((net.minecraft.client.entity.AbstractClientPlayer) player).getLocationSkin());
                GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
                Gui.drawScaledCustomSizeModalRect((int) Math.round(px - 4.0D), (int) Math.round(py - 4.0D),
                        8, 8, 8, 8, 8, 8, 64, 64);
                drawMarkerBorder(mc, (int) Math.round(px - 4.0D), (int) Math.round(py - 4.0D), 8, 8);
            } else {
                Gui.drawRect((int) px - 3, (int) py - 3, (int) px + 4, (int) py + 4, 0xFFFFFFFF);
                Gui.drawRect((int) px - 2, (int) py - 2, (int) px + 3, (int) py + 3, 0xFF33CCFF);
            }
        }

        disableScissor();
        return hover;
    }

    public static Hover findHover(BlueprintMapViewport viewport, BlueprintMapGeometry geometry, int floorOrdinal,
                                  boolean showIcons, double mouseX, double mouseY) {
        Hover hover = new Hover();
        if (!viewport.containsInner(mouseX, mouseY)) {
            return hover;
        }
        BlockPos cell = viewport.cellAt(mouseX, mouseY);
        hover.cell = cell;
        hover.floorOrdinal = floorOrdinal;
        int x = cell.getX();
        int z = cell.getZ();
        if (showIcons) {
            BlueprintMapGeometry.Icon icon = geometry.iconNear(viewport.worldX(mouseX), viewport.worldZ(mouseY), floorOrdinal);
            if (icon != null) {
                hover.icon = icon;
            }
        }
        if (floorOrdinal == BlueprintMapGeometry.ALL_FLOORS) {
            hover.footprint = geometry.footprintAtAnyFloor(x, z);
            hover.structure = geometry.structureAt(BlueprintMapGeometry.ALL_FLOORS, x, z);
        } else {
            hover.footprint = geometry.footprintAt(floorOrdinal, x, z);
            hover.structure = geometry.structureAt(floorOrdinal, x, z);
        }
        if (hover.footprint != null && hover.structure == null) {
            for (BlueprintMapGeometry.Structure structure : geometry.structures) {
                if (structure.building == hover.footprint.building) {
                    hover.structure = structure;
                    break;
                }
            }
        }
        return hover;
    }

    private static String connectorSymbol(String type) {
        if ("door".equals(type)) {
            return "D";
        }
        if ("stair".equals(type) || "ladder".equals(type)) {
            return "^";
        }
        if ("opening".equals(type)) {
            return "o";
        }
        return "+";
    }

    private static int connectorColor(String type) {
        if ("door".equals(type)) {
            return 0xFFFFC857;
        }
        if ("stair".equals(type) || "ladder".equals(type)) {
            return 0xFF7FE7FF;
        }
        return 0xFFB9F6CA;
    }

    private static void drawMarkerBorder(Minecraft mc, int x, int y, int w, int h) {
        Gui.drawRect(x - 1, y - 1, x + w + 1, y, 0xFFFFFFFF);
        Gui.drawRect(x - 1, y + h, x + w + 1, y + h + 1, 0xFFFFFFFF);
        Gui.drawRect(x - 1, y, x, y + h, 0xFFFFFFFF);
        Gui.drawRect(x + w, y, x + w + 1, y + h, 0xFFFFFFFF);
    }

    private static void emitSpans(BufferBuilder buffer, List<int[]> spans, int color) {
        for (int[] span : spans) {
            emitRect(buffer, span[0], span[1], span[2], span[3], color);
        }
    }

    private static void emitRect(BufferBuilder buffer, double x0, double z0, double x1, double z1, int color) {
        float a = ((color >> 24) & 0xFF) / 255.0F;
        float r = ((color >> 16) & 0xFF) / 255.0F;
        float g = ((color >> 8) & 0xFF) / 255.0F;
        float b = (color & 0xFF) / 255.0F;
        buffer.pos(x0, z0, 0.0D).color(r, g, b, a).endVertex();
        buffer.pos(x0, z1, 0.0D).color(r, g, b, a).endVertex();
        buffer.pos(x1, z1, 0.0D).color(r, g, b, a).endVertex();
        buffer.pos(x1, z0, 0.0D).color(r, g, b, a).endVertex();
    }

    private static void emitEdges(BufferBuilder buffer, List<int[]> edges, int color, double thickness) {
        double half = thickness / 2.0D;
        for (int[] edge : edges) {
            int x0 = edge[0];
            int z0 = edge[1];
            int x1 = edge[2];
            int z1 = edge[3];
            if (z0 == z1) {
                emitRect(buffer, Math.min(x0, x1), z0 - half, Math.max(x0, x1), z0 + half, color);
            } else {
                emitRect(buffer, x0 - half, Math.min(z0, z1), x0 + half, Math.max(z0, z1), color);
            }
        }
    }

    public static void enableScissor(Minecraft mc, int left, int top, int right, int bottom) {
        int scale = Math.max(1, mc.displayWidth / Math.max(1, mc.currentScreen == null ? mc.displayWidth : mc.currentScreen.width));
        // 使用窗口缩放比例而不是当前 GuiScreen 缓存，避免缩放分辨率变化时裁剪错位
        net.minecraft.client.gui.ScaledResolution resolution = new net.minecraft.client.gui.ScaledResolution(mc);
        scale = resolution.getScaleFactor();
        int sx = left * scale;
        int sy = mc.displayHeight - bottom * scale;
        int sw = Math.max(0, (right - left) * scale);
        int sh = Math.max(0, (bottom - top) * scale);
        org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_SCISSOR_TEST);
        org.lwjgl.opengl.GL11.glScissor(sx, sy, sw, sh);
    }

    public static void disableScissor() {
        org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_SCISSOR_TEST);
    }
}
