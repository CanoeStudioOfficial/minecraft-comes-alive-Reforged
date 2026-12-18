package mca.entity.data;

import mca.core.Constants;
import mca.entity.EntityVillagerMCA;
import mca.entity.ai.relationship.RelationshipState;
import mca.enums.EnumGender;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraft.world.storage.WorldSavedData;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Persistent family tree stored in world saved data.
 */
public class FamilyTree extends WorldSavedData {
    public static final String DATA_NAME = "MCA-FamilyTree-V1";

    private final Map<UUID, FamilyTreeNode> entries = new LinkedHashMap<>();

    public FamilyTree(String name) {
        super(name);
    }

    public static FamilyTree get(World world) {
        if (world == null) {
            return new FamilyTree(DATA_NAME);
        }
        FamilyTree data = (FamilyTree) world.loadData(FamilyTree.class, DATA_NAME);
        if (data == null) {
            data = new FamilyTree(DATA_NAME);
            world.setData(DATA_NAME, data);
        }
        return data;
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        entries.clear();
        for (String key : nbt.getKeySet()) {
            if (!nbt.hasKey(key, 10)) {
                continue;
            }
            NBTTagCompound nodeTag = nbt.getCompoundTag(key);
            if (nodeTag.hasUniqueId("id")) {
                FamilyTreeNode node = FamilyTreeNode.fromNbt(nodeTag);
                entries.put(node.id(), node);
            }
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        for (Map.Entry<UUID, FamilyTreeNode> entry : entries.entrySet()) {
            nbt.setTag(entry.getKey().toString(), entry.getValue().writeToNbt());
        }
        return nbt;
    }

    @Nullable
    public FamilyTreeNode get(@Nullable UUID id) {
        return id == null ? null : entries.get(id);
    }

    public FamilyTreeNode getOrCreate(Entity entity) {
        if (entity instanceof EntityVillagerMCA) {
            EntityVillagerMCA villager = (EntityVillagerMCA) entity;
            return getOrCreate(entity.getUniqueID(), villager.get(EntityVillagerMCA.VILLAGER_NAME),
                    EnumGender.byId(villager.get(EntityVillagerMCA.GENDER)), false);
        }
        return getOrCreate(entity.getUniqueID(), entity.getName(), EnumGender.UNASSIGNED, entity instanceof EntityPlayer);
    }

    public FamilyTreeNode getOrCreate(UUID id, String name, EnumGender gender, boolean isPlayer) {
        FamilyTreeNode node = entries.get(id);
        if (node == null) {
            node = new FamilyTreeNode(id, name, isPlayer, gender, Constants.ZERO_UUID, Constants.ZERO_UUID);
            entries.put(id, node);
            markDirty();
        } else {
            if (name != null && !name.isEmpty() && (node.getName() == null || node.getName().isEmpty())) {
                node.setName(name);
                markDirty();
            }
            if (gender != null && gender != EnumGender.UNASSIGNED && node.getGender() == EnumGender.UNASSIGNED) {
                node.setGender(gender);
                markDirty();
            }
        }
        return node;
    }

    public void remove(UUID id) {
        if (id != null && entries.remove(id) != null) {
            markDirty();
        }
    }

    public void onResurrection(UUID id) {
        FamilyTreeNode node = entries.get(id);
        if (node == null) {
            return;
        }
        node.setDeceased(false);
        for (FamilyTreeNode candidate : entries.values()) {
            if (id.equals(candidate.getFather()) || id.equals(candidate.getMother())) {
                node.addChild(candidate.id());
            }
        }
        markDirty();
    }

    public void markDeceased(EntityVillagerMCA dead) {
        if (dead == null || dead.world == null || dead.world.isRemote) {
            return;
        }
        FamilyTreeNode deadNode = getOrCreate(dead);
        deadNode.setDeceased(true);
        UUID spouseUUID = dead.get(EntityVillagerMCA.SPOUSE_UUID).or(Constants.ZERO_UUID);
        if (FamilyTreeNode.isValid(spouseUUID)) {
            boolean isPlayer = dead.world.getPlayerEntityByUUID(spouseUUID) != null
                    || PlayerSaveData.getExisting(dead.world, spouseUUID) != null;
            FamilyTreeNode spouseNode = getOrCreate(spouseUUID,
                    dead.get(EntityVillagerMCA.SPOUSE_NAME), resolveGender(dead.world, spouseUUID), isPlayer);
            deadNode.setRelationshipState(RelationshipState.WIDOW);
            deadNode.setPartner(Constants.ZERO_UUID);
            spouseNode.setRelationshipState(RelationshipState.WIDOW);
            spouseNode.setPartner(Constants.ZERO_UUID);
        }
        markDirty();
    }

    public void clearPartnership(UUID villagerId, @Nullable UUID formerPartner) {
        FamilyTreeNode node = get(villagerId);
        FamilyTreeNode partner = get(formerPartner);
        if (node != null) {
            node.setRelationshipState(RelationshipState.SINGLE);
            node.setPartner(Constants.ZERO_UUID);
        }
        if (partner != null) {
            partner.setRelationshipState(RelationshipState.SINGLE);
            partner.setPartner(Constants.ZERO_UUID);
        }
        markDirty();
    }

    public boolean isOrphan(FamilyTreeNode node) {
        boolean hasParent = false;
        for (UUID parentId : new UUID[]{node.getFather(), node.getMother()}) {
            if (!FamilyTreeNode.isValid(parentId)) {
                continue;
            }
            hasParent = true;
            FamilyTreeNode parent = entries.get(parentId);
            if (parent != null && !parent.isDeceased()) {
                return false;
            }
        }
        return hasParent;
    }

    public List<FamilyTreeNode> getAllWithNameContaining(String name, int limit) {
        List<FamilyTreeNode> result = new ArrayList<>();
        if (name == null || limit <= 0) {
            return result;
        }
        String query = name.trim().toLowerCase();
        if (query.isEmpty()) {
            return result;
        }
        for (FamilyTreeNode node : entries.values()) {
            if (node.getName().toLowerCase().contains(query)) {
                result.add(node);
                if (result.size() >= limit) {
                    break;
                }
            }
        }
        return result;
    }

    private EnumGender resolveGender(World world, UUID uuid) {
        if (world != null) {
            for (Entity entity : world.loadedEntityList) {
                if (entity.getUniqueID().equals(uuid) && entity instanceof EntityVillagerMCA) {
                    return EnumGender.byId(((EntityVillagerMCA) entity).get(EntityVillagerMCA.GENDER));
                }
            }
        }
        FamilyTreeNode existing = entries.get(uuid);
        return existing == null ? EnumGender.UNASSIGNED : existing.getGender();
    }

    public FamilyTreeNode linkPartner(World world, FamilyTreeNode node, UUID partnerId, String partnerName,
                                      RelationshipState state) {
        if (!FamilyTreeNode.isValid(partnerId) || partnerId.equals(node.id())) {
            return null;
        }
        boolean isPlayer = world != null && (world.getPlayerEntityByUUID(partnerId) != null
                || PlayerSaveData.getExisting(world, partnerId) != null);
        FamilyTreeNode partner = getOrCreate(partnerId, partnerName, resolveGender(world, partnerId), isPlayer);
        node.setRelationshipState(state);
        node.setPartner(partner.id());
        partner.setRelationshipState(state == RelationshipState.MARRIED_TO_PLAYER
                ? RelationshipState.MARRIED_TO_VILLAGER
                : state == RelationshipState.MARRIED_TO_VILLAGER ? RelationshipState.MARRIED_TO_PLAYER : state);
        partner.setPartner(node.id());
        markDirty();
        return partner;
    }

    public void linkParent(World world, FamilyTreeNode child, UUID parentId, String parentName) {
        if (!FamilyTreeNode.isValid(parentId) || parentId.equals(child.id())) {
            return;
        }
        EnumGender gender = resolveGender(world, parentId);
        boolean isPlayer = world != null && (world.getPlayerEntityByUUID(parentId) != null
                || PlayerSaveData.getExisting(world, parentId) != null);
        FamilyTreeNode parent = getOrCreate(parentId, parentName, gender, isPlayer);
        if (parent.getGender() != EnumGender.UNASSIGNED && gender == EnumGender.UNASSIGNED) {
            gender = parent.getGender();
        }
        parent.addChild(child.id());
        if (gender == EnumGender.FEMALE && !FamilyTreeNode.isValid(child.getMother())) {
            child.setMother(parent.id());
        } else if (gender == EnumGender.MALE && !FamilyTreeNode.isValid(child.getFather())) {
            child.setFather(parent.id());
        } else if (!FamilyTreeNode.isValid(child.getFather())) {
            child.setFather(parent.id());
        } else if (!FamilyTreeNode.isValid(child.getMother())) {
            child.setMother(parent.id());
        }
        markDirty();
    }

    public List<NBTTagCompound> getFamilyForPlayer(World world, EntityPlayer player) {
        List<NBTTagCompound> result = new ArrayList<>();
        if (world == null || player == null) {
            return result;
        }
        getOrCreate(player.getUniqueID(), player.getName(), EnumGender.UNASSIGNED, true);
        for (Entity entity : world.loadedEntityList) {
            if (entity instanceof EntityVillagerMCA) {
                registerLoadedVillager((EntityVillagerMCA) entity);
            }
        }
        FamilyTreeNode self = get(player.getUniqueID());
        if (self == null) {
            return result;
        }
        Map<UUID, String> relatives = new LinkedHashMap<>();
        relatives.put(self.id(), "gui.family_tree.relation.self");

        UUID activePartner = self.getActivePartner();
        if (FamilyTreeNode.isValid(activePartner) && entries.containsKey(activePartner)) {
            relatives.put(activePartner, "gui.family_tree.relation.partner");
        } else if (self.getRelationshipState() == RelationshipState.WIDOW
                && FamilyTreeNode.isValid(self.getPartner()) && entries.containsKey(self.getPartner())) {
            relatives.put(self.getPartner(), "gui.family_tree.relation.partner");
        }

        for (UUID parentId : new UUID[]{self.getFather(), self.getMother()}) {
            FamilyTreeNode parent = entries.get(parentId);
            if (parent == null) {
                continue;
            }
            relatives.put(parent.id(), "gui.family_tree.relation.parent");
            for (UUID grandId : new UUID[]{parent.getFather(), parent.getMother()}) {
                FamilyTreeNode grand = entries.get(grandId);
                if (grand != null) {
                    relatives.put(grand.id(), "gui.family_tree.relation.grandparent");
                }
            }
            for (UUID siblingId : parent.getChildren()) {
                FamilyTreeNode sibling = entries.get(siblingId);
                if (sibling != null && !sibling.id().equals(self.id())) {
                    relatives.put(sibling.id(), "gui.family_tree.relation.sibling");
                }
            }
        }
        for (UUID childId : self.getChildren()) {
            FamilyTreeNode child = entries.get(childId);
            if (child == null) {
                continue;
            }
            relatives.put(child.id(), "gui.family_tree.relation.child");
            for (UUID grandChildId : child.getChildren()) {
                FamilyTreeNode grandChild = entries.get(grandChildId);
                if (grandChild != null) {
                    relatives.put(grandChild.id(), "gui.family_tree.relation.grandchild");
                }
            }
        }

        for (Map.Entry<UUID, String> entry : relatives.entrySet()) {
            FamilyTreeNode node = entries.get(entry.getKey());
            if (node == null) {
                continue;
            }
            NBTTagCompound tag = new NBTTagCompound();
            tag.setUniqueId("uuid", node.id());
            tag.setString("name", node.getName());
            UUID partner = node.getActivePartner();
            tag.setUniqueId("spouseUUID", FamilyTreeNode.isValid(partner) ? partner : Constants.ZERO_UUID);
            tag.setInteger("gender", node.getGender().getId());
            tag.setBoolean("isPlayer", node.isPlayer());
            tag.setBoolean("isDeceased", node.isDeceased());
            tag.setInteger("relationshipState", node.getRelationshipState().ordinal());
            tag.setString("relationKey", entry.getValue());
            result.add(tag);
            if (result.size() >= 64) {
                break;
            }
        }
        return result;
    }

    public void registerLoadedVillager(EntityVillagerMCA villager) {
        if (villager == null) {
            return;
        }
        FamilyTreeNode node = getOrCreate(villager);
        if (villager.isWidowed()) {
            node.setRelationshipState(RelationshipState.WIDOW);
        } else {
            RelationshipState state = villager.getRelationshipState();
            if (state != RelationshipState.SINGLE) {
                UUID spouseUUID = villager.get(EntityVillagerMCA.SPOUSE_UUID).or(Constants.ZERO_UUID);
                if (FamilyTreeNode.isValid(spouseUUID)) {
                    linkPartner(villager.world, node, spouseUUID,
                            villager.get(EntityVillagerMCA.SPOUSE_NAME), state);
                }
            }
        }
        NBTTagCompound parentTag = villager.get(EntityVillagerMCA.PARENTS);
        if (parentTag != null && !parentTag.getKeySet().isEmpty()) {
            ParentData data = ParentData.fromNBT(parentTag);
            linkParent(villager.world, node, data.getParent1UUID(), data.getParent1Name());
            linkParent(villager.world, node, data.getParent2UUID(), data.getParent2Name());
        }
        markDirty();
    }
}
