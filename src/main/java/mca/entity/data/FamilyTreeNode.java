package mca.entity.data;

import mca.core.Constants;
import mca.entity.ai.relationship.RelationshipState;
import mca.enums.EnumGender;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * One persistent member of the family tree.
 */
public class FamilyTreeNode {
    private final UUID id;
    private String name;
    private final boolean isPlayer;
    private EnumGender gender;
    private String profession = "";
    private UUID father = Constants.ZERO_UUID;
    private UUID mother = Constants.ZERO_UUID;
    private UUID partner = Constants.ZERO_UUID;
    private RelationshipState relationshipState = RelationshipState.SINGLE;
    private boolean deceased;
    private final Set<UUID> children = new LinkedHashSet<>();
    private final Set<UUID> pendingBirths = new LinkedHashSet<>();

    public FamilyTreeNode(UUID id, String name, boolean isPlayer, EnumGender gender, UUID father, UUID mother) {
        this.id = id;
        this.name = name == null ? "" : name;
        this.isPlayer = isPlayer;
        this.gender = gender == null ? EnumGender.UNASSIGNED : gender;
        this.father = father == null ? Constants.ZERO_UUID : father;
        this.mother = mother == null ? Constants.ZERO_UUID : mother;
    }

    public static boolean isValid(UUID uuid) {
        return uuid != null && !Constants.ZERO_UUID.equals(uuid);
    }

    public static FamilyTreeNode fromNbt(NBTTagCompound nbt) {
        UUID id = nbt.getUniqueId("id");
        FamilyTreeNode node = new FamilyTreeNode(
                id,
                nbt.getString("name"),
                nbt.getBoolean("isPlayer"),
                EnumGender.byId(nbt.getInteger("gender")),
                nbt.hasUniqueId("father") ? nbt.getUniqueId("father") : Constants.ZERO_UUID,
                nbt.hasUniqueId("mother") ? nbt.getUniqueId("mother") : Constants.ZERO_UUID
        );
        node.profession = nbt.getString("profession");
        node.partner = nbt.hasUniqueId("spouse") ? nbt.getUniqueId("spouse") : Constants.ZERO_UUID;
        node.relationshipState = RelationshipState.byId(nbt.getInteger("marriageState"));
        node.deceased = nbt.getBoolean("isDeceased");
        if (nbt.hasKey("children", 9)) {
            NBTTagList list = nbt.getTagList("children", 10);
            for (int i = 0; i < list.tagCount(); i++) {
                NBTTagCompound child = list.getCompoundTagAt(i);
                if (child.hasUniqueId("uuid")) {
                    node.children.add(child.getUniqueId("uuid"));
                }
            }
        }
        if (nbt.hasKey("pendingBirths", 9)) {
            NBTTagList list = nbt.getTagList("pendingBirths", 10);
            for (int i = 0; i < list.tagCount(); i++) {
                NBTTagCompound birth = list.getCompoundTagAt(i);
                if (birth.hasUniqueId("uuid")) {
                    node.pendingBirths.add(birth.getUniqueId("uuid"));
                }
            }
        }
        return node;
    }

    public NBTTagCompound writeToNbt() {
        NBTTagCompound nbt = new NBTTagCompound();
        nbt.setUniqueId("id", id);
        nbt.setString("name", name);
        nbt.setBoolean("isPlayer", isPlayer);
        nbt.setInteger("gender", gender.getId());
        nbt.setString("profession", profession == null ? "" : profession);
        nbt.setUniqueId("father", father);
        nbt.setUniqueId("mother", mother);
        nbt.setUniqueId("spouse", partner);
        nbt.setInteger("marriageState", relationshipState.ordinal());
        nbt.setBoolean("isDeceased", deceased);

        NBTTagList childList = new NBTTagList();
        for (UUID child : children) {
            NBTTagCompound childTag = new NBTTagCompound();
            childTag.setUniqueId("uuid", child);
            childList.appendTag(childTag);
        }
        nbt.setTag("children", childList);

        NBTTagList birthList = new NBTTagList();
        for (UUID birth : pendingBirths) {
            NBTTagCompound birthTag = new NBTTagCompound();
            birthTag.setUniqueId("uuid", birth);
            birthList.appendTag(birthTag);
        }
        nbt.setTag("pendingBirths", birthList);
        return nbt;
    }

    public UUID id() {
        return id;
    }

    public String getName() {
        return name;
    }

    public FamilyTreeNode setName(String name) {
        this.name = name == null ? "" : name;
        return this;
    }

    public boolean isPlayer() {
        return isPlayer;
    }

    public EnumGender getGender() {
        return gender;
    }

    public FamilyTreeNode setGender(EnumGender gender) {
        this.gender = gender == null ? EnumGender.UNASSIGNED : gender;
        return this;
    }

    public String getProfession() {
        return profession;
    }

    public FamilyTreeNode setProfession(String profession) {
        this.profession = profession == null ? "" : profession;
        return this;
    }

    public UUID getFather() {
        return father;
    }

    public FamilyTreeNode setFather(UUID father) {
        this.father = father == null ? Constants.ZERO_UUID : father;
        return this;
    }

    public UUID getMother() {
        return mother;
    }

    public FamilyTreeNode setMother(UUID mother) {
        this.mother = mother == null ? Constants.ZERO_UUID : mother;
        return this;
    }

    public UUID getPartner() {
        return partner;
    }

    public FamilyTreeNode setPartner(UUID partner) {
        this.partner = partner == null ? Constants.ZERO_UUID : partner;
        return this;
    }

    public UUID getActivePartner() {
        switch (relationshipState) {
            case PROMISED:
            case ENGAGED:
            case MARRIED_TO_PLAYER:
            case MARRIED_TO_VILLAGER:
                return partner;
            default:
                return Constants.ZERO_UUID;
        }
    }

    public RelationshipState getRelationshipState() {
        return relationshipState;
    }

    public FamilyTreeNode setRelationshipState(RelationshipState state) {
        this.relationshipState = state == null ? RelationshipState.SINGLE : state;
        return this;
    }

    public boolean isDeceased() {
        return deceased;
    }

    public FamilyTreeNode setDeceased(boolean deceased) {
        this.deceased = deceased;
        return this;
    }

    public Set<UUID> getChildren() {
        return Collections.unmodifiableSet(children);
    }

    public boolean addChild(UUID child) {
        return isValid(child) && children.add(child);
    }

    public boolean removeChild(UUID child) {
        return children.remove(child);
    }

    public Set<UUID> getPendingBirths() {
        return Collections.unmodifiableSet(pendingBirths);
    }

    public boolean addPendingBirth(UUID otherParent) {
        return isValid(otherParent) && pendingBirths.add(otherParent);
    }

    public boolean removePendingBirth(UUID otherParent) {
        return pendingBirths.remove(otherParent);
    }

    public void clearPendingBirths() {
        pendingBirths.clear();
    }

    @Override
    public boolean equals(Object object) {
        return object instanceof FamilyTreeNode && ((FamilyTreeNode) object).id.equals(id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
