package mca.entity;

import mca.core.minecraft.SoundsMCA;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MoverType;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

import java.util.UUID;

/** Simplified fishing bobber used by MCA villagers. */
public class EntityFishingBobberMCA extends Entity {
    private static final DataParameter<Boolean> BOBBING = EntityDataManager.createKey(EntityFishingBobberMCA.class, DataSerializers.BOOLEAN);
    private UUID ownerUuid;
    private BlockPos target;

    public EntityFishingBobberMCA(World world) {
        super(world);
        setSize(0.25F, 0.25F);
        noClip = true;
    }

    @Override
    protected void entityInit() {
        dataManager.register(BOBBING, false);
    }

    public UUID getOwnerUuid() {
        return ownerUuid;
    }

    public void setOwnerUuid(UUID uuid) {
        ownerUuid = uuid;
    }

    public boolean isBobbing() {
        return dataManager.get(BOBBING);
    }

    public static EntityFishingBobberMCA cast(World world, EntityVillagerMCA owner, BlockPos target) {
        EntityFishingBobberMCA bobber = new EntityFishingBobberMCA(world);
        bobber.ownerUuid = owner.getUniqueID();
        bobber.target = target;
        double sx = owner.posX;
        double sy = owner.posY + owner.getEyeHeight() - 0.1D;
        double sz = owner.posZ;
        double tx = target.getX() + 0.5D;
        double ty = target.getY() + 0.85D;
        double tz = target.getZ() + 0.5D;
        double dx = tx - sx;
        double dy = ty - sy;
        double dz = tz - sz;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        double time = MathHelper.clamp(horizontal * 0.5D, 8.0D, 30.0D);
        bobber.setPosition(sx, sy, sz);
        bobber.motionX = dx / time;
        bobber.motionY = dy / time + 0.04D * time * 0.5D;
        bobber.motionZ = dz / time;
        world.spawnEntity(bobber);
        world.playSound(null, sx, sy, sz, SoundEvents.ENTITY_BOBBER_THROW, SoundCategory.NEUTRAL, 0.5F,
                0.4F / (world.rand.nextFloat() * 0.4F + 0.8F));
        return bobber;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (!world.isRemote) {
            Entity owner = findOwner();
            if (owner == null || !owner.isEntityAlive() || owner.getDistanceSq(this) > 32.0D * 32.0D) {
                setDead();
                return;
            }
        }

        boolean inWater = isInWater();
        if (inWater) {
            if (!dataManager.get(BOBBING)) {
                dataManager.set(BOBBING, true);
                world.playSound(null, posX, posY, posZ, SoundEvents.ENTITY_BOBBER_SPLASH, SoundCategory.NEUTRAL, 0.25F,
                        1.0F + (rand.nextFloat() - rand.nextFloat()) * 0.4F);
            }
            motionX *= 0.6D;
            motionZ *= 0.6D;
            motionY = 0.0D;
            posY = MathHelper.floor(posY) + 0.9D;
            if (ticksExisted % 40 == 0 && world.isRemote) {
                world.spawnParticle(EnumParticleTypes.WATER_BUBBLE, posX, posY, posZ, 0.0D, 0.0D, 0.0D);
            }
        } else {
            dataManager.set(BOBBING, false);
            motionY -= 0.03D;
            motionX *= 0.98D;
            motionY *= 0.92D;
            motionZ *= 0.98D;
            move(MoverType.SELF, motionX, motionY, motionZ);
        }
    }

    private Entity findOwner() {
        if (ownerUuid == null) {
            return null;
        }
        for (Entity entity : world.loadedEntityList) {
            if (ownerUuid.equals(entity.getUniqueID())) {
                return entity;
            }
        }
        return null;
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound compound) {
        if (compound.hasUniqueId("Owner")) {
            ownerUuid = compound.getUniqueId("Owner");
        }
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound compound) {
        if (ownerUuid != null) {
            compound.setUniqueId("Owner", ownerUuid);
        }
    }

    @Override
    public boolean canBeCollidedWith() {
        return false;
    }
}
