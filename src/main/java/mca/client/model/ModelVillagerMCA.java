package mca.client.model;

import mca.core.MCA;
import mca.entity.EntityVillagerMCA;
import mca.entity.EntityZombieVillagerMCA;
import mca.entity.ai.Genetics;
import mca.enums.EnumGender;
import mca.util.RangedWeaponUtil;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.opengl.GL11;

public class ModelVillagerMCA extends ModelBiped {
    private ModelRenderer breasts;
    private final boolean renderFemaleDetails;
    private float partialTicks;

    public void setPartialTicks(float partialTicks) {
        this.partialTicks = partialTicks;
    }

    public ModelVillagerMCA() {
        this(0.0F);
    }

    public ModelVillagerMCA(float modelSize) {
        this(modelSize, true);
    }

    protected ModelVillagerMCA(float modelSize, boolean renderFemaleDetails) {
        super(modelSize, 0.0F, 64, 64);
        this.renderFemaleDetails = renderFemaleDetails;
        breasts = new ModelRenderer(this, 18, 21);
        breasts.addBox(-3F, 0F, -1F, 6, 3, 3, modelSize);
        breasts.setRotationPoint(0F, 3.5F, -3F);
        breasts.setTextureSize(64, 64);
        breasts.mirror = true;
    }

    @Override
    public void setLivingAnimations(EntityLivingBase entity, float limbSwing, float limbSwingAmount, float partialTickTime) {
        this.rightArmPose = ArmPose.EMPTY;
        this.leftArmPose = ArmPose.EMPTY;

        // Use the synchronized attack state so a client cannot keep rendering the bow pose
        // after the server has released the bow.
        if (entity instanceof EntityVillagerMCA && ((EntityVillagerMCA) entity).get(EntityVillagerMCA.IS_CHARGING_RANGED_WEAPON) && isUsingBow(entity)) {
            if (entity.getPrimaryHand() == EnumHandSide.RIGHT) {
                this.rightArmPose = ArmPose.BOW_AND_ARROW;
            } else {
                this.leftArmPose = ArmPose.BOW_AND_ARROW;
            }
        }

        super.setLivingAnimations(entity, limbSwing, limbSwingAmount, partialTickTime);
    }

    private boolean isUsingBow(EntityLivingBase entity) {
        return RangedWeaponUtil.isMcaRangedWeapon(entity.getActiveItemStack()) || RangedWeaponUtil.isMcaRangedWeapon(entity.getHeldItem(EnumHand.MAIN_HAND));
    }

    @Override
    public void render(Entity entity, float swing, float swingAmount, float age, float headYaw, float headPitch, float scale) {
        super.render(entity, swing, swingAmount, age, headYaw, headPitch, scale);
        if (!(entity instanceof EntityVillagerMCA)) {
            if (!(entity instanceof EntityZombieVillagerMCA)) {
                return;
            }

            EntityZombieVillagerMCA zombie = (EntityZombieVillagerMCA)entity;
            if (shouldRenderFemaleDetails() && MCA.getConfig().enableBoobs && zombie.getGenderForMCA() == EnumGender.FEMALE && !zombie.isChild() && zombie.getItemStackFromSlot(EntityEquipmentSlot.CHEST) == ItemStack.EMPTY) {
                renderBreasts(scale, 0.5F);
            }
            return;
        }

        EntityVillagerMCA villager = (EntityVillagerMCA)entity;
        if (shouldRenderFemaleDetails() && MCA.getConfig().enableBoobs && EnumGender.byId(villager.get(EntityVillagerMCA.GENDER)) == EnumGender.FEMALE && !villager.isChild() && villager.getItemStackFromSlot(EntityEquipmentSlot.CHEST) == ItemStack.EMPTY) {
            float breastSize = villager.getGenetics().getGene(Genetics.BREAST);
            if (breastSize > 0.0F) {
                renderBreasts(scale, MathHelper.clamp(breastSize, 0.0F, 1.0F));
            }
        }
    }

    @Override
    public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks,
                                  float netHeadYaw, float headPitch, float scaleFactor, Entity entityIn) {
        EntityVillagerMCA villager = entityIn instanceof EntityVillagerMCA ? (EntityVillagerMCA) entityIn : null;
        boolean babyPose = villager != null && villager.isChild() && !villager.isRiding();
        boolean previousRiding = this.isRiding;
        if (babyPose) {
            // 对应 26.2 MCAModelMorphology.BabyPose：婴儿使用趴卧/爬行姿态。
            limbSwing = MathHelper.cos(ageInTicks / 9.0F) * 3.0F;
            limbSwingAmount = MathHelper.sin(ageInTicks / 12.0F);
            netHeadYaw = netHeadYaw + MathHelper.sin(ageInTicks / 2.0F);
            this.isRiding = true;
        }
        super.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scaleFactor, entityIn);
        if (babyPose) {
            this.isRiding = previousRiding;
        }
        if (villager == null) {
            return;
        }
        int animation = villager.getInteractionAnimation();
        int ticks = villager.getInteractionAnimationTicks();
        if (animation != 0 && ticks > 0) {
            float progress = MathHelper.clamp(1.0F - (ticks - 0.5F) / 30.0F, 0.0F, 1.0F);
            float wave = MathHelper.sin(progress * (float) Math.PI);
            switch (animation) {
                case EntityVillagerMCA.ANIMATION_NOD:
                    bipedHead.rotateAngleX += wave * 0.45F;
                    break;
                case EntityVillagerMCA.ANIMATION_SHAKE:
                    bipedHead.rotateAngleY += MathHelper.sin(progress * 14.0F) * wave * 0.55F;
                    break;
                case EntityVillagerMCA.ANIMATION_HUG:
                    bipedRightArm.rotateAngleX = -1.15F + wave * 0.2F;
                    bipedLeftArm.rotateAngleX = -1.15F + wave * 0.2F;
                    bipedRightArm.rotateAngleZ = -0.55F * wave;
                    bipedLeftArm.rotateAngleZ = 0.55F * wave;
                    bipedHead.rotateAngleZ += wave * 0.12F;
                    break;
                case EntityVillagerMCA.ANIMATION_KISS:
                    bipedHead.rotateAngleX += wave * 0.3F;
                    bipedHead.rotateAngleY += wave * 0.12F;
                    bipedRightArm.rotateAngleX = -0.65F * wave;
                    bipedLeftArm.rotateAngleX = -0.65F * wave;
                    break;
                case EntityVillagerMCA.ANIMATION_CHEER:
                    bipedRightArm.rotateAngleX = -2.25F + wave * 0.45F;
                    bipedLeftArm.rotateAngleX = -2.25F + wave * 0.45F;
                    bipedRightArm.rotateAngleZ = -0.25F * wave;
                    bipedLeftArm.rotateAngleZ = 0.25F * wave;
                    bipedHead.rotateAngleX -= wave * 0.22F;
                    break;
                case EntityVillagerMCA.ANIMATION_GIFT:
                    bipedRightArm.rotateAngleX = -1.0F + wave * 0.2F;
                    bipedLeftArm.rotateAngleX = -1.0F + wave * 0.2F;
                    bipedRightArm.rotateAngleZ = -0.2F;
                    bipedLeftArm.rotateAngleZ = 0.2F;
                    bipedHead.rotateAngleX += wave * 0.18F;
                    break;
                default:
                    break;
            }
        }
        float panic = villager.getPanicAnimationProgress(partialTicks);
        if (panic > 0.0F) {
            // 对应 26.2 VillagerPlayerModel 的惊慌挥臂动画。
            float radians = (float) Math.PI / 180.0F;
            float armRaise = ((float) Math.sin(ageInTicks / 5.0F) * 30.0F - 180.0F
                    + (float) Math.sin(ageInTicks / 3.0F) * 3.0F) * radians;
            float sideways = ((float) Math.sin(ageInTicks / 2.0F) * 12.0F - 17.0F) * radians;
            bipedLeftArm.rotateAngleX += (armRaise - bipedLeftArm.rotateAngleX) * panic;
            bipedLeftArm.rotateAngleZ += (-sideways - bipedLeftArm.rotateAngleZ) * panic;
            bipedRightArm.rotateAngleX += (-armRaise - bipedRightArm.rotateAngleX) * panic;
            bipedRightArm.rotateAngleZ += (sideways - bipedRightArm.rotateAngleZ) * panic;
        }
    }

    protected boolean shouldRenderFemaleDetails() {
        return renderFemaleDetails;
    }

    private void renderBreasts(float scale, float rawBreastSize) {
        float scaleX = rawBreastSize * 0.2F + 1.05F;
        float scaleYZ = rawBreastSize * 0.75F + 0.75F;
        float breastY = (float) (5.0F - Math.pow(rawBreastSize, 0.5D) * 2.5D);
        float breastZ = -1.5F + rawBreastSize * 0.25F;
        GL11.glPushMatrix();
        GL11.glTranslated(0.005D, -0.05D + breastY * 0.02D, -0.28D + breastZ * 0.025D);
        GL11.glScaled(1.15D * scaleX, scaleYZ, scaleYZ);
        GL11.glRotatef(60.0F, 1.0F, 0.0F, 0.0F);
        breasts.render(scale);
        GL11.glPopMatrix();
    }
}
