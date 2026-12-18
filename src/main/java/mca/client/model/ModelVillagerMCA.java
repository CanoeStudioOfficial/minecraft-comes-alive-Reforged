package mca.client.model;

import mca.entity.EntityVillagerMCA;
import mca.entity.EntityZombieVillagerMCA;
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
            if (shouldRenderFemaleDetails() && zombie.getGenderForMCA() == EnumGender.FEMALE && !zombie.isChild() && zombie.getItemStackFromSlot(EntityEquipmentSlot.CHEST) == ItemStack.EMPTY) {
                renderBreasts(scale);
            }
            return;
        }

        EntityVillagerMCA villager = (EntityVillagerMCA)entity;
        if (shouldRenderFemaleDetails() && EnumGender.byId(villager.get(EntityVillagerMCA.GENDER)) == EnumGender.FEMALE && !villager.isChild() && villager.getItemStackFromSlot(EntityEquipmentSlot.CHEST) == ItemStack.EMPTY) {
            renderBreasts(scale);
        }
    }

    @Override
    public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks,
                                  float netHeadYaw, float headPitch, float scaleFactor, Entity entityIn) {
        super.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scaleFactor, entityIn);
        if (!(entityIn instanceof EntityVillagerMCA)) {
            return;
        }
        EntityVillagerMCA villager = (EntityVillagerMCA) entityIn;
        int animation = villager.getInteractionAnimation();
        int ticks = villager.getInteractionAnimationTicks();
        if (animation == 0 || ticks <= 0) {
            return;
        }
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

    protected boolean shouldRenderFemaleDetails() {
        return renderFemaleDetails;
    }

    private void renderBreasts(float scale) {
        GL11.glPushMatrix();
        GL11.glTranslated(0.005D, -0.05D, -0.28D);
        GL11.glScaled(1.15D, 1.0D, 1.0D);
        GL11.glRotatef(60.0F, 1.0F, 0.0F, 0.0F);
        breasts.render(scale);
        GL11.glPopMatrix();
    }
}
