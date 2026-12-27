package mca.client.gui;

import mca.village.BuildingType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;

/**
 * 建筑图标绘制工具，对应 26.2 WidgetUtils.drawBuildingIcon。
 */
public final class BlueprintIcons {
    public static final ResourceLocation TEXTURE = new ResourceLocation("mca", "textures/buildings.png");

    private BlueprintIcons() {
    }

    public static void drawBuildingIcon(Minecraft mc, double x, double y, BuildingType type, double size) {
        if (type == null || !type.isIcon()) {
            return;
        }
        mc.getTextureManager().bindTexture(TEXTURE);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        Gui.drawScaledCustomSizeModalRect((int) Math.round(x), (int) Math.round(y),
                type.getIconU() * 20, type.getIconV() * 20, 20, 20,
                (int) Math.round(size), (int) Math.round(size), 256, 256);
    }
}
