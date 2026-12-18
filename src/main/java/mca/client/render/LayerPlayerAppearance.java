package mca.client.render;

import mca.appearance.AppearanceStyle;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * 玩家现代外观渲染层：当客户端收到玩家外观同步后，使用动态合成贴图覆盖渲染玩家模型。
 */
@SideOnly(Side.CLIENT)
public class LayerPlayerAppearance implements LayerRenderer<AbstractClientPlayer> {
    private final RenderPlayer renderer;

    public LayerPlayerAppearance(RenderPlayer renderer) {
        this.renderer = renderer;
    }

    @Override
    public void doRenderLayer(AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                              float partialTicks, float ageInTicks, float netHeadYaw, float headPitch, float scale) {
        if (!PlayerAppearanceClient.hasStyle(player.getUniqueID())) {
            return;
        }
        AppearanceStyle style = PlayerAppearanceClient.getStyle(player);
        ResourceLocation texture = PlayerAppearanceTextureCache.getTexture(player.getUniqueID(), style);
        if (texture == null) {
            return;
        }
        GlStateManager.enableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enablePolygonOffset();
        GlStateManager.doPolygonOffset(-1.0F, -1.0F);
        renderer.bindTexture(texture);
        renderer.getMainModel().render(player, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale);
        GlStateManager.disablePolygonOffset();
        GlStateManager.disableBlend();
    }

    @Override
    public boolean shouldCombineTextures() {
        return false;
    }
}
