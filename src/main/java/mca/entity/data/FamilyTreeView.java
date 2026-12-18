package mca.entity.data;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Bounded, serializable snapshot of a family tree view, mirroring the high-version FamilyTreeView.
 */
public class FamilyTreeView {
    public static final int MAX_NODES = 256;
    public static final int MAX_CONTINUATIONS = MAX_NODES * 2;
    public static final int MAX_UNAVAILABLE = MAX_NODES * 3;

    public enum Direction {
        ANCESTORS,
        DESCENDANTS
    }

    public static class Continuation {
        public final UUID anchor;
        public final Direction direction;

        public Continuation(UUID anchor, Direction direction) {
            this.anchor = anchor;
            this.direction = direction;
        }

        @Override
        public boolean equals(Object object) {
            if (!(object instanceof Continuation)) {
                return false;
            }
            Continuation other = (Continuation) object;
            return anchor.equals(other.anchor) && direction == other.direction;
        }

        @Override
        public int hashCode() {
            return anchor.hashCode() * 31 + direction.ordinal();
        }
    }

    /** Node compounds keyed by member UUID. Children lists are narrowed to visible nodes. */
    public final Map<UUID, NBTTagCompound> nodes;
    public final Set<Continuation> continuations;
    public final Set<UUID> unavailable;
    public final Set<UUID> orphans;
    public UUID nextCursor;

    public FamilyTreeView(Map<UUID, NBTTagCompound> nodes, Set<Continuation> continuations,
                          Set<UUID> unavailable, Set<UUID> orphans) {
        this.nodes = Collections.unmodifiableMap(new LinkedHashMap<>(nodes));
        this.continuations = Collections.unmodifiableSet(new LinkedHashSet<>(continuations));
        this.unavailable = Collections.unmodifiableSet(new LinkedHashSet<>(unavailable));
        this.orphans = Collections.unmodifiableSet(new LinkedHashSet<>(orphans));
    }

    public static FamilyTreeView empty() {
        return new FamilyTreeView(new LinkedHashMap<UUID, NBTTagCompound>(),
                new HashSet<Continuation>(), new HashSet<UUID>(), new HashSet<UUID>());
    }

    public boolean hasContinuation(UUID anchor, Direction direction) {
        for (Continuation continuation : continuations) {
            if (continuation.anchor.equals(anchor) && continuation.direction == direction) {
                return true;
            }
        }
        return false;
    }

    public NBTTagCompound toNbt() {
        NBTTagCompound nbt = new NBTTagCompound();
        NBTTagList nodeList = new NBTTagList();
        for (Map.Entry<UUID, NBTTagCompound> entry : nodes.entrySet()) {
            NBTTagCompound tag = entry.getValue().copy();
            tag.setUniqueId("uuid", entry.getKey());
            nodeList.appendTag(tag);
        }
        nbt.setTag("nodes", nodeList);

        NBTTagList continuationList = new NBTTagList();
        for (Continuation continuation : continuations) {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setUniqueId("anchor", continuation.anchor);
            tag.setInteger("direction", continuation.direction.ordinal());
            continuationList.appendTag(tag);
        }
        nbt.setTag("continuations", continuationList);

        nbt.setTag("unavailable", writeUuidList(unavailable));
        nbt.setTag("orphans", writeUuidList(orphans));
        if (nextCursor != null) {
            nbt.setUniqueId("nextCursor", nextCursor);
        }
        return nbt;
    }

    public static FamilyTreeView fromNbt(NBTTagCompound nbt) {
        if (nbt == null) {
            return empty();
        }
        Map<UUID, NBTTagCompound> nodes = new LinkedHashMap<>();
        if (nbt.hasKey("nodes", 9)) {
            NBTTagList list = nbt.getTagList("nodes", 10);
            for (int i = 0; i < list.tagCount(); i++) {
                NBTTagCompound tag = list.getCompoundTagAt(i);
                if (tag.hasUniqueId("uuid")) {
                    nodes.put(tag.getUniqueId("uuid"), tag);
                }
            }
        }
        Set<Continuation> continuations = new LinkedHashSet<>();
        if (nbt.hasKey("continuations", 9)) {
            NBTTagList list = nbt.getTagList("continuations", 10);
            for (int i = 0; i < list.tagCount(); i++) {
                NBTTagCompound tag = list.getCompoundTagAt(i);
                if (tag.hasUniqueId("anchor")) {
                    int dir = tag.getInteger("direction");
                    Direction[] values = Direction.values();
                    Direction direction = dir >= 0 && dir < values.length ? values[dir] : Direction.ANCESTORS;
                    continuations.add(new Continuation(tag.getUniqueId("anchor"), direction));
                }
            }
        }
        Set<UUID> unavailable = readUuidList(nbt, "unavailable");
        Set<UUID> orphans = readUuidList(nbt, "orphans");
        FamilyTreeView view = new FamilyTreeView(nodes, continuations, unavailable, orphans);
        view.nextCursor = nbt.hasUniqueId("nextCursor") ? nbt.getUniqueId("nextCursor") : null;
        return view;
    }

    private static NBTTagList writeUuidList(Set<UUID> uuids) {
        NBTTagList list = new NBTTagList();
        for (UUID uuid : uuids) {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setUniqueId("uuid", uuid);
            list.appendTag(tag);
        }
        return list;
    }

    private static Set<UUID> readUuidList(NBTTagCompound nbt, String key) {
        Set<UUID> result = new LinkedHashSet<>();
        if (nbt.hasKey(key, 9)) {
            NBTTagList list = nbt.getTagList(key, 10);
            for (int i = 0; i < list.tagCount(); i++) {
                NBTTagCompound tag = list.getCompoundTagAt(i);
                if (tag.hasUniqueId("uuid")) {
                    result.add(tag.getUniqueId("uuid"));
                }
            }
        }
        return result;
    }

    public static List<UUID> readUuidListTags(NBTTagCompound nbt, String key) {
        return new ArrayList<>(readUuidList(nbt, key));
    }

    public static Map<UUID, Long> readGraves(NBTTagCompound nbt) {
        Map<UUID, Long> result = new HashMap<>();
        if (nbt != null && nbt.hasKey("nodes", 9)) {
            NBTTagList list = nbt.getTagList("nodes", 10);
            for (int i = 0; i < list.tagCount(); i++) {
                NBTTagCompound tag = list.getCompoundTagAt(i);
                if (tag.hasUniqueId("uuid") && tag.hasKey("gravePos")) {
                    result.put(tag.getUniqueId("uuid"), tag.getLong("gravePos"));
                }
            }
        }
        return result;
    }
}
