package mca.client.render;

import mca.client.model.ModelCrib;
import mca.entity.EntityCribMCA;
import mca.items.CribColor;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;

public class RenderCribMCA extends Render<EntityCribMCA> {
    private final ModelCrib model = new ModelCrib();

    public RenderCribMCA(RenderManager renderManager) {
        super(renderManager);
        shadowSize = 0.75F;
    }

    @Override
    public void doRender(EntityCribMCA entity, double x, double y, double z, float entityYaw, float partialTicks) {
        GlStateManager.pushMatrix();
        GlStateManager.translate((float) x, (float) y + 0.375F, (float) z);
        GlStateManager.rotate(180.0F - entityYaw, 0.0F, 1.0F, 0.0F);
        GlStateManager.scale(-1.0F, -1.0F, 1.0F);
        GlStateManager.rotate(90.0F, 0.0F, 1.0F, 0.0F);
        bindEntityTexture(entity);
        model.render(entity, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0625F);
        GlStateManager.popMatrix();
        super.doRender(entity, x, y, z, entityYaw, partialTicks);
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityCribMCA entity) {
        String wood = entity.getWood().getId();
        String color = CribColor.name(entity.getColor());
        return new ResourceLocation("mca", "textures/entity/crib/" + wood + "_" + color + ".png");
    }
}
