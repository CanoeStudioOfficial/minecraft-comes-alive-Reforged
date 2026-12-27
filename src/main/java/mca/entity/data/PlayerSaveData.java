package mca.entity.data;

import mca.core.Constants;
import mca.core.MCA;
import mca.enums.EnumGender;
import mca.enums.EnumMarriageState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.storage.WorldSavedData;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

public class PlayerSaveData extends WorldSavedData {
    private static final String PREFIX = "MCA-Player-V1-";

    private UUID spouseUUID = Constants.ZERO_UUID;
    private EnumMarriageState marriageState = EnumMarriageState.NOT_MARRIED;
    private String spouseName = "";
    private boolean babyPresent = false;
    private int lastProcreation = 0;
    private EnumGender gender = EnumGender.MALE;
    private EnumGender genderPreference = EnumGender.UNASSIGNED;
    private String playerName = "";
    private boolean hasChosenDestiny = false;
    private boolean destinyInProgress = false;
    private boolean widowed = false;
    private int lastSeenVillageId = -1;
    private UUID ownerUUID = Constants.ZERO_UUID;
    private final List<MailLetter> inbox = new ArrayList<>();

    public static final class MailLetter {
        private final String title;
        private final List<String> pages;

        public MailLetter(String title, List<String> pages) {
            this.title = title == null ? "" : title;
            this.pages = pages == null ? new ArrayList<>() : new ArrayList<>(pages);
        }

        public String getTitle() {
            return title;
        }

        public List<String> getPages() {
            return pages;
        }
    }

    public UUID getSpouseUUID() {
        return spouseUUID;
    }

    public EnumMarriageState getMarriageState() {
        return marriageState;
    }

    public String getSpouseName() {
        return spouseName;
    }

    public boolean isBabyPresent() {
        return babyPresent;
    }

    public boolean mayProcreateAgain(long worldTime) {
        int intTime = (int) worldTime;
        int delta = intTime - lastProcreation;
        return lastProcreation == 0 || delta < 0 || delta > MCA.getConfig().procreationCooldown;
    }

    public EnumGender getGender() {
        return gender;
    }

    public boolean isHasChosenDestiny() {
        return hasChosenDestiny;
    }

    public boolean isWidowed() {
        return widowed;
    }

    public int getLastSeenVillageId() {
        return lastSeenVillageId;
    }

    public void setLastSeenVillageId(int lastSeenVillageId) {
        if (this.lastSeenVillageId != lastSeenVillageId) {
            this.lastSeenVillageId = lastSeenVillageId;
            markDirty();
        }
    }

    public mca.village.Village getLastSeenVillage(mca.village.VillageManager manager) {
        return manager != null && lastSeenVillageId > 0 ? manager.getVillage(lastSeenVillageId) : null;
    }

    public void updateLastSeenVillage(mca.village.VillageManager manager, EntityPlayer self) {
        if (manager == null || self == null || self.world == null || self.world.isRemote) {
            return;
        }
        mca.village.Village previous = getLastSeenVillage(manager);
        mca.village.Village next = previous;
        if (next == null || !next.isWithinBorder(self.getPosition(), mca.village.Village.BORDER_MARGIN)) {
            next = manager.findNearestVillage(self.getPosition(), mca.village.Village.BORDER_MARGIN);
        }
        int oldId = lastSeenVillageId;
        int newId = next == null ? -1 : next.getId();
        if (oldId != newId) {
            setLastSeenVillageId(newId);
            if (next != null) {
                mca.advancement.MCACriterionTriggers.triggerGenericEvent(self, "enter_village");
            }
            if (mca.core.MCA.getConfig().enterVillageNotification) {
                if (previous != null) {
                    self.sendMessage(new net.minecraft.util.text.TextComponentTranslation("gui.village.left", previous.getName()));
                }
                if (next != null) {
                    self.sendMessage(new net.minecraft.util.text.TextComponentTranslation("gui.village.welcome", next.getName()));
                }
            }
        }
        if (next != null) {
            mca.advancement.MCACriterionTriggers.triggerRank(self,
                    mca.village.VillageTasks.getRank(next, self));
        }
    }

    public boolean isDestinyInProgress() {
        return destinyInProgress;
    }

    public EnumGender getGenderPreference() {
        return genderPreference;
    }

    public String getPlayerName(EntityPlayer player) {
        return playerName.isEmpty() ? player.getName() : playerName;
    }

    public PlayerSaveData(String id) {
        super(id);
    }

    public static PlayerSaveData get(EntityPlayer player) {
        String dataId = PREFIX + player.getUniqueID().toString();
        PlayerSaveData data = (PlayerSaveData) player.world.loadData(PlayerSaveData.class, dataId);

        if (data == null) {
            data = new PlayerSaveData(dataId);
            player.world.setData(dataId, data);
        }
        if (Constants.ZERO_UUID.equals(data.ownerUUID)) {
            data.ownerUUID = player.getUniqueID();
            data.markDirty();
        }

        return data;
    }

    public static PlayerSaveData getExisting(World world, UUID uuid) {
        return (PlayerSaveData) world.loadData(PlayerSaveData.class, PREFIX + uuid.toString());
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        nbt.setUniqueId("spouseUUID", spouseUUID);
        nbt.setInteger("marriageState", marriageState.getId());
        nbt.setString("spouseName", spouseName);
        nbt.setBoolean("babyPresent", babyPresent);
        nbt.setInteger("lastProcreation", lastProcreation);
        nbt.setInteger("gender", gender.getId());
        nbt.setInteger("genderPreference", genderPreference.getId());
        nbt.setString("playerName", playerName);
        nbt.setBoolean("hasChosenDestiny", hasChosenDestiny);
        nbt.setBoolean("destinyInProgress", false);
        nbt.setBoolean("widowed", widowed);
        nbt.setInteger("lastSeenVillageId", lastSeenVillageId);
        nbt.setUniqueId("ownerUUID", ownerUUID);
        NBTTagList inboxTag = new NBTTagList();
        for (MailLetter letter : inbox) {
            NBTTagCompound letterTag = new NBTTagCompound();
            letterTag.setString("title", letter.title);
            NBTTagList pagesTag = new NBTTagList();
            for (String page : letter.pages) {
                pagesTag.appendTag(new NBTTagString(page == null ? "" : page));
            }
            letterTag.setTag("pages", pagesTag);
            inboxTag.appendTag(letterTag);
        }
        nbt.setTag("inbox", inboxTag);
        return nbt;
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        spouseUUID = nbt.hasUniqueId("spouseUUID") ? nbt.getUniqueId("spouseUUID") : Constants.ZERO_UUID;
        marriageState = EnumMarriageState.byId(nbt.getInteger("marriageState"));
        spouseName = nbt.getString("spouseName");
        babyPresent = nbt.getBoolean("babyPresent");
        lastProcreation = nbt.getInteger("lastProcreation");
        gender = EnumGender.byId(nbt.getInteger("gender"));
        genderPreference = EnumGender.byId(nbt.getInteger("genderPreference"));
        playerName = nbt.getString("playerName");
        hasChosenDestiny = nbt.getBoolean("hasChosenDestiny");
        destinyInProgress = false;
        widowed = nbt.getBoolean("widowed");
        lastSeenVillageId = nbt.hasKey("lastSeenVillageId") ? nbt.getInteger("lastSeenVillageId") : -1;
        ownerUUID = nbt.hasUniqueId("ownerUUID") ? nbt.getUniqueId("ownerUUID") : Constants.ZERO_UUID;
        inbox.clear();
        if (nbt.hasKey("inbox", 9)) {
            NBTTagList inboxTag = nbt.getTagList("inbox", 10);
            for (int i = 0; i < inboxTag.tagCount(); i++) {
                NBTTagCompound letterTag = inboxTag.getCompoundTagAt(i);
                List<String> pages = new ArrayList<>();
                if (letterTag.hasKey("pages", 9)) {
                    NBTTagList pagesTag = letterTag.getTagList("pages", 8);
                    for (int j = 0; j < pagesTag.tagCount(); j++) {
                        pages.add(pagesTag.getStringTagAt(j));
                    }
                }
                inbox.add(new MailLetter(letterTag.getString("title"), pages));
            }
        }

        // A relationship without a partner cannot be restored safely. This also
        // repairs saves written by older builds that only stored one side.
        if (Constants.ZERO_UUID.equals(spouseUUID)) {
            marriageState = EnumMarriageState.NOT_MARRIED;
            spouseName = "";
        }
    }

    public void setGender(EnumGender gender) {
        this.gender = gender;
        markDirty();
    }

    public void setHasChosenDestiny(boolean value) {
        this.hasChosenDestiny = value;
        markDirty();
    }

    public void setDestinyInProgress(boolean value) {
        this.destinyInProgress = value;
        markDirty();
    }

    public void setGenderPreference(EnumGender genderPreference) {
        this.genderPreference = genderPreference == null ? EnumGender.UNASSIGNED : genderPreference;
        markDirty();
    }

    public void setPlayerName(String playerName) {
        this.playerName = playerName == null ? "" : playerName.trim();
        markDirty();
    }

    public boolean isMarriedOrEngaged() {
        return isMarried() || isEngaged() || isPromised();
    }

    public boolean isMarried() {
        return marriageState == EnumMarriageState.MARRIED && !Constants.ZERO_UUID.equals(spouseUUID);
    }

    public boolean isEngaged() {
        return marriageState == EnumMarriageState.ENGAGED && !Constants.ZERO_UUID.equals(spouseUUID);
    }

    public boolean isPromised() {
        return marriageState == EnumMarriageState.PROMISED && !Constants.ZERO_UUID.equals(spouseUUID);
    }

    public boolean isMarriedTo(UUID uuid) {
        return isMarried() && spouseUUID.equals(uuid);
    }

    public boolean isEngagedTo(UUID uuid) {
        return isEngaged() && spouseUUID.equals(uuid);
    }

    public boolean isPromisedTo(UUID uuid) {
        return isPromised() && spouseUUID.equals(uuid);
    }

    public void promise(UUID uuid, String name) {
        spouseUUID = uuid;
        marriageState = EnumMarriageState.PROMISED;
        spouseName = name;
        widowed = false;
        markDirty();
    }

    public void engage(UUID uuid, String name) {
        spouseUUID = uuid;
        marriageState = EnumMarriageState.ENGAGED;
        spouseName = name;
        widowed = false;
        markDirty();
    }

    public void marry(UUID uuid, String name) {
        spouseUUID = uuid;
        marriageState = EnumMarriageState.MARRIED;
        spouseName = name;
        widowed = false;
        markDirty();
    }

    public void endMarriage() {
        spouseUUID = Constants.ZERO_UUID;
        spouseName = "";
        marriageState = EnumMarriageState.NOT_MARRIED;
        widowed = false;
        markDirty();
    }

    public void widow() {
        spouseUUID = Constants.ZERO_UUID;
        spouseName = "";
        marriageState = EnumMarriageState.NOT_MARRIED;
        widowed = true;
        markDirty();
    }

    public void setBabyPresent(boolean value) {
        this.babyPresent = value;
        markDirty();
    }

    public void markProcreated(long worldTime) {
        this.lastProcreation = (int) worldTime;
        markDirty();
    }

    public void reset() {
        endMarriage();
        setBabyPresent(false);
        lastProcreation = 0;
        markDirty();
    }

    public void sendMail(MailLetter letter) {
        if (letter != null) {
            inbox.add(letter);
        }
        markDirty();
    }

    public boolean hasMail() {
        return !inbox.isEmpty();
    }

    public net.minecraft.item.ItemStack getMail() {
        if (hasMail()) {
            MailLetter letter = inbox.remove(0);
            net.minecraft.item.ItemStack stack = new net.minecraft.item.ItemStack(mca.core.minecraft.ItemsMCA.LETTER, 1);
            NBTTagCompound tag = new NBTTagCompound();
            NBTTagList pages = new NBTTagList();
            for (String page : letter.pages) {
                pages.appendTag(new NBTTagString(page == null ? "" : page));
            }
            tag.setTag("pages", pages);
            if (!letter.title.isEmpty()) {
                tag.setString("title", letter.title);
            }
            stack.setTagCompound(tag);
            markDirty();
            return stack;
        }
        return null;
    }

    public void sendLetter(String... lines) {
        List<String> pages = new ArrayList<>();
        if (lines != null) {
            for (String line : lines) {
                if (line != null) {
                    pages.add(line);
                }
            }
        }
        sendMail(new MailLetter("", pages));
        EntityPlayer online = findOnlinePlayer();
        if (online != null) {
            showMailNotification(online);
        }
    }

    public void sendLetterOfCondolence(String deadName, String villageName) {
        String sender = playerName == null || playerName.isEmpty() ? "Mayor" : playerName;
        String text = new TextComponentTranslation("mca.letter.condolence", sender,
                deadName == null ? "?" : deadName,
                villageName == null || villageName.isEmpty() ? "?" : villageName).getUnformattedText();
        sendLetter(text);
    }

    private EntityPlayer findOnlinePlayer() {
        if (Constants.ZERO_UUID.equals(ownerUUID)) {
            return null;
        }
        MinecraftServer server = net.minecraftforge.fml.common.FMLCommonHandler.instance().getMinecraftServerInstance();
        return server == null ? null : server.getPlayerList().getPlayerByUUID(ownerUUID);
    }

    public static void showMailNotification(EntityPlayer player) {
        if (player == null) {
            return;
        }
        player.sendMessage(new TextComponentTranslation("server.mail.title"));
        player.sendMessage(new TextComponentTranslation("server.mail.description"));
    }

    public List<Field> getDataFields() {
        return Arrays.stream(this.getClass().getDeclaredFields()).filter(f -> !Modifier.isFinal(f.getModifiers())).collect(Collectors.toList());
    }

    public void dump(EntityPlayer player) {
        for (Field f : getDataFields()) {
            try {
                player.sendMessage(new TextComponentString(f.getName() + " = " + f.get(this).toString()));
            } catch (Exception e) {
                MCA.getLog().error("Error dumping player data!");
                MCA.getLog().error(e);
            }
        }
    }
}
