package mca.compat;

import com.canoestudio.retrofuturecore.goat.EntityGoat;
import com.canoestudio.retrofuturevillageandpillage.ModConfig;
import com.canoestudio.retrofuturevillageandpillage.RetroFutureVillageAndPillage;
import com.canoestudio.retrofuturevillageandpillage.block.ModSounds;
import com.canoestudio.retrofuturevillageandpillage.crossbow.ItemCrossbow;
import com.canoestudio.retrofuturevillageandpillage.illager.Crossbows;
import com.canoestudio.retrofuturevillageandpillage.illager.EntityPillager;
import com.canoestudio.retrofuturevillageandpillage.illager.EntityRavager;
import com.canoestudio.retrofuturevillageandpillage.raid.RaiderData;
import com.canoestudio.retrofuturevillageandpillage.raid.Raids;
import mca.core.MCA;
import mca.entity.EntityBanditMCA;
import mca.entity.EntityVillagerMCA;
import mca.entity.EntityZombieVillagerMCA;
import mca.util.RangedWeaponUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

import java.util.Arrays;

final class RetroFutureCompatCalls {
    private static final String CONVERTED_TAG = "MCAConvertedRaidBandit";
    private static final ResourceLocation VINDICATOR_ID = new ResourceLocation("minecraft", "vindication_illager");

    private RetroFutureCompatCalls() {
    }

    static void postInit() {
        registerBanditAsRaider();
    }

    /**
     * 让 RetroFuture 的袭击系统把 MCA 强盗当作灾厄村民：
     * 可在波次中被招募、被铃铛显形，并被村民/铁傀儡畏惧。
     */
    private static void registerBanditAsRaider() {
        String banditId = MCA.MODID + ":bandit_mca";
        String[] current = ModConfig.raids.extraRaiders;
        if (current == null) {
            ModConfig.raids.extraRaiders = new String[] {banditId};
        } else {
            for (String name : current) {
                if (name != null && banditId.equalsIgnoreCase(name.trim())) {
                    return;
                }
            }
            String[] updated = Arrays.copyOf(current, current.length + 1);
            updated[current.length] = banditId;
            ModConfig.raids.extraRaiders = updated;
        }
        Raids.reloadConfig();
    }

    static boolean isRaider(EntityLivingBase entity) {
        return Raids.isRaider(entity);
    }

    static boolean isGoat(Entity entity) {
        return entity instanceof EntityGoat;
    }

    static ItemStack getPillagerCrossbow(EntityLivingBase entity) {
        ItemStack stack = Crossbows.newCrossbow();
        return stack == null ? ItemStack.EMPTY : stack;
    }

    static boolean isCrossbow(ItemStack stack) {
        return !stack.isEmpty() && Crossbows.isCrossbow(stack);
    }

    static void setCrossbowLoaded(ItemStack stack, boolean loaded) {
        if (isCrossbow(stack)) {
            Crossbows.setCharged(stack, loaded);
        }
    }

    static boolean shootCrossbow(EntityVillagerMCA entity, ItemStack stack, EntityLivingBase target) {
        if (!isCrossbow(stack)) {
            return false;
        }

        World world = entity.world;
        EntityArrow arrow = ItemCrossbow.arrow(world, entity, stack, new ItemStack(Items.ARROW));
        if (arrow == null) {
            return false;
        }

        double dx = target.posX - entity.posX;
        double dy = target.getEntityBoundingBox().minY + target.height * 0.4F - arrow.posY;
        double dz = target.posZ - entity.posZ;
        double horizontal = MathHelper.sqrt(dx * dx + dz * dz);
        arrow.shoot(dx, dy + horizontal * 0.2D, dz, 1.6F, 14 - world.getDifficulty().getId() * 4);
        arrow.pickupStatus = EntityArrow.PickupStatus.CREATIVE_ONLY;
        world.spawnEntity(arrow);

        if (stack.isItemStackDamageable()) {
            stack.damageItem(1, entity);
        }
        Crossbows.setCharged(stack, false);

        SoundEvent sound = ModSounds.crossbowShoot;
        if (sound != null) {
            world.playSound(null, entity.posX, entity.posY, entity.posZ, sound, entity.getSoundCategory(),
                    1.0F, 1.0F / (entity.getRNG().nextFloat() * 0.4F + 0.8F));
        }
        return true;
    }

    static void onLivingUpdate(EntityLivingBase entity) {
        addMcaZombieTargetForRavager(entity);
        convertRaiderToBandit(entity);
    }

    private static void addMcaZombieTargetForRavager(EntityLivingBase entity) {
        if (!(entity instanceof EntityRavager) || hasMcaZombieTargetTask((EntityRavager) entity)) {
            return;
        }

        EntityRavager ravager = (EntityRavager) entity;
        ravager.targetTasks.addTask(4, new EntityAINearestMcaZombieTarget(ravager));
    }

    private static boolean hasMcaZombieTargetTask(EntityRavager ravager) {
        for (EntityAITasks.EntityAITaskEntry entry : ravager.targetTasks.taskEntries) {
            EntityAIBase action = entry.action;
            if (action instanceof EntityAINearestMcaZombieTarget) {
                return true;
            }
        }
        return false;
    }

    private static void convertRaiderToBandit(EntityLivingBase entity) {
        if (!(entity instanceof EntityLiving) || entity instanceof EntityVillagerMCA || entity.ticksExisted < 1) {
            return;
        }

        EntityLiving source = (EntityLiving) entity;
        if (source.isDead || source.getEntityData().getBoolean(CONVERTED_TAG)) {
            return;
        }

        boolean pillager = isPillager(source);
        if (!pillager && !isOwnRaidVindicator(source)) {
            return;
        }

        EntityBanditMCA bandit = new EntityBanditMCA(source.world);
        bandit.setPositionAndRotation(source.posX, source.posY, source.posZ, source.rotationYaw, source.rotationPitch);
        bandit.rotationYawHead = source.rotationYawHead;
        bandit.renderYawOffset = source.renderYawOffset;
        bandit.motionX = source.motionX;
        bandit.motionY = source.motionY;
        bandit.motionZ = source.motionZ;
        bandit.setNoAI(source.isAIDisabled());
        bandit.setHealth(Math.max(1.0F, Math.min(bandit.getMaxHealth(), source.getHealth())));
        bandit.getEntityData().setBoolean(CONVERTED_TAG, true);
        applyCareer(pillager, bandit);
        copyEquipment(source, bandit, pillager);
        bandit.setSwingingArms(false);
        bandit.setChargingRangedWeapon(false);
        boolean inRetroFutureRaid = copyRetroFutureRaidData(source, bandit);
        bandit.refreshSpecialAI();

        source.getEntityData().setBoolean(CONVERTED_TAG, true);
        if (!source.world.spawnEntity(bandit)) {
            source.getEntityData().setBoolean(CONVERTED_TAG, false);
            return;
        }

        if (!inRetroFutureRaid) {
            bandit.refreshSpecialAI();
        }
        source.setDead();
    }

    private static boolean isPillager(EntityLiving source) {
        if (source instanceof EntityPillager) {
            return true;
        }
        ResourceLocation id = EntityList.getKey(source);
        return id != null && RetroFutureVillageAndPillage.MOD_ID.equals(id.getNamespace())
                && "pillager".equals(id.getPath());
    }

    private static boolean isOwnRaidVindicator(EntityLiving source) {
        if (!Raids.usingOwnRaids()) {
            return false;
        }
        ResourceLocation id = EntityList.getKey(source);
        return VINDICATOR_ID.equals(id);
    }

    private static void applyCareer(boolean pillager, EntityBanditMCA bandit) {
        if (pillager) {
            bandit.setBanditPillagerCareer();
        } else {
            bandit.setBanditMeleeCareer();
        }
    }

    private static void copyEquipment(EntityLiving source, EntityBanditMCA bandit, boolean sourceWasPillager) {
        boolean copiedMainHand = false;
        for (EntityEquipmentSlot slot : EntityEquipmentSlot.values()) {
            ItemStack sourceStack = source.getItemStackFromSlot(slot);
            if (!sourceStack.isEmpty()) {
                if (slot == EntityEquipmentSlot.MAINHAND && sourceWasPillager
                        && !RangedWeaponUtil.isMcaRangedWeapon(sourceStack)) {
                    continue;
                }
                bandit.setItemStackToSlot(slot, sourceStack.copy());
                copiedMainHand |= slot == EntityEquipmentSlot.MAINHAND;
            }
        }

        if (!copiedMainHand) {
            ItemStack defaultMainHand = bandit.getItemStackFromSlot(EntityEquipmentSlot.MAINHAND);
            if (!defaultMainHand.isEmpty()) {
                bandit.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, defaultMainHand.copy());
            }
        }
    }

    /**
     * 把 RetroFuture 袭击成员数据（RaidId / RaidWave / RaidLeader）复制给强盗，
     * 生成后由 RetroFuture 自己的 RaidEvents.onJoinWorld 重新加入对应波次。
     */
    private static boolean copyRetroFutureRaidData(EntityLiving source, EntityBanditMCA bandit) {
        int raidId = RaiderData.raidId(source);
        if (raidId == 0) {
            return false;
        }
        NBTTagCompound data = source.getEntityData().getCompoundTag(RetroFutureVillageAndPillage.MOD_ID);
        if (data == null || data.getSize() == 0) {
            return false;
        }
        bandit.getEntityData().setTag(RetroFutureVillageAndPillage.MOD_ID, data.copy());
        return true;
    }

    private static final class EntityAINearestMcaZombieTarget extends EntityAINearestAttackableTarget<EntityZombieVillagerMCA> {
        private EntityAINearestMcaZombieTarget(EntityRavager ravager) {
            super(ravager, EntityZombieVillagerMCA.class, 10, true, false, null);
        }
    }
}
