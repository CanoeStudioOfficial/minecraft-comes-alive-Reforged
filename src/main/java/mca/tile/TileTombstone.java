package mca.tile;

import mca.core.MCA;
import mca.entity.EntityVillagerMCA;
import mca.entity.EntityZombieVillagerMCA;
import mca.entity.data.SavedVillagers;
import mca.enums.EnumGender;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraft.util.ITickable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.Locale;

/**
 * High-version style tombstone data: inscription, buried villager and resurrection progress.
 * The legacy four-line sign text is still supported for tombstones created by older structures.
 */
public class TileTombstone extends TileEntitySign implements ITickable {
    public static final int MAX_TEXT_LENGTH = 120;
    public static final String STACK_TAG = "mcaTombstone";

    private String text = "";
    @Nullable
    private NBTTagCompound entityData;
    private String entityName = "";
    private int entityGender = EnumGender.UNASSIGNED.getId();
    private String entityType = "";
    private int resurrectionProgress;
    private boolean cure;

    public static String sanitizeText(@Nullable String value) {
        if (value == null) {
            return "";
        }
        String source = value.replace("\r", "");
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < source.length() && builder.length() < MAX_TEXT_LENGTH; i++) {
            char c = source.charAt(i);
            if (c == '\n') {
                builder.append('\n');
            } else if (c == '\t') {
                builder.append(' ');
            } else if (c >= 32) {
                builder.append(c);
            }
        }
        return builder.toString().trim();
    }

    public String getText() {
        return text;
    }

    public String getEditableText() {
        if (!text.isEmpty()) {
            return text;
        }
        return getLegacySignText();
    }

    public String getDisplayText() {
        if (!text.isEmpty()) {
            return text;
        }
        if (!hasEntity()) {
            return getLegacySignText();
        }
        String header = MCA.getLocalizer().localize("block.mca.tombstone.header");
        String footerKey = "block.mca.tombstone.footer." + (entityGender == EnumGender.FEMALE.getId() ? "female" : "male");
        String footer = MCA.getLocalizer().localize(footerKey);
        return header + "\n" + entityName + "\n" + footer;
    }

    private String getLegacySignText() {
        StringBuilder builder = new StringBuilder();
        for (ITextComponent component : signText) {
            String line = component == null ? "" : component.getUnformattedText();
            if (line.isEmpty()) {
                continue;
            }
            if (builder.length() > 0) {
                builder.append('\n');
            }
            builder.append(line);
        }
        return builder.toString();
    }

    public void setText(@Nullable String value) {
        this.text = sanitizeText(value);
        for (int i = 0; i < signText.length; i++) {
            signText[i] = new TextComponentString("");
        }
        if (world != null && !world.isRemote) {
            sync();
        } else {
            markDirty();
        }
    }

    public boolean hasEntity() {
        return entityData != null && !entityData.getKeySet().isEmpty();
    }

    @Nullable
    public java.util.UUID getBuriedEntityUUID() {
        if (entityData == null) {
            return null;
        }
        if (entityData.hasUniqueId("UUID")) {
            return entityData.getUniqueId("UUID");
        }
        if (entityData.hasUniqueId("id")) {
            return entityData.getUniqueId("id");
        }
        return null;
    }

    public String getBuriedEntityName() {
        return entityName == null ? "" : entityName;
    }

    public boolean isResurrecting() {
        return resurrectionProgress > 0;
    }

    public boolean hasContent() {
        return hasEntity() || !text.isEmpty();
    }

    private void setEntityData(@Nullable NBTTagCompound data, String name, int gender, String type) {
        boolean hadEntity = hasEntity();
        this.entityData = data;
        this.entityName = name == null ? "" : name;
        this.entityGender = gender;
        this.entityType = type == null ? "" : type;
        if (!hasEntity() && !text.isEmpty() && hadEntity) {
            this.text = "";
        }
        markDirty();
    }

    /** Buries a dead villager in this grave. */
    public void buryVillager(EntityVillagerMCA villager) {
        NBTTagCompound data = new NBTTagCompound();
        villager.writeToNBT(data);
        data.setFloat("Health", villager.getMaxHealth());
        // Items were already dropped by EntityVillagerMCA.onDeath; do not duplicate them on revival.
        data.removeTag("inventory");
        String name = villager.get(EntityVillagerMCA.VILLAGER_NAME);
        if (name == null || name.isEmpty()) {
            name = villager.getName();
        }
        setEntityData(data, name, villager.get(EntityVillagerMCA.GENDER), "villager");
        if (world != null && !world.isRemote) {
            playBurialEffects();
            sync();
        }
    }

    /** Moves remains carried by an item stack into this grave. */
    public void buryFromRemains(ItemStack stack) {
        NBTTagCompound tag = getStackTag(stack);
        if (tag == null || !tag.hasKey("EntityData", 10)) {
            return;
        }
        NBTTagCompound data = tag.getCompoundTag("EntityData");
        if (data.getKeySet().isEmpty()) {
            return;
        }
        if (text.isEmpty()) {
            text = sanitizeText(tag.getString("Text"));
        }
        setEntityData(data.copy(), tag.getString("EntityName"), tag.getInteger("EntityGender"), tag.getString("EntityType"));
        if (world != null && !world.isRemote) {
            playBurialEffects();
            sync();
        }
    }

    public void startResurrecting(boolean cure) {
        if (!hasEntity() || resurrectionProgress > 0) {
            return;
        }
        this.resurrectionProgress = 1;
        this.cure = cure;
        if (world != null && !world.isRemote) {
            playBurialEffects();
            sync();
        }
    }

    private void playBurialEffects() {
        if (world == null || world.isRemote) {
            return;
        }
        world.playSound(null, pos, SoundEvents.BLOCK_NOTE_BELL, SoundCategory.BLOCKS, 1.0F, 1.0F);
        IBlockState state = world.getBlockState(pos);
        world.playEvent(null, 2001, pos, Block.getStateId(state));
    }

    private void generateLightning() {
        if (world == null || world.isRemote) {
            return;
        }
        world.playSound(null, pos, SoundEvents.ENTITY_LIGHTNING_THUNDER, SoundCategory.WEATHER, 0.5F, 1.0F);
        EntityLightningBolt bolt = new EntityLightningBolt(world, pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, true);
        world.spawnEntity(bolt);
    }

    @Override
    public void update() {
        if (world == null || world.isRemote) {
            return;
        }
        if (!hasEntity() || resurrectionProgress <= 0) {
            return;
        }
        resurrectionProgress++;
        markDirty();
        if (resurrectionProgress <= 500 && resurrectionProgress % 30 == 0) {
            world.playSound(null, pos, cure ? SoundEvents.BLOCK_NOTE_BELL : SoundEvents.ENTITY_POLAR_BEAR_AMBIENT,
                    SoundCategory.BLOCKS, 1.0F, 1.0F);
            IBlockState state = world.getBlockState(pos);
            world.playEvent(null, 2001, pos, Block.getStateId(state));
        }
        if (world.rand.nextInt(10) > 5 && resurrectionProgress % 20 == 0) {
            generateLightning();
        }
        if (resurrectionProgress > 500) {
            resurrectionProgress = 0;
            Entity entity = createEntity();
            if (entity != null) {
                generateLightning();
                entity.extinguish();
                if (entity instanceof EntityLivingBase) {
                    EntityLivingBase living = (EntityLivingBase) entity;
                    living.setHealth(living.getMaxHealth());
                    living.clearActivePotions();
                    living.fallDistance = 0.0F;
                    living.deathTime = 0;
                    living.hurtTime = 0;
                    living.hurtResistantTime = 0;
                }
                entity.setLocationAndAngles(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                        entity.rotationYaw, entity.rotationPitch);
                world.spawnEntity(entity);
                if (entity instanceof EntityVillagerMCA) {
                    SavedVillagers.get(world).remove(entity.getUniqueID());
                    mca.entity.data.FamilyTree.get(world).onResurrection(entity.getUniqueID());
                }
                setEntityData(null, "", EnumGender.UNASSIGNED.getId(), "");
            }
            sync();
        }
    }

    @Nullable
    private Entity createEntity() {
        if (!hasEntity()) {
            return null;
        }
        try {
            NBTTagCompound data = entityData.copy();
            data.removeTag("ActiveEffects");
            data.removeTag("Health");
            if ("zombie_villager".equals(entityType)) {
                EntityZombieVillagerMCA zombie = new EntityZombieVillagerMCA(world);
                zombie.readEntityFromNBT(data);
                return zombie;
            }
            EntityVillagerMCA villager = new EntityVillagerMCA(world);
            villager.readEntityFromNBT(data);
            if (cure) {
                villager.set(EntityVillagerMCA.IS_INFECTED, false);
            }
            return villager;
        } catch (Exception e) {
            MCA.getLog().error("Failed to resurrect villager from tombstone at " + pos, e);
            return null;
        }
    }

    public ItemStack createRemains() {
        ItemStack remains = new ItemStack(Items.BONE);
        writeToItemStack(remains, true);
        String boneName = I18n.translateToLocal("item.bone.name");
        if ("item.bone.name".equals(boneName)) {
            boneName = "Bone";
        }
        String template = MCA.getLocalizer().localize("block.mca.tombstone.remains");
        String displayName;
        try {
            displayName = String.format(Locale.ROOT, template, boneName, entityName);
        } catch (Exception e) {
            displayName = entityName + "'s " + boneName;
        }
        remains.setStackDisplayName(displayName);
        NBTTagCompound display = remains.getOrCreateSubCompound("display");
        NBTTagList lore = new NBTTagList();
        String tooltip = MCA.getLocalizer().localize("block.mca.tombstone.remains.tooltip");
        lore.appendTag(new NBTTagString(ITextComponent.Serializer.componentToJson(new TextComponentString(tooltip))));
        display.setTag("Lore", lore);
        return remains;
    }

    public void writeToItemStack(ItemStack stack, boolean includeEntity) {
        if ((!includeEntity || !hasEntity()) && text.isEmpty()) {
            return;
        }
        NBTTagCompound root = stack.getTagCompound();
        if (root == null) {
            root = new NBTTagCompound();
            stack.setTagCompound(root);
        }
        NBTTagCompound tag = new NBTTagCompound();
        if (!text.isEmpty()) {
            tag.setString("Text", text);
        }
        if (includeEntity && hasEntity()) {
            tag.setTag("EntityData", entityData.copy());
            tag.setString("EntityName", entityName);
            tag.setInteger("EntityGender", entityGender);
            tag.setString("EntityType", entityType);
        }
        root.setTag(STACK_TAG, tag);
    }

    public void readFromItemStack(ItemStack stack) {
        NBTTagCompound tag = getStackTag(stack);
        if (tag == null) {
            return;
        }
        this.text = sanitizeText(tag.getString("Text"));
        if (tag.hasKey("EntityData", 10)) {
            NBTTagCompound data = tag.getCompoundTag("EntityData").copy();
            if (!data.getKeySet().isEmpty()) {
                this.entityData = data;
                this.entityName = tag.getString("EntityName");
                this.entityGender = tag.getInteger("EntityGender");
                this.entityType = tag.getString("EntityType");
            }
        }
        if (world != null && !world.isRemote) {
            sync();
        } else {
            markDirty();
        }
    }

    public static boolean hasRemainsTag(ItemStack stack) {
        NBTTagCompound tag = getStackTag(stack);
        return stack.getItem() == Items.BONE && tag != null && tag.hasKey("EntityData", 10)
                && !tag.getCompoundTag("EntityData").getKeySet().isEmpty();
    }

    @Nullable
    public static NBTTagCompound getStackTag(ItemStack stack) {
        if (stack.isEmpty() || !stack.hasTagCompound()) {
            return null;
        }
        NBTTagCompound root = stack.getTagCompound();
        return root.hasKey(STACK_TAG, 10) ? root.getCompoundTag(STACK_TAG) : null;
    }

    public void sync() {
        markDirty();
        if (world != null && !world.isRemote) {
            IBlockState state = world.getBlockState(pos);
            world.notifyBlockUpdate(pos, state, state, 3);
            if (!state.getBlock().isAir(state, world, pos)) {
                world.notifyNeighborsOfStateChange(pos, state.getBlock(), false);
            }
        }
    }

    /** Drops the tombstone and the remains it holds. */
    public static void dropTombstone(World world, BlockPos pos, @Nullable TileTombstone tile, ItemStack tombstoneDrop) {
        if (world == null || world.isRemote) {
            return;
        }
        if (tile != null && tile.text.isEmpty()) {
            String legacy = tile.getLegacySignText();
            if (!legacy.isEmpty()) {
                tile.text = sanitizeText(legacy);
            }
        }
        if (tile != null && !tile.text.isEmpty()) {
            tile.writeToItemStack(tombstoneDrop, false);
        }
        spawnDroppedStack(world, pos, tombstoneDrop);
        if (tile != null && tile.hasEntity()) {
            spawnDroppedStack(world, pos, tile.createRemains());
        }
    }

    public static void spawnDroppedStack(World world, BlockPos pos, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        world.spawnEntity(new EntityItem(world, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, stack));
    }

    @Override
    public void readFromNBT(NBTTagCompound compound) {
        super.readFromNBT(compound);
        this.text = sanitizeText(compound.getString("Text"));
        this.entityData = compound.hasKey("EntityData", 10) ? compound.getCompoundTag("EntityData").copy() : null;
        this.entityName = compound.getString("EntityName");
        this.entityGender = compound.getInteger("EntityGender");
        this.entityType = compound.getString("EntityType");
        this.resurrectionProgress = compound.getInteger("ResurrectionProgress");
        this.cure = compound.getBoolean("Cure");
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound compound) {
        super.writeToNBT(compound);
        if (!text.isEmpty()) {
            compound.setString("Text", text);
        }
        if (entityData != null && !entityData.getKeySet().isEmpty()) {
            compound.setTag("EntityData", entityData.copy());
            compound.setString("EntityName", entityName);
            compound.setInteger("EntityGender", entityGender);
            compound.setString("EntityType", entityType);
        }
        compound.setInteger("ResurrectionProgress", resurrectionProgress);
        compound.setBoolean("Cure", cure);
        return compound;
    }

    @Override
    public NBTTagCompound getUpdateTag() {
        return writeToNBT(new NBTTagCompound());
    }

    @Override
    public SPacketUpdateTileEntity getUpdatePacket() {
        return new SPacketUpdateTileEntity(pos, 3, getUpdateTag());
    }

    @Override
    public void onDataPacket(NetworkManager net, SPacketUpdateTileEntity pkt) {
        readFromNBT(pkt.getNbtCompound());
    }

    @Override
    public void handleUpdateTag(NBTTagCompound tag) {
        readFromNBT(tag);
    }
}
