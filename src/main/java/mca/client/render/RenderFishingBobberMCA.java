package mca.client.render;

import mca.entity.EntityFishingBobberMCA;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

public class RenderFishingBobberMCA extends Render<EntityFishingBobberMCA> {
    private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/fishing_hook.png");

    public RenderFishingBobberMCA(RenderManager renderManager) {
        super(renderManager);
    }

    @Override
    public void doRender(EntityFishingBobberMCA entity, double x, double y, double z, float entityYaw, float partialTicks) {
        renderFishingLine(entity, x, y, z, partialTicks);
        GlStateManager.pushMatrix();
        GlStateManager.translate((float) x, (float) y + 0.15F, (float) z);
        GlStateManager.rotate(-renderManager.playerViewY, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate((renderManager.options.thirdPersonView == 2 ? -1 : 1) * renderManager.playerViewX, 1.0F, 0.0F, 0.0F);
        GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
        GlStateManager.scale(0.5F, 0.5F, 0.5F);
        bindEntityTexture(entity);

        int light = entity.getBrightnessForRender();
        Tessellator tessellator = Tessellator.getInstance();
        net.minecraft.client.renderer.BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_LMAP_COLOR);
        buffer.pos(-0.5D, -0.5D, 0.0D).tex(0.0D, 1.0D).lightmap(light, light).color(1.0F, 1.0F, 1.0F, 1.0F).endVertex();
        buffer.pos(0.5D, -0.5D, 0.0D).tex(1.0D, 1.0D).lightmap(light, light).color(1.0F, 1.0F, 1.0F, 1.0F).endVertex();
        buffer.pos(0.5D, 0.5D, 0.0D).tex(1.0D, 0.0D).lightmap(light, light).color(1.0F, 1.0F, 1.0F, 1.0F).endVertex();
        buffer.pos(-0.5D, 0.5D, 0.0D).tex(0.0D, 0.0D).lightmap(light, light).color(1.0F, 1.0F, 1.0F, 1.0F).endVertex();
        tessellator.draw();

        GlStateManager.popMatrix();
        super.doRender(entity, x, y, z, entityYaw, partialTicks);
    }

    /** 对应 26.2 VillagerFishingLineLayer：绘制村民手中鱼竿到浮漂的钓线。 */
    private void renderFishingLine(EntityFishingBobberMCA entity, double x, double y, double z, float partialTicks) {
        if (entity.getOwnerUuid() == null || entity.world == null) {
            return;
        }
        net.minecraft.entity.Entity owner = null;
        for (net.minecraft.entity.Entity candidate : entity.world.loadedEntityList) {
            if (entity.getOwnerUuid().equals(candidate.getUniqueID())) {
                owner = candidate;
                break;
            }
        }
        if (owner == null) {
            return;
        }
        double bobberX = entity.lastTickPosX + (entity.posX - entity.lastTickPosX) * partialTicks;
        double bobberY = entity.lastTickPosY + (entity.posY - entity.lastTickPosY) * partialTicks;
        double bobberZ = entity.lastTickPosZ + (entity.posZ - entity.lastTickPosZ) * partialTicks;
        double ownerX = owner.lastTickPosX + (owner.posX - owner.lastTickPosX) * partialTicks;
        double ownerY = owner.lastTickPosY + (owner.posY - owner.lastTickPosY) * partialTicks;
        double ownerZ = owner.lastTickPosZ + (owner.posZ - owner.lastTickPosZ) * partialTicks;
        double handX = ownerX + (owner.getLookVec().x * 0.4D);
        double handY = ownerY + owner.getEyeHeight() - 0.1D;
        double handZ = ownerZ + (owner.getLookVec().z * 0.4D);

        GlStateManager.pushMatrix();
        GlStateManager.translate((float) x, (float) y + 0.15F, (float) z);
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        net.minecraft.client.renderer.BufferBuilder buffer = Tessellator.getInstance().getBuffer();
        buffer.begin(GL11.GL_LINES, DefaultVertexFormats.POSITION_COLOR);
        buffer.pos(0.0D, 0.0D, 0.0D).color(0.25F, 0.25F, 0.25F, 1.0F).endVertex();
        buffer.pos(handX - bobberX, handY - bobberY, handZ - bobberZ).color(0.25F, 0.25F, 0.25F, 1.0F).endVertex();
        Tessellator.getInstance().draw();
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.popMatrix();
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityFishingBobberMCA entity) {
        return TEXTURE;
    }
}
