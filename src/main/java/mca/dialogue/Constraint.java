package mca.dialogue;

import mca.core.Constants;
import mca.core.MCA;
import mca.core.minecraft.ProfessionsMCA;
import mca.entity.EntityVillagerMCA;
import mca.entity.data.FamilyTree;
import mca.entity.data.FamilyTreeNode;
import mca.entity.data.ParentData;
import mca.enums.EnumAgeState;
import mca.enums.EnumChore;
import mca.enums.EnumMoveState;
import mca.village.Rank;
import mca.village.Village;
import mca.village.VillageManager;
import mca.village.VillageTasks;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 高版本风格对话约束枚举，移植自高版本 Constraint。
 * 用于判断某个回答是否对当前村民和玩家可见。
 */
public enum Constraint {
    FAMILY("family", (villager, player) -> IS_MARRIED(villager, player) || IS_RELATIVE(villager, player)),
    NOT_FAMILY("!family", (villager, player) -> !FAMILY.test(villager, player)),

    RELATIVE("relative", (villager, player) -> IS_RELATIVE(villager, player)),
    NOT_RELATIVE("!relative", (villager, player) -> !IS_RELATIVE(villager, player)),

    BABY("baby", (villager, player) -> villager.getCurrentAgeStateForMCA() == EnumAgeState.BABY),
    NOT_BABY("!baby", (villager, player) -> villager.getCurrentAgeStateForMCA() != EnumAgeState.BABY),

    TODDLER("toddler", (villager, player) -> villager.getCurrentAgeStateForMCA() == EnumAgeState.TODDLER),
    NOT_TODDLER("!toddler", (villager, player) -> villager.getCurrentAgeStateForMCA() != EnumAgeState.TODDLER),

    TEEN("teen", (villager, player) -> villager.getCurrentAgeStateForMCA() == EnumAgeState.TEEN),
    NOT_TEEN("!teen", (villager, player) -> villager.getCurrentAgeStateForMCA() != EnumAgeState.TEEN),

    ADULT("adult", (villager, player) -> villager.getCurrentAgeStateForMCA() == EnumAgeState.ADULT),
    NOT_ADULT("!adult", (villager, player) -> villager.getCurrentAgeStateForMCA() != EnumAgeState.ADULT),

    SPOUSE("spouse", (villager, player) -> IS_MARRIED(villager, player)),
    NOT_SPOUSE("!spouse", (villager, player) -> !IS_MARRIED(villager, player)),

    ENGAGED("engaged", (villager, player) -> IS_ENGAGED(villager, player)),
    NOT_ENGAGED("!engaged", (villager, player) -> !IS_ENGAGED(villager, player)),

    PROMISED("promised", (villager, player) -> IS_PROMISED(villager, player)),
    NOT_PROMISED("!promised", (villager, player) -> !IS_PROMISED(villager, player)),

    KIDS("kids", (villager, player) -> isVillagerParentOfPlayer(villager, player)),
    NOT_KIDS("!kids", (villager, player) -> !isVillagerParentOfPlayer(villager, player)),

    PARENT("parent", (villager, player) -> isPlayerParentOfVillager(villager, player)),
    NOT_PARENT("!parent", (villager, player) -> !isPlayerParentOfVillager(villager, player)),

    CLERIC("cleric", (villager, player) -> professionPath(villager).equals("cleric") || professionPath(villager).equals("priest")),
    NOT_CLERIC("!cleric", (villager, player) -> !CLERIC.test(villager, player)),

    ADVENTURER("adventurer", (villager, player) -> professionPath(villager).equals("adventurer")),
    NOT_ADVENTURER("!adventurer", (villager, player) -> !ADVENTURER.test(villager, player)),

    MERCENARY("mercenary", (villager, player) -> professionPath(villager).equals("mercenary")),
    NOT_MERCENARY("!mercenary", (villager, player) -> !MERCENARY.test(villager, player)),

    OUTLAWED("outlawed", (villager, player) -> professionPath(villager).equals("outlaw")
            || villager.getProfessionForge() == ProfessionsMCA.bandit),
    NOT_OUTLAWED("!outlawed", (villager, player) -> !OUTLAWED.test(villager, player)),

    TRADER("trader", (villager, player) -> MCA.getConfig().allowTrading && !villager.isChild()
            && !villager.get(EntityVillagerMCA.IS_INFECTED)),
    NOT_TRADER("!trader", (villager, player) -> !TRADER.test(villager, player)),

    PEASANT("peasant", (villager, player) -> isRankAtLeast(villager, player, Rank.PEASANT)),
    NOT_PEASANT("!peasant", (villager, player) -> !isRankAtLeast(villager, player, Rank.PEASANT)),

    NOBLE("noble", (villager, player) -> isRankAtLeast(villager, player, Rank.NOBLE)),
    NOT_NOBLE("!noble", (villager, player) -> !isRankAtLeast(villager, player, Rank.NOBLE)),

    MAYOR("mayor", (villager, player) -> isRankAtLeast(villager, player, Rank.MAYOR)),
    NOT_MAYOR("!mayor", (villager, player) -> !isRankAtLeast(villager, player, Rank.MAYOR)),

    MONARCH("monarch", (villager, player) -> isRankAtLeast(villager, player, Rank.MONARCH)),
    NOT_MONARCH("!monarch", (villager, player) -> !isRankAtLeast(villager, player, Rank.MONARCH)),

    ORPHAN("orphan", (villager, player) -> isOrphan(villager)),
    NOT_ORPHAN("!orphan", (villager, player) -> !isOrphan(villager)),

    FOLLOWING("following", (villager, player) -> EnumMoveState.byId(villager.get(EntityVillagerMCA.MOVE_STATE)) == EnumMoveState.FOLLOW),
    NOT_FOLLOWING("!following", (villager, player) -> !FOLLOWING.test(villager, player)),

    STAYING("staying", (villager, player) -> EnumMoveState.byId(villager.get(EntityVillagerMCA.MOVE_STATE)) == EnumMoveState.STAY),
    NOT_STAYING("!staying", (villager, player) -> !STAYING.test(villager, player)),

    VILLAGE_HAS_SPACE("village_has_space", (villager, player) -> villageHasSpace(villager, player)),
    NOT_VILLAGE_HAS_SPACE("!village_has_space", (villager, player) -> !villageHasSpace(villager, player)),

    HAS_VILLAGE("has_village", (villager, player) -> getVillage(villager) != null),
    NOT_HAS_VILLAGE("!has_village", (villager, player) -> getVillage(villager) == null),

    HIT_BY("hit_by", (villager, player) -> villager.isHitBy(player)),
    NOT_HIT_BY("!hit_by", (villager, player) -> !villager.isHitBy(player)),

    RIDING("riding", (villager, player) -> villager.getRidingEntity() != null),
    NOT_RIDING("!riding", (villager, player) -> villager.getRidingEntity() == null),

    INVALID("<invalid>", (villager, player) -> false);

    public static final Map<String, Constraint> REGISTRY = new HashMap<>();

    static {
        for (Constraint constraint : values()) {
            if (constraint != INVALID) {
                REGISTRY.put(constraint.id, constraint);
            }
        }
    }

    private final String id;
    private final Check check;

    Constraint(String id, Check check) {
        this.id = id;
        this.check = check;
    }

    public String getId() {
        return id;
    }

    public boolean test(EntityVillagerMCA villager, EntityPlayer player) {
        if (villager == null) {
            return false;
        }
        try {
            return check.test(villager, player);
        } catch (RuntimeException e) {
            return false;
        }
    }

    public static Set<Constraint> allMatching(EntityVillagerMCA villager, EntityPlayer player) {
        Set<Constraint> result = EnumSet.noneOf(Constraint.class);
        for (Constraint constraint : values()) {
            if (constraint != INVALID && constraint.test(villager, player)) {
                result.add(constraint);
            }
        }
        return result;
    }

    public static List<Constraint> fromStringList(String constraints) {
        List<Constraint> parsed = new ArrayList<>();
        if (constraints == null || constraints.trim().isEmpty()) {
            return parsed;
        }
        for (String raw : constraints.split(",")) {
            String normalized = raw.trim();
            if (normalized.isEmpty()) {
                continue;
            }
            Constraint constraint = REGISTRY.get(normalized);
            if (constraint == null) {
                MCA.getLog().warn("Unknown dialogue constraint '{}'", normalized);
                parsed.add(INVALID);
            } else {
                parsed.add(constraint);
            }
        }
        return parsed;
    }

    private static boolean IS_MARRIED(EntityVillagerMCA villager, EntityPlayer player) {
        return player != null && villager.isMarriedTo(player.getUniqueID());
    }

    private static boolean IS_ENGAGED(EntityVillagerMCA villager, EntityPlayer player) {
        return player != null && villager.isEngagedTo(player.getUniqueID());
    }

    private static boolean IS_PROMISED(EntityVillagerMCA villager, EntityPlayer player) {
        return player != null && villager.isPromisedTo(player.getUniqueID());
    }

    private static boolean IS_RELATIVE(EntityVillagerMCA villager, EntityPlayer player) {
        return player != null && isRelative(villager, player);
    }

    private static boolean isRelative(EntityVillagerMCA villager, EntityPlayer player) {
        UUID playerId = player.getUniqueID();
        UUID villagerId = villager.getUniqueID();

        ParentData parents = ParentData.fromNBT(villager.get(EntityVillagerMCA.PARENTS));
        if (playerId.equals(parents.getParent1UUID()) || playerId.equals(parents.getParent2UUID())) {
            return true;
        }
        if (villager.getWorld() == null) {
            return false;
        }
        FamilyTree tree = FamilyTree.get(villager.getWorld());
        FamilyTreeNode villagerNode = tree.get(villagerId);
        FamilyTreeNode playerNode = tree.get(playerId);
        if (villagerNode == null) {
            villagerNode = tree.getOrCreate(villager);
        }
        if (villagerNode == null) {
            return false;
        }
        if (playerId.equals(villagerNode.getFather()) || playerId.equals(villagerNode.getMother())) {
            return true;
        }
        if (villagerNode.getChildren().contains(playerId)) {
            return true;
        }
        if (playerNode != null) {
            if (villagerId.equals(playerNode.getFather()) || villagerId.equals(playerNode.getMother())) {
                return true;
            }
            if (playerNode.getChildren().contains(villagerId)) {
                return true;
            }
            for (UUID sibling : playerNode.getChildren()) {
                if (villagerNode.getChildren().contains(sibling)) {
                    return true;
                }
            }
            if (sameParent(villagerNode, playerNode)) {
                return true;
            }
        }
        return false;
    }

    private static boolean sameParent(FamilyTreeNode a, FamilyTreeNode b) {
        for (UUID parentA : new UUID[]{a.getFather(), a.getMother()}) {
            if (!FamilyTreeNode.isValid(parentA)) {
                continue;
            }
            if (parentA.equals(b.getFather()) || parentA.equals(b.getMother())) {
                return true;
            }
        }
        return false;
    }

    private static boolean isPlayerParentOfVillager(EntityVillagerMCA villager, EntityPlayer player) {
        if (player == null) {
            return false;
        }
        if (villager.playerIsParent(player)) {
            return true;
        }
        if (villager.getWorld() == null) {
            return false;
        }
        FamilyTree tree = FamilyTree.get(villager.getWorld());
        FamilyTreeNode node = tree.getOrCreate(villager);
        UUID playerId = player.getUniqueID();
        if (playerId.equals(node.getFather()) || playerId.equals(node.getMother())) {
            return true;
        }
        FamilyTreeNode playerNode = tree.get(playerId);
        return playerNode != null && playerNode.getChildren().contains(villager.getUniqueID());
    }

    private static boolean isVillagerParentOfPlayer(EntityVillagerMCA villager, EntityPlayer player) {
        if (player == null || villager.getWorld() == null) {
            return false;
        }
        FamilyTree tree = FamilyTree.get(villager.getWorld());
        FamilyTreeNode playerNode = tree.get(player.getUniqueID());
        if (playerNode != null) {
            if (villager.getUniqueID().equals(playerNode.getFather()) || villager.getUniqueID().equals(playerNode.getMother())) {
                return true;
            }
        }
        FamilyTreeNode villagerNode = tree.getOrCreate(villager);
        return villagerNode.getChildren().contains(player.getUniqueID());
    }

    private static boolean isOrphan(EntityVillagerMCA villager) {
        if (villager.getWorld() == null) {
            return false;
        }
        FamilyTree tree = FamilyTree.get(villager.getWorld());
        FamilyTreeNode node = tree.getOrCreate(villager);
        return tree.isOrphan(node);
    }

    private static String professionPath(EntityVillagerMCA villager) {
        if (villager.getProfessionForge() == null) {
            return "";
        }
        if (villager.getProfessionForge() == ProfessionsMCA.guard) {
            return mca.core.minecraft.ProfessionsMCA.isGuardArcherCareer(villager.getVanillaCareer()) ? "archer" : "guard";
        }
        if (villager.getProfessionForge().getRegistryName() == null) {
            return "";
        }
        return villager.getProfessionForge().getRegistryName().getPath().toLowerCase(Locale.ENGLISH);
    }

    private static Village getVillage(EntityVillagerMCA villager) {
        if (villager.getWorld() == null) {
            return null;
        }
        int villageId = villager.getVillageId();
        if (villageId == 0) {
            return null;
        }
        return VillageManager.get(villager.getWorld()).getVillage(villageId);
    }

    private static boolean isRankAtLeast(EntityVillagerMCA villager, EntityPlayer player, Rank rank) {
        if (player == null) {
            return false;
        }
        Village village = getVillage(villager);
        return village != null && VillageTasks.getRank(village, player).isAtLeast(rank);
    }

    private static boolean villageHasSpace(EntityVillagerMCA villager, EntityPlayer player) {
        Village village = getVillage(villager);
        if (village == null && player != null && villager.getWorld() != null) {
            village = mca.entity.data.PlayerSaveData.get(player).getLastSeenVillage(VillageManager.get(villager.getWorld()));
        }
        if (village == null) {
            return false;
        }
        return village.getPopulation() < Math.max(1, village.getBeds());
    }

    private interface Check {
        boolean test(EntityVillagerMCA villager, EntityPlayer player);
    }
}
