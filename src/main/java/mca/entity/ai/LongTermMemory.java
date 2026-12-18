package mca.entity.ai;

import com.google.gson.JsonObject;
import mca.entity.EntityVillagerMCA;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Port of the high-version long term memory: string keys remembered for a limited amount of ticks.
 */
public class LongTermMemory {
    public static final String NBT_KEY = "longTermMemory";

    private final Map<String, Long> memories = new HashMap<>();
    private final EntityVillagerMCA entity;

    public LongTermMemory(EntityVillagerMCA entity) {
        this.entity = entity;
    }

    /**
     * 解析高版本长期记忆 ID，支持 var=player 附加玩家 UUID。
     */
    public static String parseId(JsonObject json, EntityPlayer player) {
        String id = json.has("id") ? json.get("id").getAsString() : "";
        if (json.has("var") && "player".equals(json.get("var").getAsString()) && player != null) {
            id = id + "." + player.getUniqueID();
        }
        return id;
    }

    private long now() {
        return entity.world == null ? 0L : entity.world.getTotalWorldTime();
    }

    public void writeToNbt(NBTTagCompound nbt) {
        NBTTagCompound memory = new NBTTagCompound();
        for (Map.Entry<String, Long> entry : memories.entrySet()) {
            memory.setLong(entry.getKey(), entry.getValue());
        }
        nbt.setTag(NBT_KEY, memory);
    }

    public void readFromNbt(NBTTagCompound nbt) {
        memories.clear();
        if (nbt == null || !nbt.hasKey(NBT_KEY, 10)) {
            return;
        }
        NBTTagCompound memory = nbt.getCompoundTag(NBT_KEY);
        for (String key : memory.getKeySet()) {
            memories.put(key, memory.getLong(key));
        }
    }

    /** Remembers the key forever. */
    public void remember(String id) {
        remember(id, Integer.MAX_VALUE);
    }

    public void remember(String id, long ticks) {
        long currentTime = now();
        if (memories.containsKey(id)) {
            currentTime = Math.max(currentTime, memories.get(id));
        }
        memories.put(id, currentTime + ticks);
    }

    public long getMemory(String id) {
        Long expiresAt = memories.get(id);
        if (expiresAt == null) {
            return 0L;
        }
        if (now() > expiresAt) {
            memories.remove(id);
            return 0L;
        }
        return expiresAt - now();
    }

    public boolean hasMemory(String id) {
        return getMemory(id) > 0L;
    }

    public void forget(String id) {
        memories.remove(id);
    }

    public void clear() {
        memories.clear();
    }

    public Map<String, Long> getAll() {
        return Collections.unmodifiableMap(memories);
    }
}
