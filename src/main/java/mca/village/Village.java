package mca.village;

import mca.core.Constants;
import mca.entity.EntityVillagerMCA;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Persistent MCA village data: borders, residents, homes and detected buildings.
 */
public class Village {
    public static final int BORDER_MARGIN = 48;

    private final int id;
    private String name;
    private BlockPos center;
    private int radius = 64;
    private long lastScanTime;
    private long lastSocialTick;
    private boolean autoScan = true;
    private int beds;
    private int nextBuildingId = 1;
    private final Map<Integer, Building> buildings = new LinkedHashMap<>();
    private final Map<UUID, String> residentNames = new LinkedHashMap<>();
    private final Map<UUID, BlockPos> residentHomes = new LinkedHashMap<>();
    private final CivilRegistry civilRegistry = new CivilRegistry();
    private float taxes = 0.5F;
    private long lastTaxSeason = -1L;
    private final Map<UUID, Map<UUID, Integer>> reputation = new HashMap<>();
    private final List<ItemStack> storageBuffer = new ArrayList<>();

    public Village(int id, String name, BlockPos center) {
        this.id = id;
        this.name = name;
        this.center = center;
    }

    public static Village fromNbt(NBTTagCompound nbt) {
        Village village = new Village(
                nbt.getInteger("id"),
                nbt.getString("name"),
                new BlockPos(nbt.getInteger("centerX"), nbt.getInteger("centerY"), nbt.getInteger("centerZ"))
        );
        village.radius = Math.max(16, nbt.getInteger("radius"));
        village.lastScanTime = nbt.getLong("lastScanTime");
        village.lastSocialTick = nbt.getLong("lastSocialTick");
        village.autoScan = !nbt.hasKey("autoScan") || nbt.getBoolean("autoScan");
        if (nbt.hasKey("civilRegistry", 10)) {
            village.civilRegistry.readFromNbt(nbt.getCompoundTag("civilRegistry"));
        }
        village.taxes = nbt.hasKey("taxes") ? nbt.getFloat("taxes") : 0.5F;
        village.lastTaxSeason = nbt.hasKey("lastTaxSeason") ? nbt.getLong("lastTaxSeason") : -1L;
        if (nbt.hasKey("reputation", 10)) {
            NBTTagCompound reputationTag = nbt.getCompoundTag("reputation");
            for (String playerKey : reputationTag.getKeySet()) {
                try {
                    UUID playerId = UUID.fromString(playerKey);
                    NBTTagCompound inner = reputationTag.getCompoundTag(playerKey);
                    Map<UUID, Integer> values = new HashMap<>();
                    for (String villagerKey : inner.getKeySet()) {
                        try {
                            values.put(UUID.fromString(villagerKey), inner.getInteger(villagerKey));
                        } catch (IllegalArgumentException ignored) {
                        }
                    }
                    if (!values.isEmpty()) {
                        village.reputation.put(playerId, values);
                    }
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        if (nbt.hasKey("pendingTaxes", 9)) {
            NBTTagList taxList = nbt.getTagList("pendingTaxes", 10);
            for (int i = 0; i < taxList.tagCount(); i++) {
                ItemStack stack = new ItemStack(taxList.getCompoundTagAt(i));
                if (!stack.isEmpty()) {
                    village.storageBuffer.add(stack);
                }
            }
        }
        village.beds = nbt.getInteger("beds");
        village.nextBuildingId = Math.max(1, nbt.getInteger("nextBuildingId"));
        if (nbt.hasKey("buildings", 9)) {
            NBTTagList list = nbt.getTagList("buildings", 10);
            for (int i = 0; i < list.tagCount(); i++) {
                Building building = Building.fromNbt(list.getCompoundTagAt(i));
                village.buildings.put(building.getId(), building);
                village.nextBuildingId = Math.max(village.nextBuildingId, building.getId() + 1);
            }
        }
        if (nbt.hasKey("residentNames", 10)) {
            NBTTagCompound residents = nbt.getCompoundTag("residentNames");
            for (String key : residents.getKeySet()) {
                try {
                    village.residentNames.put(UUID.fromString(key), residents.getString(key));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        if (nbt.hasKey("residentHomes", 10)) {
            NBTTagCompound homes = nbt.getCompoundTag("residentHomes");
            for (String key : homes.getKeySet()) {
                try {
                    village.residentHomes.put(UUID.fromString(key), BlockPos.fromLong(homes.getLong(key)));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        return village;
    }

    public NBTTagCompound writeToNbt() {
        NBTTagCompound nbt = new NBTTagCompound();
        nbt.setInteger("id", id);
        nbt.setString("name", name == null ? "" : name);
        nbt.setInteger("centerX", center.getX());
        nbt.setInteger("centerY", center.getY());
        nbt.setInteger("centerZ", center.getZ());
        nbt.setInteger("radius", radius);
        nbt.setLong("lastScanTime", lastScanTime);
        nbt.setLong("lastSocialTick", lastSocialTick);
        nbt.setBoolean("autoScan", autoScan);
        nbt.setInteger("beds", beds);
        nbt.setInteger("nextBuildingId", nextBuildingId);
        nbt.setTag("civilRegistry", civilRegistry.writeToNbt());
        nbt.setFloat("taxes", taxes);
        nbt.setLong("lastTaxSeason", lastTaxSeason);

        NBTTagCompound reputationTag = new NBTTagCompound();
        for (Map.Entry<UUID, Map<UUID, Integer>> playerEntry : reputation.entrySet()) {
            NBTTagCompound inner = new NBTTagCompound();
            for (Map.Entry<UUID, Integer> villagerEntry : playerEntry.getValue().entrySet()) {
                inner.setInteger(villagerEntry.getKey().toString(), villagerEntry.getValue());
            }
            reputationTag.setTag(playerEntry.getKey().toString(), inner);
        }
        nbt.setTag("reputation", reputationTag);
        if (!storageBuffer.isEmpty()) {
            NBTTagList taxList = new NBTTagList();
            for (ItemStack stack : storageBuffer) {
                if (!stack.isEmpty()) {
                    taxList.appendTag(stack.writeToNBT(new NBTTagCompound()));
                }
            }
            nbt.setTag("pendingTaxes", taxList);
        }

        NBTTagList buildingList = new NBTTagList();
        for (Building building : buildings.values()) {
            buildingList.appendTag(building.writeToNbt());
        }
        nbt.setTag("buildings", buildingList);

        NBTTagCompound residents = new NBTTagCompound();
        for (Map.Entry<UUID, String> entry : residentNames.entrySet()) {
            residents.setString(entry.getKey().toString(), entry.getValue() == null ? "" : entry.getValue());
        }
        nbt.setTag("residentNames", residents);

        NBTTagCompound homes = new NBTTagCompound();
        for (Map.Entry<UUID, BlockPos> entry : residentHomes.entrySet()) {
            homes.setLong(entry.getKey().toString(), entry.getValue().toLong());
        }
        nbt.setTag("residentHomes", homes);
        return nbt;
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name == null ? "" : name;
    }

    public BlockPos getCenter() {
        return center;
    }

    public void setCenter(BlockPos center) {
        this.center = center;
    }

    public int getRadius() {
        return radius;
    }

    public void setRadius(int radius) {
        this.radius = Math.max(16, radius);
    }

    public long getLastScanTime() {
        return lastScanTime;
    }

    public void setLastScanTime(long lastScanTime) {
        this.lastScanTime = lastScanTime;
    }

    public long getLastSocialTick() {
        return lastSocialTick;
    }

    public void setLastSocialTick(long lastSocialTick) {
        this.lastSocialTick = lastSocialTick;
    }

    public CivilRegistry getCivilRegistry() {
        return civilRegistry;
    }

    public boolean isAutoScan() {
        return autoScan;
    }

    public void setAutoScan(boolean autoScan) {
        this.autoScan = autoScan;
    }

    public int getBeds() {
        return beds;
    }

    public int getPopulation() {
        return residentNames.size();
    }

    public int getMaxPopulation() {
        return Math.max(beds, residentNames.size());
    }

    public int getNextBuildingId() {
        return nextBuildingId++;
    }

    public Map<Integer, Building> getBuildings() {
        return Collections.unmodifiableMap(buildings);
    }

    @Nullable
    public Building getBuilding(int id) {
        return buildings.get(id);
    }

    public Building setBuildingType(int id, String type) {
        Building building = buildings.get(id);
        if (building != null) {
            building.setType(type);
            building.setTypeOverridden(true);
        }
        return building;
    }

    public Building addBuilding(Building building) {
        if (building == null) {
            return null;
        }
        buildings.put(building.getId(), building);
        nextBuildingId = Math.max(nextBuildingId, building.getId() + 1);
        recalculateBeds();
        return building;
    }

    public Building removeBuilding(int id) {
        Building removed = buildings.remove(id);
        if (removed != null) {
            recalculateBeds();
        }
        return removed;
    }

    private void recalculateBeds() {
        int totalBeds = 0;
        for (Building building : buildings.values()) {
            totalBeds += building.getBeds();
        }
        this.beds = totalBeds;
    }

    public void replaceBuildings(Collection<Building> newBuildings) {
        buildings.clear();
        int totalBeds = 0;
        for (Building building : newBuildings) {
            buildings.put(building.getId(), building);
            totalBeds += building.getBeds();
            nextBuildingId = Math.max(nextBuildingId, building.getId() + 1);
        }
        this.beds = totalBeds;
    }

    public List<Room> getRoomsOfType(String roomType) {
        List<Room> result = new ArrayList<>();
        for (Building building : buildings.values()) {
            result.addAll(building.getRoomsOfType(roomType));
        }
        return result;
    }

    public int getRoomCount() {
        int count = 0;
        for (Building building : buildings.values()) {
            count += building.getRooms().size();
        }
        return count;
    }

    public int getHighestFloor() {
        int highest = 0;
        for (Building building : buildings.values()) {
            for (Room room : building.getRooms()) {
                highest = Math.max(highest, room.getFloor());
            }
        }
        return highest;
    }

    public boolean isWithinBorder(BlockPos pos, int margin) {
        double max = radius + margin;
        return pos.distanceSq(center) <= max * max;
    }

    public boolean isWithinBorder(BlockPos pos) {
        return isWithinBorder(pos, 0);
    }

    public void addResident(UUID uuid, String name) {
        if (Constants.ZERO_UUID.equals(uuid)) {
            return;
        }
        residentNames.put(uuid, name == null ? "" : name);
    }

    public void removeResident(UUID uuid) {
        residentNames.remove(uuid);
        residentHomes.remove(uuid);
    }

    public Map<UUID, String> getResidents() {
        return Collections.unmodifiableMap(residentNames);
    }

    public boolean hasResident(UUID uuid) {
        return residentNames.containsKey(uuid);
    }

    public BlockPos getResidentHome(UUID uuid) {
        return residentHomes.get(uuid);
    }

    public void setResidentHome(UUID uuid, BlockPos home) {
        if (home == null) {
            residentHomes.remove(uuid);
        } else {
            residentHomes.put(uuid, home);
        }
    }

    @Nullable
    public Building findNearestBedBuilding(BlockPos pos) {
        Building best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Building building : buildings.values()) {
            if (!building.isHome()) {
                continue;
            }
            double distance = building.distanceSqTo(pos);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = building;
            }
        }
        return best;
    }

    public float getTaxes() {
        return taxes;
    }

    public void setTaxes(float taxes) {
        this.taxes = taxes;
    }

    public long getLastTaxSeason() {
        return lastTaxSeason;
    }

    public void setLastTaxSeason(long lastTaxSeason) {
        this.lastTaxSeason = lastTaxSeason;
    }

    public List<ItemStack> getStorageBuffer() {
        return storageBuffer;
    }

    public void setReputation(EntityPlayer player, EntityVillagerMCA villager, int rep) {
        if (player == null || villager == null) {
            return;
        }
        Map<UUID, Integer> values = reputation.get(player.getUniqueID());
        if (values == null) {
            values = new HashMap<>();
            reputation.put(player.getUniqueID(), values);
        }
        values.put(villager.getUniqueID(), rep);
    }

    public int getReputation(EntityPlayer player) {
        if (player == null) {
            return 0;
        }
        Map<UUID, Integer> values = reputation.get(player.getUniqueID());
        if (values == null || values.isEmpty()) {
            return 0;
        }
        int sum = 0;
        for (Integer value : values.values()) {
            if (value != null) {
                sum += value;
            }
        }
        return sum;
    }

    public void cleanReputation() {
        for (Map<UUID, Integer> values : reputation.values()) {
            values.keySet().removeIf(uuid -> !residentNames.containsKey(uuid));
        }
    }

    public boolean hasBuilding(String type) {
        if (type == null) {
            return false;
        }
        for (Building building : buildings.values()) {
            if (type.equals(building.getType())) {
                return true;
            }
        }
        return false;
    }

    public List<Building> getBuildingsOfType(String type) {
        List<Building> result = new ArrayList<>();
        if (type == null) {
            return result;
        }
        for (Building building : buildings.values()) {
            if (type.equals(building.getType())) {
                result.add(building);
            }
        }
        return result;
    }

    public String pickDefaultName() {
        return name;
    }
}
