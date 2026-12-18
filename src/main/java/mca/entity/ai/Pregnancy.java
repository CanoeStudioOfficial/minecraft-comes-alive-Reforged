package mca.entity.ai;

import com.google.common.base.Optional;
import mca.core.Constants;
import mca.core.MCA;
import mca.core.minecraft.ProfessionsMCA;
import mca.entity.EntityVillagerMCA;
import mca.entity.data.ParentData;
import mca.enums.EnumAgeState;
import mca.enums.EnumGender;
import mca.util.Util;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Port of the high-version pregnancy flow: stores a conception snapshot (parent genetics/traits)
 * and gives birth after the configured gestation time.
 */
public class Pregnancy {
    public static final String CONCEPTION_NBT_KEY = "PregnancyConception";

    private final EntityVillagerMCA mother;
    @Nullable
    private NBTTagCompound conception;

    public Pregnancy(EntityVillagerMCA mother) {
        this.mother = mother;
    }

    public boolean isPregnant() {
        return mother.get(EntityVillagerMCA.HAS_BABY);
    }

    public void setPregnant(boolean pregnant) {
        mother.set(EntityVillagerMCA.HAS_BABY, pregnant);
        if (!pregnant) {
            mother.set(EntityVillagerMCA.BABY_AGE, 0);
            mother.babyAge = 0;
            this.conception = null;
        }
    }

    public int getBabyAge() {
        return mother.get(EntityVillagerMCA.BABY_AGE);
    }

    public void setBabyAge(int age) {
        mother.set(EntityVillagerMCA.BABY_AGE, age);
        mother.babyAge = age / 60;
    }

    public EnumGender getGender() {
        return mother.get(EntityVillagerMCA.BABY_IS_MALE) ? EnumGender.MALE : EnumGender.FEMALE;
    }

    public void setGender(EnumGender gender) {
        mother.set(EntityVillagerMCA.BABY_IS_MALE, gender == EnumGender.MALE);
    }

    public boolean hasConception() {
        return conception != null && !conception.getKeySet().isEmpty();
    }

    @Nullable
    public NBTTagCompound getConception() {
        return conception == null ? null : conception.copy();
    }

    public void writeToNbt(NBTTagCompound nbt) {
        if (conception != null) {
            nbt.setTag(CONCEPTION_NBT_KEY, conception.copy());
        } else {
            nbt.removeTag(CONCEPTION_NBT_KEY);
        }
    }

    public void readFromNbt(NBTTagCompound nbt) {
        if (nbt != null && nbt.hasKey(CONCEPTION_NBT_KEY, 10)) {
            this.conception = nbt.getCompoundTag(CONCEPTION_NBT_KEY).copy();
        } else {
            this.conception = null;
        }
    }

    public boolean tryStartGestation(@Nullable Entity spouse) {
        if (isPregnant() || mother.getTraits().hasTrait(Traits.INFERTILE)) {
            return false;
        }
        if (spouse instanceof EntityVillagerMCA && ((EntityVillagerMCA) spouse).getTraits().hasTrait(Traits.INFERTILE)) {
            return false;
        }

        setGender(mother.getRNG().nextBoolean() ? EnumGender.MALE : EnumGender.FEMALE);
        NBTTagCompound snapshot = new NBTTagCompound();
        if (spouse != null) {
            snapshot.setUniqueId("OtherParent", spouse.getUniqueID());
            snapshot.setString("OtherParentName", spouse.getName());
        }
        snapshot.setTag("MotherGenetics", mother.getGenetics().getCompound());
        snapshot.setTag("MotherTraits", mother.get(EntityVillagerMCA.TRAITS).copy());
        if (spouse instanceof EntityVillagerMCA) {
            EntityVillagerMCA father = (EntityVillagerMCA) spouse;
            snapshot.setTag("FatherGenetics", father.getGenetics().getCompound());
            snapshot.setTag("FatherTraits", father.get(EntityVillagerMCA.TRAITS).copy());
        }
        this.conception = snapshot;
        setBabyAge(0);
        setPregnant(true);
        return true;
    }

    public void tick() {
        if (!isPregnant() || mother.world == null || mother.world.isRemote) {
            return;
        }
        int babyAgeSeconds = getBabyAge() + 1;
        setBabyAge(babyAgeSeconds);

        if (babyAgeSeconds < MCA.getConfig().babyGrowUpTime * 60) {
            return;
        }

        if (conception != null) {
            UUID otherParent = conception.hasUniqueId("OtherParent") ? conception.getUniqueId("OtherParent") : null;
            if (otherParent != null && otherParent.equals(mother.getUniqueID())) {
                return;
            }
            spawnChildFromConception();
        } else {
            spawnLegacyChild();
        }
        setPregnant(false);
    }

    private EntityVillagerMCA createChild() {
        EntityVillagerMCA child = new EntityVillagerMCA(mother.world,
                Optional.of(ProfessionsMCA.child), Optional.of(getGender()));
        child.set(EntityVillagerMCA.AGE_STATE, EnumAgeState.BABY.getId());
        child.setStartingAge(MCA.getConfig().childGrowUpTime * 60 * 20 * -1);
        child.setPosition(mother.posX, mother.posY, mother.posZ);
        return child;
    }

    private void spawnChildFromConception() {
        NBTTagCompound data = conception;
        if (data == null) {
            spawnLegacyChild();
            return;
        }

        EntityVillagerMCA child = createChild();
        UUID otherParent = data.hasUniqueId("OtherParent") ? data.getUniqueId("OtherParent") : null;
        String otherName = data.getString("OtherParentName");
        if ((otherName == null || otherName.isEmpty()) && otherParent != null) {
            Optional<EntityVillagerMCA> partner = Util.getEntityByUUID(mother.world, otherParent, EntityVillagerMCA.class);
            if (partner.isPresent()) {
                otherName = partner.get().get(EntityVillagerMCA.VILLAGER_NAME);
            }
        }
        UUID parent2 = otherParent == null ? Constants.ZERO_UUID : otherParent;
        child.set(EntityVillagerMCA.PARENTS, ParentData.create(mother.getUniqueID(), parent2,
                mother.get(EntityVillagerMCA.VILLAGER_NAME), otherName).toNBT());

        long seed = mother.getRNG().nextLong();
        NBTTagCompound motherGenes = data.getCompoundTag("MotherGenetics");
        NBTTagCompound fatherGenes = data.getCompoundTag("FatherGenetics");
        if (!motherGenes.getKeySet().isEmpty()) {
            child.getGenetics().combine(motherGenes, fatherGenes.getKeySet().isEmpty() ? null : fatherGenes, seed);
        } else {
            child.getGenetics().combine(mother.getGenetics(), null, seed);
        }

        NBTTagCompound motherTraits = data.getCompoundTag("MotherTraits");
        NBTTagCompound fatherTraits = data.getCompoundTag("FatherTraits");
        if (!motherTraits.getKeySet().isEmpty() || !fatherTraits.getKeySet().isEmpty()) {
            child.getTraits().inherit(motherTraits.getKeySet().isEmpty() ? null : motherTraits, seed);
            child.getTraits().inherit(fatherTraits.getKeySet().isEmpty() ? null : fatherTraits, seed);
        } else {
            inheritLegacyTraits(child, otherParent);
        }
        mother.world.spawnEntity(child);
        mca.entity.data.FamilyTree.get(mother.world).registerLoadedVillager(child);
        recordBirth(otherName);
    }

    private void inheritLegacyTraits(EntityVillagerMCA child, @Nullable UUID otherParent) {
        child.getTraits().inherit(mother.getTraits());
        if (otherParent != null) {
            Optional<EntityVillagerMCA> spouse = Util.getEntityByUUID(mother.world, otherParent, EntityVillagerMCA.class);
            if (spouse.isPresent()) {
                child.getTraits().inherit(spouse.get().getTraits());
            }
        }
    }

    private void spawnLegacyChild() {
        EntityVillagerMCA child = createChild();
        UUID spouseId = mother.get(EntityVillagerMCA.SPOUSE_UUID).or(Constants.ZERO_UUID);
        child.set(EntityVillagerMCA.PARENTS, ParentData.create(mother.getUniqueID(), spouseId,
                mother.get(EntityVillagerMCA.VILLAGER_NAME), mother.get(EntityVillagerMCA.SPOUSE_NAME)).toNBT());

        Optional<EntityVillagerMCA> spouseVillager = Util.getEntityByUUID(mother.world, spouseId, EntityVillagerMCA.class);
        child.getTraits().inherit(mother.getTraits());
        if (spouseVillager.isPresent()) {
            child.getTraits().inherit(spouseVillager.get().getTraits());
            child.getGenetics().combine(mother.getGenetics(), spouseVillager.get().getGenetics());
        } else {
            child.getGenetics().combine(mother.getGenetics(), null);
        }
        mother.world.spawnEntity(child);
        mca.entity.data.FamilyTree.get(mother.world).registerLoadedVillager(child);
        recordBirth(mother.get(EntityVillagerMCA.SPOUSE_NAME));
    }

    private void recordBirth(@Nullable String otherParentName) {
        if (mother.world == null || mother.world.isRemote) {
            return;
        }
        mca.village.VillageManager.get(mother.world).recordBirth(mother, otherParentName);
        UUID partner = mother.get(EntityVillagerMCA.SPOUSE_UUID).or(Constants.ZERO_UUID);
        net.minecraft.entity.player.EntityPlayer player = mother.world.getPlayerEntityByUUID(partner);
        if (player != null) {
            mca.advancement.MCACriterionTriggers.triggerBaby(player, 1);
            mca.advancement.MCACriterionTriggers.triggerFamily(player);
        }
    }
}
