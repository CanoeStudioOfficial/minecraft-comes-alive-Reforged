package mca.entity.data;

import mca.entity.EntityVillagerMCA;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.WorldSavedData;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 全存档村民位置追踪器（对应 26.2 的 VillagerTrackerManager）。
 * 记录所有已见过村民的名称、职业、维度与坐标，未加载区块中的村民也能继续被追踪器定位。
 */
public class VillagerTrackerManager extends WorldSavedData {
    private static final String DATA_ID = "MCA-Villager-Tracker-V1";
    private static final int MAX_ENTRIES = 1024 * 16;

    private final Map<UUID, Entry> entries = new LinkedHashMap<>();

    public VillagerTrackerManager(String id) {
        super(id);
    }

    public static VillagerTrackerManager get(World world) {
        World storageWorld = world;
        if (world != null && !world.isRemote && world.provider != null && world.provider.getDimension() != 0) {
            MinecraftServer server = world.getMinecraftServer();
            if (server != null && server.getWorld(0) != null) {
                storageWorld = server.getWorld(0);
            }
        }
        VillagerTrackerManager data = (VillagerTrackerManager) storageWorld.loadData(VillagerTrackerManager.class, DATA_ID);
        if (data == null) {
            data = new VillagerTrackerManager(DATA_ID);
            storageWorld.setData(DATA_ID, data);
        }
        return data;
    }

    public static void update(Entity entity) {
        if (entity != null && entity.isEntityAlive() && entity.world != null && !entity.world.isRemote) {
            get(entity.world).set(entity);
        }
    }

    public void set(Entity entity) {
        UUID id = entity.getUniqueID();
        Entry existing = entries.get(id);
        Entry entry = existing == null ? new Entry() : existing;
        boolean changed = existing == null;
        entry.uuid = id;
        entry.x = MathHelper.floor(entity.posX);
        entry.y = MathHelper.floor(entity.posY);
        entry.z = MathHelper.floor(entity.posZ);
        entry.dim = entity.world.provider.getDimension();
        entry.alive = entity.isEntityAlive();
        entry.lastSeen = entity.world.getTotalWorldTime();
        if (entity instanceof EntityVillagerMCA) {
            EntityVillagerMCA villager = (EntityVillagerMCA) entity;
            String name = villager.get(EntityVillagerMCA.VILLAGER_NAME);
            if (name == null) {
                name = "";
            }
            if (!name.equals(entry.name)) {
                entry.name = name;
                changed = true;
            }
            String profession = resolveProfession(villager);
            if (!profession.equals(entry.profession)) {
                entry.profession = profession;
                changed = true;
            }
            boolean child = villager.isChild();
            if (child != entry.child) {
                entry.child = child;
                changed = true;
            }
        }
        if (existing == null) {
            entry.name = entry.name == null ? "" : entry.name;
            entry.profession = entry.profession == null ? "" : entry.profession;
            entries.put(id, entry);
            changed = true;
        }
        if (changed) {
            trimToLimit();
            markDirty();
        }
    }

    public static String resolveProfession(EntityVillagerMCA villager) {
        try {
            if (villager.getProfessionForge() != null && villager.getProfessionForge().getRegistryName() != null) {
                return villager.getProfessionForge().getRegistryName().getPath();
            }
        } catch (RuntimeException ignored) {
        }
        return "";
    }

    public void markDead(EntityVillagerMCA villager) {
        if (villager == null) {
            return;
        }
        Entry entry = entries.get(villager.getUniqueID());
        if (entry == null) {
            set(villager);
            entry = entries.get(villager.getUniqueID());
        }
        if (entry != null) {
            entry.x = MathHelper.floor(villager.posX);
            entry.y = MathHelper.floor(villager.posY);
            entry.z = MathHelper.floor(villager.posZ);
            entry.dim = villager.world.provider.getDimension();
            entry.alive = false;
            entry.lastSeen = villager.world.getTotalWorldTime();
            markDirty();
        }
    }

    public void remove(UUID id) {
        if (entries.remove(id) != null) {
            markDirty();
        }
    }

    public Entry get(UUID id) {
        Entry entry = entries.get(id);
        return entry == null ? null : entry.copy();
    }

    /** 返回按“存活优先、名称排序”的快照列表。 */
    public List<Entry> getEntries() {
        List<Entry> result = new ArrayList<>(entries.size());
        for (Entry entry : entries.values()) {
            result.add(entry.copy());
        }
        result.sort(Comparator.comparing((Entry e) -> !e.alive)
                .thenComparing(e -> e.name == null ? "" : e.name, String.CASE_INSENSITIVE_ORDER));
        return result;
    }

    private void trimToLimit() {
        while (entries.size() > MAX_ENTRIES) {
            Iterator<Map.Entry<UUID, Entry>> iterator = entries.entrySet().iterator();
            if (!iterator.hasNext()) {
                return;
            }
            Map.Entry<UUID, Entry> oldest = null;
            while (iterator.hasNext()) {
                Map.Entry<UUID, Entry> candidate = iterator.next();
                if (!candidate.getValue().alive) {
                    oldest = candidate;
                    break;
                }
                if (oldest == null || candidate.getValue().lastSeen < oldest.getValue().lastSeen) {
                    oldest = candidate;
                }
            }
            if (oldest == null) {
                return;
            }
            entries.remove(oldest.getKey());
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        NBTTagList list = new NBTTagList();
        for (Entry entry : entries.values()) {
            list.appendTag(entry.writeToNBT());
        }
        nbt.setTag("Entries", list);
        return nbt;
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        entries.clear();
        NBTTagList list = nbt.getTagList("Entries", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            Entry entry = Entry.readFromNBT(list.getCompoundTagAt(i));
            if (entry != null) {
                entries.put(entry.uuid, entry);
            }
        }
    }

    public static final class Entry {
        public UUID uuid = new UUID(0L, 0L);
        public String name = "";
        public String profession = "";
        public int x;
        public int y;
        public int z;
        public int dim;
        public boolean alive = true;
        public boolean child;
        public long lastSeen;

        public Entry() {
        }

        public Entry copy() {
            Entry copy = new Entry();
            copy.uuid = uuid;
            copy.name = name;
            copy.profession = profession;
            copy.x = x;
            copy.y = y;
            copy.z = z;
            copy.dim = dim;
            copy.alive = alive;
            copy.child = child;
            copy.lastSeen = lastSeen;
            return copy;
        }

        public BlockPos getPos() {
            return new BlockPos(x, y, z);
        }

        private NBTTagCompound writeToNBT() {
            NBTTagCompound nbt = new NBTTagCompound();
            nbt.setString("UUID", uuid.toString());
            nbt.setString("Name", name == null ? "" : name);
            nbt.setString("Profession", profession == null ? "" : profession);
            nbt.setInteger("X", x);
            nbt.setInteger("Y", y);
            nbt.setInteger("Z", z);
            nbt.setInteger("Dim", dim);
            nbt.setBoolean("Alive", alive);
            nbt.setBoolean("Child", child);
            nbt.setLong("LastSeen", lastSeen);
            return nbt;
        }

        private static Entry readFromNBT(NBTTagCompound nbt) {
            try {
                Entry entry = new Entry();
                entry.uuid = UUID.fromString(nbt.getString("UUID"));
                entry.name = nbt.getString("Name");
                entry.profession = nbt.getString("Profession");
                entry.x = nbt.getInteger("X");
                entry.y = nbt.getInteger("Y");
                entry.z = nbt.getInteger("Z");
                entry.dim = nbt.getInteger("Dim");
                entry.alive = nbt.getBoolean("Alive");
                entry.child = nbt.getBoolean("Child");
                entry.lastSeen = nbt.getLong("LastSeen");
                return entry;
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
    }
}
