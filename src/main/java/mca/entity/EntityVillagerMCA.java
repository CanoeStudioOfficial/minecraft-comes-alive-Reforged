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
import mca.compat.RetroFutureCompat;
import mca.compat.TConstructCompat;
import mca.entity.ai.*;
import mca.entity.ai.relationship.RelationshipState;
import mca.entity.ai.pathfinding.PathNavigateGroundMCA;
import mca.entity.ai.pathfinding.TeleportBlockBlacklist;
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
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.effect.EntityLightningBolt;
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

public class EntityVillagerMCA extends EntityVillager implements IRangedAttackMob, mca.entity.ai.Messenger {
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
    public static final DataParameter<Integer> MOOD = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.VARINT);
    public static final DataParameter<String> PERSONALITY = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.STRING);
    public static final DataParameter<NBTTagCompound> TRAITS = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.COMPOUND_TAG);
    public static final DataParameter<NBTTagCompound> GENETICS = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.COMPOUND_TAG);
    public static final DataParameter<Boolean> WIDOWED = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.BOOLEAN);
    public static final DataParameter<Integer> VILLAGE_ID = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.VARINT);
    public static final DataParameter<Integer> APPEARANCE_STYLE = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.VARINT);
    public static final DataParameter<Integer> PANIC_TIMER = EntityDataManager.createKey(EntityVillagerMCA.class, DataSerializers.VARINT);

    private static final UUID TRAIT_SPEED_MODIFIER = UUID.fromString("e1f6c8e2-3c4d-4d5e-9a1b-7f2a6c3d8b01");
    private static final UUID TRAIT_DAMAGE_MODIFIER = UUID.fromString("e1f6c8e2-3c4d-4d5e-9a1b-7f2a6c3d8b02");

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
    private float panicAnimationProgress;
    private float panicAnimationProgressO;
    private int panicAnimationHoldTicks;
    private ItemStack defaultMainHandStack = ItemStack.EMPTY;
    private VillagerRegistry.VillagerProfession defaultMainHandProfession;
    private VillagerRegistry.VillagerCareer defaultMainHandCareer;

    @Nullable
    private BlockPos mourningSite;
    private boolean mourningAmbient;
    private long mourningRetryAt;
    private ItemStack mourningPreviousHand = ItemStack.EMPTY;
    private ItemStack mourningFlower = ItemStack.EMPTY;
    private long lastAmbientMourning = Long.MIN_VALUE;
    private UUID lastHitByPlayer;
    private long lastHitByPlayerTime;

    private final mca.entity.ai.ConversationManager conversationManager = new mca.entity.ai.ConversationManager(this);
    private UUID interactingPlayerUUID;
    private long interactingPlayerExpire;
    private boolean wearsArmor;
    private boolean armorWearEnabled = true;
    private boolean hideDefaultEquipment;
    private mca.entity.ai.RangedCombatState rangedCombatState = mca.entity.ai.RangedCombatState.HOLD;
    @Nullable
    private BlockPos mourningPosition;

    private final LongTermMemory longTermMemory = new LongTermMemory(this);
    private final Traits traits = new Traits(this);
    private final Genetics genetics = new Genetics(this);
    private final Pregnancy pregnancy = new Pregnancy(this);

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
        this.moveHelper = new mca.entity.ai.MCAMoveHelper(this);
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
            set(MOOD, randomMoodValue());
            boolean child = profession.isPresent() && profession.get() == ProfessionsMCA.child;
            set(PERSONALITY, Personality.getRandom(worldIn.rand, child).getId());
            if (child) {
                set(TRAITS, new NBTTagCompound());
            } else {
                this.traits.randomize();
                if (!profession.isPresent() && this.traits.hasTrait(Traits.SIRBEN)) {
                    setProfession(ProfessionsMCA.cultist);
                    setVanillaCareer(0);
                }
            }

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
        this.dataManager.register(MOOD, 0);
        this.dataManager.register(PERSONALITY, Personality.UNASSIGNED.getId());
        this.dataManager.register(TRAITS, new NBTTagCompound());
        this.dataManager.register(GENETICS, new NBTTagCompound());
        this.dataManager.register(WIDOWED, false);
        this.dataManager.register(VILLAGE_ID, 0);
        this.dataManager.register(APPEARANCE_STYLE, 0);
        this.dataManager.register(PANIC_TIMER, 0);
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

    @Override
    public EntityVillagerMCA asMessenger() {
        return this;
    }

    public mca.entity.ai.ConversationManager getConversationManager() {
        return this.conversationManager;
    }

    public InventoryMCA getInventory() {
        return this.inventory;
    }

    public void queueMessage(Entity receiver, String message) {
        this.conversationManager.addMessage(receiver, message);
    }

    public void queueMessage(Entity receiver, String phraseId, Object... params) {
        this.conversationManager.addMessage(receiver, phraseId, params);
    }

    @Nullable
    public EntityPlayer getInteractingPlayer() {
        if (interactingPlayerUUID == null || world == null) {
            return null;
        }
        if (world.getTotalWorldTime() > interactingPlayerExpire) {
            interactingPlayerUUID = null;
            return null;
        }
        EntityPlayer player = world.getPlayerEntityByUUID(interactingPlayerUUID);
        if (player == null || !player.isEntityAlive()) {
            interactingPlayerUUID = null;
            return null;
        }
        return player;
    }

    public void setInteractingPlayer(@Nullable EntityPlayer player) {
        if (player == null || world == null) {
            interactingPlayerUUID = null;
            interactingPlayerExpire = 0L;
            return;
        }
        interactingPlayerUUID = player.getUniqueID();
        interactingPlayerExpire = world.getTotalWorldTime() + 200L;
    }

    public void clearInteractingPlayer() {
        interactingPlayerUUID = null;
        interactingPlayerExpire = 0L;
    }

    public boolean isUsingRecoveryFood() {
        if (!isHandActive()) {
            return false;
        }
        ItemStack active = getActiveItemStack();
        return !active.isEmpty() && (active.getItem() instanceof net.minecraft.item.ItemFood
                || active.getItem() instanceof net.minecraft.item.ItemPotion)
                && isSafeConsumable(active);
    }

    /**
     * 26.2 VillagerEntityMCA.canEat：含危险状态效果的食物/药水不作为恢复进食。
     */
    public boolean isSafeConsumable(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (stack.getItem() instanceof net.minecraft.item.ItemFood) {
            Object potionEffect = ObfuscationReflectionHelper.getPrivateValue(net.minecraft.item.ItemFood.class,
                    (net.minecraft.item.ItemFood) stack.getItem(), "potionId");
            if (potionEffect instanceof net.minecraft.potion.PotionEffect
                    && mca.entity.ai.StatusEffectDangerSet.isDangerous((net.minecraft.potion.PotionEffect) potionEffect)) {
                return false;
            }
        }
        for (net.minecraft.potion.PotionEffect effect : net.minecraft.potion.PotionUtils.getEffectsFromStack(stack)) {
            if (mca.entity.ai.StatusEffectDangerSet.isDangerous(effect)) {
                return false;
            }
        }
        return true;
    }

    public boolean isWearingArmor() {
        return wearsArmor;
    }

    public void setWearsArmor(boolean wearsArmor) {
        this.wearsArmor = wearsArmor;
    }

    public boolean isArmorWearEnabled() {
        return armorWearEnabled;
    }

    public void setArmorWearEnabled(boolean enabled) {
        this.armorWearEnabled = enabled;
    }

    public boolean isHideDefaultEquipment() {
        return hideDefaultEquipment;
    }

    public void setHideDefaultEquipment(boolean hide) {
        this.hideDefaultEquipment = hide;
    }

    public mca.entity.ai.RangedCombatState getRangedCombatState() {
        return rangedCombatState;
    }

    public void setRangedCombatState(mca.entity.ai.RangedCombatState state) {
        this.rangedCombatState = state == null ? mca.entity.ai.RangedCombatState.HOLD : state;
    }

    public boolean isLeftHanded() {
        return traits.hasTrait(Traits.LEFT_HANDED);
    }

    public EnumHand getDominantHand() {
        return isLeftHanded() ? EnumHand.OFF_HAND : EnumHand.MAIN_HAND;
    }

    public EnumHand getOpposingHand() {
        return isLeftHanded() ? EnumHand.MAIN_HAND : EnumHand.OFF_HAND;
    }

    public EntityEquipmentSlot getDominantSlot() {
        return isLeftHanded() ? EntityEquipmentSlot.OFFHAND : EntityEquipmentSlot.MAINHAND;
    }

    public EntityEquipmentSlot getOpposingSlot() {
        return isLeftHanded() ? EntityEquipmentSlot.MAINHAND : EntityEquipmentSlot.OFFHAND;
    }

    public int getVillagerCareerLevel() {
        try {
            Integer level = ObfuscationReflectionHelper.getPrivateValue(EntityVillager.class, this, VANILLA_CAREER_LEVEL_FIELD_INDEX);
            return level == null ? 1 : Math.max(1, level);
        } catch (RuntimeException e) {
            return 1;
        }
    }

    @Nullable
    public BlockPos getMourningPosition() {
        return mourningPosition;
    }

    public void setMourningPosition(@Nullable BlockPos mourningPosition) {
        this.mourningPosition = mourningPosition;
    }

    @Override
    public boolean attemptTeleport(double x, double y, double z) {
        if (TeleportBlockBlacklist.isBlocked(world, x, y, z)) {
            return false;
        }
        return super.attemptTeleport(x, y, z);
    }

    @Override
    public void faceEntity(Entity entityIn, float maxYawIncrease, float maxPitchIncrease) {
        super.faceEntity(entityIn, maxYawIncrease, maxPitchIncrease);
        if (mca.entity.ai.RangedWeaponHelper.isHoldingSupportedWeapon(this)) {
            // 远程战斗时保持身体朝向目标，避免横移/后撤瞬间身体背对敌人。
            this.rotationYawHead = this.rotationYaw;
        }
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
        return entityIn.attackEntityFrom(DamageSource.causeMobDamage(this), ProfessionsMCA.isMilitaryProfession(this.getProfessionForge()) ? 9.0F : 2.0F);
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
        set(WIDOWED, nbt.getBoolean("widowed"));
        set(VILLAGE_ID, nbt.getInteger("villageId"));
        set(APPEARANCE_STYLE, nbt.getInteger("appearanceStyle"));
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
        if (nbt.getBoolean("hasMourningSite")) {
            this.mourningSite = new BlockPos(nbt.getInteger("mourningSiteX"), nbt.getInteger("mourningSiteY"), nbt.getInteger("mourningSiteZ"));
        } else {
            this.mourningSite = null;
        }
        this.mourningAmbient = nbt.getBoolean("mourningAmbient");
        this.mourningRetryAt = nbt.getLong("mourningRetryAt");
        this.lastAmbientMourning = nbt.hasKey("lastAmbientMourning") ? nbt.getLong("lastAmbientMourning") : Long.MIN_VALUE;
        this.mourningPreviousHand = nbt.hasKey("mourningPreviousHand", 10)
                ? new ItemStack(nbt.getCompoundTag("mourningPreviousHand")) : ItemStack.EMPTY;
        this.mourningFlower = nbt.hasKey("mourningFlower", 10)
                ? new ItemStack(nbt.getCompoundTag("mourningFlower")) : ItemStack.EMPTY;
        inventory.readInventoryFromNBT(nbt.getTagList("inventory", 10));

        // Vanilla Age doesn't apply from the superclass call. Causes children to revert to the starting age on world reload.
        this.startingAge = nbt.hasKey("startingAge") ? nbt.getInteger("startingAge") : getDefaultStartingAge(nbt.getInteger("Age"));
        setIfDataReady(STARTING_AGE, this.startingAge);
        setGrowingAge(nbt.getInteger("Age"));
        if (nbt.hasKey("mood")) {
            set(MOOD, MoodGroup.clampMood(nbt.getInteger("mood")));
        } else {
            set(MOOD, randomMoodValue());
        }
        Personality personality = Personality.getById(nbt.getString("personality"));
        if (personality == Personality.UNASSIGNED || !personality.isValidFor(isChild())) {
            personality = Personality.getRandom(this.rand, isChild());
        }
        set(PERSONALITY, personality.getId());
        if (nbt.hasKey("traits", 10)) {
            set(TRAITS, nbt.getCompoundTag("traits").copy());
        } else {
            set(TRAITS, new NBTTagCompound());
            this.traits.randomize();
        }
        this.longTermMemory.readFromNbt(nbt);
        if (this.traits.hasTrait(Traits.SIRBEN)) {
            set(SIRBEN, true);
        }
        if (nbt.hasKey("genetics", 10)) {
            set(GENETICS, nbt.getCompoundTag("genetics").copy());
        } else {
            set(GENETICS, new NBTTagCompound());
            if (world != null && !world.isRemote) {
                this.genetics.randomize();
            }
        }

        this.home = new BlockPos(nbt.getDouble("homePositionX"), nbt.getDouble("homePositionY"), nbt.getDouble("homePositionZ"));
        this.playerToFollowUUID = nbt.getUniqueId("playerToFollowUUID");
        this.babyAge = nbt.getInteger("babyAge");
        set(BABY_AGE, nbt.hasKey("babyAgeSeconds") ? nbt.getInteger("babyAgeSeconds") : this.babyAge * 60);
        this.pregnancy.readFromNbt(nbt);

        restoreLoadedTransientState();
        // EntityLiving creates the initial task list before MCA profession data is
        // read. Rebuild it now, after the profession and movement state are valid,
        // so the first server tick cannot use the wrong AI profile.
        if (world != null && !world.isRemote) {
            refreshLoadedAI();
        }
        applyTraitAttributeModifiers();
        if (world != null) {
            updateAgeStateAndDimensions();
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
        nbt.setBoolean("widowed", get(WIDOWED));
        nbt.setInteger("villageId", get(VILLAGE_ID));
        nbt.setInteger("appearanceStyle", get(APPEARANCE_STYLE));
        nbt.setInteger("lastProcreation", get(LAST_PROCREATION));
        nbt.setBoolean("infected", get(IS_INFECTED));
        nbt.setInteger("ageState", get(AGE_STATE));
        nbt.setInteger("startingAge", startingAge);
        nbt.setInteger("activeChore", get(ACTIVE_CHORE));
        nbt.setUniqueId("choreAssigningPlayer", get(CHORE_ASSIGNING_PLAYER).or(Constants.ZERO_UUID));
        nbt.setTag("inventory", inventory.writeInventoryToNBT());
        nbt.setInteger("babyAge", get(BABY_AGE) / 60);
        nbt.setInteger("babyAgeSeconds", get(BABY_AGE));
        this.pregnancy.writeToNbt(nbt);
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
        nbt.setInteger("mood", getMoodValue());
        nbt.setString("personality", getPersonality().getId());
        nbt.setTag("traits", get(TRAITS).copy());
        nbt.setTag("genetics", get(GENETICS).copy());
        this.longTermMemory.writeToNbt(nbt);
        nbt.setBoolean("hasMourningSite", this.mourningSite != null);
        if (this.mourningSite != null) {
            nbt.setInteger("mourningSiteX", this.mourningSite.getX());
            nbt.setInteger("mourningSiteY", this.mourningSite.getY());
            nbt.setInteger("mourningSiteZ", this.mourningSite.getZ());
        }
        nbt.setBoolean("mourningAmbient", this.mourningAmbient);
        nbt.setLong("mourningRetryAt", this.mourningRetryAt);
        nbt.setLong("lastAmbientMourning", this.lastAmbientMourning);
        if (!this.mourningPreviousHand.isEmpty()) {
            nbt.setTag("mourningPreviousHand", this.mourningPreviousHand.writeToNBT(new NBTTagCompound()));
        }
        if (!this.mourningFlower.isEmpty()) {
            nbt.setTag("mourningFlower", this.mourningFlower.writeToNBT(new NBTTagCompound()));
        }
    }

    @Override
    protected void damageEntity(@Nonnull DamageSource damageSource, float damageAmount) {
        // Guards, archers and mercenaries take 50% less damage
        if (ProfessionsMCA.isMilitaryProfession(getProfessionForge())) {
            damageAmount *= 0.50;
        }
        super.damageEntity(damageSource, damageAmount);

        Entity attacker = damageSource.getTrueSource();
        if (world != null && attacker instanceof EntityPlayer) {
            lastHitByPlayer = attacker.getUniqueID();
            lastHitByPlayerTime = world.getTotalWorldTime();
        }

        // Check for infection to apply. Does not affect guards.
        if (MCA.getConfig().enableInfection && getProfessionForge() != ProfessionsMCA.guard && damageSource.getImmediateSource() instanceof EntityZombie && getRNG().nextFloat() < MCA.getConfig().infectionChance / 100) {
            set(IS_INFECTED, true);
        }
    }

    public static final int ANIMATION_NOD = 1;
    public static final int ANIMATION_SHAKE = 2;
    public static final int ANIMATION_HUG = 3;
    public static final int ANIMATION_KISS = 4;
    public static final int ANIMATION_CHEER = 5;
    public static final int ANIMATION_GIFT = 6;

    private int interactionAnimation;
    private int interactionAnimationTicks;

    /** 播放交互动画（点头、摇头、拥抱、亲吻、欢呼、赠礼），通过实体状态包同步客户端。 */
    public void playInteractionAnimation(int animation) {
        if (animation < 1 || animation > 6) {
            return;
        }
        if (!world.isRemote) {
            world.setEntityState(this, (byte) (80 + animation));
        } else {
            setClientInteractionAnimation(animation);
        }
    }

    private void setClientInteractionAnimation(int animation) {
        this.interactionAnimation = animation;
        this.interactionAnimationTicks = 30;
    }

    @Override
    public void handleStatusUpdate(byte id) {
        if (id >= 81 && id <= 86) {
            setClientInteractionAnimation(id - 80);
        } else {
            super.handleStatusUpdate(id);
        }
    }

    public int getInteractionAnimation() {
        return interactionAnimation;
    }

    public int getInteractionAnimationTicks() {
        return interactionAnimationTicks;
    }

    public void tickPanicAnimation(boolean panicking) {
        panicAnimationProgressO = panicAnimationProgress;
        if (panicking) {
            panicAnimationHoldTicks = 35;
        } else if (panicAnimationHoldTicks > 0) {
            panicAnimationHoldTicks--;
        }
        float target = panicAnimationHoldTicks > 0 ? 1.0F : 0.0F;
        float delta = MathHelper.clamp(target - panicAnimationProgress, -0.12F, 0.12F);
        panicAnimationProgress = MathHelper.clamp(panicAnimationProgress + delta, 0.0F, 1.0F);
    }

    public float getPanicAnimationProgress(float partialTicks) {
        return MathHelper.clamp(panicAnimationProgressO + (panicAnimationProgress - panicAnimationProgressO) * partialTicks, 0.0F, 1.0F);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        updateSwinging();
        updateSleeping();
        tickCombatFacing();

        if (world.isRemote && interactionAnimationTicks > 0) {
            interactionAnimationTicks--;
            if (interactionAnimationTicks == 0) {
                interactionAnimation = 0;
            }
        }

        if (!world.isRemote && this.ticksExisted == 1 && home.equals(BlockPos.ORIGIN)) {
            forcePositionAsHome();
        }

        if (this.isServerWorld()) {
            if (ticksExisted % 20 == 0) {
                mca.entity.data.VillagerTrackerManager.get(world).set(this);
            }
            boolean panicking = hurtTime > 0 || getRevengeTarget() != null
                    || (isEntityAlive() && getHealth() < getMaxHealth() * 0.35F);
            int panicTimer = get(PANIC_TIMER);
            int nextPanicTimer = panicking ? 40 : Math.max(0, panicTimer - 1);
            if (nextPanicTimer != panicTimer) {
                set(PANIC_TIMER, nextPanicTimer);
            }
            onEachServerUpdate();
        } else {
            tickPanicAnimation(get(PANIC_TIMER) > 0);
            onEachClientUpdate();
        }

        if (this.ticksExisted % 60 == 0 && this.rand.nextInt(50) == 0 && get(SIRBEN)) {
            SoundEvent sirbenSound = EnumGender.byId(get(GENDER)) == EnumGender.FEMALE
                    ? mca.core.minecraft.SoundsMCA.sirben_female : mca.core.minecraft.SoundsMCA.sirben_male;
            this.world.playSound(null, this.posX, this.posY, this.posZ, sirbenSound, this.getSoundCategory(), this.getSoundVolume(), this.getSoundPitch());
        }
        // 村庄环境声：村民在所属村庄内偶尔播放轻量环境音
        if (!this.world.isRemote && this.ticksExisted % 200 == 0 && getVillageId() > 0 && this.rand.nextInt(100) < 3) {
            this.world.playSound(null, this.posX, this.posY, this.posZ,
                    mca.core.minecraft.SoundsMCA.ambient_village, SoundCategory.NEUTRAL, 0.4F, 0.9F + this.rand.nextFloat() * 0.2F);
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        if (world == null) {
            return null;
        }
        boolean female = EnumGender.byId(get(GENDER)) == EnumGender.FEMALE;
        if (this.isChild()) {
            return mca.core.minecraft.SoundsMCA.villager_baby_laugh;
        }
        if (this.isSleeping()) {
            return female ? mca.core.minecraft.SoundsMCA.villager_female_snore : mca.core.minecraft.SoundsMCA.villager_male_snore;
        }
        if (get(IS_INFECTED)) {
            return this.rand.nextBoolean()
                    ? (female ? mca.core.minecraft.SoundsMCA.villager_female_cough : mca.core.minecraft.SoundsMCA.villager_male_cough)
                    : null;
        }
        Mood mood = getMood();
        if (mood.getSoundInterval() > 0 && this.ticksExisted % mood.getSoundInterval() == 0) {
            return female ? mood.getSoundFemale() : mood.getSoundMale();
        }
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource damageSourceIn) {
        boolean female = EnumGender.byId(get(GENDER)) == EnumGender.FEMALE;
        return female ? mca.core.minecraft.SoundsMCA.villager_female_hurt : mca.core.minecraft.SoundsMCA.villager_male_hurt;
    }

    @Override
    protected SoundEvent getDeathSound() {
        if (get(IS_INFECTED)) {
            return SoundEvents.ENTITY_ZOMBIE_DEATH;
        }
        boolean female = EnumGender.byId(get(GENDER)) == EnumGender.FEMALE;
        return female ? mca.core.minecraft.SoundsMCA.villager_female_scream : mca.core.minecraft.SoundsMCA.villager_male_scream;
    }

    public void playWelcomeSound() {
        if (world == null || this.isChild() || get(IS_INFECTED)) {
            return;
        }
        boolean female = EnumGender.byId(get(GENDER)) == EnumGender.FEMALE;
        playSound(female ? mca.core.minecraft.SoundsMCA.villager_female_greet : mca.core.minecraft.SoundsMCA.villager_male_greet,
                getSoundVolume(), getSoundPitch());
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
            mca.entity.data.VillagerTrackerManager.get(world).markDead(this);
            String causeName = cause.getImmediateSource() == null ? cause.getDamageType() : cause.getImmediateSource().getName();
            if (MCA.getConfig().logVillagerDeaths) {
                MCA.getLog().info("Villager death: " + get(VILLAGER_NAME) + ". Caused by: " + causeName + ". UUID: " + this.getUniqueID().toString());
            }

            inventory.dropAllItems();
            mca.entity.data.FamilyTree.get(world).markDeceased(this);
            String deathMessage = "";
            try {
                ITextComponent deathComponent = getCombatTracker().getDeathMessage();
                if (deathComponent != null) {
                    deathMessage = deathComponent.getUnformattedComponentText();
                }
            } catch (RuntimeException ignored) {
            }
            mca.village.VillageManager.get(world).recordDeath(this, deathMessage);
            mca.village.VillageManager.get(world).onVillagerDeath(this);

            // 高版本 villager_fate 进度触发器。
            Entity trueSource = cause == null ? null : cause.getTrueSource();
            mca.village.VillageManager villageManager = mca.village.VillageManager.get(world);
            mca.village.Village deathVillage = villageManager.getVillage(getVillageId());
            if (deathVillage == null) {
                deathVillage = villageManager.findNearestVillage(getPosition(), 64);
            }
            if (trueSource instanceof EntityPlayer) {
                EntityPlayer killer = (EntityPlayer) trueSource;
                mca.village.Rank rank = deathVillage == null
                        ? mca.village.Rank.OUTLAW : mca.village.VillageTasks.getRank(deathVillage, killer);
                mca.advancement.MCACriterionTriggers.triggerVillagerFate(killer,
                        mca.advancement.MCACriterionTriggers.villagerCause(this), rank);
                mca.advancement.MCACriterionTriggers.triggerVillagerFate(killer, "minecraft:villager", rank);
            } else if (trueSource != null) {
                String entityId = net.minecraft.entity.EntityList.getEntityString(trueSource);
                if (entityId == null) {
                    entityId = trueSource.getClass().getSimpleName();
                }
                for (EntityPlayer nearby : world.playerEntities) {
                    if (nearby.getDistance(this) <= 64.0F) {
                        mca.village.Rank rank = deathVillage == null
                                ? mca.village.Rank.OUTLAW : mca.village.VillageTasks.getRank(deathVillage, nearby);
                        mca.advancement.MCACriterionTriggers.triggerVillagerFate(nearby, entityId, rank);
                    }
                }
            }

            mca.village.Village homeVillage = mca.village.VillageManager.get(world).getVillage(getVillageId());
            String homeVillageName = homeVillage == null ? "" : homeVillage.getName();

            if (isMarried()) {
                UUID spouseUUID = get(SPOUSE_UUID).or(Constants.ZERO_UUID);
                Optional<EntityVillagerMCA> spouse = Util.getEntityByUUID(world, spouseUUID, EntityVillagerMCA.class);
                PlayerSaveData playerSaveData = PlayerSaveData.getExisting(world, spouseUUID);

                // Notify spouse of the death
                if (spouse.isPresent()) {
                    spouse.get().widow();
                } else if (playerSaveData != null) {
                    playerSaveData.widow();
                    EntityPlayer player = world.getPlayerEntityByUUID(spouseUUID);
                    if (player != null) {
                        playerSaveData = PlayerSaveData.get(player);
                        player.sendMessage(new TextComponentString(Constants.Color.RED + MCA.getLocalizer().localize("notify.spousedied", get(VILLAGER_NAME), causeName)));
                    }
                    playerSaveData.sendLetterOfCondolence(get(VILLAGER_NAME), homeVillageName);
                }
            }

            // Notify all parents of the death
            ParentData parents = ParentData.fromNBT(get(PARENTS));
            Arrays.stream(parents.getParentEntities(world))
                    .filter(e -> e instanceof EntityPlayer)
                    .forEach(e -> {
                        EntityPlayer player = (EntityPlayer) e;
                        player.sendMessage(new TextComponentString(Constants.Color.RED + MCA.getLocalizer().localize("notify.childdied", get(VILLAGER_NAME), causeName)));
                        PlayerSaveData.get(player).sendLetterOfCondolence(get(VILLAGER_NAME), homeVillageName);
                    });

            EntityVillagerMCA loadedSpouse = null;
            if (isMarried()) {
                UUID spouseUUID = get(SPOUSE_UUID).or(Constants.ZERO_UUID);
                Optional<EntityVillagerMCA> spouse = Util.getEntityByUUID(world, spouseUUID, EntityVillagerMCA.class);
                if (spouse.isPresent()) {
                    loadedSpouse = spouse.get();
                }
            }

            BlockPos burialSite = null;
            if (MCA.getConfig().enableGraveyardBurial) {
                burialSite = mca.entity.data.GraveyardManager.bury(world, this);
            }
            if (burialSite != null) {
                // Buried in a gravestone; the remains can be revived from the grave instead.
            } else {
                SavedVillagers.get(world).save(this);
            }

            Mourning.onTragedy(this, cause, burialSite, loadedSpouse);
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
        String color = this.getProfessionForge() == ProfessionsMCA.outlaw ? Constants.Color.RED
                : ProfessionsMCA.isMilitaryProfession(this.getProfessionForge()) ? Constants.Color.GREEN : "";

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
        if (!TConstructCompat.isCrossbow(getHeldItemMainhand()) && !RetroFutureCompat.isCrossbow(getHeldItemMainhand())) {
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
        if (TConstructCompat.shootCrossbow(this, heldItem, target) || RetroFutureCompat.shootCrossbow(this, heldItem, target)) {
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
            boolean military = getProfessionForge() != null && (ProfessionsMCA.isMilitaryProfession(getProfessionForge())
                    || getProfessionForge() == ProfessionsMCA.bandit);
            return !military || wearsArmor ? inventory.getBestArmorOfType(slotIn) : ItemStack.EMPTY;
        }
    }

    private ItemStack getDefaultMainHandStack(VillagerRegistry.VillagerProfession profession, VillagerRegistry.VillagerCareer career) {
        if (hideDefaultEquipment) {
            return ItemStack.EMPTY;
        }
        if (defaultMainHandStack.isEmpty() || defaultMainHandProfession != profession || defaultMainHandCareer != career) {
            defaultMainHandProfession = profession;
            defaultMainHandCareer = career;
            defaultMainHandStack = createDefaultMainHandStack(profession, career);
        }

        return defaultMainHandStack;
    }

    private ItemStack createDefaultMainHandStack(VillagerRegistry.VillagerProfession profession, VillagerRegistry.VillagerCareer career) {
        if (profession == ProfessionsMCA.bandit && ProfessionsMCA.isBanditPillagerCareer(career)) {
            ItemStack crossbow = RetroFutureCompat.getPillagerCrossbow(this);
            if (crossbow.isEmpty()) {
                crossbow = TConstructCompat.getPillagerCrossbow(this);
            }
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
        if (this.traits != null && this.traits.hasTrait(Traits.NO_AGING)
                && getGrowingAge() < 0 && age > getGrowingAge()) {
            return;
        }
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
        set(WIDOWED, false);
        set(VILLAGE_ID, 0);
        this.pregnancy.setPregnant(false);
    }

    public VillagerRegistry.VillagerCareer getVanillaCareer() {
        return this.getProfessionForge().getCareer(ObfuscationReflectionHelper.getPrivateValue(EntityVillager.class, this, VANILLA_CAREER_ID_FIELD_INDEX));
    }

    public void setVanillaCareer(int careerId) {
        ObfuscationReflectionHelper.setPrivateValue(EntityVillager.class, this, careerId, VANILLA_CAREER_ID_FIELD_INDEX);
    }

    private void tickCombatFacing() {
        if (!mca.entity.ai.RangedWeaponHelper.isHoldingSupportedWeapon(this)) {
            return;
        }
        boolean aiming = rangedCombatState != null && rangedCombatState.permitsAiming(this);
        if (aiming) {
            this.renderYawOffset = approachAngle(this.renderYawOffset, this.rotationYawHead, 30.0F);
        } else if (this.rotationYawHead != this.renderYawOffset) {
            this.rotationYawHead = approachAngle(this.rotationYawHead, this.renderYawOffset, 30.0F);
        }
    }

    private static float approachAngle(float from, float to, float maxDelta) {
        float delta = MathHelper.wrapDegrees(to - from);
        if (delta > maxDelta) delta = maxDelta;
        if (delta < -maxDelta) delta = -maxDelta;
        return from + delta;
    }

    private void setSizeForAge() {
        EnumAgeState age = getCurrentAgeState();
        float delta = getAgeProgressDelta();
        float horizontal = traits.getHorizontalScaleFactor() * genetics.getHorizontalScaleFactor();
        float vertical = traits.getVerticalScaleFactor() * genetics.getVerticalScaleFactor();
        this.setSize(MCAVillagerDimensions.getCollisionWidth(age, delta) * horizontal,
                MCAVillagerDimensions.getCollisionHeight(age, delta) * vertical);
        this.setScale(1.0F); // trigger rebuild of the bounding box
    }

    @Override
    public void onStruckByLightning(EntityLightningBolt lightningBolt) {
        super.onStruckByLightning(lightningBolt);
        if (world != null && !world.isRemote) {
            traits.addTrait(Traits.ELECTRIFIED);
        }
    }

    public float getRenderScaleForAge() {
        return MCAVillagerDimensions.getRenderScale(getCurrentAgeState(), getAgeProgressDelta());
    }

    public EnumAgeState getCurrentAgeStateForMCA() {
        return getCurrentAgeState();
    }

    /**
     * 高版本风格：判断村民最近是否被指定玩家攻击（用于对话道歉约束）。
     */
    public boolean isHitBy(EntityPlayer player) {
        return player != null && lastHitByPlayer != null
                && lastHitByPlayer.equals(player.getUniqueID())
                && world != null && world.getTotalWorldTime() - lastHitByPlayerTime < 2400L;
    }

    public void clearHitBy() {
        lastHitByPlayer = null;
        lastHitByPlayerTime = 0L;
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
        EnumAgeState previous = EnumAgeState.byId(get(AGE_STATE));
        if (serverSide && previous != target) {
            set(AGE_STATE, target.getId());
            if (this.world != null && !this.world.isRemote
                    && (target == EnumAgeState.CHILD || target == EnumAgeState.ADULT)
                    && previous != EnumAgeState.UNASSIGNED && previous.ordinal() < target.ordinal()) {
                for (Entity parent : ParentData.fromNBT(get(PARENTS)).getParentEntities(this.world)) {
                    if (parent instanceof EntityPlayer) {
                        mca.advancement.MCACriterionTriggers.triggerChildAgeState((EntityPlayer) parent, target.name());
                    }
                }
            }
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

    public boolean canMarryVillager() {
        return !isChild() && !isMarried() && !isEngaged() && !isPromised() && !get(IS_INFECTED);
    }

    public boolean canBeAttractedToVillager(EntityVillagerMCA other) {
        if (other == null || other == this || !canMarryVillager() || !other.canMarryVillager()) {
            return false;
        }
        EnumGender own = EnumGender.byId(get(GENDER));
        EnumGender theirs = EnumGender.byId(other.get(GENDER));
        return own != EnumGender.UNASSIGNED && theirs != EnumGender.UNASSIGNED && own != theirs;
    }

    public void marryVillager(EntityVillagerMCA other) {
        if (other == null || other == this) {
            return;
        }
        set(SPOUSE_UUID, Optional.of(other.getUniqueID()));
        set(SPOUSE_NAME, other.get(EntityVillagerMCA.VILLAGER_NAME));
        set(MARRIAGE_STATE, EnumMarriageState.MARRIED.getId());
        set(WIDOWED, false);
        if (world != null && !world.isRemote) {
            mca.entity.data.FamilyTree tree = mca.entity.data.FamilyTree.get(world);
            mca.entity.data.FamilyTreeNode node = tree.getOrCreate(this);
            tree.linkPartner(world, node, other.getUniqueID(), other.get(EntityVillagerMCA.VILLAGER_NAME),
                    RelationshipState.MARRIED_TO_VILLAGER);
            mca.entity.data.FamilyTreeNode otherNode = tree.getOrCreate(other);
            tree.linkPartner(world, otherNode, getUniqueID(), get(EntityVillagerMCA.VILLAGER_NAME),
                    RelationshipState.MARRIED_TO_VILLAGER);
        }
    }

    public void marry(EntityPlayer player) {
        set(SPOUSE_UUID, Optional.of(player.getUniqueID()));
        set(SPOUSE_NAME, player.getName());
        set(MARRIAGE_STATE, EnumMarriageState.MARRIED.getId());
        set(WIDOWED, false);
        syncFamilyPartner(player, RelationshipState.MARRIED_TO_PLAYER);
        if (world != null && !world.isRemote && player != null) {
            mca.village.VillageManager.get(world).recordMarriage(this, player.getName());
            mca.advancement.MCACriterionTriggers.triggerGenericEvent(player, "marriage");
        }
    }

    public void engage(EntityPlayer player) {
        set(SPOUSE_UUID, Optional.of(player.getUniqueID()));
        set(SPOUSE_NAME, player.getName());
        set(MARRIAGE_STATE, EnumMarriageState.ENGAGED.getId());
        set(WIDOWED, false);
        syncFamilyPartner(player, RelationshipState.ENGAGED);
    }

    public void endMarriage() {
        UUID formerPartner = get(SPOUSE_UUID).or(Constants.ZERO_UUID);
        set(SPOUSE_UUID, Optional.of(Constants.ZERO_UUID));
        set(SPOUSE_NAME, "");
        set(MARRIAGE_STATE, EnumMarriageState.NOT_MARRIED.getId());
        set(WIDOWED, false);
        if (world != null && !world.isRemote && mca.entity.data.FamilyTreeNode.isValid(formerPartner)) {
            mca.entity.data.FamilyTree.get(world).clearPartnership(getUniqueID(), formerPartner);
        }
    }

    private void syncFamilyPartner(EntityPlayer player, RelationshipState state) {
        if (world == null || world.isRemote || player == null) {
            return;
        }
        mca.entity.data.FamilyTree tree = mca.entity.data.FamilyTree.get(world);
        mca.entity.data.FamilyTreeNode node = tree.getOrCreate(this);
        tree.linkPartner(world, node, player.getUniqueID(), player.getName(), state);
    }

    public void widow() {
        set(SPOUSE_UUID, Optional.of(Constants.ZERO_UUID));
        set(SPOUSE_NAME, "");
        set(MARRIAGE_STATE, EnumMarriageState.NOT_MARRIED.getId());
        set(WIDOWED, true);
    }

    public boolean isWidowed() {
        return get(WIDOWED);
    }

    public int getVillageId() {
        return get(VILLAGE_ID);
    }

    public void setVillageId(int villageId) {
        set(VILLAGE_ID, villageId);
    }

    public void setVillageHome(BlockPos home) {
        if (home == null) {
            return;
        }
        this.home = home;
        this.setHomePosAndDistance(home, 64);
    }

    public RelationshipState getRelationshipState() {
        if (get(WIDOWED)) {
            return RelationshipState.WIDOW;
        }
        EnumMarriageState state = EnumMarriageState.byId(get(MARRIAGE_STATE));
        if (state == EnumMarriageState.PROMISED) {
            return RelationshipState.PROMISED;
        }
        if (state == EnumMarriageState.ENGAGED) {
            return RelationshipState.ENGAGED;
        }
        if (state == EnumMarriageState.MARRIED) {
            UUID spouseUUID = get(SPOUSE_UUID).or(Constants.ZERO_UUID);
            if (Constants.ZERO_UUID.equals(spouseUUID)) {
                return RelationshipState.SINGLE;
            }
            if (world == null) {
                return RelationshipState.MARRIED_TO_PLAYER;
            }
            if (world.getPlayerEntityByUUID(spouseUUID) != null) {
                return RelationshipState.MARRIED_TO_PLAYER;
            }
            if (world.isRemote) {
                return RelationshipState.MARRIED_TO_PLAYER;
            }
            return PlayerSaveData.getExisting(world, spouseUUID) != null
                    ? RelationshipState.MARRIED_TO_PLAYER : RelationshipState.MARRIED_TO_VILLAGER;
        }
        return RelationshipState.SINGLE;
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
        set(WIDOWED, false);
        syncFamilyPartner(player, RelationshipState.PROMISED);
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
        Personality personality = getPersonality();

        successChance -= button.getConstraints().contains(EnumConstraint.ADULTS) ? 0.25F : 0.0F;
        successChance += (history.getHearts() / 10.0D) * 0.025F;

        if (MCA.getConfig().enableDiminishingReturns) successChance -= history.getInteractionFatigue() * 0.05F;
        if (personality == Personality.CRABBY) successChance -= 0.10F;
        if (personality == Personality.ODD && isPersonalInteraction(interactionName)) successChance -= 0.10F;
        if (personality == Personality.PLAYFUL && isPlayfulInteraction(interactionName)) successChance += 0.10F;
        if (personality == Personality.UPBEAT && interactionName.equals("joke")) successChance += 0.15F;

        boolean succeeded = rand.nextFloat() < successChance;
        if (MCA.getConfig().enableDiminishingReturns && succeeded)
            heartsBoost -= history.getInteractionFatigue() * 0.05F;
        if (succeeded && personality == Personality.FRIENDLY) heartsBoost += 5;
        if (!succeeded && personality == Personality.SENSITIVE) heartsBoost *= 2;

        int heartsDelta = succeeded ? heartsBoost : (heartsBoost * -1);
        history.changeInteractionFatigue(1);
        history.changeHearts(heartsDelta, "interaction");
        modifyMoodValue(heartsDelta);
        longTermMemory.remember("interacted." + player.getUniqueID(), 24_000L);
        spawnParticles(succeeded ? EnumParticleTypes.VILLAGER_HAPPY : EnumParticleTypes.VILLAGER_ANGRY);
        String responseId = String.format("%s.%s", interactionName, succeeded ? "success" : "fail");
        say(Optional.of(player), responseId);
    }

    private static boolean isPlayfulInteraction(String interactionName) {
        return interactionName.equals("joke") || interactionName.equals("flirt")
                || interactionName.equals("hug") || interactionName.equals("kiss");
    }

    private static boolean isPersonalInteraction(String interactionName) {
        return interactionName.equals("flirt") || interactionName.equals("hug") || interactionName.equals("kiss");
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
                boolean consumeGift = false;
                if (!handleSpecialCaseGift(player, stack)) {
                    if (stack.getItem() == Items.GOLDEN_APPLE) {
                        set(IS_INFECTED, false);
                        consumeGift = true;
                    } else if (mca.entity.interaction.gifts.GiftManager.handleSpecialCultGift(this, player, stack)) {
                        consumeGift = false;
                    } else {
                        mca.entity.interaction.gifts.GiftManager.Feedback feedback =
                                mca.entity.interaction.gifts.GiftManager.evaluate(this, history, stack);
                        if ("gift.fail".equals(feedback.getResponseKey())) {
                            say(Optional.of(player), "gift.fail");
                        } else {
                            mca.entity.interaction.gifts.GiftManager.apply(this, player, history, stack, feedback);
                            say(Optional.of(player), mca.entity.interaction.gifts.GiftDialogue.responseKey(stack, feedback));
                        }
                        consumeGift = feedback.shouldConsume();
                    }
                }
                if (consumeGift) {
                    player.inventory.decrStackSize(player.inventory.currentItem, 1);
                }
                break;
            case "gui.button.procreate":
                if (PlayerSaveData.get(player).isBabyPresent())
                    say(Optional.of(player), "interaction.procreate.fail.hasbaby");
                else if (getTraits().hasTrait(Traits.INFERTILE))
                    say(Optional.of(player), "interaction.procreate.fail.infertile");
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

                if (getTraits().hasTrait(Traits.INFERTILE) || (spouseVillager != null && spouseVillager.getTraits().hasTrait(Traits.INFERTILE))) {
                    say(Optional.of(player), "interaction.procreate.fail.infertile");
                    return false;
                }
                if (progressor.getPregnancy().isPregnant()) {
                    say(Optional.of(player), "interaction.procreate.fail.hasbaby");
                    return false;
                }
                if (!mayProcreateAgain(world.getTotalWorldTime()) || !spouseMayProcreate) {
                    say(Optional.of(player), "interaction.procreate.fail.toosoon");
                    return false;
                }
                if (!progressor.getPregnancy().tryStartGestation(spouseEntity)) {
                    say(Optional.of(player), "gift.cake.fail");
                    return false;
                }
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

        Mood mood = getMood();
        if (mood.getParticle() != null && mood.getParticleInterval() > 0
                && this.ticksExisted % mood.getParticleInterval() == 0 && this.rand.nextBoolean()) {
            spawnParticles(mood.getParticle());
        }

        if (this.ticksExisted % 20 == 0) {
            onEachClientSecond();
        }
    }

    private void onEachClientSecond() {
        this.setSizeForAge();
    }

    private void onEachServerUpdate() {
        if (ProfessionsMCA.isMilitaryProfession(getProfessionForge()) && (this.ticksExisted <= 5 || this.ticksExisted % 20 == 0)) {
            removeExternalAvoidTasks();
        }

        if (this.ticksExisted == 1 && !genetics.isInitialized() && world != null && !world.isRemote) {
            genetics.randomize();
        }
        if (this.ticksExisted == 1 && world != null && !world.isRemote) {
            mca.entity.data.FamilyTree.get(world).registerLoadedVillager(this);
            mca.village.VillageManager.get(world).registerVillager(this);
        }

        if (this.ticksExisted % 12000 == 0) {
            // Twice a day, randomize the mood a bit.
            int base = Math.round(getMoodValue() / 12.0F);
            int value = this.rand.nextInt(7) - 3;
            modifyMoodValue(value - base);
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

        this.pregnancy.tick();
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
        this.tasks.addTask(0, new EntityAIStay(this));
        this.tasks.addTask(0, new EntityAIGrieve(this));
        this.tasks.addTask(0, new EntityAIMournAtGrave(this));
        this.tasks.addTask(1, new EntityAIDeliverMessage(this));
        this.tasks.addTask(1, new EntityAIEquipment(this, mca.entity.ai.EntityAIEquipment::isOnDuty,
                mca.entity.ai.EntityAIEquipment::resolveGuardSetOrNull));
        this.tasks.addTask(3, new EntityAIInteract(this, 0.5F));
        this.tasks.addTask(0, new EntityAIProspecting(this));
        this.tasks.addTask(0, new EntityAIHunting(this));
        this.tasks.addTask(0, new EntityAIChopping(this));
        this.tasks.addTask(0, new EntityAIHarvesting(this));
        this.tasks.addTask(0, new EntityAIFishing(this));
        this.tasks.addTask(0, new EntityAIMoveState(this));
        this.tasks.addTask(0, new EntityAIProcreate(this));
        this.tasks.addTask(5, new EntityAIGoWorkplace(this));
        this.tasks.addTask(5, new EntityAIGoHangout(this));
        this.tasks.addTask(6, new EntityAIEnterFavoredBuilding(this));
        this.tasks.addTask(6, new EntityAIPlayMusic(this));
        this.tasks.addTask(4, new EntityAIMCAOpenDoor(this, true));
        this.tasks.addTask(1, new EntityAISleeping(this));
        this.tasks.addTask(2, new EntityAISeekIndoorShelter(this));
        this.tasks.addTask(3, new EntityAIGreetPlayer(this));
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
        RetroFutureCompat.setCrossbowLoaded(getHeldItemMainhand(), false);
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
        if (ProfessionsMCA.isMilitaryProfession(getProfessionForge())) {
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
            this.tasks.addTask(0, new EntityAIStay(this));
            this.tasks.addTask(0, new EntityAIGrieve(this));
            this.tasks.addTask(1, new EntityAIDeliverMessage(this));
            this.tasks.addTask(1, new EntityAIEquipment(this, mca.entity.ai.EntityAIEquipment::isOnDuty,
                    mca.entity.ai.EntityAIEquipment::resolveGuardSetOrNull));
            this.tasks.addTask(3, new EntityAIInteract(this, 0.5F));
            if (isBanditArcher()) {
                this.tasks.addTask(1, new EntityAIArcherGuard(this, GUARD_ARCHER_SPEED, 20, 15.0F));
            } else {
                this.tasks.addTask(1, new EntityAIAttackMelee(this, GUARD_MELEE_SPEED, false));
            }
            this.tasks.addTask(2, new EntityAIPatrolVillage(this));
            this.tasks.addTask(4, new EntityAIMCAOpenDoor(this, true));
            this.tasks.addTask(8, new EntityAIMCAWander(this, GUARD_PATROL_SPEED, 80));
            this.tasks.addTask(9, new EntityAIWatchClosest(this, EntityPlayer.class, 8.0F));
            this.tasks.addTask(10, new EntityAILookIdle(this));

            this.targetTasks.addTask(0, new EntityAIHurtByTarget(this, false));
            this.targetTasks.addTask(1, new EntityAINearestAttackableTarget<>(this, EntityZombieVillagerMCA.class, 10, true, false, null));
            this.targetTasks.addTask(2, new EntityAINearestAttackableTarget<>(this, EntityVillagerMCA.class, 10, false, false, BANDIT_TARGET_SELECTOR));
            this.targetTasks.addTask(3, new EntityAINearestAttackableTarget<>(this, EntityPlayer.class, true));
        } else if (ProfessionsMCA.isMilitaryProfession(getProfessionForge())) {
            removeExternalAvoidTasks();

            this.tasks.addTask(0, new EntityAISwimming(this));
            if (isGuardArcher()) {
                this.tasks.addTask(1, new EntityAIArcherGuard(this, GUARD_ARCHER_SPEED, 20, 15.0F));
            } else {
                this.tasks.addTask(1, new EntityAIAttackMelee(this, GUARD_MELEE_SPEED, false));
            }
            this.tasks.addTask(2, new EntityAIPatrolVillage(this));
            this.tasks.addTask(0, new EntityAISay(this, "villager.retreat", 100,
                    e -> e.getHealth() < e.getMaxHealth() * 0.25F && e.get(EntityVillagerMCA.PANIC_TIMER) > 0));
            this.tasks.addTask(0, new EntityAISay(this, "villager.attack", 160,
                    e -> e.getHealth() >= e.getMaxHealth() * 0.25F && e.getAttackTarget() != null));
            this.tasks.addTask(8, new EntityAIMCAWander(this, GUARD_PATROL_SPEED, 80));
            this.tasks.addTask(9, new EntityAIWatchClosest(this, EntityPlayer.class, 8.0F));
            this.tasks.addTask(10, new EntityAILookIdle(this));

            this.targetTasks.addTask(0, new EntityAIHurtByTarget(this, false));
            this.targetTasks.addTask(1, new EntityAINearestAttackableTarget<>(this, EntityZombieVillagerMCA.class, 10, true, false, null));
            this.targetTasks.addTask(2, new EntityAINearestAttackableTarget<>(this, EntityLivingBase.class, 20, false, false,
                    target -> isGuardArcher() ? GuardTargeting.isPreferredRangedTarget(this, target) : GuardTargeting.isGuardEnemy(this, target)));
        } else {
            // Restore the movement layer present on vanilla villagers. MCA's profession
            // and chore tasks are layered on top of these instead of replacing them.
            this.tasks.addTask(0, new EntityAISwimming(this));
            // Vanilla villagers flee hostile mobs. MCA bandits are villagers by
            // inheritance, so they must be included explicitly in the selector.
            Predicate<EntityLivingBase> threatSelector = getProfessionForge() == ProfessionsMCA.adventurer
                    ? (target) -> target instanceof EntityMob && !(target instanceof EntityBanditMCA)
                    : VILLAGER_THREAT_SELECTOR;
            this.tasks.addTask(1, new EntityAIAvoidEntity<>(this, EntityLivingBase.class, threatSelector, 8.0F, 0.8D, 0.8D));
            this.tasks.addTask(2, new EntityAIMoveIndoors(this));
            this.tasks.addTask(3, new EntityAIRestrictOpenDoor(this));
            this.tasks.addTask(5, new EntityAIMoveTowardsRestriction(this, 0.6D));
            this.tasks.addTask(7, new EntityAIFollowGolem(this));
            this.tasks.addTask(0, new EntityAIDefendFromTarget(this));
            this.tasks.addTask(8, new EntityAIMCAWander(this, VILLAGER_IDLE_SPEED, VILLAGER_WANDER_EXECUTION_CHANCE));
            if (getProfessionForge() == ProfessionsMCA.adventurer) {
                // 冒险者战斗协同：主动迎击强盗与感染者，其余威胁仍按村民逻辑躲避
                this.tasks.addTask(4, new EntityAIAttackMelee(this, 0.7D, false));
                this.tasks.addTask(6, new mca.entity.ai.EntityAIAdventurerExplore(this));
                this.targetTasks.addTask(1, new EntityAINearestAttackableTarget<>(this, EntityBanditMCA.class, 10, true, false, null));
                this.targetTasks.addTask(2, new EntityAINearestAttackableTarget<>(this, EntityZombieVillagerMCA.class, 10, true, false, null));
            }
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
        removeCertainTasks(EntityAIPatrolVillage.class);
        removeCertainTasks(EntityAIDefendFromTarget.class);
        removeCertainTasks(EntityAIAvoidEntity.class);
        removeCertainTasks(EntityAIWanderAvoidWater.class);
        removeCertainTasks(EntityAIMCAWander.class);
        removeCertainTasks(mca.entity.ai.EntityAIAdventurerExplore.class);
        removeCertainTasks(EntityAIWatchClosest.class);
        removeCertainTasks(EntityAILookIdle.class);
    }

    private boolean isGuardArcher() {
        return getProfessionForge() == ProfessionsMCA.archer
                || (getProfessionForge() == ProfessionsMCA.guard && ProfessionsMCA.isGuardArcherCareer(getVanillaCareer()));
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

    public int getMoodValue() {
        return get(MOOD);
    }

    public Mood getMood() {
        return MoodGroup.INSTANCE.getMood(getMoodValue());
    }

    public void setMoodValue(int value) {
        set(MOOD, MoodGroup.clampMood(value));
    }

    public void modifyMoodValue(int delta) {
        setMoodValue(getMoodValue() + delta);
    }

    public Personality getPersonality() {
        return Personality.getById(get(PERSONALITY));
    }

    public void setPersonality(@Nullable Personality personality) {
        set(PERSONALITY, (personality == null ? Personality.UNASSIGNED : personality).getId());
    }

    public Traits getTraits() {
        return traits;
    }

    public Genetics getGenetics() {
        return genetics;
    }

    public Pregnancy getPregnancy() {
        return pregnancy;
    }

    public boolean isPregnant() {
        return pregnancy.isPregnant();
    }

    public void onGeneticsChanged() {
        if (world != null && !isSleeping()) {
            setSizeForAge();
        }
    }

    public int getAppearanceStyle() {
        return get(APPEARANCE_STYLE);
    }

    public void setAppearanceStyle(int style) {
        set(APPEARANCE_STYLE, style);
    }

    public LongTermMemory getLongTermMemory() {
        return longTermMemory;
    }

    public void onTraitChanged(@Nullable Traits.Trait trait, boolean active) {
        if (trait == Traits.SIRBEN) {
            set(SIRBEN, active);
        }
        if (trait == null || trait == Traits.DWARFISM || trait == Traits.TOUGH
                || trait == Traits.WEAK || trait == Traits.ATHLETIC || trait == Traits.NO_AGING) {
            if (world != null && !isSleeping()) {
                setSizeForAge();
            }
            applyTraitAttributeModifiers();
        }
    }

    public void applyTraitAttributeModifiers() {
        IAttributeInstance speed = getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED);
        if (speed != null) {
            AttributeModifier existing = speed.getModifier(TRAIT_SPEED_MODIFIER);
            if (existing != null) {
                speed.removeModifier(existing);
            }
            if (traits.hasTrait(Traits.ATHLETIC)) {
                speed.applyModifier(new AttributeModifier(TRAIT_SPEED_MODIFIER, "mca.trait.speed", 0.10D, 1));
            }
        }

        IAttributeInstance damage = getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE);
        if (damage != null) {
            AttributeModifier existing = damage.getModifier(TRAIT_DAMAGE_MODIFIER);
            if (existing != null) {
                damage.removeModifier(existing);
            }
            double damageFactor = 0.0D;
            if (traits.hasTrait(Traits.TOUGH)) {
                damageFactor += 0.5D;
            }
            if (traits.hasTrait(Traits.WEAK)) {
                damageFactor -= 0.25D;
            }
            if (damageFactor != 0.0D) {
                damage.applyModifier(new AttributeModifier(TRAIT_DAMAGE_MODIFIER, "mca.trait.damage", damageFactor, 1));
            }
        }
    }

    private int randomMoodValue() {
        return this.rand.nextInt(MoodGroup.MAX_LEVEL - MoodGroup.NORMAL_MIN_LEVEL + 1) + MoodGroup.NORMAL_MIN_LEVEL;
    }

    /**
     * Returns the actual held stack without the profession/chore fallback applied by
     * {@link #getItemStackFromSlot(net.minecraft.inventory.EntityEquipmentSlot)}.
     */
    public ItemStack getRawMainHandStack() {
        return super.getItemStackFromSlot(EntityEquipmentSlot.MAINHAND);
    }

    @Nullable
    public BlockPos getMourningSite() {
        return mourningSite;
    }

    public void setMourningSite(@Nullable BlockPos mourningSite) {
        this.mourningSite = mourningSite;
    }

    public boolean isMourningAmbient() {
        return mourningAmbient;
    }

    public void setMourningAmbient(boolean mourningAmbient) {
        this.mourningAmbient = mourningAmbient;
    }

    public long getMourningRetryAt() {
        return mourningRetryAt;
    }

    public void setMourningRetryAt(long mourningRetryAt) {
        this.mourningRetryAt = mourningRetryAt;
    }

    public ItemStack getMourningPreviousHand() {
        return mourningPreviousHand;
    }

    public void setMourningPreviousHand(ItemStack stack) {
        this.mourningPreviousHand = stack == null ? ItemStack.EMPTY : stack;
    }

    public ItemStack getMourningFlower() {
        return mourningFlower;
    }

    public void setMourningFlower(ItemStack stack) {
        this.mourningFlower = stack == null ? ItemStack.EMPTY : stack;
    }

    public long getLastAmbientMourning() {
        return lastAmbientMourning;
    }

    public void setLastAmbientMourning(long lastAmbientMourning) {
        this.lastAmbientMourning = lastAmbientMourning;
    }

    public void startChore(EnumChore chore, EntityPlayer player) {
        set(ACTIVE_CHORE, chore.getId());
        set(CHORE_ASSIGNING_PLAYER, Optional.of(player.getUniqueID()));
        set(MOVE_STATE, EnumMoveState.MOVE.getId());
        this.playerToFollowUUID = Constants.ZERO_UUID;
        getNavigator().clearPath();
        if (world != null && !world.isRemote && chore != EnumChore.NONE) {
            mca.advancement.MCACriterionTriggers.triggerGenericEvent(player, "chores");
        }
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
