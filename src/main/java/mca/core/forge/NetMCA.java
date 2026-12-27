package mca.core.forge;

import io.netty.buffer.ByteBuf;
import mca.client.gui.GuiInteract;
import mca.client.gui.GuiStaffOfLife;
import mca.client.gui.GuiVillagerTracker;
import mca.client.gui.GuiWhistle;
import mca.client.network.ClientMessageQueue;
import mca.core.MCA;
import mca.dialogue.Dialogues;
import mca.core.minecraft.ProfessionsMCA;
import mca.entity.EntityVillagerMCA;
import mca.entity.data.PlayerSaveData;
import mca.entity.data.SavedVillagers;
import mca.entity.inventory.InventoryMCA;
import mca.enums.EnumGender;
import mca.enums.EnumSetupType;
import mca.items.ItemBaby;
import mca.items.ItemCrystalBall;
import mca.server.ServerMessageHandler;
import mca.structure.McaDestinyManager;
import mca.structure.McaBlueprintManager;
import mca.tile.TileTombstone;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.common.registry.VillagerRegistry;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.*;

public class NetMCA {
    public static final SimpleNetworkWrapper INSTANCE = NetworkRegistry.INSTANCE.newSimpleChannel("mca");

    public static void registerMessages() {
        INSTANCE.registerMessage(ButtonActionHandler.class, ButtonAction.class, 0, Side.SERVER);
        INSTANCE.registerMessage(SayHandler.class, Say.class, 1, Side.CLIENT);
        INSTANCE.registerMessage(BabyNameHandler.class, BabyName.class, 2, Side.SERVER);
        INSTANCE.registerMessage(CareerResponseHandler.class, CareerResponse.class, 3, Side.CLIENT);
        INSTANCE.registerMessage(CareerRequestHandler.class, CareerRequest.class, 4, Side.SERVER);
        INSTANCE.registerMessage(InventoryRequestHandler.class, InventoryRequest.class, 5, Side.SERVER);
        INSTANCE.registerMessage(InventoryResponseHandler.class, InventoryResponse.class, 6, Side.CLIENT);
        INSTANCE.registerMessage(SavedVillagersRequestHandler.class, SavedVillagersRequest.class, 7, Side.SERVER);
        INSTANCE.registerMessage(SavedVillagersResponseHandler.class, SavedVillagersResponse.class, 8, Side.CLIENT);
        INSTANCE.registerMessage(ReviveVillagerHandler.class, ReviveVillager.class, 9, Side.SERVER);
        INSTANCE.registerMessage(SetNameHandler.class, SetName.class, 10, Side.SERVER);
        INSTANCE.registerMessage(SpawnParticlesHandler.class, SpawnParticles.class, 11, Side.CLIENT);
        INSTANCE.registerMessage(GetFamilyHandler.class, GetFamily.class, 12, Side.SERVER);
        INSTANCE.registerMessage(GetFamilyResponseHandler.class, GetFamilyResponse.class, 13, Side.CLIENT);
        INSTANCE.registerMessage(GetFamilyTreeHandler.class, GetFamilyTree.class, 23, Side.SERVER);
        INSTANCE.registerMessage(FamilyTreeResponseHandler.class, FamilyTreeResponse.class, 24, Side.CLIENT);
        INSTANCE.registerMessage(CallToPlayerHandler.class, CallToPlayer.class, 14, Side.SERVER);
        INSTANCE.registerMessage(SetTextureHandler.class, SetTexture.class, 15, Side.SERVER);
        INSTANCE.registerMessage(SetProfessionHandler.class, SetProfession.class, 16, Side.SERVER);
        INSTANCE.registerMessage(SetPlayerGenderHandler.class, SetPlayerGender.class, 17, Side.SERVER);
        INSTANCE.registerMessage(SetupCompleteHandler.class, SetupComplete.class, 18, Side.SERVER);
        INSTANCE.registerMessage(BlueprintScanHandler.class, BlueprintScan.class, 19, Side.SERVER);
        INSTANCE.registerMessage(SetTrackerTargetHandler.class, SetTrackerTarget.class, 20, Side.SERVER);
        INSTANCE.registerMessage(DamageHeldItemHandler.class, DamageHeldItem.class, 21, Side.SERVER);
        INSTANCE.registerMessage(EditTombstoneHandler.class, EditTombstone.class, 22, Side.SERVER);
        INSTANCE.registerMessage(CivilRegistryPageHandler.class, CivilRegistryPage.class, 25, Side.SERVER);
        INSTANCE.registerMessage(CivilRegistryResponseHandler.class, CivilRegistryResponse.class, 26, Side.CLIENT);
        INSTANCE.registerMessage(FamilyTreeSearchHandler.class, FamilyTreeSearch.class, 27, Side.SERVER);
        INSTANCE.registerMessage(FamilyTreeSearchResponseHandler.class, FamilyTreeSearchResponse.class, 28, Side.CLIENT);
        // 高版本风格数据驱动对话
        INSTANCE.registerMessage(InteractionDialogueInitHandler.class, InteractionDialogueInit.class, 29, Side.SERVER);
        INSTANCE.registerMessage(InteractionDialogueResponseHandler.class, InteractionDialogueResponse.class, 30, Side.CLIENT);
        INSTANCE.registerMessage(InteractionDialogueQuestionResponseHandler.class, InteractionDialogueQuestionResponse.class, 31, Side.CLIENT);
        INSTANCE.registerMessage(InteractionDialogueMessageHandler.class, InteractionDialogueMessage.class, 32, Side.SERVER);
        INSTANCE.registerMessage(SetAppearanceHandler.class, SetAppearance.class, 33, Side.SERVER);
        INSTANCE.registerMessage(BlueprintSelectHandler.class, BlueprintSelect.class, 34, Side.SERVER);
        INSTANCE.registerMessage(SetPlayerAppearanceHandler.class, SetPlayerAppearance.class, 35, Side.SERVER);
        INSTANCE.registerMessage(SyncPlayerAppearanceHandler.class, SyncPlayerAppearance.class, 36, Side.CLIENT);
        INSTANCE.registerMessage(DestinyTeleportHandler.class, DestinyTeleport.class, 37, Side.SERVER);
        INSTANCE.registerMessage(BlueprintRequestHandler.class, BlueprintRequest.class, 38, Side.SERVER);
        INSTANCE.registerMessage(BlueprintVillageResponseHandler.class, BlueprintVillageResponse.class, 39, Side.CLIENT);
        INSTANCE.registerMessage(BlueprintActionHandler.class, BlueprintAction.class, 40, Side.SERVER);
        INSTANCE.registerMessage(BuildingPolymorphHandler.class, BuildingPolymorph.class, 41, Side.CLIENT);
        INSTANCE.registerMessage(BuildingPolymorphConfirmHandler.class, BuildingPolymorphConfirm.class, 42, Side.SERVER);
        INSTANCE.registerMessage(EditorUpdateHandler.class, EditorUpdate.class, 43, Side.SERVER);
        INSTANCE.registerMessage(TrackerListRequestHandler.class, TrackerListRequest.class, 44, Side.SERVER);
        INSTANCE.registerMessage(TrackerListResponseHandler.class, TrackerListResponse.class, 45, Side.CLIENT);
    }

    @SideOnly(Side.CLIENT)
    private static EntityPlayer getPlayerClient() {
        return Minecraft.getMinecraft().player;
    }

    public static class ButtonAction implements IMessage {
        private String guiKey;
        private String buttonId;
        private UUID targetUUID;

        public ButtonAction() {
        }

        public ButtonAction(String guiKey, String buttonId, UUID targetUUID) {
            this.guiKey = guiKey;
            this.buttonId = buttonId;
            this.targetUUID = targetUUID;
        }

        public String getGuiKey() {
            return guiKey;
        }

        public String getButtonId() {
            return buttonId;
        }

        public UUID getTargetUUID() {
            return targetUUID;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeBoolean(targetUUID != null);
            ByteBufUtils.writeUTF8String(buf, this.guiKey);
            ByteBufUtils.writeUTF8String(buf, this.buttonId);

            if (targetUUID != null) {
                ByteBufUtils.writeUTF8String(buf, this.targetUUID.toString());
            }
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            boolean hasTarget = buf.readBoolean();
            this.guiKey = ByteBufUtils.readUTF8String(buf);
            this.buttonId = ByteBufUtils.readUTF8String(buf);

            if (hasTarget) {
                this.targetUUID = UUID.fromString(ByteBufUtils.readUTF8String(buf));
            }
        }

        public boolean targetsServer() {
            return getTargetUUID() == null;
        }
    }

    public static class ButtonActionHandler implements IMessageHandler<ButtonAction, IMessage> {
        @Override
        public IMessage onMessage(ButtonAction message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;

            if (!message.targetsServer()) {
                EntityVillagerMCA villager = (EntityVillagerMCA) player.getServerWorld().getEntityFromUuid(message.targetUUID);
                if (villager != null) player.getServerWorld().addScheduledTask(() -> villager.handleButtonClick(player, message.guiKey, message.buttonId));
            } else player.getServerWorld().addScheduledTask(() -> ServerMessageHandler.handleMessage(player, message));
            return null;
        }
    }

    public static class Say implements IMessage {
        private String phraseId;
        private int speakingEntityId;

        public Say() {
        }

        public Say(String phraseId, int speakingEntityId) {
            this.phraseId = phraseId;
            this.speakingEntityId = speakingEntityId;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            ByteBufUtils.writeUTF8String(buf, this.phraseId);
            buf.writeInt(this.speakingEntityId);
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            this.phraseId = ByteBufUtils.readUTF8String(buf);
            this.speakingEntityId = buf.readInt();
        }
    }

    public static class SayHandler implements IMessageHandler<Say, IMessage> {

        @Override
        public IMessage onMessage(Say message, MessageContext ctx) {
            EntityPlayer player = getPlayerClient();
            EntityVillagerMCA villager = (EntityVillagerMCA) player.getEntityWorld().getEntityByID(message.speakingEntityId);

            if (villager != null) villager.say(com.google.common.base.Optional.of(player), message.phraseId);

            return null;
        }
    }

    public static class BabyName implements IMessage {
        private String babyName;

        public BabyName() {
        }

        public BabyName(String babyName) {
            this.babyName = babyName;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            ByteBufUtils.writeUTF8String(buf, this.babyName);
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            this.babyName = ByteBufUtils.readUTF8String(buf);
        }
    }

    public static class BabyNameHandler implements IMessageHandler<BabyName, IMessage> {

        @Override
        public IMessage onMessage(BabyName message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            ItemStack stack = player.inventory.getStackInSlot(player.inventory.currentItem);

            if (stack.getItem() instanceof ItemBaby) stack.getTagCompound().setString("name", message.babyName);

            return null;
        }
    }

    public static class CareerResponse implements IMessage {
        private int careerId;
        private UUID entityUUID;

        public CareerResponse() {
        }

        public CareerResponse(int careerId, UUID entityUUID) {
            this.careerId = careerId;
            this.entityUUID = entityUUID;
        }

        public int getCareerId() {
            return careerId;
        }

        public UUID getEntityUUID() {
            return entityUUID;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            ByteBufUtils.writeVarInt(buf, careerId, 4);
            ByteBufUtils.writeUTF8String(buf, entityUUID.toString());
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            this.careerId = ByteBufUtils.readVarInt(buf, 4);
            this.entityUUID = UUID.fromString(ByteBufUtils.readUTF8String(buf));
        }
    }

    public static class CareerResponseHandler implements IMessageHandler<CareerResponse, IMessage> {

        @Override
        public IMessage onMessage(CareerResponse message, MessageContext ctx) {
            ClientMessageQueue.add(message);
            return null;
        }
    }

    public static class CareerRequest implements IMessage {
        private UUID entityUUID;

        public CareerRequest() {
        }

        public CareerRequest(UUID entityUUID) {
            this.entityUUID = entityUUID;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            ByteBufUtils.writeUTF8String(buf, entityUUID.toString());
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            this.entityUUID = UUID.fromString(ByteBufUtils.readUTF8String(buf));
        }
    }

    public static class CareerRequestHandler implements IMessageHandler<CareerRequest, IMessage> {

        @Override
        public IMessage onMessage(CareerRequest message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            int careerId = -255;

            try {
                EntityVillagerMCA villager = (EntityVillagerMCA) player.getServerWorld().getEntityFromUuid(message.entityUUID);

                if (villager != null) careerId = ObfuscationReflectionHelper.getPrivateValue(EntityVillager.class, villager, EntityVillagerMCA.VANILLA_CAREER_ID_FIELD_INDEX);
            } catch (ClassCastException ignored) {
                MCA.getLog().error("UUID provided in career request does not match an MCA villager!: " + message.entityUUID.toString());
                return null;
            } catch (NullPointerException ignored) {
                MCA.getLog().error("UUID provided in career request does not match a loaded MCA villager!: " + message.entityUUID.toString());
                return null;
            }

            if (careerId == -255) {
                MCA.getLog().error("Career ID wasn't assigned for UUID: " + message.entityUUID);
                return null;
            }

            return new CareerResponse(careerId, message.entityUUID);
        }
    }

    public static class InventoryRequest implements IMessage {
        private UUID entityUUID;

        public InventoryRequest() {
        }

        public InventoryRequest(UUID entityUUID) {
            this.entityUUID = entityUUID;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            ByteBufUtils.writeUTF8String(buf, entityUUID.toString());
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            this.entityUUID = UUID.fromString(ByteBufUtils.readUTF8String(buf));
        }
    }

    public static class InventoryRequestHandler implements IMessageHandler<InventoryRequest, IMessage> {

        @Override
        public IMessage onMessage(InventoryRequest message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            EntityVillagerMCA villager = (EntityVillagerMCA) player.getServerWorld().getEntityFromUuid(message.entityUUID);
            if (villager != null && villager.inventory != null) return new InventoryResponse(villager.getUniqueID(), villager.inventory);
            return null;
        }
    }

    public static class InventoryResponse implements IMessage {
        private UUID entityUUID;
        private NBTTagCompound inventoryNBT;

        public InventoryResponse() {
        }

        public InventoryResponse(UUID entityUUID, InventoryMCA inventory) {
            this.inventoryNBT = new NBTTagCompound();
            this.entityUUID = entityUUID;
            this.inventoryNBT.setTag("inventory", inventory.writeInventoryToNBT());
        }

        public UUID getEntityUUID() {
            return entityUUID;
        }

        public NBTTagCompound getInventoryNBT() {
            return inventoryNBT;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            ByteBufUtils.writeUTF8String(buf, entityUUID.toString());
            ByteBufUtils.writeTag(buf, inventoryNBT);
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            this.entityUUID = UUID.fromString(ByteBufUtils.readUTF8String(buf));
            this.inventoryNBT = ByteBufUtils.readTag(buf);
        }
    }

    public static class InventoryResponseHandler implements IMessageHandler<InventoryResponse, IMessage> {

        @Override
        public IMessage onMessage(InventoryResponse message, MessageContext ctx) {
            ClientMessageQueue.add(message);
            return null;
        }
    }

    public static class SavedVillagersRequest implements IMessage {

        @Override
        public void fromBytes(ByteBuf buf) {}

        @Override
        public void toBytes(ByteBuf buf) {}
    }

    public static class SavedVillagersRequestHandler implements IMessageHandler<SavedVillagersRequest, IMessage> {

        @Override
        public IMessage onMessage(SavedVillagersRequest message, MessageContext ctx) {
            return new SavedVillagersResponse(ctx.getServerHandler().player);
        }
    }

    public static class SavedVillagersResponse implements IMessage {
        private Map<String, NBTTagCompound> villagers = new HashMap<>();

        public SavedVillagersResponse() {
        }

        public SavedVillagersResponse(EntityPlayer player) {
            villagers = SavedVillagers.get(player.world).getMap();
        }

        public Map<String, NBTTagCompound> getVillagers() {
            return villagers;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeInt(villagers.size());
            villagers.forEach((k,v) -> {
                ByteBufUtils.writeUTF8String(buf, k);
                ByteBufUtils.writeTag(buf, v);
            });
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            int size = buf.readInt();
            for (int i = 0; i < size; i++) {
                String k = ByteBufUtils.readUTF8String(buf);
                NBTTagCompound v = ByteBufUtils.readTag(buf);
                villagers.put(k, v);
            }
        }
    }

    public static class SavedVillagersResponseHandler implements IMessageHandler<SavedVillagersResponse, IMessage> {

        @Override
        public IMessage onMessage(SavedVillagersResponse message, MessageContext ctx) {
            GuiScreen screen = Minecraft.getMinecraft().currentScreen;
            if (screen instanceof GuiStaffOfLife) ((GuiStaffOfLife) screen).setVillagerData(message.villagers);
            return null;
        }
    }

    public static class ReviveVillager implements IMessage {
        private UUID target;

        public ReviveVillager() {
        }

        public ReviveVillager(UUID target) {
            this.target = target;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            ByteBufUtils.writeUTF8String(buf, target.toString());
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            target = UUID.fromString(ByteBufUtils.readUTF8String(buf));
        }
    }

    public static class ReviveVillagerHandler implements IMessageHandler<ReviveVillager, IMessage> {

        @Override
        public IMessage onMessage(ReviveVillager message, MessageContext ctx) {
            EntityPlayer player = ctx.getServerHandler().player;
            SavedVillagers villagers = SavedVillagers.get(player.world);
            NBTTagCompound nbt = SavedVillagers.get(player.world).loadByUUID(message.target);
            if (nbt != null) {
                EntityVillagerMCA villager = new EntityVillagerMCA(player.world);
                villager.setPosition(player.posX, player.posY, player.posZ);
                player.world.spawnEntity(villager);

                villager.readEntityFromNBT(nbt);
                villager.reset();

                villagers.remove(message.target);
                player.inventory.mainInventory.get(player.inventory.currentItem).damageItem(1, player);
                if (player.getHeldItemMainhand().getItem() == mca.core.minecraft.ItemsMCA.STAFF_OF_LIFE) {
                    mca.advancement.MCACriterionTriggers.triggerGenericEvent(player, "staffOfLife");
                }
            }

            return null;
        }
    }

    public static class SetName implements IMessage {
        private String name;
        private UUID entityUUID;

        public SetName() {
        }

        public SetName(String name, UUID entityUUID) {
            this.name = name;
            this.entityUUID = entityUUID;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            ByteBufUtils.writeUTF8String(buf, entityUUID.toString());
            ByteBufUtils.writeUTF8String(buf, name);
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            entityUUID = UUID.fromString(ByteBufUtils.readUTF8String(buf));
            name = ByteBufUtils.readUTF8String(buf);
        }
    }

    public static class SetNameHandler implements IMessageHandler<SetName, IMessage> {

        @Override
        public IMessage onMessage(SetName message, MessageContext ctx) {
            World world = ctx.getServerHandler().player.world;
            java.util.Optional<Entity> entity = world.loadedEntityList.stream().filter((e) -> e.getUniqueID().equals(message.entityUUID)).findFirst();
            if (!entity.isPresent()) return null;
            if (entity.get() instanceof EntityVillagerMCA) {
                EntityVillagerMCA villager = (EntityVillagerMCA) entity.get();
                villager.set(EntityVillagerMCA.VILLAGER_NAME, message.name);
            }
            return null;
        }
    }

    public static class SpawnParticles implements IMessage {
        private UUID entityUUID;
        private EnumParticleTypes particleType;

        public SpawnParticles() {
        }

        public SpawnParticles(UUID entityUUID, EnumParticleTypes particleType) {
            this.entityUUID = entityUUID;
            this.particleType = particleType;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            ByteBufUtils.writeUTF8String(buf, entityUUID.toString());
            buf.writeInt(particleType.getParticleID());
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            entityUUID = UUID.fromString(ByteBufUtils.readUTF8String(buf));
            particleType = EnumParticleTypes.getParticleFromId(buf.readInt());
        }
    }

    public static class SpawnParticlesHandler implements IMessageHandler<SpawnParticles, IMessage> {
        @Override
        public IMessage onMessage(SpawnParticles message, MessageContext ctx) {
            World world = getPlayerClient().world;
            java.util.Optional<Entity> entity = world.loadedEntityList.stream().filter((e) -> e.getUniqueID().equals(message.entityUUID)).findFirst();
            if (!entity.isPresent()) return null;
            if (entity.get() instanceof EntityVillagerMCA) {
                EntityVillagerMCA villager = (EntityVillagerMCA) entity.get();
                villager.spawnParticles(message.particleType);
            }
            return null;
        }
    }

    public static class GetFamily implements IMessage {
        @Override
        public void toBytes(ByteBuf buf) {}

        @Override
        public void fromBytes(ByteBuf buf) {}
    }

    public static class GetFamilyHandler implements IMessageHandler<GetFamily, IMessage> {
        @Override
        public IMessage onMessage(GetFamily message, MessageContext ctx) {
            EntityPlayer player = ctx.getServerHandler().player;
            List<EntityVillagerMCA> villagers = new ArrayList<>();
            List<NBTTagCompound> familyData = new ArrayList<>();

            player.world.loadedEntityList.stream().filter(e -> e instanceof EntityVillagerMCA).forEach(e -> villagers.add((EntityVillagerMCA)e));
            villagers.stream().filter(e -> e.isMarriedTo(player.getUniqueID()) || e.isPromisedTo(player.getUniqueID()) || e.playerIsParent(player)).forEach(e -> {
                NBTTagCompound nbt = new NBTTagCompound();
                e.writeEntityToNBT(nbt);
                familyData.add(nbt);
            });
            return new GetFamilyResponse(familyData);
        }
    }

    public static class GetFamilyResponse implements IMessage {
        private List<NBTTagCompound> familyData;

        public GetFamilyResponse() {
        }

        public GetFamilyResponse(List<NBTTagCompound> familyData) {
            this.familyData = familyData;
        }

        public List<NBTTagCompound> getFamilyData() {
            return familyData;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeInt(familyData.size());
            familyData.stream().forEach(n -> ByteBufUtils.writeTag(buf, n));
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            familyData = new ArrayList<>();
            int size = buf.readInt();
            for (int i = 0; i < size; i++) {
                familyData.add(ByteBufUtils.readTag(buf));
            }
        }
    }

    public static class GetFamilyResponseHandler implements IMessageHandler<GetFamilyResponse, IMessage> {
        @Override
        public IMessage onMessage(GetFamilyResponse message, MessageContext ctx) {
            GuiScreen screen = Minecraft.getMinecraft().currentScreen;
            if (screen instanceof GuiWhistle) {
                GuiWhistle whistleScreen = (GuiWhistle)screen;
                whistleScreen.setVillagerDataList(message.familyData);
            }
            return null;
        }
    }

    public static class GetFamilyTree implements IMessage {
        private UUID target;
        private int ancestorDepth = 1;
        private int descendantDepth = 1;
        private long requestId;
        private boolean oneGeneration;
        private UUID after;

        public GetFamilyTree() {
        }

        public GetFamilyTree(UUID target, int ancestorDepth, int descendantDepth, long requestId) {
            this(target, ancestorDepth, descendantDepth, requestId, false, null);
        }

        public GetFamilyTree(UUID target, int ancestorDepth, int descendantDepth, long requestId,
                             boolean oneGeneration, UUID after) {
            this.target = target;
            this.ancestorDepth = ancestorDepth;
            this.descendantDepth = descendantDepth;
            this.requestId = requestId;
            this.oneGeneration = oneGeneration;
            this.after = after;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeBoolean(target != null);
            if (target != null) {
                ByteBufUtils.writeUTF8String(buf, target.toString());
            }
            buf.writeInt(ancestorDepth);
            buf.writeInt(descendantDepth);
            buf.writeLong(requestId);
            buf.writeBoolean(oneGeneration);
            buf.writeBoolean(after != null);
            if (after != null) {
                ByteBufUtils.writeUTF8String(buf, after.toString());
            }
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            target = buf.readBoolean() ? UUID.fromString(ByteBufUtils.readUTF8String(buf)) : null;
            ancestorDepth = buf.readInt();
            descendantDepth = buf.readInt();
            requestId = buf.readLong();
            oneGeneration = buf.readBoolean();
            after = buf.readBoolean() ? UUID.fromString(ByteBufUtils.readUTF8String(buf)) : null;
        }
    }

    public static class GetFamilyTreeHandler implements IMessageHandler<GetFamilyTree, IMessage> {
        @Override
        public IMessage onMessage(GetFamilyTree message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                mca.entity.data.FamilyTree tree = mca.entity.data.FamilyTree.get(player.world);
                tree.getOrCreate(player);
                UUID target = message.target == null ? player.getUniqueID() : message.target;
                if (tree.get(target) == null) {
                    if (player.world.getPlayerEntityByUUID(target) != null) {
                        tree.getOrCreate(player.world.getPlayerEntityByUUID(target));
                    } else {
                        Entity entity = player.getServerWorld().getEntityFromUuid(target);
                        if (entity instanceof EntityVillagerMCA) {
                            tree.registerLoadedVillager((EntityVillagerMCA) entity);
                        }
                    }
                }
                if (tree.get(target) == null) {
                    INSTANCE.sendTo(new FamilyTreeResponse(message.requestId, target, false, null,
                            null), player);
                    return;
                }
                Map<UUID, net.minecraft.util.math.BlockPos> graves = collectGraves(player.world);
                if (message.oneGeneration) {
                    mca.entity.data.FamilyTreeView.Direction direction;
                    if (message.ancestorDepth == 1 && message.descendantDepth == 0) {
                        direction = mca.entity.data.FamilyTreeView.Direction.ANCESTORS;
                    } else if (message.descendantDepth == 1 && message.ancestorDepth == 0) {
                        direction = mca.entity.data.FamilyTreeView.Direction.DESCENDANTS;
                    } else {
                        INSTANCE.sendTo(new FamilyTreeResponse(message.requestId, target, false, null, null), player);
                        return;
                    }
                    mca.entity.data.FamilyTreeViewBuilder.GenerationPage page =
                            mca.entity.data.FamilyTreeViewBuilder.buildGenerationPage(tree, target, direction,
                                    message.after, graves);
                    if (page == null) {
                        INSTANCE.sendTo(new FamilyTreeResponse(message.requestId, target, false, null, null), player);
                    } else {
                        INSTANCE.sendTo(new FamilyTreeResponse(message.requestId, target, true,
                                page.view.toNbt(), page.nextCursor), player);
                    }
                    return;
                }
                mca.entity.data.FamilyTreeView view = mca.entity.data.FamilyTreeViewBuilder.build(tree, target,
                        message.ancestorDepth, message.descendantDepth, graves);
                INSTANCE.sendTo(new FamilyTreeResponse(message.requestId, target, !view.nodes.isEmpty(),
                        view.toNbt(), view.nextCursor), player);
            });
            return null;
        }

        private static Map<UUID, net.minecraft.util.math.BlockPos> collectGraves(World world) {
            Map<UUID, net.minecraft.util.math.BlockPos> graves = new HashMap<>();
            for (TileEntity tile : world.loadedTileEntityList) {
                if (tile instanceof TileTombstone) {
                    TileTombstone tombstone = (TileTombstone) tile;
                    UUID buried = tombstone.getBuriedEntityUUID();
                    if (buried != null && !graves.containsKey(buried)) {
                        graves.put(buried, tile.getPos());
                    }
                }
            }
            return graves;
        }
    }

    public static class FamilyTreeResponse implements IMessage {
        private long requestId;
        private UUID target;
        private boolean found;
        private NBTTagCompound view;
        private UUID nextCursor;

        public FamilyTreeResponse() {
        }

        public FamilyTreeResponse(long requestId, UUID target, boolean found, NBTTagCompound view, UUID nextCursor) {
            this.requestId = requestId;
            this.target = target;
            this.found = found;
            this.view = view;
            this.nextCursor = nextCursor;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeLong(requestId);
            buf.writeBoolean(target != null);
            if (target != null) {
                ByteBufUtils.writeUTF8String(buf, target.toString());
            }
            buf.writeBoolean(found);
            ByteBufUtils.writeTag(buf, view);
            buf.writeBoolean(nextCursor != null);
            if (nextCursor != null) {
                ByteBufUtils.writeUTF8String(buf, nextCursor.toString());
            }
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            requestId = buf.readLong();
            target = buf.readBoolean() ? UUID.fromString(ByteBufUtils.readUTF8String(buf)) : null;
            found = buf.readBoolean();
            view = ByteBufUtils.readTag(buf);
            nextCursor = buf.readBoolean() ? UUID.fromString(ByteBufUtils.readUTF8String(buf)) : null;
        }
    }

    public static class FamilyTreeResponseHandler implements IMessageHandler<FamilyTreeResponse, IMessage> {
        @Override
        public IMessage onMessage(FamilyTreeResponse message, MessageContext ctx) {
            GuiScreen screen = Minecraft.getMinecraft().currentScreen;
            if (screen instanceof mca.client.gui.GuiFamilyTree) {
                ((mca.client.gui.GuiFamilyTree) screen).setFamilyTreeResponse(message.requestId, message.target,
                        message.found, message.view, message.nextCursor);
            }
            return null;
        }
    }

    public static class FamilyTreeSearch implements IMessage {
        private String query = "";

        public FamilyTreeSearch() {
        }

        public FamilyTreeSearch(String query) {
            this.query = query == null ? "" : query;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            ByteBufUtils.writeUTF8String(buf, query);
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            query = ByteBufUtils.readUTF8String(buf);
        }
    }

    public static class FamilyTreeSearchHandler implements IMessageHandler<FamilyTreeSearch, IMessage> {
        @Override
        public IMessage onMessage(FamilyTreeSearch message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                mca.entity.data.FamilyTree tree = mca.entity.data.FamilyTree.get(player.world);
                List<NBTTagCompound> results = new ArrayList<>();
                String query = message.query == null ? "" : message.query.trim();
                if (!query.isEmpty()) {
                    mca.entity.data.FamilyTreeNode direct = null;
                    try {
                        direct = tree.get(UUID.fromString(query));
                    } catch (IllegalArgumentException ignored) {
                    }
                    if (direct != null) {
                        results.add(describeSearchResult(direct));
                    }
                    for (mca.entity.data.FamilyTreeNode node : tree.getAllWithNameContaining(query, 12)) {
                        if (direct != null && direct.id().equals(node.id())) {
                            continue;
                        }
                        results.add(describeSearchResult(node));
                        if (results.size() >= 12) {
                            break;
                        }
                    }
                }
                INSTANCE.sendTo(new FamilyTreeSearchResponse(results), player);
            });
            return null;
        }

        private static NBTTagCompound describeSearchResult(mca.entity.data.FamilyTreeNode node) {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setUniqueId("uuid", node.id());
            tag.setString("name", node.getName());
            tag.setBoolean("isPlayer", node.isPlayer());
            tag.setBoolean("isDeceased", node.isDeceased());
            tag.setInteger("gender", node.getGender().getId());
            return tag;
        }
    }

    public static class FamilyTreeSearchResponse implements IMessage {
        private List<NBTTagCompound> results = new ArrayList<>();

        public FamilyTreeSearchResponse() {
        }

        public FamilyTreeSearchResponse(List<NBTTagCompound> results) {
            this.results = results == null ? new ArrayList<NBTTagCompound>() : results;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeInt(results.size());
            for (NBTTagCompound tag : results) {
                ByteBufUtils.writeTag(buf, tag);
            }
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            results = new ArrayList<>();
            int size = buf.readInt();
            for (int i = 0; i < size; i++) {
                results.add(ByteBufUtils.readTag(buf));
            }
        }
    }

    public static class FamilyTreeSearchResponseHandler implements IMessageHandler<FamilyTreeSearchResponse, IMessage> {
        @Override
        public IMessage onMessage(FamilyTreeSearchResponse message, MessageContext ctx) {
            GuiScreen screen = Minecraft.getMinecraft().currentScreen;
            if (screen instanceof mca.client.gui.GuiFamilyTree) {
                ((mca.client.gui.GuiFamilyTree) screen).setSearchResults(message.results);
            }
            return null;
        }
    }

    public static class CallToPlayer implements IMessage {
        private UUID targetUUID;

        public CallToPlayer() {
        }

        public CallToPlayer(UUID targetUUID) {
            this.targetUUID = targetUUID;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            ByteBufUtils.writeUTF8String(buf, targetUUID.toString());
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            targetUUID = UUID.fromString(ByteBufUtils.readUTF8String(buf));
        }
    }

    public static class CallToPlayerHandler implements IMessageHandler<CallToPlayer, IMessage> {
        @Override
        public IMessage onMessage(CallToPlayer message, MessageContext ctx) {
            EntityPlayer player = ctx.getServerHandler().player;
            Optional<Entity> entity = player.world.loadedEntityList.stream().filter(e -> e.getUniqueID().equals(message.targetUUID)).findFirst();
            entity.ifPresent(e -> {
                e.setPosition(player.posX, player.posY, player.posZ);
                ((EntityLiving)e).getNavigator().clearPath();
            });
            return null;
        }
    }

    public static class SetProfession implements IMessage {
        private UUID targetUUID;
        private String profession;

        public SetProfession() {
        }

        public SetProfession(UUID targetUUID, String profession) {
            this.targetUUID = targetUUID;
            this.profession = profession;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            ByteBufUtils.writeUTF8String(buf, targetUUID.toString());
            ByteBufUtils.writeUTF8String(buf, profession);
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            targetUUID = UUID.fromString(ByteBufUtils.readUTF8String(buf));
            profession = ByteBufUtils.readUTF8String(buf);
        }
    }

    public static class SetProfessionHandler implements IMessageHandler<SetProfession, IMessage> {
        @Override
        public IMessage onMessage(SetProfession message, MessageContext ctx) {
            boolean isCareerSet = false;
            EntityPlayer player = ctx.getServerHandler().player;
            Optional<Entity> entity = player.world.loadedEntityList.stream().filter(e -> e.getUniqueID().equals(message.targetUUID)).findFirst();
            if (entity.isPresent()) {
                for (Map.Entry<ResourceLocation, VillagerRegistry.VillagerProfession> professionEntry : ProfessionsMCA.registry.getEntries()) {
                    List<VillagerRegistry.VillagerCareer> careers = ObfuscationReflectionHelper.getPrivateValue(VillagerRegistry.VillagerProfession.class, professionEntry.getValue(), 3);

                    for (int i = 0; i < careers.size(); i++) {
                        VillagerRegistry.VillagerCareer career = careers.get(i);

                        if (career.getName().equals(message.profession)) {
                            EntityVillagerMCA villager = (EntityVillagerMCA)entity.get();
                            villager.setProfession(professionEntry.getValue());
                            villager.setVanillaCareer(i);
                            villager.refreshSpecialAI();
                            player.sendMessage(new TextComponentTranslation("notify.profession.set", message.profession));
                            isCareerSet = true;
                            break;
                        }
                    }
                }
            } else {
                MCA.getLog().error("Entity not found on career set!: " + message.targetUUID.toString());
                return null;
            }

            if (!isCareerSet) {
                player.sendMessage(new TextComponentTranslation("notify.profession.notfound", message.profession));
            }
            return null;
        }
    }

    public static class SetTexture implements IMessage {
        private UUID targetUUID;
        private String texture;

        public SetTexture() {
        }

        public SetTexture(UUID targetUUID, String texture) {
            this.targetUUID = targetUUID;
            this.texture = texture;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            ByteBufUtils.writeUTF8String(buf, targetUUID.toString());
            ByteBufUtils.writeUTF8String(buf, texture);
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            targetUUID = UUID.fromString(ByteBufUtils.readUTF8String(buf));
            texture = ByteBufUtils.readUTF8String(buf);
        }
    }

    public static class SetTextureHandler implements IMessageHandler<SetTexture, IMessage> {
        @Override
        public IMessage onMessage(SetTexture message, MessageContext ctx) {
            EntityPlayer player = ctx.getServerHandler().player;
            Optional<Entity> entity = player.world.loadedEntityList.stream().filter(e -> e.getUniqueID().equals(message.targetUUID)).findFirst();
            entity.ifPresent(e -> ((EntityVillagerMCA)e).set(EntityVillagerMCA.TEXTURE, message.texture));
            return null;
        }
    }

    public static class SetAppearance implements IMessage {
        private UUID targetUUID;
        private int style;

        public SetAppearance() {
        }

        public SetAppearance(UUID targetUUID, int style) {
            this.targetUUID = targetUUID;
            this.style = style;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            ByteBufUtils.writeUTF8String(buf, targetUUID.toString());
            buf.writeInt(style);
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            this.targetUUID = UUID.fromString(ByteBufUtils.readUTF8String(buf));
            this.style = buf.readInt();
        }
    }

    public static class SetAppearanceHandler implements IMessageHandler<SetAppearance, IMessage> {
        @Override
        public IMessage onMessage(SetAppearance message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                for (Entity entity : player.world.loadedEntityList) {
                    if (entity instanceof EntityVillagerMCA && entity.getUniqueID().equals(message.targetUUID)) {
                        ((EntityVillagerMCA) entity).setAppearanceStyle(message.style);
                        break;
                    }
                }
            });
            return null;
        }
    }

    public static class SetPlayerGender implements IMessage {
        private EnumGender gender;

        public SetPlayerGender() {
        }

        public SetPlayerGender(EnumGender gender) {
            this.gender = gender;
        }

        public EnumGender getGender() {
            return gender;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeInt(gender.getId());
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            this.gender = EnumGender.byId(buf.readInt());
        }
    }

    public static class SetPlayerGenderHandler implements IMessageHandler<SetPlayerGender, IMessage> {
        @Override
        public IMessage onMessage(SetPlayerGender message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                PlayerSaveData data = PlayerSaveData.get(player);
                data.setGender(message.gender);
            });
            return null;
        }
    }

    public static class SetupComplete implements IMessage {
        private EnumSetupType setupType;
        private String playerName = "";
        private EnumGender genderPreference = EnumGender.UNASSIGNED;

        public SetupComplete() {
        }

        public SetupComplete(EnumSetupType setupType) {
            this.setupType = setupType;
        }

        public SetupComplete(EnumSetupType setupType, String playerName, EnumGender genderPreference) {
            this.setupType = setupType;
            this.playerName = playerName == null ? "" : playerName;
            this.genderPreference = genderPreference == null ? EnumGender.UNASSIGNED : genderPreference;
        }

        public EnumSetupType getSetupType() {
            return setupType;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeInt(setupType.getId());
            ByteBufUtils.writeUTF8String(buf, playerName == null ? "" : playerName);
            buf.writeInt(genderPreference == null ? EnumGender.UNASSIGNED.getId() : genderPreference.getId());
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            this.setupType = EnumSetupType.byId(buf.readInt());
            this.playerName = ByteBufUtils.readUTF8String(buf);
            this.genderPreference = EnumGender.byId(buf.readInt());
        }
    }

    public static class SetupCompleteHandler implements IMessageHandler<SetupComplete, IMessage> {
        @Override
        public IMessage onMessage(SetupComplete message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                PlayerSaveData data = PlayerSaveData.get(player);
                McaDestinyManager.choose(player, message.setupType, message.playerName, message.genderPreference);
            });
            return null;
        }
    }

    public static class BlueprintScan implements IMessage {
        @Override
        public void toBytes(ByteBuf buf) {
        }

        @Override
        public void fromBytes(ByteBuf buf) {
        }
    }

    public static class BlueprintScanHandler implements IMessageHandler<BlueprintScan, IMessage> {
        @Override
        public IMessage onMessage(BlueprintScan message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> McaBlueprintManager.scan(player));
            return null;
        }
    }

    public static class BlueprintSelect implements IMessage {
        private String structureId;

        public BlueprintSelect() {
        }

        public BlueprintSelect(String structureId) {
            this.structureId = structureId;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            ByteBufUtils.writeUTF8String(buf, structureId == null ? "" : structureId);
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            structureId = ByteBufUtils.readUTF8String(buf);
        }
    }

    public static class BlueprintSelectHandler implements IMessageHandler<BlueprintSelect, IMessage> {
        @Override
        public IMessage onMessage(BlueprintSelect message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                for (ItemStack stack : player.inventory.mainInventory) {
                    if (!stack.isEmpty() && stack.getItem() instanceof mca.items.ItemBlueprint) {
                        if (!stack.hasTagCompound()) {
                            stack.setTagCompound(new NBTTagCompound());
                        }
                        stack.getTagCompound().setString("mca:blueprintId", message.structureId);
                        break;
                    }
                }
            });
            return null;
        }
    }

    public static class SetPlayerAppearance implements IMessage {
        private int style;

        public SetPlayerAppearance() {
        }

        public SetPlayerAppearance(int style) {
            this.style = style;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeInt(style);
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            style = buf.readInt();
        }
    }

    public static class SetPlayerAppearanceHandler implements IMessageHandler<SetPlayerAppearance, IMessage> {
        @Override
        public IMessage onMessage(SetPlayerAppearance message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                mca.appearance.PlayerAppearanceData.setPacked(player, message.style);
                int gender = PlayerSaveData.get(player).getGender().getId();
                NetMCA.INSTANCE.sendToAll(new SyncPlayerAppearance(player.getUniqueID(),
                        mca.appearance.PlayerAppearanceData.getPacked(player), gender));
            });
            return null;
        }
    }

    public static class SyncPlayerAppearance implements IMessage {
        private UUID uuid;
        private int style;
        private int gender;

        public SyncPlayerAppearance() {
        }

        public SyncPlayerAppearance(UUID uuid, int style) {
            this(uuid, style, mca.enums.EnumGender.MALE.getId());
        }

        public SyncPlayerAppearance(UUID uuid, int style, int gender) {
            this.uuid = uuid;
            this.style = style;
            this.gender = gender;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            ByteBufUtils.writeUTF8String(buf, uuid.toString());
            buf.writeInt(style);
            buf.writeInt(gender);
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            uuid = UUID.fromString(ByteBufUtils.readUTF8String(buf));
            style = buf.readInt();
            gender = buf.readInt();
        }
    }

    public static class SyncPlayerAppearanceHandler implements IMessageHandler<SyncPlayerAppearance, IMessage> {
        @Override
        public IMessage onMessage(SyncPlayerAppearance message, MessageContext ctx) {
            mca.client.render.PlayerAppearanceClient.setStyle(message.uuid, message.style, message.gender);
            return null;
        }
    }

    public static class SetTrackerTarget implements IMessage {
        private UUID uuid;
        private String name;

        public SetTrackerTarget() {
        }

        public SetTrackerTarget(UUID uuid, String name) {
            this.uuid = uuid;
            this.name = name;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            ByteBufUtils.writeUTF8String(buf, uuid.toString());
            ByteBufUtils.writeUTF8String(buf, name == null ? "" : name);
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            uuid = UUID.fromString(ByteBufUtils.readUTF8String(buf));
            name = ByteBufUtils.readUTF8String(buf);
        }
    }

    public static class SetTrackerTargetHandler implements IMessageHandler<SetTrackerTarget, IMessage> {
        @Override
        public IMessage onMessage(SetTrackerTarget message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                ItemStack stack = null;
                for (ItemStack candidate : player.inventory.mainInventory) {
                    if (candidate.getItem() instanceof mca.items.ItemVillagerTracker) {
                        stack = candidate;
                        break;
                    }
                }
                if (stack == null) {
                    for (ItemStack candidate : player.inventory.offHandInventory) {
                        if (candidate.getItem() instanceof mca.items.ItemVillagerTracker) {
                            stack = candidate;
                            break;
                        }
                    }
                }
                if (stack == null) {
                    return;
                }
                Entity entity = player.getServerWorld().getEntityFromUuid(message.uuid);
                if (entity instanceof EntityVillagerMCA) {
                    mca.items.ItemVillagerTracker.setTarget(stack, (EntityVillagerMCA) entity);
                } else {
                    mca.entity.data.VillagerTrackerManager.Entry tracked = mca.entity.data.VillagerTrackerManager.get(player.world).get(message.uuid);
                    if (tracked != null) {
                        mca.items.ItemVillagerTracker.setTarget(stack, message.uuid, message.name, tracked.x, tracked.y, tracked.z, tracked.dim, tracked.alive);
                    } else {
                        NBTTagCompound tag = stack.getTagCompound();
                        if (tag == null) {
                            tag = new NBTTagCompound();
                            stack.setTagCompound(tag);
                        }
                        tag.setString(mca.items.ItemVillagerTracker.TAG_UUID, message.uuid.toString());
                        tag.setString(mca.items.ItemVillagerTracker.TAG_NAME, message.name == null ? "" : message.name);
                    }
                }
            });
            return null;
        }
    }

    public static class TrackerListRequest implements IMessage {
        public TrackerListRequest() {
        }

        @Override
        public void toBytes(ByteBuf buf) {
        }

        @Override
        public void fromBytes(ByteBuf buf) {
        }
    }

    public static class TrackerListRequestHandler implements IMessageHandler<TrackerListRequest, IMessage> {
        @Override
        public IMessage onMessage(TrackerListRequest message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                List<mca.entity.data.VillagerTrackerManager.Entry> entries =
                        mca.entity.data.VillagerTrackerManager.get(player.world).getEntries();
                NetMCA.INSTANCE.sendTo(new TrackerListResponse(entries), player);
            });
            return null;
        }
    }

    public static class TrackerListResponse implements IMessage {
        private List<mca.entity.data.VillagerTrackerManager.Entry> entries = new ArrayList<>();

        public TrackerListResponse() {
        }

        public TrackerListResponse(List<mca.entity.data.VillagerTrackerManager.Entry> entries) {
            this.entries = entries == null ? new ArrayList<>() : entries;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeInt(entries.size());
            for (mca.entity.data.VillagerTrackerManager.Entry entry : entries) {
                ByteBufUtils.writeUTF8String(buf, entry.uuid.toString());
                ByteBufUtils.writeUTF8String(buf, entry.name == null ? "" : entry.name);
                ByteBufUtils.writeUTF8String(buf, entry.profession == null ? "" : entry.profession);
                buf.writeInt(entry.x);
                buf.writeInt(entry.y);
                buf.writeInt(entry.z);
                buf.writeInt(entry.dim);
                buf.writeBoolean(entry.alive);
                buf.writeBoolean(entry.child);
                buf.writeLong(entry.lastSeen);
            }
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            int size = buf.readInt();
            entries = new ArrayList<>(Math.max(0, Math.min(size, 16384)));
            for (int i = 0; i < size; i++) {
                mca.entity.data.VillagerTrackerManager.Entry entry = new mca.entity.data.VillagerTrackerManager.Entry();
                try {
                    entry.uuid = UUID.fromString(ByteBufUtils.readUTF8String(buf));
                } catch (IllegalArgumentException e) {
                    entry.uuid = new UUID(0L, 0L);
                }
                entry.name = ByteBufUtils.readUTF8String(buf);
                entry.profession = ByteBufUtils.readUTF8String(buf);
                entry.x = buf.readInt();
                entry.y = buf.readInt();
                entry.z = buf.readInt();
                entry.dim = buf.readInt();
                entry.alive = buf.readBoolean();
                entry.child = buf.readBoolean();
                entry.lastSeen = buf.readLong();
                entries.add(entry);
            }
        }
    }

    public static class TrackerListResponseHandler implements IMessageHandler<TrackerListResponse, IMessage> {
        @Override
        public IMessage onMessage(TrackerListResponse message, MessageContext ctx) {
            Minecraft.getMinecraft().addScheduledTask(() -> {
                GuiScreen screen = Minecraft.getMinecraft().currentScreen;
                if (screen instanceof GuiVillagerTracker) {
                    ((GuiVillagerTracker) screen).onTrackerEntries(message.entries);
                }
            });
            return null;
        }
    }

    public static class DamageHeldItem implements IMessage {
        @Override
        public void toBytes(ByteBuf buf) {
        }

        @Override
        public void fromBytes(ByteBuf buf) {
        }
    }

    public static class DamageHeldItemHandler implements IMessageHandler<DamageHeldItem, IMessage> {
        @Override
        public IMessage onMessage(DamageHeldItem message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                ItemStack stack = player.getHeldItemMainhand();
                if (!player.capabilities.isCreativeMode
                        && (stack.getItem() instanceof mca.items.ItemNeedleAndThread || stack.getItem() instanceof mca.items.ItemComb)) {
                    stack.damageItem(1, player);
                }
            });
            return null;
        }
    }

    public static class EditTombstone implements IMessage {
        private BlockPos pos;
        private String text;

        public EditTombstone() {
        }

        public EditTombstone(BlockPos pos, String text) {
            this.pos = pos;
            this.text = text == null ? "" : text;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeLong(pos.toLong());
            ByteBufUtils.writeUTF8String(buf, text);
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            pos = BlockPos.fromLong(buf.readLong());
            text = ByteBufUtils.readUTF8String(buf);
        }
    }

    public static class CivilRegistryPage implements IMessage {
        private int index;
        private int from;
        private int snapshotSize;
        private int journalId;

        public CivilRegistryPage() {
        }

        public CivilRegistryPage(int index, int from, int snapshotSize, int journalId) {
            this.index = index;
            this.from = from;
            this.snapshotSize = snapshotSize;
            this.journalId = journalId;
        }

        public int getIndex() {
            return index;
        }

        public int getFrom() {
            return from;
        }

        public int getSnapshotSize() {
            return snapshotSize;
        }

        public int getJournalId() {
            return journalId;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeInt(index);
            buf.writeInt(from);
            buf.writeInt(snapshotSize);
            buf.writeInt(journalId);
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            index = buf.readInt();
            from = buf.readInt();
            snapshotSize = buf.readInt();
            journalId = buf.readInt();
        }
    }

    public static class CivilRegistryPageHandler implements IMessageHandler<CivilRegistryPage, IMessage> {
        @Override
        public IMessage onMessage(CivilRegistryPage message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                mca.village.VillageManager manager = mca.village.VillageManager.get(player.world);
                mca.village.Village village = PlayerSaveData.get(player).getLastSeenVillage(manager);
                if (village == null) {
                    INSTANCE.sendTo(new CivilRegistryResponse(message.getIndex(), 0, -1,
                            new ArrayList<NBTTagCompound>()), player);
                    return;
                }
                int currentJournalId = village.getId();
                boolean opening = message.getFrom() == 0 && message.getSnapshotSize() == -1 && message.getJournalId() < 0;
                if (!opening && (message.getSnapshotSize() < 0 || message.getFrom() < 0
                        || message.getFrom() > message.getSnapshotSize() || message.getJournalId() != currentJournalId)) {
                    INSTANCE.sendTo(new CivilRegistryResponse(message.getIndex(), 0, -1,
                            new ArrayList<NBTTagCompound>()), player);
                    return;
                }
                mca.village.CivilRegistry registry = village.getCivilRegistry();
                if (opening) {
                    registry.openReader(player.getUniqueID());
                } else if (!registry.continueReader(player.getUniqueID())) {
                    INSTANCE.sendTo(new CivilRegistryResponse(message.getIndex(), 0, -1,
                            new ArrayList<NBTTagCompound>()), player);
                    return;
                }
                int size = registry.getEntryCount();
                int snapshot = message.getSnapshotSize() == -1 && message.getFrom() == 0
                        ? size : message.getSnapshotSize();
                if (message.getFrom() < 0 || snapshot < 0 || snapshot > size || message.getFrom() > snapshot) {
                    INSTANCE.sendTo(new CivilRegistryResponse(message.getIndex(), snapshot, -1,
                            new ArrayList<NBTTagCompound>()), player);
                    return;
                }
                int start = size - snapshot + message.getFrom();
                List<NBTTagCompound> entries = new ArrayList<>();
                for (mca.village.CivilRegistry.Entry entry : registry.getPage(start, start + mca.village.CivilRegistry.PAGE_ENTRIES)) {
                    entries.add(entry.toNbt());
                }
                INSTANCE.sendTo(new CivilRegistryResponse(message.getIndex(), snapshot, currentJournalId, entries), player);
            });
            return null;
        }
    }

    public static class CivilRegistryResponse implements IMessage {
        private int index;
        private int snapshotSize;
        private int journalId;
        private List<NBTTagCompound> entries = new ArrayList<>();

        public CivilRegistryResponse() {
        }

        public CivilRegistryResponse(int index, int snapshotSize, int journalId, List<NBTTagCompound> entries) {
            this.index = index;
            this.snapshotSize = snapshotSize;
            this.journalId = journalId;
            this.entries = entries == null ? new ArrayList<NBTTagCompound>() : entries;
        }

        public int getIndex() {
            return index;
        }

        public int getSnapshotSize() {
            return snapshotSize;
        }

        public int getJournalId() {
            return journalId;
        }

        public List<NBTTagCompound> getEntries() {
            return entries;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeInt(index);
            buf.writeInt(snapshotSize);
            buf.writeInt(journalId);
            buf.writeInt(entries.size());
            for (NBTTagCompound entry : entries) {
                ByteBufUtils.writeTag(buf, entry);
            }
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            index = buf.readInt();
            snapshotSize = buf.readInt();
            journalId = buf.readInt();
            int size = buf.readInt();
            entries = new ArrayList<>();
            for (int i = 0; i < size; i++) {
                entries.add(ByteBufUtils.readTag(buf));
            }
        }
    }

    public static class CivilRegistryResponseHandler implements IMessageHandler<CivilRegistryResponse, IMessage> {
        @Override
        public IMessage onMessage(CivilRegistryResponse message, MessageContext ctx) {
            GuiScreen screen = Minecraft.getMinecraft().currentScreen;
            if (screen instanceof mca.client.gui.GuiMCAWrittenBook) {
                ((mca.client.gui.GuiMCAWrittenBook) screen).receiveCivilRegistryResponse(message);
            }
            return null;
        }
    }

    public static class EditTombstoneHandler implements IMessageHandler<EditTombstone, IMessage> {
        @Override
        public IMessage onMessage(EditTombstone message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                if (player.isSpectator() || message.pos == null) {
                    return;
                }
                if (player.getDistanceSq(message.pos) > 64.0D) {
                    return;
                }
                TileEntity tile = player.world.getTileEntity(message.pos);
                if (tile instanceof TileTombstone) {
                    ((TileTombstone) tile).setText(message.text);
                }
            });
            return null;
        }
    }

    // ===== 高版本风格数据驱动对话网络包 =====

    public static class InteractionDialogueInit implements IMessage {
        private UUID targetUUID;

        public InteractionDialogueInit() {
        }

        public InteractionDialogueInit(UUID targetUUID) {
            this.targetUUID = targetUUID;
        }

        public UUID getTargetUUID() {
            return targetUUID;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeBoolean(targetUUID != null);
            if (targetUUID != null) {
                buf.writeLong(targetUUID.getMostSignificantBits());
                buf.writeLong(targetUUID.getLeastSignificantBits());
            }
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            if (buf.readBoolean()) {
                targetUUID = new UUID(buf.readLong(), buf.readLong());
            }
        }
    }

    public static class InteractionDialogueInitHandler implements IMessageHandler<InteractionDialogueInit, IMessage> {
        @Override
        public IMessage onMessage(InteractionDialogueInit message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                if (message.targetUUID == null) {
                    return;
                }
                Entity entity = player.getServerWorld().getEntityFromUuid(message.targetUUID);
                if (entity instanceof EntityVillagerMCA) {
                    Dialogues.getInstance().handleInit((EntityVillagerMCA) entity, player);
                }
            });
            return null;
        }
    }

    public static class InteractionDialogueResponse implements IMessage {
        private String question;
        private List<String> answers = new ArrayList<>();

        public InteractionDialogueResponse() {
        }

        public InteractionDialogueResponse(String question, List<String> answers) {
            this.question = question == null ? "" : question;
            this.answers = answers == null ? new ArrayList<String>() : answers;
        }

        public String getQuestion() {
            return question;
        }

        public List<String> getAnswers() {
            return answers;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            ByteBufUtils.writeUTF8String(buf, question == null ? "" : question);
            buf.writeInt(answers.size());
            for (String answer : answers) {
                ByteBufUtils.writeUTF8String(buf, answer == null ? "" : answer);
            }
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            question = ByteBufUtils.readUTF8String(buf);
            int size = buf.readInt();
            answers = new ArrayList<>();
            for (int i = 0; i < size; i++) {
                answers.add(ByteBufUtils.readUTF8String(buf));
            }
        }
    }

    public static class InteractionDialogueResponseHandler implements IMessageHandler<InteractionDialogueResponse, IMessage> {
        @Override
        public IMessage onMessage(InteractionDialogueResponse message, MessageContext ctx) {
            Minecraft.getMinecraft().addScheduledTask(() -> {
                GuiScreen screen = Minecraft.getMinecraft().currentScreen;
                if (screen instanceof GuiInteract) {
                    ((GuiInteract) screen).setDialogue(message.question, message.answers);
                }
            });
            return null;
        }
    }

    public static class InteractionDialogueQuestionResponse implements IMessage {
        private String text = "";
        private boolean silent;

        public InteractionDialogueQuestionResponse() {
        }

        public InteractionDialogueQuestionResponse(String text, boolean silent) {
            this.text = text == null ? "" : text;
            this.silent = silent;
        }

        public String getText() {
            return text;
        }

        public boolean isSilent() {
            return silent;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            ByteBufUtils.writeUTF8String(buf, text == null ? "" : text);
            buf.writeBoolean(silent);
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            text = ByteBufUtils.readUTF8String(buf);
            silent = buf.readBoolean();
        }
    }

    public static class InteractionDialogueQuestionResponseHandler implements IMessageHandler<InteractionDialogueQuestionResponse, IMessage> {
        @Override
        public IMessage onMessage(InteractionDialogueQuestionResponse message, MessageContext ctx) {
            Minecraft.getMinecraft().addScheduledTask(() -> {
                GuiScreen screen = Minecraft.getMinecraft().currentScreen;
                if (screen instanceof GuiInteract) {
                    ((GuiInteract) screen).setLastPhrase(message.text, message.silent);
                }
            });
            return null;
        }
    }

    public static class InteractionDialogueMessage implements IMessage {
        private UUID targetUUID;
        private String question;
        private String answer;

        public InteractionDialogueMessage() {
        }

        public InteractionDialogueMessage(UUID targetUUID, String question, String answer) {
            this.targetUUID = targetUUID;
            this.question = question;
            this.answer = answer;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeBoolean(targetUUID != null);
            if (targetUUID != null) {
                buf.writeLong(targetUUID.getMostSignificantBits());
                buf.writeLong(targetUUID.getLeastSignificantBits());
            }
            ByteBufUtils.writeUTF8String(buf, question == null ? "" : question);
            ByteBufUtils.writeUTF8String(buf, answer == null ? "" : answer);
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            if (buf.readBoolean()) {
                targetUUID = new UUID(buf.readLong(), buf.readLong());
            }
            question = ByteBufUtils.readUTF8String(buf);
            answer = ByteBufUtils.readUTF8String(buf);
        }
    }

    public static class InteractionDialogueMessageHandler implements IMessageHandler<InteractionDialogueMessage, IMessage> {
        @Override
        public IMessage onMessage(InteractionDialogueMessage message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                if (message.targetUUID == null) {
                    return;
                }
                Entity entity = player.getServerWorld().getEntityFromUuid(message.targetUUID);
                if (entity instanceof EntityVillagerMCA) {
                    Dialogues.getInstance().selectAnswer((EntityVillagerMCA) entity, player, message.question, message.answer);
                }
            });
            return null;
        }
    }

    public static class DestinyTeleport implements IMessage {
        private String destination;
        private String playerName;
        private int genderPreferenceId;

        public DestinyTeleport() {
        }

        public DestinyTeleport(String destination, String playerName, int genderPreferenceId) {
            this.destination = destination;
            this.playerName = playerName;
            this.genderPreferenceId = genderPreferenceId;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            ByteBufUtils.writeUTF8String(buf, destination == null ? "" : destination);
            ByteBufUtils.writeUTF8String(buf, playerName == null ? "" : playerName);
            buf.writeInt(genderPreferenceId);
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            destination = ByteBufUtils.readUTF8String(buf);
            playerName = ByteBufUtils.readUTF8String(buf);
            genderPreferenceId = buf.readInt();
        }
    }

    public static class DestinyTeleportHandler implements IMessageHandler<DestinyTeleport, IMessage> {
        @Override
        public IMessage onMessage(DestinyTeleport message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> mca.structure.McaDestinyManager.teleportToStructure(
                    player, message.destination, message.playerName,
                    mca.enums.EnumGender.byId(message.genderPreferenceId)));
            return null;
        }
    }

    public static class BlueprintRequest implements IMessage {
        @Override
        public void toBytes(ByteBuf buf) {
        }

        @Override
        public void fromBytes(ByteBuf buf) {
        }
    }

    public static class BlueprintRequestHandler implements IMessageHandler<BlueprintRequest, IMessage> {
        @Override
        public IMessage onMessage(BlueprintRequest message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> mca.structure.BlueprintServer.handleRequest(player));
            return null;
        }
    }

    public static class BlueprintVillageResponse implements IMessage {
        private boolean hasVillage;
        private NBTTagCompound villageData;
        private String rankName;
        private int reputation;

        public BlueprintVillageResponse() {
        }

        public BlueprintVillageResponse(boolean hasVillage, NBTTagCompound villageData, String rankName, int reputation) {
            this.hasVillage = hasVillage;
            this.villageData = villageData;
            this.rankName = rankName;
            this.reputation = reputation;
        }

        public boolean hasVillage() {
            return hasVillage;
        }

        public NBTTagCompound getVillageData() {
            return villageData;
        }

        public String getRankName() {
            return rankName;
        }

        public int getReputation() {
            return reputation;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeBoolean(hasVillage);
            if (hasVillage) {
                buf.writeInt(reputation);
                ByteBufUtils.writeUTF8String(buf, rankName == null ? "PEASANT" : rankName);
                ByteBufUtils.writeTag(buf, villageData);
            }
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            hasVillage = buf.readBoolean();
            if (hasVillage) {
                reputation = buf.readInt();
                rankName = ByteBufUtils.readUTF8String(buf);
                villageData = ByteBufUtils.readTag(buf);
            }
        }
    }

    public static class BlueprintVillageResponseHandler implements IMessageHandler<BlueprintVillageResponse, IMessage> {
        @Override
        public IMessage onMessage(BlueprintVillageResponse message, MessageContext ctx) {
            Minecraft.getMinecraft().addScheduledTask(() -> {
                Minecraft mc = Minecraft.getMinecraft();
                if (mc.currentScreen instanceof mca.client.gui.GuiBlueprint) {
                    ((mca.client.gui.GuiBlueprint) mc.currentScreen).applySnapshot(message);
                } else if (mc.currentScreen instanceof mca.client.gui.GuiBuildingPolymorph) {
                    // 正在选择建筑类型时不要用快照替换当前界面
                } else if (message.hasVillage()) {
                    mca.client.gui.GuiBlueprint gui = new mca.client.gui.GuiBlueprint();
                    mc.displayGuiScreen(gui);
                    gui.applySnapshot(message);
                }
            });
            return null;
        }
    }

    public static class BlueprintAction implements IMessage {
        private String action;
        private int expectedId;
        private String data;
        private BlockPos pos;

        public BlueprintAction() {
        }

        public BlueprintAction(String action, int expectedId, String data, BlockPos pos) {
            this.action = action;
            this.expectedId = expectedId;
            this.data = data;
            this.pos = pos;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            ByteBufUtils.writeUTF8String(buf, action == null ? "" : action);
            buf.writeInt(expectedId);
            ByteBufUtils.writeUTF8String(buf, data == null ? "" : data);
            buf.writeBoolean(pos != null);
            if (pos != null) {
                buf.writeLong(pos.toLong());
            }
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            action = ByteBufUtils.readUTF8String(buf);
            expectedId = buf.readInt();
            data = ByteBufUtils.readUTF8String(buf);
            pos = buf.readBoolean() ? BlockPos.fromLong(buf.readLong()) : null;
        }
    }

    public static class BlueprintActionHandler implements IMessageHandler<BlueprintAction, IMessage> {
        @Override
        public IMessage onMessage(BlueprintAction message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> mca.structure.BlueprintServer.handleAction(
                    player, message.action, message.expectedId, message.data, message.pos));
            return null;
        }
    }

    public static class BuildingPolymorph implements IMessage {
        private List<String> types;
        private BlockPos pos;
        private String action;
        private int expectedId;

        public BuildingPolymorph() {
        }

        public BuildingPolymorph(List<String> types, BlockPos pos, String action, int expectedId) {
            this.types = types;
            this.pos = pos;
            this.action = action;
            this.expectedId = expectedId;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeInt(types == null ? 0 : types.size());
            if (types != null) {
                for (String type : types) {
                    ByteBufUtils.writeUTF8String(buf, type);
                }
            }
            buf.writeLong(pos == null ? 0L : pos.toLong());
            ByteBufUtils.writeUTF8String(buf, action == null ? "" : action);
            buf.writeInt(expectedId);
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            int size = buf.readInt();
            types = new ArrayList<>();
            for (int i = 0; i < size; i++) {
                types.add(ByteBufUtils.readUTF8String(buf));
            }
            pos = BlockPos.fromLong(buf.readLong());
            action = ByteBufUtils.readUTF8String(buf);
            expectedId = buf.readInt();
        }
    }

    public static class BuildingPolymorphHandler implements IMessageHandler<BuildingPolymorph, IMessage> {
        @Override
        public IMessage onMessage(BuildingPolymorph message, MessageContext ctx) {
            Minecraft.getMinecraft().addScheduledTask(() -> {
                Minecraft mc = Minecraft.getMinecraft();
                GuiScreen parent = mc.currentScreen;
                mc.displayGuiScreen(new mca.client.gui.GuiBuildingPolymorph(
                        message.types, message.pos, message.action, message.expectedId, parent));
            });
            return null;
        }
    }

    public static class BuildingPolymorphConfirm implements IMessage {
        private BlockPos scanPos;
        private String action;
        private int expectedId;
        private String chosenType;

        public BuildingPolymorphConfirm() {
        }

        public BuildingPolymorphConfirm(BlockPos scanPos, String action, int expectedId, String chosenType) {
            this.scanPos = scanPos;
            this.action = action;
            this.expectedId = expectedId;
            this.chosenType = chosenType;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeLong(scanPos == null ? 0L : scanPos.toLong());
            ByteBufUtils.writeUTF8String(buf, action == null ? "" : action);
            buf.writeInt(expectedId);
            ByteBufUtils.writeUTF8String(buf, chosenType == null ? "" : chosenType);
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            scanPos = BlockPos.fromLong(buf.readLong());
            action = ByteBufUtils.readUTF8String(buf);
            expectedId = buf.readInt();
            chosenType = ByteBufUtils.readUTF8String(buf);
        }
    }

    public static class BuildingPolymorphConfirmHandler implements IMessageHandler<BuildingPolymorphConfirm, IMessage> {
        @Override
        public IMessage onMessage(BuildingPolymorphConfirm message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> mca.structure.BlueprintServer.handlePolymorphConfirm(
                    player, message.scanPos, message.action, message.expectedId, message.chosenType));
            return null;
        }
    }

    /** 村民编辑器完整更新：一次同步姓名/性别/感染/职业/外观/基因/特质/性格/心情。 */
    public static class EditorUpdate implements IMessage {
        private UUID targetUUID;
        private String name;
        private int gender;
        private boolean infected;
        private String texture;
        private String profession;
        private int appearanceStyle;
        private NBTTagCompound genetics;
        private NBTTagCompound traits;
        private String personality;
        private int mood;
        private int growingAge;

        public EditorUpdate() {
        }

        public EditorUpdate(UUID targetUUID, String name, int gender, boolean infected, String texture,
                            String profession, int appearanceStyle, NBTTagCompound genetics,
                            NBTTagCompound traits, String personality, int mood, int growingAge) {
            this.targetUUID = targetUUID;
            this.name = name;
            this.gender = gender;
            this.infected = infected;
            this.texture = texture;
            this.profession = profession;
            this.appearanceStyle = appearanceStyle;
            this.genetics = genetics;
            this.traits = traits;
            this.personality = personality;
            this.mood = mood;
            this.growingAge = growingAge;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            ByteBufUtils.writeUTF8String(buf, targetUUID.toString());
            ByteBufUtils.writeUTF8String(buf, name == null ? "" : name);
            buf.writeInt(gender);
            buf.writeBoolean(infected);
            ByteBufUtils.writeUTF8String(buf, texture == null ? "" : texture);
            ByteBufUtils.writeUTF8String(buf, profession == null ? "" : profession);
            buf.writeInt(appearanceStyle);
            ByteBufUtils.writeTag(buf, genetics == null ? new NBTTagCompound() : genetics);
            ByteBufUtils.writeTag(buf, traits == null ? new NBTTagCompound() : traits);
            ByteBufUtils.writeUTF8String(buf, personality == null ? "unassigned" : personality);
            buf.writeInt(mood);
            buf.writeInt(growingAge);
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            targetUUID = UUID.fromString(ByteBufUtils.readUTF8String(buf));
            name = ByteBufUtils.readUTF8String(buf);
            gender = buf.readInt();
            infected = buf.readBoolean();
            texture = ByteBufUtils.readUTF8String(buf);
            profession = ByteBufUtils.readUTF8String(buf);
            appearanceStyle = buf.readInt();
            genetics = ByteBufUtils.readTag(buf);
            traits = ByteBufUtils.readTag(buf);
            personality = ByteBufUtils.readUTF8String(buf);
            mood = buf.readInt();
            growingAge = buf.readInt();
        }
    }

    public static class EditorUpdateHandler implements IMessageHandler<EditorUpdate, IMessage> {
        @Override
        public IMessage onMessage(EditorUpdate message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                EntityVillagerMCA villager = null;
                for (Entity entity : player.world.loadedEntityList) {
                    if (entity instanceof EntityVillagerMCA && entity.getUniqueID().equals(message.targetUUID)) {
                        villager = (EntityVillagerMCA) entity;
                        break;
                    }
                }
                if (villager == null) {
                    return;
                }
                if (message.name != null && !message.name.trim().isEmpty()) {
                    villager.set(EntityVillagerMCA.VILLAGER_NAME, message.name.trim());
                }
                villager.setGender(genderById(message.gender));
                villager.set(EntityVillagerMCA.IS_INFECTED, message.infected);
                if (message.texture != null) {
                    villager.set(EntityVillagerMCA.TEXTURE, message.texture);
                }
                villager.setAppearanceStyle(message.appearanceStyle);
                villager.getGenetics().setCompound(message.genetics == null ? new NBTTagCompound() : message.genetics);
                villager.onGeneticsChanged();
                villager.set(EntityVillagerMCA.TRAITS, message.traits == null ? new NBTTagCompound() : message.traits);
                villager.onTraitChanged(null, false);
                villager.setPersonality(mca.entity.ai.Personality.getById(message.personality));
                villager.setMoodValue(message.mood);
                villager.setGrowingAge(message.growingAge);
                if (message.profession != null && !message.profession.isEmpty()) {
                    boolean applied = false;
                    for (Map.Entry<ResourceLocation, VillagerRegistry.VillagerProfession> professionEntry : ProfessionsMCA.registry.getEntries()) {
                        List<VillagerRegistry.VillagerCareer> careers = ObfuscationReflectionHelper.getPrivateValue(
                                VillagerRegistry.VillagerProfession.class, professionEntry.getValue(), 3);
                        for (int i = 0; i < careers.size(); i++) {
                            if (careers.get(i).getName().equals(message.profession)) {
                                villager.setProfession(professionEntry.getValue());
                                villager.setVanillaCareer(i);
                                villager.refreshSpecialAI();
                                applied = true;
                                break;
                            }
                        }
                        if (applied) {
                            break;
                        }
                    }
                }
            });
            return null;
        }

        private static EnumGender genderById(int id) {
            for (EnumGender gender : EnumGender.values()) {
                if (gender.getId() == id) {
                    return gender;
                }
            }
            return EnumGender.UNASSIGNED;
        }
    }
}
