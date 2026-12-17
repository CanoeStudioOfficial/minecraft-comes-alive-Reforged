package mca.entity;

import com.google.common.base.Optional;
import com.google.common.base.Predicate;
import mca.api.API;
import mca.api.types.APIButton;
import mca.core.Constants;
import mca.core.MCA;
import mca.core.forge.NetMCA;
import mca.core.minecraft.ItemsMCA;
import mca.core.minecraft.ProfessionsMCA;
import mca.compat.TConstructCompat;
import mca.entity.ai.*;
import mca.entity.ai.pathfinding.PathNavigateGroundMCA;
import mca.entity.data.ParentData;
import mca.entity.data.PlayerHistory;
import mca.entity.data.PlayerSaveData;
import mca.entity.data.SavedVillagers;
import mca.entity.inventory.InventoryMCA;
import mca.enums.*;
import mca.items.ItemSpecialCaseGift;
import mca.util.ItemStackCache;
import mca.util.RangedWeaponUtil;
import mca.util.ResourceLocationCache;
import mca.util.Util;
import net.minecraft.block.BlockBed;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IRangedAttackMob;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityTippedArrow;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.PathNavigateGround;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.registry.RegistryNamespaced;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.registry.VillagerRegistry;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.*;

import static net.minecraft.block.BlockBed.OCCUPIED;
import static net.minecraft.block.BlockBed.PART;

public class EntityVillagerMCA extends EntityVillager implements IRangedAttackMob {
    public static final int VANILLA_CAREER_ID_FIELD_INDEX = 13;
    public static final int VANILLA_CAREER_LEVEL_FIELD_INDEX = 14;

    public static final DataParameter<String> VILLAGER_NAME = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.STRING);
    public static final DataParameter<String> TEXTURE = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.STRING);
    public static final DataParameter<Integer> GENDER = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.VARINT);
    public static final DataParameter<Float> GIRTH = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.FLOAT);
    public static final DataParameter<Float> TALLNESS = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.FLOAT);
    public static final DataParameter<NBTTagCompound> PLAYER_HISTORY_MAP = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.COMPOUND_TAG);
    public static final DataParameter<Integer> MOVE_STATE = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.VARINT);
    public static final DataParameter<String> SPOUSE_NAME = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.STRING);
    public static final DataParameter<Optional<UUID>> SPOUSE_UUID = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.OPTIONAL_UNIQUE_ID);
    public static final DataParameter<Integer> MARRIAGE_STATE = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.VARINT);
    public static final DataParameter<Boolean> IS_PROCREATING = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.BOOLEAN);
    public static final DataParameter<Integer> LAST_PROCREATION = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.VARINT);
    public static final DataParameter<NBTTagCompound> PARENTS = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.COMPOUND_TAG);
    public static final DataParameter<Boolean> IS_INFECTED = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.BOOLEAN);
    public static final DataParameter<Integer> AGE_STATE = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.VARINT);
    public static final DataParameter<Integer> GROWTH_AMOUNT = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.VARINT);
    public static final DataParameter<Integer> STARTING_AGE = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.VARINT);
    public static final DataParameter<Integer> ACTIVE_CHORE = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.VARINT);
    public static final DataParameter<Boolean> IS_SWINGING = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.BOOLEAN);
    public static final DataParameter<Boolean> IS_CHARGING_RANGED_WEAPON = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.BOOLEAN);
    public static final DataParameter<Boolean> HAS_BABY = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.BOOLEAN);
    public static final DataParameter<Boolean> BABY_IS_MALE = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.BOOLEAN);
    public static final DataParameter<Integer> BABY_AGE = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.VARINT);
    public static final DataParameter<Optional<UUID>> CHORE_ASSIGNING_PLAYER = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.OPTIONAL_UNIQUE_ID);
    public static final DataParameter<BlockPos> BED_POS = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.BLOCK_POS);
    public static final DataParameter<BlockPos> WORKPLACE_POS = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.BLOCK_POS);
    public static final DataParameter<BlockPos> HANGOUT_POS = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.BLOCK_POS);
    public static final DataParameter<Boolean> SLEEPING = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.BOOLEAN);
    public static final DataParameter<Boolean> SIRBEN = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.BOOLEAN);

    private static final Predicate<EntityVillagerMCA> BANDIT_TARGET_SELECTOR = (v) -> v.getProfessionForge() != ProfessionsMCA.bandit && v.getProfessionForge() != ProfessionsMCA.child;
    private static final Predicate<EntityLivingBase> VILLAGER_THREAT_SELECTOR = (target) -> target instanceof EntityMob
            || (target instanceof EntityVillagerMCA && ((EntityVillagerMCA) target).getProfessionForge() == ProfessionsMCA.bandit);
    private static final double GUARD_ARCHER_SPEED = 0.5D;
    private static final double GUARD_MELEE_SPEED = 0.75D;
    private static final double GUARD_PATROL_SPEED = 0.4D;
    private static final double VILLAGER_IDLE_SPEED = 0.5D;
    private static final int VILLAGER_WANDER_EXECUTION_CHANCE = 40;

    public final InventoryMCA inventory;
    public int babyAge = 0;
    public UUID playerToFollowUUID = Constants.ZERO_UUID;

    private BlockPos home = BlockPos.ORIGIN;
    private int startingAge = 0;
    private float swingProgressTicks;
    private ItemStack defaultMainHandStack = ItemStack.EMPTY;
    private VillagerRegistry.VillagerProfession defaultMainHandProfession;
    private VillagerRegistry.VillagerCareer defaultMainHandCareer;

    public float renderOffsetX;
    public float renderOffsetY;
    public float renderOffsetZ;

    public EntityVillagerMCA() {
        super(null);
        inventory = null;
    }

    public EntityVillagerMCA(World worldIn) {
        super(worldIn);
        inventory = new InventoryMCA(this);
        configureDoorNavigation();

        // EntityLiving builds its task list before this constructor body runs. Rebuild it
        // after the world-backed entity is ready so newly spawned villagers and guards get
        // their profession-specific tasks immediately.
        if (worldIn != null && !worldIn.isRemote) {
            refreshSpecialAI();
        }
    }

    public EntityVillagerMCA(World worldIn, Optional<VillagerRegistry.VillagerProfession> profession, Optional<EnumGender> gender) {
        this(worldIn);

        if (!worldIn.isRemote) {
            EnumGender eGender = gender.isPresent() ? gender.get() : EnumGender.getRandom();
            set(GENDER, eGender.getId());
            set(VILLAGER_NAME, API.getRandomName(eGender));
            setProfession(profession.isPresent() ? profession.get() : ProfessionsMCA.randomProfession());
            setVanillaCareer(getProfessionForge().getRandomCareer(worldIn.rand));
            set(TEXTURE, API.getRandomSkin(this));

            refreshSpecialAI();
        }
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        this.dataManager.register(VILLAGER_NAME, "");
        this.dataManager.register(TEXTURE, "");
        this.dataManager.register(GENDER, EnumGender.MALE.getId());
        this.dataManager.register(GIRTH, 0.0F);
        this.dataManager.register(TALLNESS, 0.0F);
        this.dataManager.register(PLAYER_HISTORY_MAP, new NBTTagCompound());
        this.dataManager.register(MOVE_STATE, EnumMoveState.MOVE.getId());
        this.dataManager.register(SPOUSE_NAME, "");
        this.dataManager.register(SPOUSE_UUID, Optional.of(Constants.ZERO_UUID));
        this.dataManager.register(MARRIAGE_STATE, EnumMarriageState.NOT_MARRIED.getId());
        this.dataManager.register(IS_PROCREATING, false);
        this.dataManager.register(LAST_PROCREATION, 0);
        this.dataManager.register(PARENTS, new NBTTagCompound());
        this.dataManager.register(IS_INFECTED, false);
        this.dataManager.register(AGE_STATE, EnumAgeState.ADULT.getId());
        this.dataManager.register(GROWTH_AMOUNT, 0);
        this.dataManager.register(STARTING_AGE, 0);
        this.dataManager.register(ACTIVE_CHORE, EnumChore.NONE.getId());
        this.dataManager.register(IS_SWINGING, false);
        this.dataManager.register(IS_CHARGING_RANGED_WEAPON, false);
        this.dataManager.register(HAS_BABY, false);
        this.dataManager.register(BABY_IS_MALE, false);
        this.dataManager.register(BABY_AGE, 0);
        this.dataManager.register(CHORE_ASSIGNING_PLAYER, Optional.of(Constants.ZERO_UUID));
        this.dataManager.register(BED_POS, BlockPos.ORIGIN);
        this.dataManager.register(WORKPLACE_POS, BlockPos.ORIGIN);
        this.dataManager.register(HANGOUT_POS, BlockPos.ORIGIN);
        this.dataManager.register(SLEEPING, false);
        this.dataManager.register(SIRBEN, false);
        this.setSilent(false);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(MCA.getConfig().villagerMaxHealth);
        this.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(32.0D);
        this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(MCAVillagerDimensions.BASE_MOVEMENT_SPEED);

        if (this.getHealth() <= MCA.getConfig().villagerMaxHealth) {
            this.setHealth(MCA.getConfig().villagerMaxHealth);
        }
    }

    @Override
    protected PathNavigate createNavigator(World worldIn) {
        return new PathNavigateGroundMCA(this, worldIn);
    }

    public <T> T get(DataParameter<T> key) {
        return this.dataManager.get(key);
    }

    public <T> void set(DataParameter<T> key, T value) {
        this.dataManager.set(key, value);
    }

    @Override
    public boolean attackEntityAsMob(@Nonnull Entity entityIn) {
        super.attackEntityAsMob(entityIn);
        return entityIn.attackEntityFrom(DamageSource.causeMobDamage(this), this.getProfessionForge() == ProfessionsMCA.guard ? 9.0F : 2.0F);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound nbt) {
        super.readEntityFromNBT(nbt);
        set(VILLAGER_NAME, nbt.getString("name"));
        set(GENDER, nbt.getInteger("gender"));
        String texture = nbt.getString("texture");
        set(TEXTURE, API.isLegacySkinPath(texture) ? API.getRandomSkin(this) : texture);
        set(GIRTH, nbt.getFloat("girth"));
        set(TALLNESS, nbt.getFloat("tallness"));
        set(PLAYER_HISTORY_MAP, nbt.getCompoundTag("playerHistoryMap"));
        // Old or externally-created MCA entities may not have this key. MOVE is the
        // vanilla-like default; an explicit STAY/FOLLOW state must still survive a reload.
        int moveState = nbt.hasKey("moveState", 3) ? nbt.getInteger("moveState") : EnumMoveState.MOVE.getId();
        set(MOVE_STATE, EnumMoveState.byId(moveState).getId());
        UUID spouseUUID = nbt.hasUniqueId("spouseUUID") ? nbt.getUniqueId("spouseUUID") : Constants.ZERO_UUID;
        int marriageState = nbt.getInteger("marriageState");
        if (Constants.ZERO_UUID.equals(spouseUUID)) {
            marriageState = EnumMarriageState.NOT_MARRIED.getId();
        }
        set(MARRIAGE_STATE, marriageState);
        set(SPOUSE_UUID, Optional.of(spouseUUID));
        set(SPOUSE_NAME, nbt.getString("spouseName"));
        set(IS_PROCREATING, nbt.getBoolean("isProcreating"));
        set(LAST_PROCREATION, nbt.getInteger("lastProcreation"));
        set(IS_INFECTED, nbt.getBoolean("infected"));
        set(AGE_STATE, nbt.getInteger("ageState"));
        set(ACTIVE_CHORE, nbt.getInteger("activeChore"));
        set(CHORE_ASSIGNING_PLAYER, Optional.of(nbt.getUniqueId("choreAssigningPlayer")));
        set(HAS_BABY, nbt.getBoolean("hasBaby"));
        set(BABY_IS_MALE, nbt.getBoolean("babyIsMale"));
        set(PARENTS, nbt.getCompoundTag("parents"));
        set(BED_POS, new BlockPos(nbt.getInteger("bedX"), nbt.getInteger("bedY"), nbt.getInteger("bedZ")));
        set(HANGOUT_POS, new BlockPos(nbt.getInteger("hangoutX"), nbt.getInteger("hangoutY"), nbt.getInteger("hangoutZ")));
        set(WORKPLACE_POS, new BlockPos(nbt.getInteger("workplaceX"), nbt.getInteger("workplaceY"), nbt.getInteger("workplaceZ")));
        set(SLEEPING, nbt.getBoolean("sleeping"));
        set(SIRBEN, nbt.getBoolean("sirben"));
        inventory.readInventoryFromNBT(nbt.getTagList("inventory", 10));

        // Vanilla Age doesn't apply from the superclass call. Causes children to revert to the starting age on world reload.
        this.startingAge = nbt.hasKey("startingAge") ? nbt.getInteger("startingAge") : getDefaultStartingAge(nbt.getInteger("Age"));
        setIfDataReady(STARTING_AGE, this.startingAge);
        setGrowingAge(nbt.getInteger("Age"));

        this.home = new BlockPos(nbt.getDouble("homePositionX"), nbt.getDouble("homePositionY"), nbt.getDouble("homePositionZ"));
        this.playerToFollowUUID = nbt.getUniqueId("playerToFollowUUID");
        this.babyAge = nbt.getInteger("babyAge");
        set(BABY_AGE, nbt.hasKey("babyAgeSeconds") ? nbt.getInteger("babyAgeSeconds") : this.babyAge * 60);

        restoreLoadedTransientState();
        // EntityLiving creates the initial task list before MCA profession data is
        // read. Rebuild it now, after the profession and movement state are valid,
        // so the first server tick cannot use the wrong AI profile.
        if (world != null && !world.isRemote) {
            refreshLoadedAI();
        }
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound nbt) {
        super.writeEntityToNBT(nbt);
        nbt.setUniqueId("uuid", this.getUniqueID()); // for SavedVillagers
        nbt.setString("name", get(VILLAGER_NAME));
        nbt.setString("texture", get(TEXTURE));
        nbt.setInteger("gender", get(GENDER));
        nbt.setFloat("girth", get(GIRTH));
        nbt.setFloat("tallness", get(TALLNESS));
        nbt.setTag("playerHistoryMap", get(PLAYER_HISTORY_MAP));
        nbt.setInteger("moveState", get(MOVE_STATE));
        nbt.setInteger("marriageState", get(MARRIAGE_STATE));
        nbt.setDouble("homePositionX", home.getX());
        nbt.setDouble("homePositionY", home.getY());
        nbt.setDouble("homePositionZ", home.getZ());
        nbt.setUniqueId("playerToFollowUUID", playerToFollowUUID);
        nbt.setUniqueId("spouseUUID", get(SPOUSE_UUID).or(Constants.ZERO_UUID));
        nbt.setString("spouseName", get(SPOUSE_NAME));
        nbt.setBoolean("isProcreating", get(IS_PROCREATING));
        nbt.setInteger("lastProcreation", get(LAST_PROCREATION));
        nbt.setBoolean("infected", get(IS_INFECTED));
        nbt.setInteger("ageState", get(AGE_STATE));
        nbt.setInteger("startingAge", startingAge);
        nbt.setInteger("activeChore", get(ACTIVE_CHORE));
        nbt.setUniqueId("choreAssigningPlayer", get(CHORE_ASSIGNING_PLAYER).or(Constants.ZERO_UUID));
        nbt.setTag("inventory", inventory.writeInventoryToNBT());
        nbt.setInteger("babyAge", get(BABY_AGE) / 60);
        nbt.setInteger("babyAgeSeconds", get(BABY_AGE));
        nbt.setTag("parents", get(PARENTS));
        nbt.setInteger("bedX", get(BED_POS).getX());
        nbt.setInteger("bedY", get(BED_POS).getY());
        nbt.setInteger("bedZ", get(BED_POS).getZ());
        nbt.setInteger("workplaceX", get(WORKPLACE_POS).getX());
        nbt.setInteger("workplaceY", get(WORKPLACE_POS).getY());
        nbt.setInteger("workplaceZ", get(WORKPLACE_POS).getZ());
        nbt.setInteger("hangoutX", get(HANGOUT_POS).getX());
        nbt.setInteger("hangoutY", get(HANGOUT_POS).getY());
        nbt.setInteger("hangoutZ", get(HANGOUT_POS).getZ());
        nbt.setBoolean("sleeping", get(SLEEPING));
        nbt.setBoolean("sirben", get(SIRBEN));
    }

    @Override
    protected void damageEntity(@Nonnull DamageSource damageSource, float damageAmount) {
        // Guards take 50% less damage
        if (getProfessionForge() == ProfessionsMCA.guard) {
            damageAmount *= 0.50;
        }
        super.damageEntity(damageSource, damageAmount);

        // Check for infection to apply. Does not affect guards.
        if (MCA.getConfig().enableInfection && getProfessionForge() != ProfessionsMCA.guard && damageSource.getImmediateSource() instanceof EntityZombie && getRNG().nextFloat() < MCA.getConfig().infectionChance / 100) {
            set(IS_INFECTED, true);
        }
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        updateSwinging();
        updateSleeping();

        if (!world.isRemote && this.ticksExisted == 1 && home.equals(BlockPos.ORIGIN)) {
            forcePositionAsHome();
        }

        if (this.isServerWorld()) {
            onEachServerUpdate();
        } else {
            onEachClientUpdate();
        }

        if (this.ticksExisted % 60 == 0 && this.rand.nextInt(50) == 0 && get(SIRBEN)) {
            SoundEvent sirbenSound = EnumGender.byId(get(GENDER)) == EnumGender.FEMALE
                    ? mca.core.minecraft.SoundsMCA.sirben_female : mca.core.minecraft.SoundsMCA.sirben_male;
            this.world.playSound(null, this.posX, this.posY, this.posZ, sirbenSound, this.getSoundCategory(), this.getSoundVolume(), this.getSoundPitch());
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource damageSourceIn) {
        return SoundEvents.ENTITY_GENERIC_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return get(IS_INFECTED) ? SoundEvents.ENTITY_ZOMBIE_DEATH : null;
    }

    @Override
    protected float getSoundPitch() {
        float agePitch = MCAVillagerDimensions.getSoundPitch(getCurrentAgeState(), getAgeProgressDelta());
        return (this.rand.nextFloat() - this.rand.nextFloat()) * 0.2F + agePitch;
    }

    @Override
    public boolean processInteract(EntityPlayer player, @Nonnull EnumHand hand) {
        // No-op, handled by EventHooks
        return true;
    }

    @Override
    public void onDeath(@Nonnull DamageSource cause) {
        if (!world.isRemote) {
            String causeName = cause.getImmediateSource() == null ? cause.getDamageType() : cause.getImmediateSource().getName();
            if (MCA.getConfig().logVillagerDeaths) {
                MCA.getLog().info("Villager death: " + get(VILLAGER_NAME) + ". Caused by: " + causeName + ". UUID: " + this.getUniqueID().toString());
            }

            inventory.dropAllItems();

            if (isMarried()) {
                UUID spouseUUID = get(SPOUSE_UUID).or(Constants.ZERO_UUID);
                Optional<EntityVillagerMCA> spouse = Util.getEntityByUUID(world, spouseUUID, EntityVillagerMCA.class);
                PlayerSaveData playerSaveData = PlayerSaveData.getExisting(world, spouseUUID);

                // Notify spouse of the death
                if (spouse.isPresent()) {
                    spouse.get().endMarriage();
                } else if (playerSaveData != null) {
                    playerSaveData.endMarriage();
                    EntityPlayer player = world.getPlayerEntityByUUID(spouseUUID);
                    if (player != null) {
                        player.sendMessage(new TextComponentString(Constants.Color.RED + MCA.getLocalizer().localize("notify.spousedied", get(VILLAGER_NAME), causeName)));
                    }
                }
            }

            // Notify all parents of the death
            ParentData parents = ParentData.fromNBT(get(PARENTS));
            Arrays.stream(parents.getParentEntities(world))
                    .filter(e -> e instanceof EntityPlayer)
                    .forEach(e -> {
                        EntityPlayer player = (EntityPlayer) e;
                        player.sendMessage(new TextComponentString(Constants.Color.RED + MCA.getLocalizer().localize("notify.childdied", get(VILLAGER_NAME), causeName)));
                    });

            SavedVillagers.get(world).save(this);
        }
    }

    @Override
    protected void onGrowingAdult() {
        Entity[] parents = ParentData.fromNBT(get(PARENTS)).getParentEntities(world);
        set(AGE_STATE, EnumAgeState.ADULT.getId());
        updateAgeStateAndDimensions();
        Arrays.stream(parents).filter((e) -> e instanceof EntityPlayer).forEach((e) -> {
            PlayerHistory history = getPlayerHistoryFor(e.getUniqueID());
            history.setDialogueType(EnumDialogueType.ADULT);
            e.sendMessage(new TextComponentString(MCA.getLocalizer().localize("notify.child.grownup", this.get(VILLAGER_NAME))));
        });

        // set profession away from child for villager children
        if (getProfessionForge() == ProfessionsMCA.child) {
            setProfession(ProfessionsMCA.randomProfession());
            setVanillaCareer(getProfessionForge().getRandomCareer(world.rand));
        }
    }

    @Override
    @Nonnull
    public ITextComponent getDisplayName() {
        // translate profession name
        ITextComponent careerName = new TextComponentTranslation("entity.Villager." + getVanillaCareer().getName());
        EnumAgeState age = EnumAgeState.byId(get(AGE_STATE));
        String professionName = age != EnumAgeState.ADULT ? age.localizedName() : careerName.getUnformattedText();
        String color = this.getProfessionForge() == ProfessionsMCA.bandit ? Constants.Color.RED : this.getProfessionForge() == ProfessionsMCA.guard ? Constants.Color.GREEN : "";

        return new TextComponentString(String.format("%1$s%2$s%3$s (%4$s)", color, MCA.getConfig().villagerChatPrefix, get(VILLAGER_NAME), professionName));
    }

    @Override
    @Nonnull
    public String getCustomNameTag() {
        return get(VILLAGER_NAME);
    }

    @Override
    @Nonnull
    public boolean hasCustomName() {
        return true;
    }

    @Override
    public void setActiveHand(EnumHand hand) {
        super.setActiveHand(hand);
        setChargingRangedWeapon(RangedWeaponUtil.isMcaRangedWeapon(getHeldItem(hand)));
    }

    @Override
    public void resetActiveHand() {
        super.resetActiveHand();
        setChargingRangedWeapon(false);
    }

    @Override
    public void swingArm(EnumHand hand) {
        if (!TConstructCompat.isCrossbow(getHeldItemMainhand())) {
            this.setActiveHand(EnumHand.MAIN_HAND);
        }
        super.swingArm(EnumHand.MAIN_HAND);

        if (!get(IS_SWINGING) || swingProgressTicks >= 8 / 2 || swingProgressTicks < 0) {
            swingProgressTicks = -1;
            set(IS_SWINGING, true);
        }
    }

    private void updateSwinging() {
        if (get(IS_SWINGING)) {
            swingProgressTicks++;

            if (swingProgressTicks >= 8) {
                swingProgressTicks = 0;
                set(IS_SWINGING, false);
            }
        } else {
            swingProgressTicks = 0;
        }
        swingProgress = swingProgressTicks / (float) 8;
    }

    @Override
    public void attackEntityWithRangedAttack(EntityLivingBase target, float distanceFactor) {
        ItemStack heldItem = getHeldItemMainhand();
        if (TConstructCompat.shootCrossbow(this, heldItem, target)) {
            setChargingRangedWeapon(false);
            return;
        }

        EntityArrow arrow = getArrow(distanceFactor);

        if (heldItem.getItem() instanceof ItemBow) {
            arrow = ((ItemBow) heldItem.getItem()).customizeArrow(arrow);
        }

        double targetX = target.posX - this.posX;
        double targetY = target.getEntityBoundingBox().minY + (double) (target.height / 3.0F) - arrow.posY;
        double targetZ = target.posZ - this.posZ;
        double horizontalDistance = MathHelper.sqrt(targetX * targetX + targetZ * targetZ);

        arrow.shoot(targetX, targetY + horizontalDistance * 0.20000000298023224D, targetZ, 1.6F, 14 - this.world.getDifficulty().getId() * 4);
        playSound(SoundEvents.ENTITY_SKELETON_SHOOT, 1.0F, 1.0F / (getRNG().nextFloat() * 0.4F + 0.8F));
        world.spawnEntity(arrow);
        resetActiveHand();
        setSwingingArms(false);
    }

    protected EntityArrow getArrow(float distanceFactor) {
        EntityTippedArrow arrow = new EntityTippedArrow(world, this);
        arrow.setEnchantmentEffectsFromEntity(this, distanceFactor);
        return arrow;
    }

    @Override
    public void setSwingingArms(boolean swingingArms) {
        setIfDataReady(IS_SWINGING, swingingArms);
    }

    public void setChargingRangedWeapon(boolean charging) {
        setIfDataReady(IS_CHARGING_RANGED_WEAPON, charging);
    }

    @Override
    @Nonnull
    public ItemStack getItemStackFromSlot(EntityEquipmentSlot slotIn) {
        ItemStack equipped = super.getItemStackFromSlot(slotIn);
        if (!equipped.isEmpty()) {
            return equipped;
        }

        if (slotIn == EntityEquipmentSlot.MAINHAND) {
            VillagerRegistry.VillagerProfession profession = getProfessionForge();
            EnumChore chore = EnumChore.byId(get(ACTIVE_CHORE));
            if (get(HAS_BABY)) {
                return ItemStackCache.get(get(BABY_IS_MALE) ? ItemsMCA.BABY_BOY : ItemsMCA.BABY_GIRL);
            } else if (chore != EnumChore.NONE) {
                return chore == EnumChore.HUNT ? inventory.getBestHuntingWeapon() : inventory.getBestItemOfType(chore.getToolType());
            } else {
                return getDefaultMainHandStack(profession, getVanillaCareer());
            }
        } else {
            return inventory.getBestArmorOfType(slotIn);
        }
    }

    private ItemStack getDefaultMainHandStack(VillagerRegistry.VillagerProfession profession, VillagerRegistry.VillagerCareer career) {
        if (defaultMainHandStack.isEmpty() || defaultMainHandProfession != profession || defaultMainHandCareer != career) {
            defaultMainHandProfession = profession;
            defaultMainHandCareer = career;
            defaultMainHandStack = createDefaultMainHandStack(profession, career);
        }

        return defaultMainHandStack;
    }

    private ItemStack createDefaultMainHandStack(VillagerRegistry.VillagerProfession profession, VillagerRegistry.VillagerCareer career) {
        if (profession == ProfessionsMCA.bandit && ProfessionsMCA.isBanditPillagerCareer(career)) {
            ItemStack crossbow = TConstructCompat.getPillagerCrossbow(this);
            if (!crossbow.isEmpty()) {
                return crossbow;
            }
        }

        return ProfessionsMCA.getDefaultHeldItem(profession, career);
    }

    public void setStartingAge(int value) {
        this.startingAge = value;
        setIfDataReady(STARTING_AGE, value);
        setGrowingAge(value);
    }

    @Override
    public void setGrowingAge(int age) {
        if (age < 0 && this.startingAge >= 0) {
            this.startingAge = age;
            setIfDataReady(STARTING_AGE, this.startingAge);
        }

        super.setGrowingAge(age);
        setIfDataReady(GROWTH_AMOUNT, Math.min(age, 0));
        updateAgeStateAndDimensions();
    }

    @Override
    public void setScaleForAge(boolean child) {
        updateAgeStateAndDimensions();
    }

    @Override
    public void notifyDataManagerChange(DataParameter<?> key) {
        super.notifyDataManagerChange(key);

        if (AGE_STATE.equals(key) || GROWTH_AMOUNT.equals(key) || STARTING_AGE.equals(key) || SLEEPING.equals(key)) {
            updateAgeStateAndDimensions();
        }
    }

    public PlayerHistory getPlayerHistoryFor(UUID uuid) {
        if (!get(PLAYER_HISTORY_MAP).hasKey(uuid.toString())) {
            updatePlayerHistoryMap(PlayerHistory.getNew(this, uuid));
        }
        return PlayerHistory.fromNBT(this, uuid, get(PLAYER_HISTORY_MAP).getCompoundTag(uuid.toString()));
    }

    public void updatePlayerHistoryMap(PlayerHistory history) {
        NBTTagCompound nbt = get(PLAYER_HISTORY_MAP);
        nbt.setTag(history.getPlayerUUID().toString(), history.toNBT());
        set(PLAYER_HISTORY_MAP, nbt);
        this.dataManager.setDirty(PLAYER_HISTORY_MAP);
    }

    public void reset() {
        set(PLAYER_HISTORY_MAP, new NBTTagCompound());
        dataManager.setDirty(PLAYER_HISTORY_MAP);

        setHealth(20.0F);

        set(SPOUSE_NAME, "");
        set(SPOUSE_UUID, Optional.of(Constants.ZERO_UUID));
        set(MARRIAGE_STATE, EnumMarriageState.NOT_MARRIED.getId());
        set(HAS_BABY, false);
    }

    public VillagerRegistry.VillagerCareer getVanillaCareer() {
        return this.getProfessionForge().getCareer(ObfuscationReflectionHelper.getPrivateValue(EntityVillager.class, this, VANILLA_CAREER_ID_FIELD_INDEX));
    }

    public void setVanillaCareer(int careerId) {
        ObfuscationReflectionHelper.setPrivateValue(EntityVillager.class, this, careerId, VANILLA_CAREER_ID_FIELD_INDEX);
    }

    private void setSizeForAge() {
        EnumAgeState age = getCurrentAgeState();
        float delta = getAgeProgressDelta();
        this.setSize(MCAVillagerDimensions.getCollisionWidth(age, delta), MCAVillagerDimensions.getCollisionHeight(age, delta));
        this.setScale(1.0F); // trigger rebuild of the bounding box
    }

    public float getRenderScaleForAge() {
        return MCAVillagerDimensions.getRenderScale(getCurrentAgeState(), getAgeProgressDelta());
    }

    public EnumAgeState getCurrentAgeStateForMCA() {
        return getCurrentAgeState();
    }

    public int getStartingAgeForMCA() {
        return getTrackedStartingAge();
    }

    public int getGrowingAgeForMCA() {
        return getTrackedGrowingAge();
    }

    private void updateAgeStateAndDimensions() {
        if (!hasDataParameter(AGE_STATE) || !hasDataParameter(GROWTH_AMOUNT) || !hasDataParameter(STARTING_AGE)) {
            return;
        }

        boolean serverSide = this.world == null || !this.world.isRemote;
        int growthAmount = serverSide ? Math.min(getGrowingAge(), 0) : getTrackedGrowingAge();
        if (serverSide) {
            setIfDataReady(GROWTH_AMOUNT, growthAmount);
            setIfDataReady(STARTING_AGE, startingAge);
        }

        EnumAgeState target = EnumAgeState.byCurrentAge(getTrackedStartingAge(), growthAmount);
        if (serverSide && get(AGE_STATE) != target.getId()) {
            set(AGE_STATE, target.getId());
        }

        if (this.world != null && !isSleeping()) {
            setSizeForAge();
        }

        if (this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED) != null) {
            this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(
                    MCAVillagerDimensions.getMovementSpeed(target, getAgeProgressDelta()));
        }
    }

    private EnumAgeState getCurrentAgeState() {
        EnumAgeState target = EnumAgeState.byCurrentAge(getTrackedStartingAge(), getTrackedGrowingAge());
        EnumAgeState syncedState = hasDataParameter(AGE_STATE) ? EnumAgeState.byId(get(AGE_STATE)) : target;
        return target == EnumAgeState.ADULT && syncedState != EnumAgeState.ADULT && syncedState != EnumAgeState.UNASSIGNED ? syncedState : target;
    }

    private float getAgeProgressDelta() {
        return EnumAgeState.getDelta(getTrackedStartingAge(), getTrackedGrowingAge());
    }

    private int getTrackedStartingAge() {
        return hasDataParameter(STARTING_AGE) ? get(STARTING_AGE) : startingAge;
    }

    private int getTrackedGrowingAge() {
        return hasDataParameter(GROWTH_AMOUNT) ? get(GROWTH_AMOUNT) : getGrowingAge();
    }

    private <T> void setIfDataReady(DataParameter<T> key, T value) {
        if (hasDataParameter(key) && !Objects.equals(get(key), value)) {
            set(key, value);
        }
    }

    private boolean hasDataParameter(DataParameter<?> key) {
        if (this.dataManager == null) {
            return false;
        }

        try {
            this.dataManager.get(key);
            return true;
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private int getDefaultStartingAge(int age) {
        return age < 0 ? MCA.getConfig().childGrowUpTime * 60 * 20 * -1 : 0;
    }

    private void configureDoorNavigation() {
        if (this.getNavigator() instanceof PathNavigateGround) {
            PathNavigateGround navigator = (PathNavigateGround) this.getNavigator();
            navigator.setBreakDoors(true);
            navigator.setEnterDoors(true);
        }
    }

    private void toggleMount(EntityPlayerMP player) {
        if (getRidingEntity() != null) {
            dismountRidingEntity();
        } else {
            try {
                List<EntityHorse> horses = world.getEntities(EntityHorse.class, h -> (h.isHorseSaddled() && !h.isBeingRidden() && h.getDistance(this) < 3.0D));
                startRiding(horses.stream().min(Comparator.comparingDouble(this::getDistance)).get(), true);
                getNavigator().clearPath();
            } catch (NoSuchElementException e) {
                say(Optional.of(player), "interaction.ridehorse.fail.notnearby");
            }
        }
    }

    private void goHome(EntityPlayerMP player) {
        if (home.equals(BlockPos.ORIGIN)) {
            say(Optional.of(player), "interaction.gohome.fail");
        } else {
            say(Optional.of(player), "interaction.gohome.success");
            if (!getNavigator().setPath(getNavigator().getPathToXYZ(home.getX(), home.getY(), home.getZ()), 1.0D)) {
                attemptTeleport(home.getX(), home.getY(), home.getZ());
            }
        }
    }

    public BlockPos getWorkplace() {
        return get(WORKPLACE_POS);
    }

    public BlockPos getHangout() {
        return get(HANGOUT_POS);
    }

    /**
     * Forces the villager's home to be set to their position. No checks for safety are made.
     * This is used on overwriting the original villager.
     */
    public void forcePositionAsHome() {
        this.home = this.getPosition();
    }

    private void setHome(EntityPlayerMP player) {
        if (attemptTeleport(player.posX, player.posY, player.posZ)) {
            say(Optional.of(player), "interaction.sethome.success");
            this.home = player.getPosition();
            this.setHomePosAndDistance(this.home, 32);
            BlockPos bed = searchBed();
            if (bed != null) {
                set(BED_POS, bed);
            }
        } else {
            say(Optional.of(player), "interaction.sethome.fail");
        }
    }

    public void setWorkplace(EntityPlayerMP player) {
        say(Optional.of(player), "interaction.setworkplace.success");
        set(WORKPLACE_POS, player.getPosition());
    }

    public void setHangout(EntityPlayerMP player) {
        say(Optional.of(player), "interaction.sethangout.success");
        set(HANGOUT_POS, player.getPosition());
    }

    public void say(Optional<EntityPlayer> player, String phraseId, @Nullable String... params) {
        ArrayList<String> paramsList = new ArrayList<>();
        if (params != null) Collections.addAll(paramsList, params);

        if (player.isPresent()) {
            EntityPlayer thePlayer = player.get();

            // Provide player as the first param, always
            paramsList.add(0, thePlayer.getName());

            // Infected villagers do not speak.
            if (get(IS_INFECTED)) {
                thePlayer.sendMessage(new TextComponentString(getDisplayName().getFormattedText() + ": " + "???"));
                this.playSound(SoundEvents.ENTITY_ZOMBIE_AMBIENT, 0.5F, rand.nextFloat() + 0.5F);
            } else {
                String dialogueType = getPlayerHistoryFor(player.get().getUniqueID()).getDialogueType().getId();
                String phrase = MCA.getLocalizer().localize(dialogueType + "." + phraseId, paramsList);
                thePlayer.sendMessage(new TextComponentString(String.format("%1$s: %2$s", getDisplayName().getFormattedText(), phrase)));
            }
        } else {
            MCA.getLog().warn(new Throwable("Say called on player that is not present!"));
        }
    }

    public boolean isMarried() {
        return EnumMarriageState.byId(get(MARRIAGE_STATE)) == EnumMarriageState.MARRIED
                && !get(SPOUSE_UUID).or(Constants.ZERO_UUID).equals(Constants.ZERO_UUID);
    }

    public boolean isMarriedTo(UUID uuid) {
        return isMarried() && get(SPOUSE_UUID).or(Constants.ZERO_UUID).equals(uuid);
    }

    public boolean isEngaged() {
        return EnumMarriageState.byId(get(MARRIAGE_STATE)) == EnumMarriageState.ENGAGED
                && !get(SPOUSE_UUID).or(Constants.ZERO_UUID).equals(Constants.ZERO_UUID);
    }

    public boolean isEngagedTo(UUID uuid) {
        return isEngaged() && get(SPOUSE_UUID).or(Constants.ZERO_UUID).equals(uuid);
    }

    public boolean mayProcreateAgain(long worldTime) {
        int lastProcreation = get(LAST_PROCREATION);
        int intTime = (int) worldTime;
        int delta = intTime - lastProcreation;
        return lastProcreation == 0 || delta < 0 || delta > MCA.getConfig().procreationCooldown;
    }

    public void markProcreated(long worldTime) {
        set(LAST_PROCREATION, (int) worldTime);
    }

    public void marry(EntityPlayer player) {
        set(SPOUSE_UUID, Optional.of(player.getUniqueID()));
        set(SPOUSE_NAME, player.getName());
        set(MARRIAGE_STATE, EnumMarriageState.MARRIED.getId());
    }

    public void engage(EntityPlayer player) {
        set(SPOUSE_UUID, Optional.of(player.getUniqueID()));
        set(SPOUSE_NAME, player.getName());
        set(MARRIAGE_STATE, EnumMarriageState.ENGAGED.getId());
    }

    public void endMarriage() {
        set(SPOUSE_UUID, Optional.of(Constants.ZERO_UUID));
        set(SPOUSE_NAME, "");
        set(MARRIAGE_STATE, EnumMarriageState.NOT_MARRIED.getId());
    }

    public boolean isPromised() {
        return EnumMarriageState.byId(get(MARRIAGE_STATE)) == EnumMarriageState.PROMISED
                && !get(SPOUSE_UUID).or(Constants.ZERO_UUID).equals(Constants.ZERO_UUID);
    }

    public boolean isPromisedTo(UUID uuid) {
        return isPromised() && get(SPOUSE_UUID).or(Constants.ZERO_UUID).equals(uuid);
    }

    public void promise(EntityPlayer player) {
        set(SPOUSE_UUID, Optional.of(player.getUniqueID()));
        set(SPOUSE_NAME, player.getName());
        set(MARRIAGE_STATE, EnumMarriageState.PROMISED.getId());
    }

    public boolean isRomanticPartner(EntityPlayer player) {
        return isMarriedTo(player.getUniqueID()) || isEngagedTo(player.getUniqueID()) || isPromisedTo(player.getUniqueID());
    }

    public void setGender(EnumGender gender) {
        set(GENDER, gender.getId());
        set(TEXTURE, mca.api.API.getRandomSkin(this));
    }

    public boolean isRelativeOf(EntityPlayer player) {
        if (playerIsParent(player)) return true;
        ParentData parents = ParentData.fromNBT(get(PARENTS));
        return parents.getParent1UUID().equals(player.getUniqueID()) || parents.getParent2UUID().equals(player.getUniqueID());
    }

    private void handleInteraction(EntityPlayerMP player, PlayerHistory history, APIButton button) {
        float successChance = 0.85F;
        int heartsBoost = button.getConstraints().contains(EnumConstraint.ADULTS) ? 15 : 5;

        String interactionName = button.getIdentifier().replace("gui.button.", "");

        successChance -= button.getConstraints().contains(EnumConstraint.ADULTS) ? 0.25F : 0.0F;
        successChance += (history.getHearts() / 10.0D) * 0.025F;

        if (MCA.getConfig().enableDiminishingReturns) successChance -= history.getInteractionFatigue() * 0.05F;

        boolean succeeded = rand.nextFloat() < successChance;
        if (MCA.getConfig().enableDiminishingReturns && succeeded)
            heartsBoost -= history.getInteractionFatigue() * 0.05F;

        history.changeInteractionFatigue(1);
        history.changeHearts(succeeded ? heartsBoost : (heartsBoost * -1));
        String responseId = String.format("%s.%s", interactionName, succeeded ? "success" : "fail");
        say(Optional.of(player), responseId);
    }

    public void handleButtonClick(EntityPlayerMP player, String guiKey, String buttonId) {
        PlayerHistory history = getPlayerHistoryFor(player.getUniqueID());
        APIButton button = API.getButtonById(guiKey, buttonId);
        if (button == null) {
            MCA.getLog().warn("Button not found for key and ID: " + guiKey + ", " + buttonId);
        } else if (button.isInteraction()) handleInteraction(player, history, button);

        switch (buttonId) {
            case "gui.button.move":
                set(MOVE_STATE, EnumMoveState.MOVE.getId());
                this.playerToFollowUUID = Constants.ZERO_UUID;
                break;
            case "gui.button.stay":
                set(MOVE_STATE, EnumMoveState.STAY.getId());
                this.playerToFollowUUID = Constants.ZERO_UUID;
                stopChore();
                break;
            case "gui.button.follow":
                set(MOVE_STATE, EnumMoveState.FOLLOW.getId());
                this.playerToFollowUUID = player.getUniqueID();
                stopChore();
                break;
            case "gui.button.ridehorse":
                toggleMount(player);
                break;
            case "gui.button.sethome":
                setHome(player);
                break;
            case "gui.button.gohome":
                goHome(player);
                break;
            case "gui.button.setworkplace":
                setWorkplace(player);
                break;
            case "gui.button.sethangout":
                setHangout(player);
                break;
            case "gui.button.trade":
                if (MCA.getConfig().allowTrading) {
                    setCustomer(player);
                    player.displayVillagerTradeGui(this);
                } else {
                    player.sendMessage(new TextComponentString(MCA.getLocalizer().localize("info.trading.disabled")));
                }
                break;
            case "gui.button.inventory":
                player.openGui(MCA.getInstance(), Constants.GUI_ID_INVENTORY, player.world, this.getEntityId(), 0, 0);
                break;
            case "gui.button.gift":
                ItemStack stack = player.inventory.getStackInSlot(player.inventory.currentItem);
                int giftValue = API.getGiftValueFromStack(stack);
                if (!handleSpecialCaseGift(player, stack)) {
                    if (stack.getItem() == Items.GOLDEN_APPLE) set(IS_INFECTED, false);
                    else {
                        history.changeHearts(giftValue);
                        say(Optional.of(player), API.getResponseForGift(stack));
                    }
                }
                if (giftValue > 0) {
                    player.inventory.decrStackSize(player.inventory.currentItem, 1);
                }
                break;
            case "gui.button.procreate":
                if (PlayerSaveData.get(player).isBabyPresent())
                    say(Optional.of(player), "interaction.procreate.fail.hasbaby");
                else if (history.getHearts() < 100) say(Optional.of(player), "interaction.procreate.fail.lowhearts");
                else if (!mayProcreateAgain(world.getTotalWorldTime())) say(Optional.of(player), "interaction.procreate.fail.toosoon");
                else {
                    EntityAITasks.EntityAITaskEntry task = tasks.taskEntries.stream().filter((ai) -> ai.action instanceof EntityAIProcreate).findFirst().orElse(null);
                    if (task != null) {
                        ((EntityAIProcreate) task.action).procreateTimer = 20 * 3; // 3 seconds
                        set(IS_PROCREATING, true);
                        markProcreated(world.getTotalWorldTime());
                    }
                }
                break;
            case "gui.button.infected":
                set(IS_INFECTED, !get(IS_INFECTED));
                break;
            case "gui.button.texture.randomize":
                set(TEXTURE, API.getRandomSkin(this));
                break;
            case "gui.button.profession.randomize":
                setProfession(ProfessionsMCA.randomProfession());
                setVanillaCareer(getProfessionForge().getRandomCareer(world.rand));
                refreshSpecialAI();
                break;
            case "gui.button.gender":
                EnumGender gender = EnumGender.byId(get(GENDER));
                if (gender == EnumGender.MALE) {
                    set(GENDER, EnumGender.FEMALE.getId());
                } else {
                    set(GENDER, EnumGender.MALE.getId());
                }
                // intentional fall-through here
            case "gui.button.texture":
                set(TEXTURE, API.getRandomSkin(this));
                break;
            case "gui.button.random":
                set(VILLAGER_NAME, API.getRandomName(EnumGender.byId(get(GENDER))));
                break;
            case "gui.button.profession":
                RegistryNamespaced<ResourceLocation, VillagerRegistry.VillagerProfession> registry = ObfuscationReflectionHelper.getPrivateValue(VillagerRegistry.class, VillagerRegistry.instance(), "REGISTRY");
                setProfession(ProfessionsMCA.randomProfession());
                setVanillaCareer(getProfessionForge().getRandomCareer(world.rand));
                refreshSpecialAI();
                break;
            case "gui.button.prospecting":
                startChore(EnumChore.PROSPECT, player);
                break;
            case "gui.button.hunting":
                startChore(EnumChore.HUNT, player);
                break;
            case "gui.button.fishing":
                startChore(EnumChore.FISH, player);
                break;
            case "gui.button.chopping":
                startChore(EnumChore.CHOP, player);
                break;
            case "gui.button.harvesting":
                startChore(EnumChore.HARVEST, player);
                break;
            case "gui.button.stopworking":
                stopChore();
                break;
        }
    }

    private boolean handleSpecialCaseGift(EntityPlayer player, ItemStack stack) {
        Item item = stack.getItem();

        if (item instanceof ItemSpecialCaseGift && !this.isChild()) { // special case gifts are rings so far so prevent giving them to children
            ItemSpecialCaseGift specialGift = (ItemSpecialCaseGift) item;
            boolean decStackSize = specialGift.handle(player, this);
            if (decStackSize && !player.isCreative()) {
                player.inventory.decrStackSize(player.inventory.currentItem, specialGift.getStackSizeToConsume());
            }
            return true;
        } else if (item == Items.CAKE) {
            Optional<Entity> spouse = Util.getEntityByUUID(world, get(SPOUSE_UUID).or(Constants.ZERO_UUID));
            if (spouse.isPresent()) {
                Entity spouseEntity = spouse.get();
                EntityVillagerMCA spouseVillager = spouseEntity instanceof EntityVillagerMCA ? (EntityVillagerMCA) spouseEntity : null;
                PlayerSaveData spousePlayerData = spouseEntity instanceof EntityPlayer ? PlayerSaveData.get((EntityPlayer) spouseEntity) : null;
                EntityVillagerMCA progressor = this.get(GENDER) == EnumGender.FEMALE.getId() || spouseVillager == null ? this : spouseVillager;
                boolean spouseMayProcreate = spouseVillager == null
                        ? spousePlayerData == null || spousePlayerData.mayProcreateAgain(world.getTotalWorldTime())
                        : spouseVillager.mayProcreateAgain(world.getTotalWorldTime());

                if (!mayProcreateAgain(world.getTotalWorldTime()) || !spouseMayProcreate) {
                    say(Optional.of(player), "interaction.procreate.fail.toosoon");
                    return false;
                }
                progressor.set(HAS_BABY, true);
                progressor.set(BABY_IS_MALE, rand.nextBoolean());
                progressor.set(BABY_AGE, 0);
                progressor.babyAge = 0;
                markProcreated(world.getTotalWorldTime());
                if (spouseVillager != null) {
                    spouseVillager.markProcreated(world.getTotalWorldTime());
                } else if (spousePlayerData != null) {
                    spousePlayerData.markProcreated(world.getTotalWorldTime());
                }
                progressor.spawnParticles(EnumParticleTypes.HEART);
            } else say(Optional.of(player), "gift.cake.fail");
        } else if (item == Items.GOLDEN_APPLE && this.isChild()) {
            this.addGrowth(((startingAge / 4) / 20 * -1));
            return true;
        }

        return false;
    }

    private void onEachClientUpdate() {
        if (get(IS_PROCREATING)) {
            this.rotationYawHead += 50.0F;
        }

        if (this.ticksExisted % 20 == 0) {
            onEachClientSecond();
        }
    }

    private void onEachClientSecond() {
        this.setSizeForAge();
    }

    private void onEachServerUpdate() {
        if (getProfessionForge() == ProfessionsMCA.guard && (this.ticksExisted <= 5 || this.ticksExisted % 20 == 0)) {
            removeExternalAvoidTasks();
        }

        if (this.ticksExisted % 20 == 0) { // Every second
            onEachServerSecond();
        }

        if (this.ticksExisted % 200 == 0 && this.getHealth() > 0.0F) { // Every 10 seconds and when we're not already dead
            if (this.getHealth() < this.getMaxHealth()) {
                this.setHealth(this.getHealth() + 1.0F); // heal
            }
        }

        updateAgeStateAndDimensions();
    }

    private void onEachServerSecond() {
        NBTTagCompound memories = get(PLAYER_HISTORY_MAP);
        memories.getKeySet().forEach((key) -> PlayerHistory.fromNBT(this, UUID.fromString(key), memories.getCompoundTag(key)).update());

        if (get(HAS_BABY)) {
            int babyAgeSeconds = get(BABY_AGE) + 1;
            set(BABY_AGE, babyAgeSeconds);
            this.babyAge = babyAgeSeconds / 60;

            if (babyAgeSeconds >= MCA.getConfig().babyGrowUpTime * 60) { // grow up time is in minutes and we measure age in seconds
                EntityVillagerMCA child = new EntityVillagerMCA(world, Optional.of(ProfessionsMCA.child), Optional.of(get(BABY_IS_MALE) ? EnumGender.MALE : EnumGender.FEMALE));
                child.set(EntityVillagerMCA.AGE_STATE, EnumAgeState.BABY.getId());
                child.setStartingAge(MCA.getConfig().childGrowUpTime * 60 * 20 * -1);
                child.setPosition(this.posX, this.posY, this.posZ);
                child.set(EntityVillagerMCA.PARENTS, ParentData.create(this.getUniqueID(), this.get(SPOUSE_UUID).get(), this.get(VILLAGER_NAME), this.get(SPOUSE_NAME)).toNBT());
                world.spawnEntity(child);

                set(HAS_BABY, false);
                set(BABY_AGE, 0);
                this.babyAge = 0;
            }
        }
    }

    public ResourceLocation getTextureResourceLocation() {
        EnumGender gender = EnumGender.byId(get(GENDER));
        String texture = get(TEXTURE);
        if (API.isLegacySkinPath(texture)) {
            texture = API.getFallbackSkin(gender);
        }

        return ResourceLocationCache.getResourceLocationFor(texture);
    }

    @Override
    protected void initEntityAI() {
        configureDoorNavigation();
        this.tasks.addTask(0, new EntityAIProspecting(this));
        this.tasks.addTask(0, new EntityAIHunting(this));
        this.tasks.addTask(0, new EntityAIChopping(this));
        this.tasks.addTask(0, new EntityAIHarvesting(this));
        this.tasks.addTask(0, new EntityAIFishing(this));
        this.tasks.addTask(0, new EntityAIMoveState(this));
        this.tasks.addTask(0, new EntityAIProcreate(this));
        this.tasks.addTask(5, new EntityAIGoWorkplace(this));
        this.tasks.addTask(5, new EntityAIGoHangout(this));
        this.tasks.addTask(4, new EntityAIMCAOpenDoor(this, true));
        this.tasks.addTask(1, new EntityAISleeping(this));
    }

    public void refreshSpecialAI() {
        getNavigator().clearPath();
        clearAITasks();
        setAttackTarget(null);
        clearTransientAIState();
        if (isSleeping()) {
            stopSleeping();
        }
        initEntityAI();
        applySpecialAI();
    }

    private void refreshLoadedAI() {
        this.getNavigator().clearPath();
        clearAITasks();
        setAttackTarget(null);
        initEntityAI();
        applySpecialAI();
    }

    private void clearAITasks() {
        for (EntityAITasks.EntityAITaskEntry entry : new ArrayList<>(this.tasks.taskEntries)) {
            this.tasks.removeTask(entry.action);
        }
        for (EntityAITasks.EntityAITaskEntry entry : new ArrayList<>(this.targetTasks.taskEntries)) {
            this.targetTasks.removeTask(entry.action);
        }
    }

    private void restoreLoadedTransientState() {
        clearTransientAIState();
        set(IS_PROCREATING, false);

        if (get(SLEEPING) && !shouldStaySleepingAfterLoad()) {
            set(SLEEPING, false);
            set(BED_POS, BlockPos.ORIGIN);
        }
    }

    private void clearTransientAIState() {
        setSwingingArms(false);
        setChargingRangedWeapon(false);
        resetActiveHand();
        TConstructCompat.setCrossbowLoaded(getHeldItemMainhand(), false);
    }

    private boolean shouldStaySleepingAfterLoad() {
        if (world == null || world.isDaytime()) {
            return false;
        }

        BlockPos bedLocation = get(BED_POS);
        if (BlockPos.ORIGIN.equals(bedLocation) || !world.isBlockLoaded(bedLocation)) {
            return false;
        }

        IBlockState state = world.getBlockState(bedLocation);
        return state != null && state.getBlock().isBed(state, world, bedLocation, this);
    }

    public void removeExternalAvoidTasks() {
        if (getProfessionForge() == ProfessionsMCA.guard) {
            removeCertainTasks(EntityAIAvoidEntity.class);
        }
    }

    public void setBanditPillagerCareer() {
        setBanditCareer("pillager", ProfessionsMCA.bandit_pillager);
    }

    public void setBanditMeleeCareer() {
        setBanditCareer("marauder", ProfessionsMCA.bandit_marauder);
    }

    public boolean hasBanditCareer() {
        VillagerRegistry.VillagerCareer career = getVanillaCareer();
        return career != null && (career == ProfessionsMCA.bandit_marauder || career == ProfessionsMCA.bandit_outlaw || career == ProfessionsMCA.bandit_pillager
                || "marauder".equals(career.getName()) || "outlaw".equals(career.getName()) || "pillager".equals(career.getName()));
    }

    private void setBanditCareer(String careerName, VillagerRegistry.VillagerCareer fallbackCareer) {
        List<VillagerRegistry.VillagerCareer> careers = ObfuscationReflectionHelper.getPrivateValue(VillagerRegistry.VillagerProfession.class, ProfessionsMCA.bandit, 3);
        for (int i = 0; i < careers.size(); i++) {
            if (careers.get(i) == fallbackCareer || careerName.equals(careers.get(i).getName())) {
                setVanillaCareer(i);
                return;
            }
        }

        if (world != null) {
            setVanillaCareer(ProfessionsMCA.bandit.getRandomCareer(world.rand));
        }
    }

    private void applySpecialAI() {
        resetSpecialAI();

        if (getProfessionForge() == ProfessionsMCA.bandit) {
            this.tasks.taskEntries.clear();
            this.tasks.addTask(0, new EntityAISwimming(this));
            if (isBanditArcher()) {
                this.tasks.addTask(1, new EntityAIArcherGuard(this, GUARD_ARCHER_SPEED, 20, 15.0F));
            } else {
                this.tasks.addTask(1, new EntityAIAttackMelee(this, GUARD_MELEE_SPEED, false));
            }
            this.tasks.addTask(2, new EntityAIMoveThroughVillage(this, GUARD_PATROL_SPEED, false));
            this.tasks.addTask(4, new EntityAIMCAOpenDoor(this, true));
            this.tasks.addTask(8, new EntityAIMCAWander(this, GUARD_PATROL_SPEED, 80));
            this.tasks.addTask(9, new EntityAIWatchClosest(this, EntityPlayer.class, 8.0F));
            this.tasks.addTask(10, new EntityAILookIdle(this));

            this.targetTasks.addTask(0, new EntityAIHurtByTarget(this, false));
            this.targetTasks.addTask(1, new EntityAINearestAttackableTarget<>(this, EntityZombieVillagerMCA.class, 10, true, false, null));
            this.targetTasks.addTask(2, new EntityAINearestAttackableTarget<>(this, EntityVillagerMCA.class, 10, false, false, BANDIT_TARGET_SELECTOR));
            this.targetTasks.addTask(3, new EntityAINearestAttackableTarget<>(this, EntityPlayer.class, true));
        } else if (getProfessionForge() == ProfessionsMCA.guard) {
            removeExternalAvoidTasks();

            this.tasks.addTask(0, new EntityAISwimming(this));
            if (isGuardArcher()) {
                this.tasks.addTask(1, new EntityAIArcherGuard(this, GUARD_ARCHER_SPEED, 20, 15.0F));
            } else {
                this.tasks.addTask(1, new EntityAIAttackMelee(this, GUARD_MELEE_SPEED, false));
            }
            this.tasks.addTask(2, new EntityAIMoveThroughVillage(this, GUARD_PATROL_SPEED, false));
            this.tasks.addTask(8, new EntityAIMCAWander(this, GUARD_PATROL_SPEED, 80));
            this.tasks.addTask(9, new EntityAIWatchClosest(this, EntityPlayer.class, 8.0F));
            this.tasks.addTask(10, new EntityAILookIdle(this));

            this.targetTasks.addTask(0, new EntityAIHurtByTarget(this, false));
            this.targetTasks.addTask(1, new EntityAINearestAttackableTarget<>(this, EntityZombieVillagerMCA.class, 10, true, false, null));
            this.targetTasks.addTask(2, new EntityAINearestAttackableTarget<>(this, EntityLivingBase.class, 20, false, false, target -> GuardTargeting.isGuardEnemy(this, target)));
        } else {
            // Restore the movement layer present on vanilla villagers. MCA's profession
            // and chore tasks are layered on top of these instead of replacing them.
            this.tasks.addTask(0, new EntityAISwimming(this));
            // Vanilla villagers flee hostile mobs. MCA bandits are villagers by
            // inheritance, so they must be included explicitly in the selector.
            this.tasks.addTask(1, new EntityAIAvoidEntity<>(this, EntityLivingBase.class, VILLAGER_THREAT_SELECTOR, 8.0F, 0.8D, 0.8D));
            this.tasks.addTask(2, new EntityAIMoveIndoors(this));
            this.tasks.addTask(3, new EntityAIRestrictOpenDoor(this));
            this.tasks.addTask(5, new EntityAIMoveTowardsRestriction(this, 0.6D));
            this.tasks.addTask(7, new EntityAIFollowGolem(this));
            this.tasks.addTask(0, new EntityAIDefendFromTarget(this));
            this.tasks.addTask(8, new EntityAIMCAWander(this, VILLAGER_IDLE_SPEED, VILLAGER_WANDER_EXECUTION_CHANCE));
            this.tasks.addTask(9, new EntityAIWatchClosest(this, EntityPlayer.class, 8.0F));
            this.tasks.addTask(10, new EntityAILookIdle(this));

            this.targetTasks.addTask(0, new EntityAINearestAttackableTarget<>(this, EntityZombie.class, 100, false, false, null));
        }

        configureDoorNavigation();
    }

    private void resetSpecialAI() {
        this.targetTasks.taskEntries.clear();
        removeCertainTasks(EntityAISwimming.class);
        removeCertainTasks(EntityAIMoveIndoors.class);
        removeCertainTasks(EntityAIRestrictOpenDoor.class);
        removeCertainTasks(EntityAIMoveTowardsRestriction.class);
        removeCertainTasks(EntityAIFollowGolem.class);
        removeCertainTasks(EntityAIAttackMelee.class);
        removeCertainTasks(EntityAIAttackRanged.class);
        removeCertainTasks(EntityAIArcherGuard.class);
        removeCertainTasks(EntityAIMoveThroughVillage.class);
        removeCertainTasks(EntityAIDefendFromTarget.class);
        removeCertainTasks(EntityAIAvoidEntity.class);
        removeCertainTasks(EntityAIWanderAvoidWater.class);
        removeCertainTasks(EntityAIMCAWander.class);
        removeCertainTasks(EntityAIWatchClosest.class);
        removeCertainTasks(EntityAILookIdle.class);
    }

    private boolean isGuardArcher() {
        return getProfessionForge() == ProfessionsMCA.guard && ProfessionsMCA.isGuardArcherCareer(getVanillaCareer());
    }

    private boolean isBanditArcher() {
        return getProfessionForge() == ProfessionsMCA.bandit && ProfessionsMCA.isBanditPillagerCareer(getVanillaCareer());
    }

    //guards should not run away from zombies
    //TODO: should only avoid zombies when low on health
    private void removeCertainTasks(Class typ) {
        Iterator<EntityAITasks.EntityAITaskEntry> iterator = this.tasks.taskEntries.iterator();

        while (iterator.hasNext()) {
            EntityAITasks.EntityAITaskEntry entityaitasks$entityaitaskentry = iterator.next();
            EntityAIBase entityaibase = entityaitasks$entityaitaskentry.action;

            if (typ.isInstance(entityaibase)) {
                iterator.remove();
            }
        }
    }

    public void spawnParticles(EnumParticleTypes particleType) {
        if (this.world.isRemote) {
            for (int i = 0; i < 5; ++i) {
                double d0 = this.rand.nextGaussian() * 0.02D;
                double d1 = this.rand.nextGaussian() * 0.02D;
                double d2 = this.rand.nextGaussian() * 0.02D;
                this.world.spawnParticle(particleType, this.posX + (double) (this.rand.nextFloat() * this.width * 2.0F) - (double) this.width, this.posY + 1.0D + (double) (this.rand.nextFloat() * this.height), this.posZ + (double) (this.rand.nextFloat() * this.width * 2.0F) - (double) this.width, d0, d1, d2);
            }
        } else {
            NetMCA.INSTANCE.sendToAll(new NetMCA.SpawnParticles(this.getUniqueID(), particleType));
        }
    }

    public void stopChore() {
        set(ACTIVE_CHORE, EnumChore.NONE.getId());
        set(CHORE_ASSIGNING_PLAYER, Optional.of(Constants.ZERO_UUID));
        getNavigator().clearPath();
    }

    public void startChore(EnumChore chore, EntityPlayer player) {
        set(ACTIVE_CHORE, chore.getId());
        set(CHORE_ASSIGNING_PLAYER, Optional.of(player.getUniqueID()));
        set(MOVE_STATE, EnumMoveState.MOVE.getId());
        this.playerToFollowUUID = Constants.ZERO_UUID;
        getNavigator().clearPath();
    }

    public boolean playerIsParent(EntityPlayer player) {
        ParentData data = ParentData.fromNBT(get(PARENTS));
        return data.getParent1UUID().equals(player.getUniqueID()) || data.getParent2UUID().equals(player.getUniqueID());
    }

    @Override
    public BlockPos getHomePosition() {
        return home;
    }

    @Override
    public void detachHome() {
        // no-op, skip EntityVillager's detaching homes which messes up MoveTowardsRestriction.
    }

    public String getCurrentActivity() {
        EnumMoveState moveState = EnumMoveState.byId(get(MOVE_STATE));
        if (moveState != EnumMoveState.MOVE) {
            return moveState.getFriendlyName();
        }

        EnumChore chore = EnumChore.byId(get(ACTIVE_CHORE));
        if (chore != EnumChore.NONE) {
            return chore.getFriendlyName();
        }

        return null;
    }

    public boolean moveTowardsBlock(BlockPos target) {
        return moveTowardsBlock(target, 0.5D);
    }

    public boolean moveTowardsBlock(BlockPos target, double speed) {
        if (target == null || BlockPos.ORIGIN.equals(target)) {
            getNavigator().clearPath();
            return false;
        }

        double range = getNavigator().getPathSearchRange() - 6.0D;

        if (getDistanceSq(target) > Math.pow(range, 2.0)) {
            Vec3d vec3d = RandomPositionGenerator.findRandomTargetBlockTowards(this, (int) range, 8, new Vec3d(target.getX(), target.getY(), target.getZ()));
            if (vec3d == null) {
                return false;
            }

            if (getNavigator().setPath(getNavigator().getPathToXYZ(vec3d.x, vec3d.y, vec3d.z), speed)) {
                return true;
            }

            return attemptTeleport(vec3d.x, vec3d.y, vec3d.z);
        } else {
            if (getNavigator().setPath(getNavigator().getPathToPos(target), speed)) {
                return true;
            }

            return attemptTeleport(target.getX(), target.getY(), target.getZ());
        }
    }

    //searches for the nearest bed
    public BlockPos searchBed() {
        List<BlockPos> nearbyBeds = Util.getNearbyBlocks(getPos(), world, BlockBed.class, 8, 8);
        List<BlockPos> valid = new ArrayList<>();
        for (BlockPos pos : nearbyBeds) {
            IBlockState state = world.getBlockState(pos);
            if (!(state.getValue(OCCUPIED)) && state.getValue(PART) != BlockBed.EnumPartType.HEAD) {
                valid.add(pos);
            }
        }
        return Util.getNearestPoint(getPos(), valid);
    }

    /**
     * Returns the orientation of the bed in degrees.
     */
    @SideOnly(Side.CLIENT)
    public float getBedOrientationInDegrees() {
        BlockPos bedLocation = get(EntityVillagerMCA.BED_POS);
        IBlockState state = BlockPos.ORIGIN.equals(bedLocation) ? null : this.world.getBlockState(bedLocation);
        if (state != null && state.getBlock().isBed(state, world, bedLocation, this)) {
            EnumFacing enumfacing = state.getBlock().getBedDirection(state, world, bedLocation);

            switch (enumfacing) {
                case SOUTH:
                    return 90.0F;
                case WEST:
                    return 0.0F;
                case NORTH:
                    return 270.0F;
                case EAST:
                    return 180.0F;
            }
        }

        return 0.0F;
    }

    public boolean isSleeping() {
        return get(SLEEPING);
    }

    private void updateSleeping() {
        if (isSleeping()) {
            BlockPos bedLocation = get(EntityVillagerMCA.BED_POS);

            final IBlockState state = this.world.isBlockLoaded(bedLocation) ? this.world.getBlockState(bedLocation) : null;
            final boolean isBed = state != null && state.getBlock().isBed(state, this.world, bedLocation, this);

            if (isBed) {
                final EnumFacing enumfacing = state.getBlock() instanceof BlockHorizontal ? state.getValue(BlockHorizontal.FACING) : null;

                if (enumfacing != null) {
                    float f1 = 0.5F + (float) enumfacing.getXOffset() * 0.4F;
                    float f = 0.5F + (float) enumfacing.getZOffset() * 0.4F;
                    this.setRenderOffsetForSleep(enumfacing);
                    this.setPosition((double) ((float) bedLocation.getX() + f1), (double) ((float) bedLocation.getY() + 0.6875F), (double) ((float) bedLocation.getZ() + f));
                } else {
                    this.setPosition((double) ((float) bedLocation.getX() + 0.5F), (double) ((float) bedLocation.getY() + 0.6875F), (double) ((float) bedLocation.getZ() + 0.5F));
                }

                this.setSize(MCAVillagerDimensions.SLEEPING_WIDTH, MCAVillagerDimensions.SLEEPING_HEIGHT);

                this.motionX = 0.0D;
                this.motionY = 0.0D;
                this.motionZ = 0.0D;
            } else {
                set(EntityVillagerMCA.BED_POS, BlockPos.ORIGIN);
                stopSleeping();
            }
        } else {
            this.setSizeForAge();
        }
    }

    private void setRenderOffsetForSleep(EnumFacing bedDirection) {
        this.renderOffsetX = -1.0F * (float) bedDirection.getXOffset();
        this.renderOffsetZ = -1.0F * (float) bedDirection.getZOffset();
    }

    public void startSleeping() {
        if (this.isRiding()) {
            this.dismountRidingEntity();
        }

        set(SLEEPING, true);

        BlockPos bedLocation = get(EntityVillagerMCA.BED_POS);
        IBlockState blockstate = this.world.getBlockState(bedLocation);
        if (blockstate.getBlock() == Blocks.BED) {
            blockstate.getBlock().setBedOccupied(world, bedLocation, null, true);
        }
    }

    public void stopSleeping() {
        BlockPos bedLocation = get(EntityVillagerMCA.BED_POS);
        if (!BlockPos.ORIGIN.equals(bedLocation)) {
            IBlockState blockstate = this.world.getBlockState(bedLocation);

            if (blockstate.getBlock().isBed(blockstate, world, bedLocation, this)) {
                blockstate.getBlock().setBedOccupied(world, bedLocation, null, false);
                BlockPos blockpos = blockstate.getBlock().getBedSpawnPosition(blockstate, world, bedLocation, null);

                if (blockpos == null) {
                    blockpos = bedLocation.up();
                }

                this.setPosition((double) ((float) blockpos.getX() + 0.5F), (double) ((float) blockpos.getY() + 0.1F), (double) ((float) blockpos.getZ() + 0.5F));
            }
        }

        set(SLEEPING, false);
    }
}
