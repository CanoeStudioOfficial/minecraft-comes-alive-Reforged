package mca.adventurer;

import mca.advancement.MCACriterionTriggers;
import mca.core.MCA;
import mca.core.minecraft.ProfessionsMCA;
import mca.core.minecraft.SoundsMCA;
import mca.entity.EntityBanditMCA;
import mca.entity.EntityVillagerMCA;
import mca.entity.data.PlayerHistory;
import mca.structure.McaBlueprintPlacer;
import mca.structure.McaStructure;
import mca.structure.McaStructureLocations;
import mca.structure.McaStructureRegistry;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

import com.google.common.base.Optional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 冒险者任务与探索目标管理：探索、巡逻、侦察结构、清剿强盗。
 * 任务数据保存在村民 ForgeData 中，随实体持久化。
 */
public final class AdventurerQuestManager {
    private static final String TAG = "mca:adventurerQuest";

    private AdventurerQuestManager() {
    }

    public static boolean isAdventurer(EntityVillagerMCA villager) {
        return villager != null && !villager.isChild() && villager.getProfessionForge() == ProfessionsMCA.adventurer;
    }

    public static boolean assignQuest(EntityVillagerMCA villager, EntityPlayer player, String rawType) {
        if (!isAdventurer(villager) || player == null) {
            return false;
        }
        String normalizedRaw = rawType == null ? "" : rawType.toLowerCase();
        String branch = normalizedRaw.startsWith("story_") ? normalizedRaw.substring(6) : "main";
        String type = normalizeType(rawType);
        int stages = "patrol".equals(type) ? 3 : ("hunt".equals(type) || "story".equals(type)) ? 2 : 1;
        BlockPos target;
        String structureId;
        if ("scout".equals(type) || "story".equals(type)) {
            // 优先选取蓝图记录结构，其次自动扫描附近已加载区块中的天然/残留结构
            McaStructureLocations.Entry entry = mca.structure.McaStructureLocator.findNearby(villager.world,
                    villager.getPosition(), 512.0D);
            if (entry != null) {
                structureId = entry.getStructureId();
                McaStructure structure = McaStructureRegistry.get(structureId);
                target = structure != null ? McaBlueprintPlacer.centerOf(structure, entry.getPos()) : entry.getPos();
            } else {
                target = pickTarget(villager.world, villager, type);
                structureId = randomStructureId();
            }
        } else {
            target = pickTarget(villager.world, villager, type);
            structureId = randomStructureId();
        }
        NBTTagCompound quest = new NBTTagCompound();
        quest.setString("type", type);
        quest.setInteger("progress", 0);
        quest.setInteger("stages", stages);
        quest.setString("owner", player.getUniqueID().toString());
        quest.setInteger("x", target.getX());
        quest.setInteger("y", target.getY());
        quest.setInteger("z", target.getZ());
        quest.setString("structure", structureId);
        quest.setString("branch", branch);
        quest.setString("villager", villager.getUniqueID().toString());
        villager.getEntityData().setTag(TAG, quest);

        updatePlayerLog(player, villager, quest, "active");
        player.sendMessage(new TextComponentTranslation("adventurer.quest.assigned." + type,
                target.getX(), target.getY(), target.getZ()));
        if (villager.getLongTermMemory() != null) {
            villager.getLongTermMemory().remember("adventurer.quest." + player.getUniqueID(), 24_000L * 3L);
        }
        playQuestSound(villager);
        villager.playInteractionAnimation(EntityVillagerMCA.ANIMATION_NOD);
        return true;
    }

    public static boolean reportStatus(EntityVillagerMCA villager, EntityPlayer player) {
        if (player == null) {
            return false;
        }
        NBTTagCompound quest = getQuest(villager);
        if (quest == null) {
            player.sendMessage(new TextComponentTranslation("adventurer.quest.none"));
            return false;
        }
        BlockPos target = getTarget(villager);
        player.sendMessage(new TextComponentTranslation("adventurer.quest.status", quest.getString("type"),
                quest.getInteger("progress"), quest.getInteger("stages"),
                target == null ? 0 : target.getX(), target == null ? 0 : target.getY(), target == null ? 0 : target.getZ()));
        if (quest.hasKey("structure")) {
            player.sendMessage(new TextComponentTranslation("adventurer.quest.structure", quest.getString("structure")));
        }
        return true;
    }

    public static NBTTagCompound getQuest(EntityVillagerMCA villager) {
        if (villager == null || !villager.getEntityData().hasKey(TAG, 10)) {
            return null;
        }
        return villager.getEntityData().getCompoundTag(TAG);
    }

    public static boolean isHunting(EntityVillagerMCA villager) {
        NBTTagCompound quest = getQuest(villager);
        if (quest == null) {
            return false;
        }
        String type = quest.getString("type");
        return "hunt".equals(type) || ("story".equals(type) && quest.getInteger("progress") >= 1);
    }

    public static BlockPos getTarget(EntityVillagerMCA villager) {
        NBTTagCompound quest = getQuest(villager);
        if (quest == null || isHunting(villager)) {
            return null;
        }
        return new BlockPos(quest.getInteger("x"), quest.getInteger("y"), quest.getInteger("z"));
    }

    public static void onArrive(EntityVillagerMCA villager) {
        NBTTagCompound quest = getQuest(villager);
        if (quest != null && !isHunting(villager)) {
            advanceProgress(villager, quest);
        }
    }

    /** 冒险者自身击杀强盗时推进其追捕/剧情任务，形成战斗协同。 */
    public static void onAdventurerKill(EntityVillagerMCA adventurer, EntityBanditMCA bandit) {
        if (adventurer == null || bandit == null || adventurer.world == null || adventurer.world.isRemote) {
            return;
        }
        if (isAdventurer(adventurer) && isHunting(adventurer)) {
            NBTTagCompound quest = getQuest(adventurer);
            if (quest != null) {
                advanceProgress(adventurer, quest);
            }
        }
    }

    /** 玩家击杀远古邪教徒时，推进 cult 分支剧情任务的追捕阶段。 */
    public static void onPlayerKillCultist(EntityPlayer killer) {
        if (killer == null || killer.world == null || killer.world.isRemote) {
            return;
        }
        AxisAlignedBB area = new AxisAlignedBB(killer.posX - 32.0D, killer.posY - 16.0D, killer.posZ - 32.0D,
                killer.posX + 32.0D, killer.posY + 16.0D, killer.posZ + 32.0D);
        for (EntityVillagerMCA villager : killer.world.getEntitiesWithinAABB(EntityVillagerMCA.class, area)) {
            if (!isAdventurer(villager) || !isHunting(villager)) {
                continue;
            }
            NBTTagCompound quest = getQuest(villager);
            if (quest != null && "story".equals(quest.getString("type")) && "cult".equals(quest.getString("branch"))
                    && killer.getUniqueID().toString().equals(quest.getString("owner"))) {
                advanceProgress(villager, quest);
            }
        }
    }

    /** 冒险者击杀远古邪教徒时推进自身 cult 分支剧情。 */
    public static void onAdventurerKillCultist(EntityVillagerMCA adventurer) {
        if (adventurer == null || adventurer.world == null || adventurer.world.isRemote) {
            return;
        }
        if (isAdventurer(adventurer) && isHunting(adventurer)) {
            NBTTagCompound quest = getQuest(adventurer);
            if (quest != null && "story".equals(quest.getString("type"))
                    && "cult".equals(quest.getString("branch"))) {
                advanceProgress(adventurer, quest);
            }
        }
    }

    public static void onPlayerKill(EntityPlayer killer, EntityBanditMCA bandit) {
        if (killer == null || killer.world == null || killer.world.isRemote || bandit == null) {
            return;
        }
        AxisAlignedBB area = new AxisAlignedBB(bandit.posX - 32.0D, bandit.posY - 16.0D, bandit.posZ - 32.0D,
                bandit.posX + 32.0D, bandit.posY + 16.0D, bandit.posZ + 32.0D);
        List<EntityVillagerMCA> villagers = killer.world.getEntitiesWithinAABB(EntityVillagerMCA.class, area);
        for (EntityVillagerMCA villager : villagers) {
            if (isAdventurer(villager)) {
                NBTTagCompound quest = getQuest(villager);
                if (quest != null && isHunting(villager)
                        && killer.getUniqueID().toString().equals(quest.getString("owner"))) {
                    advanceProgress(villager, quest);
                }
            }
        }
    }

    private static void advanceProgress(EntityVillagerMCA villager, NBTTagCompound quest) {
        int progress = quest.getInteger("progress") + 1;
        int stages = Math.max(1, quest.getInteger("stages"));
        if (progress >= stages) {
            completeQuest(villager);
            return;
        }
        quest.setInteger("progress", progress);
        String type = quest.getString("type");
        if ("story".equals(type)) {
            // 剧情任务第二阶段转为追捕强盗，清空坐标由探索 AI 追踪附近强盗
            if (progress == 1) {
                quest.setInteger("x", 0);
                quest.setInteger("y", 0);
                quest.setInteger("z", 0);
            }
        } else if (!"hunt".equals(type)) {
            BlockPos next = pickTarget(villager.world, villager, type);
            quest.setInteger("x", next.getX());
            quest.setInteger("y", next.getY());
            quest.setInteger("z", next.getZ());
        }
        villager.getEntityData().setTag(TAG, quest);
        EntityPlayer owner = findOwner(villager, quest);
        if (owner != null) {
            updatePlayerLog(owner, villager, quest, "active");
            owner.sendMessage(new TextComponentTranslation("adventurer.quest.progress", progress, stages));
        }
    }

    private static void completeQuest(EntityVillagerMCA villager) {
        NBTTagCompound quest = getQuest(villager);
        villager.getEntityData().removeTag(TAG);
        EntityPlayer owner = findOwner(villager, quest);
        if (quest == null) {
            return;
        }
        if (owner == null) {
            return;
        }
        String type = quest.getString("type");
        String branch = quest.getString("branch");
        if (branch.isEmpty()) {
            branch = "main";
        }
        int chain = incrementChain(owner);
        int baseReward = 4 + ThreadLocalRandom.current().nextInt(5);
        int reward = baseReward + Math.min(8, chain) + ("story".equals(type) ? 6 : 0)
                + ("cult".equals(branch) ? 4 : "ruins".equals(branch) ? 2 : 0);
        owner.inventory.addItemStackToInventory(new ItemStack(Items.EMERALD, reward));
        if (!owner.inventory.addItemStackToInventory(new ItemStack(Items.COMPASS))) {
            owner.entityDropItem(new ItemStack(Items.COMPASS), 0.5F);
        }
        if (chain == 1 || ThreadLocalRandom.current().nextInt(4) == 0) {
            ItemStack journal = new ItemStack(mca.core.minecraft.ItemsMCA.ADVENTURER_JOURNAL, 1);
            if (!owner.inventory.addItemStackToInventory(journal)) {
                owner.entityDropItem(journal, 0.5F);
            }
        }
        PlayerHistory history = villager.getPlayerHistoryFor(owner.getUniqueID());
        history.changeHearts("story".equals(type) ? 12 : 8, "adventurer_quest");
        villager.modifyMoodValue("story".equals(type) ? 15 : 10);
        if ("story".equals(type) && !"main".equals(branch)) {
            String branchKey = "adventurer.quest.completed." + branch;
            String localized = MCA.getLocalizer().localize(branchKey);
            villager.say(Optional.of(owner), localized == null || branchKey.equals(localized)
                    ? "adventurer.quest.completed" : branchKey);
        } else {
            villager.say(Optional.of(owner), "adventurer.quest.completed");
        }
        owner.sendMessage(new TextComponentTranslation("adventurer.quest.reward", reward));
        updatePlayerLog(owner, villager, quest, "completed");
        playQuestSound(villager);
        villager.playInteractionAnimation(EntityVillagerMCA.ANIMATION_CHEER);
        MCACriterionTriggers.triggerGenericEvent(owner, "adventurer");
        if ("story".equals(type)) {
            MCACriterionTriggers.triggerGenericEvent(owner, "adventurer_story");
            if (!"main".equals(branch)) {
                MCACriterionTriggers.triggerGenericEvent(owner, "adventurer_story_" + branch);
            }
        }
        MCA.getLog().debug("Adventurer quest completed by {} for {}", villager.getName(), owner.getName());
    }

    private static void playQuestSound(EntityVillagerMCA villager) {
        if (villager.world != null && SoundsMCA.adventurer_quest != null) {
            villager.world.playSound(null, villager.posX, villager.posY, villager.posZ,
                    SoundsMCA.adventurer_quest, SoundCategory.NEUTRAL, 1.0F, 1.0F);
        }
    }

    /** 玩家任务日志（用于冒险者任务书 GUI 与任务链奖励）。 */
    public static NBTTagList getPlayerLog(EntityPlayer player) {
        if (player == null) {
            return new NBTTagList();
        }
        NBTTagCompound persisted = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        return persisted.getTagList("mca:adventurerLog", 10);
    }

    public static int getChain(EntityPlayer player) {
        if (player == null) {
            return 0;
        }
        return player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG).getInteger("mca:adventurerChain");
    }

    private static int incrementChain(EntityPlayer player) {
        NBTTagCompound persisted = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        int chain = persisted.getInteger("mca:adventurerChain") + 1;
        persisted.setInteger("mca:adventurerChain", chain);
        player.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
        return chain;
    }

    private static void updatePlayerLog(EntityPlayer player, EntityVillagerMCA villager, NBTTagCompound quest, String state) {
        if (player == null || quest == null) {
            return;
        }
        NBTTagCompound persisted = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        NBTTagList list = persisted.getTagList("mca:adventurerLog", 10);
        String villagerId = villager == null ? "" : villager.getUniqueID().toString();
        NBTTagCompound entry = null;
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound tag = list.getCompoundTagAt(i);
            if (villagerId.equals(tag.getString("villager"))) {
                entry = tag;
                break;
            }
        }
        if (entry == null) {
            entry = new NBTTagCompound();
            list.appendTag(entry);
        }
        entry.setString("villager", villagerId);
        entry.setString("owner", quest.getString("owner"));
        entry.setString("type", quest.getString("type"));
        entry.setString("branch", quest.getString("branch"));
        entry.setString("structure", quest.getString("structure"));
        entry.setInteger("progress", quest.getInteger("progress"));
        entry.setInteger("stages", Math.max(1, quest.getInteger("stages")));
        entry.setInteger("x", quest.getInteger("x"));
        entry.setInteger("y", quest.getInteger("y"));
        entry.setInteger("z", quest.getInteger("z"));
        entry.setString("state", state);
        persisted.setTag("mca:adventurerLog", list);
        player.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
    }

    private static EntityPlayer findOwner(EntityVillagerMCA villager, NBTTagCompound quest) {
        if (villager.world == null || quest == null || !quest.hasKey("owner")) {
            return null;
        }
        try {
            UUID uuid = UUID.fromString(quest.getString("owner"));
            EntityPlayer player = villager.world.getPlayerEntityByUUID(uuid);
            return player != null && player.isEntityAlive() ? player : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static BlockPos pickTarget(World world, EntityVillagerMCA villager, String type) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        double distance = "scout".equals(type) ? 96.0D + random.nextDouble() * 64.0D : 48.0D + random.nextDouble() * 64.0D;
        double angle = random.nextDouble() * Math.PI * 2.0D;
        int x = (int) Math.round(villager.posX + Math.cos(angle) * distance);
        int z = (int) Math.round(villager.posZ + Math.sin(angle) * distance);
        int y = Math.max(1, world.getHeight(x, z));
        return new BlockPos(x, y, z);
    }

    private static String normalizeType(String rawType) {
        if (rawType == null || rawType.isEmpty()) {
            return "explore";
        }
        String normalized = rawType == null ? "" : rawType.toLowerCase();
        if (normalized.startsWith("story")) {
            return "story";
        }
        switch (normalized) {
            case "patrol":
            case "hunt":
            case "scout":
                return normalized;
            default:
                return "explore";
        }
    }

    private static String randomStructureId() {
        List<McaStructure> all = new ArrayList<>(McaStructureRegistry.all());
        if (all.isEmpty()) {
            return "village";
        }
        return all.get(ThreadLocalRandom.current().nextInt(all.size())).getId();
    }
}
