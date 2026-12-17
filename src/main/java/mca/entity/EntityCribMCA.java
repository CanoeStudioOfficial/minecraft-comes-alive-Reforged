package mca.entity;

import mca.core.minecraft.ItemsMCA;
import mca.items.ItemBaby;
import mca.items.ItemCrib;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

import java.util.List;

public class EntityCribMCA extends Entity {
    private static final DataParameter<Integer> WOOD = EntityDataManager.createKey(EntityCribMCA.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> COLOR = EntityDataManager.createKey(EntityCribMCA.class, DataSerializers.VARINT);
    private static final DataParameter<NBTTagCompound> BABY_TAG = EntityDataManager.createKey(EntityCribMCA.class, DataSerializers.COMPOUND_TAG);

    public EntityCribMCA(World world) {
        super(world);
        setSize(1.2F, 1.0F);
        preventEntitySpawning = true;
    }

    @Override
    protected void entityInit() {
        dataManager.register(WOOD, 0);
        dataManager.register(COLOR, 0);
        dataManager.register(BABY_TAG, new NBTTagCompound());
    }

    public CribWoodType getWood() {
        return CribWoodType.byId(dataManager.get(WOOD));
    }

    public void setWood(CribWoodType wood) {
        dataManager.set(WOOD, wood.ordinal());
    }

    public int getColor() {
        return dataManager.get(COLOR);
    }

    public void setColor(int color) {
        dataManager.set(COLOR, color);
    }

    public ItemStack getBaby() {
        NBTTagCompound tag = dataManager.get(BABY_TAG);
        if (tag == null || !tag.hasKey("Item")) {
            return ItemStack.EMPTY;
        }
        return new ItemStack(tag.getCompoundTag("Item"));
    }

    public void setBaby(ItemStack stack) {
        NBTTagCompound tag = new NBTTagCompound();
        if (stack != null && !stack.isEmpty()) {
            NBTTagCompound itemTag = new NBTTagCompound();
            stack.writeToNBT(itemTag);
            tag.setTag("Item", itemTag);
        }
        dataManager.set(BABY_TAG, tag);
    }

    public boolean hasBaby() {
        return !getBaby().isEmpty();
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (onGround) {
            motionX = 0.0D;
            motionY = 0.0D;
            motionZ = 0.0D;
        } else if (!hasNoGravity()) {
            motionY -= 0.04D;
        }
        move(net.minecraft.entity.MoverType.SELF, motionX, motionY, motionZ);

        if (!world.isRemote) {
            ItemStack baby = getBaby();
            if (!baby.isEmpty() && baby.getItem() != null) {
                baby.getItem().onUpdate(baby, world, this, 0, false);
                if (!ItemStack.areItemStacksEqual(baby, getBaby())) {
                    setBaby(baby);
                }
            }
        }
    }

    @Override
    public boolean processInitialInteract(EntityPlayer player, EnumHand hand) {
        if (world.isRemote) {
            return true;
        }

        List<Entity> passengers = getPassengers();
        if (!passengers.isEmpty()) {
            Entity passenger = passengers.get(0);
            passenger.dismountRidingEntity();
            if (!world.isRemote) {
                passenger.setPosition(this.posX, this.posY + 0.5D, this.posZ);
            }
            return true;
        }

        ItemStack baby = getBaby();
        ItemStack held = player.getHeldItem(hand);
        if (!baby.isEmpty()) {
            ItemStack copy = baby.copy();
            if (!player.inventory.addItemStackToInventory(copy)) {
                player.sendMessage(new TextComponentTranslation("interaction.crib.inventory_full"));
                return true;
            }
            setBaby(ItemStack.EMPTY);
            return true;
        }
        if (held.getItem() instanceof ItemBaby) {
            setBaby(held.copy());
            if (!player.capabilities.isCreativeMode) {
                held.shrink(1);
            }
            return true;
        }
        return true;
    }

    @Override
    public boolean canBeCollidedWith() {
        return true;
    }

    @Override
    public boolean canBePushed() {
        return false;
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (world.isRemote || isDead) {
            return false;
        }
        if (source.isExplosion() || source.isFireDamage()) {
            setDead();
            return false;
        }
        Entity attacker = source.getTrueSource();
        boolean allowed = attacker instanceof EntityPlayer || source.getImmediateSource() instanceof EntityArrow;
        if (!allowed) {
            return false;
        }
        if (hasBaby()) {
            return false;
        }
        Item drop = ItemsMCA.getCribItem(getWood(), getColor());
        if (drop != null && !(attacker instanceof EntityPlayer && ((EntityPlayer) attacker).capabilities.isCreativeMode)) {
            entityDropItem(new ItemStack(drop), 0.0F);
        }
        IBlockState state = Blocks.PLANKS.getDefaultState();
        int blockId = Block.getStateId(state);
        for (int i = 0; i < 8; i++) {
            world.spawnParticle(EnumParticleTypes.BLOCK_CRACK,
                    posX + (rand.nextDouble() - 0.5D) * width, posY + rand.nextDouble() * height,
                    posZ + (rand.nextDouble() - 0.5D) * width, 0.0D, 0.0D, 0.0D, blockId);
        }
        world.playSound(null, posX, posY + 0.5D, posZ, SoundEvents.ENTITY_ARMORSTAND_BREAK, SoundCategory.BLOCKS, 0.75F, 0.8F);
        setDead();
        return true;
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound compound) {
        dataManager.set(WOOD, compound.getInteger("Wood"));
        dataManager.set(COLOR, compound.getInteger("Color"));
        if (compound.hasKey("Baby", 10)) {
            dataManager.set(BABY_TAG, compound.getCompoundTag("Baby"));
        } else {
            dataManager.set(BABY_TAG, new NBTTagCompound());
        }
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound compound) {
        compound.setInteger("Wood", dataManager.get(WOOD));
        compound.setInteger("Color", dataManager.get(COLOR));
        compound.setTag("Baby", dataManager.get(BABY_TAG));
    }

    @Override
    protected boolean canTriggerWalking() {
        return false;
    }

    @Override
    public boolean canRenderOnFire() {
        return false;
    }

    @Override
    public boolean isEntityInsideOpaqueBlock() {
        return false;
    }

    @Override
    public boolean shouldRenderInPass(int pass) {
        return pass == 0;
    }
}
