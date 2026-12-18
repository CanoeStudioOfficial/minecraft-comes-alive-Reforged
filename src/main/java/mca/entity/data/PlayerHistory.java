package mca.entity.data;

import mca.core.Constants;
import mca.core.MCA;
import mca.entity.EntityVillagerMCA;
import mca.entity.interaction.gifts.GiftSaturation;
import mca.enums.EnumDialogueType;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import java.util.UUID;

public class PlayerHistory {
    private int hearts;
    private int interactionFatigue;
    private boolean giftPresent;
    private int greetTimer;
    private int lastSeenDay;
    private EnumDialogueType dialogueType;
    private final GiftSaturation giftSaturation = new GiftSaturation();

    private UUID playerUUID;
    private EntityVillagerMCA villager;

    private PlayerHistory() {
        hearts = 0;
        interactionFatigue = 0;
        giftPresent = false;
        greetTimer = 0;
        lastSeenDay = 0;
        playerUUID = Constants.ZERO_UUID;
        dialogueType = EnumDialogueType.ADULT;
    }

    public int getHearts() {
        return hearts;
    }

    public int getInteractionFatigue() {
        return interactionFatigue;
    }

    public boolean isGiftPresent() {
        return giftPresent;
    }

    public int getGreetTimer() {
        return greetTimer;
    }

    public int getLastSeenDay() {
        return lastSeenDay;
    }

    public void setLastSeenDay(int lastSeenDay) {
        this.lastSeenDay = lastSeenDay;
        villager.updatePlayerHistoryMap(this);
    }

    public EnumDialogueType getDialogueType() {
        return dialogueType;
    }

    public GiftSaturation getGiftSaturation() {
        return giftSaturation;
    }

    public UUID getPlayerUUID() {
        return playerUUID;
    }

    public static PlayerHistory getNew(EntityVillagerMCA villager, UUID uuid) {
        PlayerHistory history = new PlayerHistory();
        history.villager = villager;
        history.playerUUID = uuid;

        if (villager.isChild()) {
            history.setDialogueType(EnumDialogueType.CHILD);
        } else {
            history.setDialogueType(EnumDialogueType.ADULT);
        }
        return history;
    }

    public static PlayerHistory fromNBT(EntityVillagerMCA villager, UUID uuid, NBTTagCompound nbt) {
        PlayerHistory history = new PlayerHistory();
        history.villager = villager;
        history.playerUUID = uuid;

        history.hearts = nbt.getInteger("hearts");
        history.interactionFatigue = nbt.getInteger("interactionFatigue");
        history.giftPresent = nbt.getBoolean("giftPresent");
        history.greetTimer = nbt.getInteger("greetTimer");
        history.lastSeenDay = nbt.getInteger("lastSeenDay");
        history.dialogueType = EnumDialogueType.byValue(nbt.getString("dialogueType"));
        if (nbt.hasKey("giftSaturation", 9)) {
            history.giftSaturation.readFromNbt(nbt.getTagList("giftSaturation", 8));
        }

        return history;
    }

    public NBTTagCompound toNBT() {
        NBTTagCompound nbt = new NBTTagCompound();

        nbt.setInteger("hearts", hearts);
        nbt.setInteger("interactionFatigue", interactionFatigue);
        nbt.setBoolean("giftPresent", giftPresent);
        nbt.setInteger("greetTimer", greetTimer);
        nbt.setInteger("lastSeenDay", lastSeenDay);
        nbt.setString("dialogueType", dialogueType.getId());
        nbt.setTag("giftSaturation", giftSaturation.toNbt());

        return nbt;
    }

    public void setHearts(int value) {
        hearts = value;
        villager.updatePlayerHistoryMap(this);
    }

    public void changeHearts(int value) {
        changeHearts(value, "interaction");
    }

    public void changeHearts(int value, String source) {
        hearts += value;
        villager.updatePlayerHistoryMap(this);
        if (villager.world != null && !villager.world.isRemote) {
            net.minecraft.entity.player.EntityPlayer player = villager.world.getPlayerEntityByUUID(playerUUID);
            if (player != null) {
                mca.advancement.MCACriterionTriggers.triggerHearts(player, hearts, value, source);
            }
        }
    }

    public void changeInteractionFatigue(int value) {
        interactionFatigue += value;
        villager.updatePlayerHistoryMap(this);
    }

    public void update() {
        if (villager.ticksExisted % 6000 == 0) changeInteractionFatigue(-1);
        if (MCA.getConfig().giftDesaturationReset > 0
                && villager.ticksExisted % MCA.getConfig().giftDesaturationReset == 0) {
            giftSaturation.pop();
        }
    }

    public void setDialogueType(EnumDialogueType type) {
        this.dialogueType = type;
        villager.updatePlayerHistoryMap(this);
    }
}
