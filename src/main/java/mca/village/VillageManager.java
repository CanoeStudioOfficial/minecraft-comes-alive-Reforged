package mca.village;

import com.google.common.base.Optional;
import mca.core.MCA;
import mca.core.minecraft.ProfessionsMCA;
import mca.entity.EntityVillagerMCA;
import mca.entity.ai.Traits;
import mca.entity.data.FamilyTree;
import mca.entity.data.FamilyTreeNode;
import mca.entity.data.PlayerSaveData;
import mca.enums.EnumGender;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBed;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.fml.common.registry.VillagerRegistry.VillagerProfession;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Persistent village manager and simplified high-version building scanner.
 */
public class VillageManager extends WorldSavedData {
    public static final String DATA_NAME = "MCA-Villages-V1";
    private static final int CLUSTER_DISTANCE_SQ = 49;
    private static final long SCAN_DISTANCE_SQ = 16L * 16L;

    private static final String[] VILLAGE_NAMES = {
            "Oakhaven", "Riverton", "Greenfield", "Hillcrest", "Meadowbrook",
            "Stonebridge", "Fairview", "Sunvale", "Pinewood", "Brookside",
            "Elmstead", "Dawnford", "Maplewood", "Clearwater", "Highreach",
            "Redwood", "Silverdale", "Willowdale", "Cedarville", "Lakeshore"
    };

    private final Map<Integer, Village> villages = new LinkedHashMap<>();
    private int nextVillageId = 1;

    public VillageManager(String name) {
        super(name);
    }

    public static VillageManager get(World world) {
        if (world == null) {
            return new VillageManager(DATA_NAME);
        }
        VillageManager data = (VillageManager) world.loadData(VillageManager.class, DATA_NAME);
        if (data == null) {
            data = new VillageManager(DATA_NAME);
            world.setData(DATA_NAME, data);
        }
        return data;
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        villages.clear();
        nextVillageId = Math.max(1, nbt.getInteger("nextVillageId"));
        if (nbt.hasKey("villages", 9)) {
            NBTTagList list = nbt.getTagList("villages", 10);
            for (int i = 0; i < list.tagCount(); i++) {
                Village village = Village.fromNbt(list.getCompoundTagAt(i));
                villages.put(village.getId(), village);
                nextVillageId = Math.max(nextVillageId, village.getId() + 1);
            }
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        nbt.setInteger("nextVillageId", nextVillageId);
        NBTTagList list = new NBTTagList();
        for (Village village : villages.values()) {
            list.appendTag(village.writeToNbt());
        }
        nbt.setTag("villages", list);
        return nbt;
    }

    public Collection<Village> getVillages() {
        return Collections.unmodifiableCollection(villages.values());
    }

    @Nullable
    public Village getVillage(int id) {
        return villages.get(id);
    }

    @Nullable
    public Village findNearestVillage(BlockPos pos, int extraMargin) {
        if (pos == null) {
            return null;
        }
        Village best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Village village : villages.values()) {
            double max = village.getRadius() + extraMargin;
            double distance = village.getCenter().distanceSq(pos);
            if (distance <= max * max && distance < bestDistance) {
                bestDistance = distance;
                best = village;
            }
        }
        return best;
    }

    @Nullable
    public Village getVillageForVillager(EntityVillagerMCA villager) {
        if (villager == null) {
            return null;
        }
        Village village = villages.get(villager.getVillageId());
        if (village == null) {
            village = findNearestVillage(villager.getPosition(), 0);
        }
        return village;
    }

    public void registerVillager(EntityVillagerMCA villager) {
        if (villager == null || villager.world == null || villager.world.isRemote) {
            return;
        }
        Village village = villages.get(villager.getVillageId());
        if (village == null) {
            village = findNearestVillage(villager.getPosition(), 0);
        }
        if (village == null) {
            village = createVillage(villager);
        }
        village.addResident(villager.getUniqueID(), villager.get(EntityVillagerMCA.VILLAGER_NAME));
        if (villager.getVillageId() != village.getId()) {
            villager.setVillageId(village.getId());
        }
        if (villager.getHomePosition().equals(BlockPos.ORIGIN)) {
            BlockPos home = village.getResidentHome(villager.getUniqueID());
            if (home != null) {
                villager.setVillageHome(home);
            }
        }
        markDirty();
    }

    private Village createVillage(EntityVillagerMCA villager) {
        int id = nextVillageId++;
        String name = mca.api.API.getRandomVillageName();
        if (name.isEmpty()) {
            String base = VILLAGE_NAMES[(id - 1) % VILLAGE_NAMES.length];
            name = id > VILLAGE_NAMES.length ? base + " " + id : base;
        }
        Village village = new Village(id, name, villager.getPosition());
        village.setRadius(MCA.getConfig().villageRadius);
        village.setAutoScan(MCA.getConfig().enableVillageAutoScan);
        villages.put(id, village);
        markDirty();
        return village;
    }

    public void onVillagerDeath(EntityVillagerMCA villager) {
        if (villager == null || villager.world == null || villager.world.isRemote) {
            return;
        }
        Village village = villages.get(villager.getVillageId());
        if (village == null) {
            village = findNearestVillage(villager.getPosition(), 0);
        }
        if (village != null) {
            village.removeResident(villager.getUniqueID());
            markDirty();
        }
    }

    public static void tick(World world) {
        if (world == null || world.isRemote) {
            return;
        }
        VillageManager manager = get(world);
        long now = world.getTotalWorldTime();
        boolean dirty = false;

        for (EntityPlayer player : new ArrayList<>(world.playerEntities)) {
            PlayerSaveData.get(player).updateLastSeenVillage(manager, player);
        }

        for (Village village : new ArrayList<>(manager.villages.values())) {
            if (village.isAutoScan()) {
                long interval = Math.max(200, MCA.getConfig().villageScanInterval);
                if (village.getLastScanTime() == 0L
                        || now < village.getLastScanTime()
                        || now - village.getLastScanTime() >= interval) {
                    manager.scanVillage(world, village);
                    dirty = true;
                }
            }
            long social = village.getLastSocialTick();
            if (social == 0L || now < social) {
                village.setLastSocialTick(now);
                dirty = true;
            } else if (now - social >= 1200L) {
                village.setLastSocialTick(now);
                manager.tickSocial(world, village);
                dirty = true;
            }
        }
        if (dirty) {
            manager.markDirty();
        }
    }

    private void tickSocial(World world, Village village) {
        ensureGuards(world, village);
        updateInn(world, village);
        updateReputation(world, village);
        village.cleanReputation();
        long seasonTicks = Math.max(1200, MCA.getConfig().taxSeason);
        long season = world.getTotalWorldTime() / seasonTicks;
        if (season != village.getLastTaxSeason()) {
            village.setLastTaxSeason(season);
            VillageTaxesManager.collectTaxes(world, village);
        }
        if (world.rand.nextFloat() < MCA.getConfig().marriageChancePerMinute) {
            tryVillageMarriage(world, village);
        }
        if (world.rand.nextFloat() < MCA.getConfig().villagerProcreationChancePerMinute) {
            tryVillageProcreation(world, village);
        }
    }

    /**
     * Port of the high-version VillageGuardsManager: promote residents to guards
     * when the village population requires more protection.
     */
    private void ensureGuards(World world, Village village) {
        int rate = Math.max(1, MCA.getConfig().guardSpawnRate);
        int capacity = (int) Math.ceil(village.getPopulation() / (double) rate);
        if (capacity <= 0) {
            return;
        }
        List<EntityVillagerMCA> residents = getLoadedResidents(world, village);
        int guards = 0;
        List<EntityVillagerMCA> candidates = new ArrayList<>();
        for (EntityVillagerMCA resident : residents) {
            if (resident.isChild() || resident.get(EntityVillagerMCA.IS_INFECTED)) {
                continue;
            }
            if (resident.getProfessionForge() == ProfessionsMCA.guard) {
                guards++;
            } else if (resident.getProfessionForge() != ProfessionsMCA.bandit
                    && resident.getProfessionForge() != ProfessionsMCA.child) {
                candidates.add(resident);
            }
        }
        // Unloaded residents still count toward the roster statistically.
        int unloaded = Math.max(0, village.getPopulation() - residents.size());
        guards += (int) Math.ceil(unloaded / (double) rate);
        if (guards >= capacity || candidates.isEmpty()) {
            return;
        }
        EntityVillagerMCA chosen = candidates.get(world.rand.nextInt(candidates.size()));
        chosen.setProfession(ProfessionsMCA.guard);
        chosen.setVanillaCareer(chosen.getProfessionForge().getRandomCareer(world.rand));
        chosen.refreshSpecialAI();
        markDirty();
    }

    /**
     * 仿照高版本 Residency，周期性把村民对玩家的好感同步为村庄声望。
     */
    private void updateReputation(World world, Village village) {
        if (world.playerEntities.isEmpty()) {
            return;
        }
        for (EntityVillagerMCA villager : getLoadedResidents(world, village)) {
            for (EntityPlayer player : world.playerEntities) {
                int hearts = villager.getPlayerHistoryFor(player.getUniqueID()).getHearts();
                village.setReputation(player, villager, hearts);
            }
        }
    }

    /**
     * 高版本 VillageInnManager 的 1.12 移植：客栈每分钟有概率吸引访客。
     */
    private void updateInn(World world, Village village) {
        List<Building> inns = new ArrayList<>();
        for (Building building : village.getBuildings().values()) {
            if ("inn".equals(building.getType())) {
                inns.add(building);
            }
        }
        if (inns.isEmpty()) {
            return;
        }
        for (Building inn : inns) {
            if (world.rand.nextFloat() < MCA.getConfig().adventurerAtInnChancePerMinute) {
                trySpawnInnVisitor(world, village, inn);
            }
        }
    }

    private void trySpawnInnVisitor(World world, Village village, Building inn) {
        BlockPos spawnPos = findInnSpawnPos(world, inn);
        if (spawnPos == null) {
            return;
        }
        int roll = world.rand.nextInt(10);
        VillagerProfession profession = null;
        if (roll == 0 && MCA.getConfig().innSpawnsWanderingTraders) {
            // 1.12 没有流浪商人实体，使用旅行商人职业的村民代替。
            profession = ProfessionsMCA.sinister_merchant;
        } else if (roll == 1 && MCA.getConfig().innSpawnsCultists) {
            profession = ProfessionsMCA.sinister_merchant;
        } else if (MCA.getConfig().innSpawnsAdventurers) {
            profession = randomAdventurerProfession(world);
        }
        if (profession == null) {
            return;
        }
        EntityVillagerMCA visitor = new EntityVillagerMCA(world, Optional.of(profession), Optional.absent());
        visitor.setPosition(spawnPos.getX() + 0.5D, spawnPos.getY(), spawnPos.getZ() + 0.5D);
        visitor.finalizeMobSpawn(world.getDifficultyForLocation(spawnPos), null, false);
        if (!world.spawnEntity(visitor)) {
            return;
        }
        visitor.setVillageId(village.getId());
        village.setResidentHome(visitor.getUniqueID(), inn.getAnchor());
        visitor.setVillageHome(inn.getAnchor());
        registerVillager(visitor);
        if (MCA.getConfig().innArrivalNotification) {
            broadcastVillage(world, village, "events.arrival.inn", displayName(visitor));
        }
        markDirty();
    }

    @Nullable
    private BlockPos findInnSpawnPos(World world, Building inn) {
        BlockPos anchor = inn.getAnchor();
        for (int attempt = 0; attempt < 24; attempt++) {
            BlockPos base = attempt == 0 ? anchor : anchor.add(
                    world.rand.nextInt(9) - 4, world.rand.nextInt(3) - 1, world.rand.nextInt(9) - 4);
            if (!inn.contains(base)) {
                continue;
            }
            for (int dy = 1; dy <= 3; dy++) {
                BlockPos pos = base.up(dy);
                if (!inn.contains(pos)) {
                    continue;
                }
                if (world.isAirBlock(pos) && world.isAirBlock(pos.up())
                        && world.getBlockState(pos.down()).isTopSolid()) {
                    return pos;
                }
            }
        }
        return null;
    }

    private VillagerProfession randomAdventurerProfession(World world) {
        if (ProfessionsMCA.registry != null) {
            List<VillagerProfession> candidates = new ArrayList<>();
            for (ResourceLocation key : ProfessionsMCA.registry.getKeys()) {
                VillagerProfession profession = ProfessionsMCA.registry.getValue(key);
                if (profession == null || profession == ProfessionsMCA.guard
                        || profession == ProfessionsMCA.bandit || profession == ProfessionsMCA.child
                        || profession == ProfessionsMCA.sinister_merchant) {
                    continue;
                }
                candidates.add(profession);
            }
            if (!candidates.isEmpty()) {
                return candidates.get(world.rand.nextInt(candidates.size()));
            }
        }
        return ProfessionsMCA.baker;
    }

    private void tryVillageMarriage(World world, Village village) {
        List<EntityVillagerMCA> residents = getLoadedResidents(world, village);
        if (residents.size() <= 1) {
            return;
        }
        List<EntityVillagerMCA> available = new ArrayList<>();
        for (EntityVillagerMCA resident : residents) {
            if (resident.canMarryVillager()) {
                available.add(resident);
            }
        }
        if (available.size() <= 1
                || available.size() <= residents.size() * (1.0D - MCA.getConfig().villageMarriageThreshold)) {
            return;
        }
        Collections.shuffle(available, world.rand);
        EntityVillagerMCA suitor = available.remove(0);
        FamilyTree tree = FamilyTree.get(world);
        EntityVillagerMCA mate = null;
        for (EntityVillagerMCA candidate : available) {
            if (!suitor.canBeAttractedToVillager(candidate) || areRelatives(tree, suitor, candidate)) {
                continue;
            }
            mate = candidate;
            break;
        }
        if (mate == null) {
            return;
        }
        suitor.marryVillager(mate);
        mate.marryVillager(suitor);
        String suitorName = displayName(suitor);
        String mateName = displayName(mate);
        village.getCivilRegistry().addText("events.marry", suitorName, mateName);
        if (MCA.getConfig().villagerMarriageNotification) {
            broadcastVillage(world, village, "events.marry", suitorName, mateName);
        }
        markDirty();
    }

    private void tryVillageProcreation(World world, Village village) {
        int maxPopulation = village.getMaxPopulation();
        if (maxPopulation <= 0
                || village.getPopulation() >= maxPopulation * MCA.getConfig().villagePopulationThreshold) {
            return;
        }
        List<EntityVillagerMCA> candidates = new ArrayList<>();
        for (EntityVillagerMCA resident : getLoadedResidents(world, village)) {
            if (resident.isChild() || resident.getPregnancy().isPregnant()) {
                continue;
            }
            if (EnumGender.byId(resident.get(EntityVillagerMCA.GENDER)) != EnumGender.FEMALE) {
                continue;
            }
            if (!resident.isMarried()) {
                continue;
            }
            UUID spouseId = resident.get(EntityVillagerMCA.SPOUSE_UUID).or(mca.core.Constants.ZERO_UUID);
            if (!FamilyTreeNode.isValid(spouseId)) {
                continue;
            }
            EntityVillagerMCA spouse = findLoadedVillager(world, spouseId);
            if (spouse == null || spouse.isChild()) {
                continue;
            }
            if (resident.getTraits().hasTrait(Traits.INFERTILE) || spouse.getTraits().hasTrait(Traits.INFERTILE)) {
                continue;
            }
            long time = world.getTotalWorldTime();
            if (!resident.mayProcreateAgain(time) || !spouse.mayProcreateAgain(time)) {
                continue;
            }
            candidates.add(resident);
        }
        if (candidates.isEmpty()) {
            return;
        }
        EntityVillagerMCA mother = candidates.get(world.rand.nextInt(candidates.size()));
        UUID spouseId = mother.get(EntityVillagerMCA.SPOUSE_UUID).or(mca.core.Constants.ZERO_UUID);
        EntityVillagerMCA spouse = findLoadedVillager(world, spouseId);
        if (spouse == null || !mother.getPregnancy().tryStartGestation(spouse)) {
            return;
        }
        mother.markProcreated(world.getTotalWorldTime());
        spouse.markProcreated(world.getTotalWorldTime());
        if (MCA.getConfig().villagerBirthNotification) {
            broadcastVillage(world, village, "events.baby", displayName(mother), displayName(spouse));
        }
        markDirty();
    }

    private boolean areRelatives(FamilyTree tree, EntityVillagerMCA one, EntityVillagerMCA two) {
        if (tree == null || one == null || two == null) {
            return false;
        }
        FamilyTreeNode a = tree.get(one.getUniqueID());
        FamilyTreeNode b = tree.get(two.getUniqueID());
        if (a == null || b == null) {
            return false;
        }
        if (FamilyTreeNode.isValid(a.getFather()) && a.getFather().equals(b.id())) {
            return true;
        }
        if (FamilyTreeNode.isValid(a.getMother()) && a.getMother().equals(b.id())) {
            return true;
        }
        if (FamilyTreeNode.isValid(b.getFather()) && b.getFather().equals(a.id())) {
            return true;
        }
        if (FamilyTreeNode.isValid(b.getMother()) && b.getMother().equals(a.id())) {
            return true;
        }
        return sharesParent(a.getFather(), b.getFather()) || sharesParent(a.getFather(), b.getMother())
                || sharesParent(a.getMother(), b.getFather()) || sharesParent(a.getMother(), b.getMother());
    }

    private boolean sharesParent(UUID one, UUID two) {
        return FamilyTreeNode.isValid(one) && one.equals(two);
    }

    private List<EntityVillagerMCA> getLoadedResidents(World world, Village village) {
        List<EntityVillagerMCA> result = new ArrayList<>();
        for (UUID resident : new ArrayList<>(village.getResidents().keySet())) {
            EntityVillagerMCA villager = findLoadedVillager(world, resident);
            if (villager != null && !villager.isDead) {
                result.add(villager);
            }
        }
        return result;
    }

    private static String displayName(EntityVillagerMCA villager) {
        String name = villager == null ? "" : villager.get(EntityVillagerMCA.VILLAGER_NAME);
        return name == null || name.isEmpty() ? "???" : name;
    }

    private void broadcastVillage(World world, Village village, String key, String... args) {
        double max = village.getRadius() + Village.BORDER_MARGIN;
        for (EntityPlayer player : new ArrayList<>(world.playerEntities)) {
            if (player.getPosition().distanceSq(village.getCenter()) <= max * max) {
                player.sendMessage(new TextComponentTranslation(key, (Object[]) args));
            }
        }
    }

    @Nullable
    private Village resolveVillage(EntityVillagerMCA villager) {
        if (villager == null || villager.world == null || villager.world.isRemote) {
            return null;
        }
        Village village = villages.get(villager.getVillageId());
        if (village == null) {
            village = findNearestVillage(villager.getPosition(), 0);
        }
        if (village == null) {
            registerVillager(villager);
            village = villages.get(villager.getVillageId());
        }
        return village;
    }

    public void recordDeath(EntityVillagerMCA dead, String deathMessage) {
        Village village = resolveVillage(dead);
        if (village == null) {
            return;
        }
        String text = deathMessage == null ? "" : deathMessage;
        if (text.isEmpty()) {
            text = displayName(dead) + " died";
        }
        village.getCivilRegistry().addLiteral(text);
        markDirty();
    }

    public void recordMarriage(EntityVillagerMCA villager, String partnerName) {
        Village village = resolveVillage(villager);
        if (village == null) {
            return;
        }
        village.getCivilRegistry().addText("events.marry", displayName(villager),
                partnerName == null || partnerName.isEmpty() ? "???" : partnerName);
        markDirty();
    }

    public void recordBirth(EntityVillagerMCA mother, @Nullable String otherParentName) {
        Village village = resolveVillage(mother);
        if (village == null) {
            return;
        }
        village.getCivilRegistry().addText("events.baby", displayName(mother),
                otherParentName == null || otherParentName.isEmpty() ? "???" : otherParentName);
        markDirty();
    }

    public void recordPlayerMarriage(EntityPlayer one, EntityPlayer two) {
        if (one == null || two == null || one.world == null || one.world.isRemote) {
            return;
        }
        Village village = PlayerSaveData.get(one).getLastSeenVillage(this);
        if (village == null) {
            village = PlayerSaveData.get(two).getLastSeenVillage(this);
        }
        if (village == null) {
            village = findNearestVillage(one.getPosition(), Village.BORDER_MARGIN);
        }
        if (village == null) {
            return;
        }
        village.getCivilRegistry().addText("events.marry", one.getName(), two.getName());
        markDirty();
    }

    public void recordBirthForPlayer(EntityPlayer player, String motherName, String otherParentName) {
        if (player == null || player.world == null || player.world.isRemote) {
            return;
        }
        Village village = PlayerSaveData.get(player).getLastSeenVillage(this);
        if (village == null) {
            village = findNearestVillage(player.getPosition(), Village.BORDER_MARGIN);
        }
        if (village == null) {
            return;
        }
        village.getCivilRegistry().addText("events.baby", motherName == null || motherName.isEmpty() ? "???" : motherName,
                otherParentName == null || otherParentName.isEmpty() ? "???" : otherParentName);
        markDirty();
    }

    public void scanVillage(World world, Village village) {
        if (world == null || world.isRemote || village == null) {
            return;
        }
        int scanRadius = Math.max(16, Math.min(village.getRadius(), MCA.getConfig().villageScanRadius));
        BlockPos center = village.getCenter();
        int minX = center.getX() - scanRadius;
        int maxX = center.getX() + scanRadius;
        int minZ = center.getZ() - scanRadius;
        int maxZ = center.getZ() + scanRadius;
        int minY = Math.max(0, center.getY() - 24);
        int maxY = Math.min(255, center.getY() + 24);

        Map<BlockPos, Set<String>> relevant = new LinkedHashMap<>();
        int minChunkX = minX >> 4;
        int maxChunkX = maxX >> 4;
        int minChunkZ = minZ >> 4;
        int maxChunkZ = maxZ >> 4;
        for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                if (world.getChunkProvider().getLoadedChunk(cx, cz) == null) {
                    continue;
                }
                int startX = Math.max(minX, cx << 4);
                int endX = Math.min(maxX, (cx << 4) + 15);
                int startZ = Math.max(minZ, cz << 4);
                int endZ = Math.min(maxZ, (cz << 4) + 15);
                for (int x = startX; x <= endX; x++) {
                    for (int z = startZ; z <= endZ; z++) {
                        int dx = x - center.getX();
                        int dz = z - center.getZ();
                        if (dx * dx + dz * dz > scanRadius * scanRadius) {
                            continue;
                        }
                        for (int y = minY; y <= maxY; y++) {
                            BlockPos pos = new BlockPos(x, y, z);
                            IBlockState state = world.getBlockState(pos);
                            Block block = state.getBlock();
                            if (BuildingTypes.isRelevantBlock(block)) {
                                relevant.put(pos, BuildingTypes.getRequirementKeys(block));
                            }
                        }
                    }
                }
            }
        }

        List<BlockPos> remaining = new ArrayList<>(relevant.keySet());
        boolean[] used = new boolean[remaining.size()];
        Map<Integer, Building> oldBuildings = new LinkedHashMap<>(village.getBuildings());
        Set<Integer> usedIds = new HashSet<>();
        List<Building> newBuildings = new ArrayList<>();

        for (int i = 0; i < remaining.size(); i++) {
            if (used[i]) {
                continue;
            }
            List<BlockPos> cluster = new ArrayList<>();
            List<Integer> queue = new ArrayList<>();
            queue.add(i);
            used[i] = true;
            while (!queue.isEmpty()) {
                int index = queue.remove(queue.size() - 1);
                BlockPos pos = remaining.get(index);
                cluster.add(pos);
                for (int j = 0; j < remaining.size(); j++) {
                    if (!used[j] && pos.distanceSq(remaining.get(j)) <= CLUSTER_DISTANCE_SQ) {
                        used[j] = true;
                        queue.add(j);
                    }
                }
            }

            Map<String, Integer> counts = new HashMap<>();
            int beds = 0;
            int sumX = 0;
            int sumY = 0;
            int sumZ = 0;
            BlockPos min = null;
            BlockPos max = null;
            for (BlockPos pos : cluster) {
                Block block = world.getBlockState(pos).getBlock();
                for (String requirement : relevant.get(pos)) {
                    Integer current = counts.get(requirement);
                    counts.put(requirement, current == null ? 1 : current + 1);
                }
                if (block instanceof BlockBed) {
                    beds++;
                }
                sumX += pos.getX();
                sumY += pos.getY();
                sumZ += pos.getZ();
                min = min == null ? pos : new BlockPos(Math.min(min.getX(), pos.getX()),
                        Math.min(min.getY(), pos.getY()), Math.min(min.getZ(), pos.getZ()));
                max = max == null ? pos : new BlockPos(Math.max(max.getX(), pos.getX()),
                        Math.max(max.getY(), pos.getY()), Math.max(max.getZ(), pos.getZ()));
            }
            BuildingType type = BuildingTypes.match(counts);
            if (type == null || min == null || max == null) {
                continue;
            }
            BlockPos roughCenter = new BlockPos(sumX / cluster.size(), sumY / cluster.size(), sumZ / cluster.size());
            BlockPos anchor = roughCenter;
            if (beds > 0) {
                BlockPos bestBed = null;
                double bestDistance = Double.MAX_VALUE;
                for (BlockPos pos : cluster) {
                    if (world.getBlockState(pos).getBlock() instanceof BlockBed) {
                        double distance = pos.distanceSq(roughCenter);
                        if (distance < bestDistance) {
                            bestDistance = distance;
                            bestBed = pos;
                        }
                    }
                }
                if (bestBed != null) {
                    anchor = bestBed;
                }
            }
            int margin = type.getMargin();
            BlockPos expandedMin = min.add(-margin, -2, -margin);
            BlockPos expandedMax = max.add(margin, 4, margin);

            int buildingId = -1;
            for (Building old : oldBuildings.values()) {
                if (usedIds.contains(old.getId()) || !old.getType().equals(type.getName())) {
                    continue;
                }
                if (old.getAnchor().distanceSq(anchor) <= SCAN_DISTANCE_SQ) {
                    buildingId = old.getId();
                    break;
                }
            }
            if (buildingId < 0) {
                buildingId = village.getNextBuildingId();
            }
            usedIds.add(buildingId);
            List<Room> rooms = RoomDetector.detect(world, expandedMin, expandedMax, anchor);
            newBuildings.add(new Building(buildingId, type.getName(), anchor, expandedMin, expandedMax, beds, rooms));
        }

        village.replaceBuildings(mergeGroupedBuildings(newBuildings));
        village.setLastScanTime(world.getTotalWorldTime());
        assignHomes(world, village);
        markDirty();
    }

    /**
     * 合并 grouped 类型（如墓园、城镇中心）在 mergeRange 范围内的相邻建筑。
     */
    private List<Building> mergeGroupedBuildings(List<Building> buildings) {
        List<Building> result = new ArrayList<>(buildings);
        boolean changed = true;
        while (changed) {
            changed = false;
            outer:
            for (int i = 0; i < result.size(); i++) {
                Building one = result.get(i);
                BuildingType type = one.getTypeDefinition();
                if (type == null || !type.isGrouped() || type.getMergeRange() <= 0) {
                    continue;
                }
                double rangeSq = (double) type.getMergeRange() * type.getMergeRange();
                for (int j = i + 1; j < result.size(); j++) {
                    Building two = result.get(j);
                    if (!one.getType().equals(two.getType())) {
                        continue;
                    }
                    if (one.getAnchor().distanceSq(two.getAnchor()) > rangeSq) {
                        continue;
                    }
                    BlockPos min = new BlockPos(
                            Math.min(one.getMin().getX(), two.getMin().getX()),
                            Math.min(one.getMin().getY(), two.getMin().getY()),
                            Math.min(one.getMin().getZ(), two.getMin().getZ()));
                    BlockPos max = new BlockPos(
                            Math.max(one.getMax().getX(), two.getMax().getX()),
                            Math.max(one.getMax().getY(), two.getMax().getY()),
                            Math.max(one.getMax().getZ(), two.getMax().getZ()));
                    List<Room> mergedRooms = new ArrayList<>(one.getRooms());
                    mergedRooms.addAll(two.getRooms());
                    result.set(i, new Building(one.getId(), one.getType(), one.getAnchor(), min, max,
                            one.getBeds() + two.getBeds(), mergedRooms));
                    result.remove(j);
                    changed = true;
                    break outer;
                }
            }
        }
        return result;
    }

    private void assignHomes(World world, Village village) {
        for (UUID resident : new ArrayList<>(village.getResidents().keySet())) {
            EntityVillagerMCA villager = findLoadedVillager(world, resident);
            BlockPos currentHome = village.getResidentHome(resident);
            Building currentBuilding = null;
            if (currentHome != null) {
                for (Building building : village.getBuildings().values()) {
                    if (building.contains(currentHome)) {
                        currentBuilding = building;
                        break;
                    }
                }
            }
            if (currentBuilding == null) {
                BlockPos reference = villager != null ? villager.getPosition() : village.getCenter();
                Building best = village.findNearestBedBuilding(reference);
                if (best != null) {
                    village.setResidentHome(resident, best.getAnchor());
                    if (villager != null) {
                        villager.setVillageHome(best.getAnchor());
                    }
                }
            }
        }
    }

    @Nullable
    private EntityVillagerMCA findLoadedVillager(World world, UUID uuid) {
        for (Entity entity : world.loadedEntityList) {
            if (entity instanceof EntityVillagerMCA && entity.getUniqueID().equals(uuid)) {
                return (EntityVillagerMCA) entity;
            }
        }
        return null;
    }
}
