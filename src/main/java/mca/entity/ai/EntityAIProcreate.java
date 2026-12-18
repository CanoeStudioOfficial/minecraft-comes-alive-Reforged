package mca.entity.ai;

import mca.core.Constants;
import mca.core.MCA;
import mca.core.minecraft.ItemsMCA;
import mca.entity.EntityVillagerMCA;
import mca.entity.data.PlayerSaveData;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;

public class EntityAIProcreate extends EntityAIBase {
    private final EntityVillagerMCA villager;
    public int procreateTimer;

    public EntityAIProcreate(EntityVillagerMCA villager) {
        this.villager = villager;
        this.setMutexBits(1);
    }

    @Override
    public boolean shouldExecute() {
        return villager.get(EntityVillagerMCA.IS_PROCREATING);
    }

    @Override
    public boolean shouldContinueExecuting() {
        return villager.get(EntityVillagerMCA.IS_PROCREATING) && villager.getAttackTarget() == null;
    }

    @Override
    public void updateTask() {
        if (procreateTimer % 5 == 0) villager.spawnParticles(EnumParticleTypes.HEART);

        if (--procreateTimer <= 0) {
            villager.set(EntityVillagerMCA.IS_PROCREATING, false);

            EntityPlayer spousePlayer = villager.world.getPlayerEntityByUUID(villager.get(EntityVillagerMCA.SPOUSE_UUID).or(Constants.ZERO_UUID));
            if (spousePlayer != null) {
                villager.world.playSound(null, villager.posX, villager.posY, villager.posZ, SoundEvents.ENTITY_CHICKEN_EGG, SoundCategory.NEUTRAL, 1.0F, 1.0F);
                spousePlayer.inventory.addItemStackToInventory(createBabyStack(spousePlayer));
                PlayerSaveData spouseData = PlayerSaveData.get(spousePlayer);
                spouseData.setBabyPresent(true);
                spouseData.markProcreated(villager.world.getTotalWorldTime());

                int babyCount = 1;
                if (villager.getRNG().nextFloat() < MCA.getConfig().chanceToHaveTwins / 100) {
                    spousePlayer.inventory.addItemStackToInventory(createBabyStack(spousePlayer));
                    babyCount++;
                }
                mca.advancement.MCACriterionTriggers.triggerBaby(spousePlayer, babyCount);
            }
        }
    }

    @Override
    public void resetTask() {
        procreateTimer = 0;
        villager.set(EntityVillagerMCA.IS_PROCREATING, false);
    }

    private ItemStack createBabyStack(EntityPlayer spousePlayer) {
        ItemStack stack = new ItemStack(villager.getRNG().nextBoolean() ? ItemsMCA.BABY_BOY : ItemsMCA.BABY_GIRL);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("name", "");
        tag.setInteger("age", 0);
        tag.setUniqueId("ownerUUID", spousePlayer.getUniqueID());
        tag.setString("ownerName", spousePlayer.getName());
        tag.setBoolean("isInfected", false);
        tag.setUniqueId("parentUUID", villager.getUniqueID());
        tag.setTag("ParentGenetics", villager.getGenetics().getCompound());
        tag.setTag("ParentTraits", villager.get(EntityVillagerMCA.TRAITS).copy());
        stack.setTagCompound(tag);
        return stack;
    }
}
