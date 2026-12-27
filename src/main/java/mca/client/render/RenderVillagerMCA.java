package mca.client.render;

import mca.client.gui.GuiVillagerEditor;
import mca.client.model.ModelVillagerMCA;
import mca.core.MCA;
import mca.entity.EntityVillagerMCA;
import mca.enums.EnumGender;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderBiped;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.layers.LayerBipedArmor;
import net.minecraft.client.renderer.entity.layers.LayerHeldItem;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

public class RenderVillagerMCA<T extends EntityVillagerMCA> extends RenderBiped<EntityVillagerMCA> {
    private static final ResourceLocation gui = new ResourceLocation("mca:textures/gui.png");
    private static final float LABEL_SCALE = 0.027F;

    public RenderVillagerMCA(RenderManager manager) {
        super(manager, new ModelVillagerMCA(), 0.5F);
        this.addLayer(new LayerBipedArmor(this));
        this.addLayer(new LayerHeldItem(this));
    }

    @Override
    protected void preRenderCallback(EntityVillagerMCA villager, float partialTickTime) {
        if (villager.isChild()) {
            float scaleForAge = villager.getRenderScaleForAge();
            GlStateManager.scale(scaleForAge, scaleForAge, scaleForAge);
            if (!villager.isRiding()) {
                // 对应 26.2 applyBodyScale：婴儿趴卧姿态抬升身体中心。
                GlStateManager.translate(0.0F, 0.6F, 0.0F);
            }
        }

        float horizontal = villager.getTraits().getHorizontalScaleFactor() * villager.getGenetics().getHorizontalScaleFactor();
        float vertical = villager.getTraits().getVerticalScaleFactor() * villager.getGenetics().getVerticalScaleFactor();
        if (horizontal != 1.0F || vertical != 1.0F) {
            GlStateManager.scale(horizontal, vertical, horizontal);
        }

        if (villager.isRiding()) {
            GlStateManager.translate(0, 0.5, 0);
        }
    }

    @Override
    public void doRender(EntityVillagerMCA villager, double x, double y, double z, float entityYaw, float partialTicks) {
        if (this.mainModel instanceof ModelVillagerMCA) {
            ((ModelVillagerMCA) this.mainModel).setPartialTicks(partialTicks);
        }
        int animation = villager.getInteractionAnimation();
        int animationTicks = villager.getInteractionAnimationTicks();
        if (animation == 0 || animationTicks <= 0) {
            super.doRender(villager, x, y, z, entityYaw, partialTicks);
            return;
        }

        float progress = 1.0F - (animationTicks - partialTicks) / 30.0F;
        progress = MathHelper.clamp(progress, 0.0F, 1.0F);
        float wave = MathHelper.sin(progress * (float) Math.PI);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        switch (animation) {
            case EntityVillagerMCA.ANIMATION_NOD:
                GlStateManager.rotate(-wave * 18.0F, 1.0F, 0.0F, 0.0F);
                break;
            case EntityVillagerMCA.ANIMATION_SHAKE:
                GlStateManager.rotate(wave * 16.0F * MathHelper.sin(progress * 14.0F), 0.0F, 1.0F, 0.0F);
                break;
            case EntityVillagerMCA.ANIMATION_HUG:
                GlStateManager.translate(0.0F, wave * 0.06F, 0.0F);
                GlStateManager.scale(1.0F + wave * 0.04F, 1.0F + wave * 0.04F, 1.0F + wave * 0.04F);
                break;
            case EntityVillagerMCA.ANIMATION_KISS:
                GlStateManager.translate(0.0F, wave * 0.05F, 0.0F);
                GlStateManager.rotate(wave * 10.0F, 1.0F, 0.0F, 0.0F);
                GlStateManager.scale(1.0F + wave * 0.03F, 1.0F, 1.0F + wave * 0.03F);
                break;
            case EntityVillagerMCA.ANIMATION_CHEER:
                GlStateManager.translate(0.0F, Math.abs(MathHelper.sin(progress * (float) Math.PI * 3.0F)) * 0.15F, 0.0F);
                break;
            case EntityVillagerMCA.ANIMATION_GIFT:
                GlStateManager.translate(0.0F, wave * 0.04F, 0.0F);
                GlStateManager.scale(1.0F + wave * 0.05F, 1.0F, 1.0F + wave * 0.05F);
                break;
            default:
                break;
        }
        GlStateManager.translate(-x, -y, -z);
        super.doRender(villager, x, y, z, entityYaw, partialTicks);
        GlStateManager.popMatrix();
    }

    @Override
    public void renderName(EntityVillagerMCA entity, double x, double y, double z) {
        float modY = entity.isSleeping() ? -1.5F : 0;
        super.renderName(entity, x, y + modY, z);

        if (canRenderName(entity)) {
            if (entity.getHealth() < entity.getMaxHealth()) {
                renderHealth(entity, x, y + modY, z, (int) entity.getHealth(), (int) entity.getMaxHealth());
            }

            if (entity.getCurrentActivity() != null) {
                double d0 = entity.getDistanceSq(this.renderManager.renderViewEntity);
                float f = entity.isSneaking() ? NAME_TAG_RANGE_SNEAK : NAME_TAG_RANGE;
                if (d0 < (double) (f * f)) {
                    this.renderEntityName(entity, x, y - 0.25F + modY , z, "(" + entity.getCurrentActivity() + ")", d0);
                }
            }
        }
    }

    private void renderHealth(EntityVillagerMCA villager, double posX, double posY, double posZ, int currentHealth, int maxHealth) {
        final int redHeartU = 80;
        final int darkHeartU = 96;
        int heartsDrawn = 0;

        if (maxHealth <= 0) return;

        float maxHealthF = (float) maxHealth / 2.0F;
        float currentHealthF = (float) currentHealth / 2.0F;
        int heartsMax = 10;
        int heartsToDraw = (int) ((currentHealthF / maxHealthF) * 10.0F);

        for (int i = 0; i < heartsMax; i++) {
            int heartU = i < heartsToDraw ? redHeartU : darkHeartU;
            heartsDrawn++;

            GlStateManager.pushMatrix();
            GlStateManager.translate((float) posX, (float) posY + villager.height + 1.0F, (float) posZ);
            GlStateManager.rotate(-renderManager.playerViewY, 0.0F, 1.0F, 0.0F);
            GlStateManager.rotate(renderManager.playerViewX, 1.0F, 0.0F, 0.0F);
            GlStateManager.scale(-LABEL_SCALE, -LABEL_SCALE, LABEL_SCALE);
            GlStateManager.disableLighting();
            GlStateManager.depthMask(false);
            GlStateManager.translate(-2.0F, 2.0F, -2.0F);
            
            drawTexturedRectangle(gui, heartsDrawn * 8 - 45, -4, heartU, 0, 16, 16);
            
            GlStateManager.depthMask(true);
            GlStateManager.enableLighting();
            GlStateManager.popMatrix();
        }
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityVillagerMCA villager) {
        return GeneticVillagerTextureCache.getTexture(villager);
    }

    @Override
    protected boolean canRenderName(EntityVillagerMCA entity) {
        net.minecraft.client.entity.EntityPlayerSP player = Minecraft.getMinecraft().player;
        if (player == null) {
            return false;
        }
        return entity.hasCustomName()
                && MCA.getConfig().showNameTags
                && !(Minecraft.getMinecraft().currentScreen instanceof GuiVillagerEditor)
                && player.getDistance(entity) < MCA.getConfig().nameTagDistance
                && !entity.isInvisibleToPlayer(player);
    }

    public static void drawTexturedRectangle(ResourceLocation texture, int x, int y, int u, int v, int width, int height)
    {
        Minecraft.getMinecraft().renderEngine.bindTexture(texture);

        float f = 0.00390625F;
        float f1 = 0.00390625F;

        final Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();

        buffer.begin(7, DefaultVertexFormats.POSITION_TEX);
        buffer.pos(x + 0, y + height, 0.0D).tex((u + 0) * f, ((v + height) * f1)).endVertex();
        buffer.pos(x + width, y + height, 0.0D).tex((u + width) * f, ((v + height) * f1)).endVertex();
        buffer.pos(x + width, y + 0,	0.0D).tex((u + width) * f, ((v + 0) * f1)).endVertex();
        buffer.pos(x + 0, y + 0, 0.0D).tex((u + 0) * f, ((v + 0) * f1)).endVertex();
        tessellator.draw();
    }

    @Override
    protected void renderLivingAt(EntityVillagerMCA entityLiving, double x, double y, double z) {
        if (entityLiving.isEntityAlive() && entityLiving.isSleeping()) {
            super.renderLivingAt(entityLiving, x + (double)entityLiving.renderOffsetX, y + (double)entityLiving.renderOffsetY, z + (double)entityLiving.renderOffsetZ);
        } else {
            super.renderLivingAt(entityLiving, x, y, z);
        }
    }

    @Override
    protected void applyRotations(EntityVillagerMCA entityLiving, float p_77043_2_, float rotationYaw, float partialTicks) {
        if (entityLiving.isSleeping()) {
            GlStateManager.rotate(entityLiving.getBedOrientationInDegrees(), 0.0F, 1.0F, 0.0F);
            GlStateManager.rotate(this.getDeathMaxRotation(entityLiving), 0.0F, 0.0F, 1.0F);
            GlStateManager.rotate(270.0F, 0.0F, 1.0F, 0.0F);
            rotationYaw = 180.0f;
        }
        super.applyRotations(entityLiving, p_77043_2_, rotationYaw, partialTicks);
    }
}
