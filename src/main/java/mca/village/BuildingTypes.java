package mca.village;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mca.blocks.BlockHeadstone;
import mca.core.MCA;
import mca.core.minecraft.BlocksMCA;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBed;
import net.minecraft.init.Blocks;
import net.minecraft.util.ResourceLocation;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Built-in port of the high-version building_types data.
 * High-version blocks are resolved against vanilla first and then RetroFuture namespaces.
 */
public final class BuildingTypes {
    private static final Map<String, BuildingType> TYPES = new LinkedHashMap<>();
    private static final Map<Block, Set<String>> BLOCK_REQUIREMENTS = new HashMap<>();
    private static boolean initialized;

    private BuildingTypes() {
    }

    private static void register(String name, int margin, String color, int priority, boolean visible, boolean noBeds,
                                 boolean icon, int iconU, int iconV, boolean grouped, int mergeRange,
                                 Object... requirements) {
        Map<String, Integer> blocks = new LinkedHashMap<>();
        for (int i = 0; i + 1 < requirements.length; i += 2) {
            blocks.put((String) requirements[i], (Integer) requirements[i + 1]);
        }
        TYPES.put(name, new BuildingType(name, margin, color, priority, visible, noBeds, icon, iconU, iconV,
                grouped, mergeRange, blocks));
    }

    static {
        register("armorer", 0, "ffaaaaaa", 1, false, false, false, 0, 0, false, 0,
                "minecraft:blast_furnace", 1);
        register("armory", 0, "ffcccccc", 4, true, false, false, 3, 0, false, 0,
                "minecraft:smithing_table", 1, "minecraft:grindstone", 1, "#mca:anvils", 1);
        register("bakery", 0, "ffaaaaaa", 1, false, false, false, 0, 0, false, 0,
                "minecraft:cake", 1, "minecraft:smoker", 1);
        register("big_house", 0, "ff03fca1", 3, true, false, false, 4, 1, false, 0,
                "#minecraft:beds", 4);
        register("blacksmith", 0, "ffff6666", 4, true, false, false, 0, 1, false, 0,
                "minecraft:grindstone", 1, "minecraft:blast_furnace", 2, "#mca:anvils", 1);
        register("blocked", 0, "22AAAAAA", 0, false, true, false, 0, 0, false, 0,
                "blocked", 1);
        register("bookkeeper", 0, "ffaaaaaa", 1, false, false, false, 0, 0, false, 0,
                "minecraft:lectern", 1);
        register("building", 0, "ffdddddd", 0, false, false, false, 0, 0, false, 0);
        register("butcher", 0, "ffaaaaaa", 1, false, false, false, 0, 0, false, 0,
                "minecraft:smoker", 1);
        register("cartographer", 0, "ffaaaaaa", 1, false, false, false, 0, 0, false, 0,
                "minecraft:cartography_table", 1);
        register("fishermans_hut", 0, "ffaaaaaa", 1, false, false, false, 0, 0, false, 0,
                "minecraft:barrel", 1);
        register("fletcher", 0, "ffaaaaaa", 1, false, false, false, 0, 0, false, 0,
                "minecraft:fletching_table", 1);
        register("graveyard", 8, "ffff00ff", 0, true, false, true, 0, 0, true, 24,
                "#mca:tombstones", 3);
        register("house", 0, "ffffffff", 1, false, false, false, 4, 1, false, 0,
                "#minecraft:beds", 1);
        register("infirmary", 0, "ffff00ff", 4, true, true, false, 7, 1, false, 0,
                "minecraft:brewing_stand", 1, "#minecraft:cauldrons", 1,
                "#minecraft:beds", 1, "#minecraft:flower_pots", 1);
        register("inn", 0, "ffffff00", 4, true, true, false, 5, 1, false, 0,
                "#minecraft:beds", 4, "minecraft:jukebox", 1, "minecraft:smoker", 1);
        register("leatherworker", 0, "ffaaaaaa", 1, false, false, false, 0, 0, false, 0,
                "#minecraft:cauldrons", 1);
        register("library", 0, "ffff00cc", 4, true, false, false, 7, 0, false, 0,
                "minecraft:bookshelf", 32, "minecraft:lectern", 1);
        register("mason", 0, "ffaaaaaa", 1, false, false, false, 0, 0, false, 0,
                "minecraft:stonecutter", 1);
        register("music_store", 0, "ffcc66ff", 5, true, false, false, 1, 1, false, 0,
                "minecraft:jukebox", 1, "minecraft:note_block", 2, "#mca:chests", 1);
        register("prison", 0, "ff888888", 4, true, false, false, 6, 1, false, 0,
                "#mca:iron_bars", 8, "#mca:iron_doors", 1, "#minecraft:beds", 1);
        register("storage", 0, "ff5599ff", 4, true, false, false, 3, 1, false, 0,
                "minecraft:lectern", 1, "#mca:chests", 4);
        register("toolsmith", 0, "ffaaaaaa", 1, false, false, false, 0, 0, false, 0,
                "minecraft:smithing_table", 1);
        register("town_center", 8, "ffff00ff", 0, false, false, true, 1, 0, true, 32,
                "#mca:town_center", 1);
        register("weaponsmith", 0, "ffaaaaaa", 1, false, false, false, 0, 0, false, 0,
                "minecraft:grindstone", 1);
        register("weaving_mill", 0, "ffaaaaaa", 1, false, false, false, 0, 0, false, 0,
                "minecraft:loom", 1);
    }

    public static BuildingType getByName(String name) {
        ensureInitialized();
        return name == null ? null : TYPES.get(name);
    }

    public static List<BuildingType> getTypes() {
        ensureInitialized();
        return new ArrayList<>(TYPES.values());
    }

    public static boolean isRelevantBlock(Block block) {
        ensureInitialized();
        return BLOCK_REQUIREMENTS.containsKey(block);
    }

    public static Set<String> getRequirementKeys(Block block) {
        ensureInitialized();
        Set<String> keys = BLOCK_REQUIREMENTS.get(block);
        return keys == null ? Collections.<String>emptySet() : keys;
    }

    public static BuildingType match(Map<String, Integer> counts) {
        ensureInitialized();
        int bedCount = counts.containsKey("#minecraft:beds") ? counts.get("#minecraft:beds") : 0;
        BuildingType best = null;
        int bestScore = Integer.MIN_VALUE;
        for (BuildingType type : TYPES.values()) {
            if (type.getMinBlocks() <= 0 || !type.matches(counts)) {
                continue;
            }
            boolean homeType = "house".equals(type.getName()) || "big_house".equals(type.getName())
                    || "inn".equals(type.getName());
            if (bedCount > 0 && !homeType && type.getPriority() <= 1 && !type.isVisible()) {
                continue;
            }
            int score = type.getPriority() * 10000 + type.getBlocks().size() * 100 + type.getMinBlocks();
            if (score > bestScore || (score == bestScore && best != null
                    && type.getName().compareTo(best.getName()) < 0)) {
                bestScore = score;
                best = type;
            }
        }
        return best;
    }

    /**
     * 返回所有满足方块需求且允许被多态选择的建筑类型，按优先级与匹配度排序。
     */
    public static List<String> getMatchingTypes(Map<String, Integer> counts) {
        ensureInitialized();
        int bedCount = counts.containsKey("#minecraft:beds") ? counts.get("#minecraft:beds") : 0;
        final Map<String, Integer> scores = new LinkedHashMap<>();
        List<String> matches = new ArrayList<>();
        for (BuildingType type : TYPES.values()) {
            if (type.getMinBlocks() <= 0 || "blocked".equals(type.getName()) || !type.matches(counts)) {
                continue;
            }
            boolean homeType = "house".equals(type.getName()) || "big_house".equals(type.getName())
                    || "inn".equals(type.getName());
            if (bedCount > 0 && !homeType && type.getPriority() <= 1 && !type.isVisible()) {
                continue;
            }
            matches.add(type.getName());
            scores.put(type.getName(), type.getPriority() * 10000 + type.getBlocks().size() * 100 + type.getMinBlocks());
        }
        Collections.sort(matches, new Comparator<String>() {
            @Override
            public int compare(String a, String b) {
                int scoreA = scores.containsKey(a) ? scores.get(a) : 0;
                int scoreB = scores.containsKey(b) ? scores.get(b) : 0;
                if (scoreA != scoreB) {
                    return scoreB - scoreA;
                }
                return a.compareTo(b);
            }
        });
        return matches;
    }

    /**
     * 返回目录里可选择的所有非隐藏建筑类型。
     */
    public static List<String> getSelectableTypes() {
        ensureInitialized();
        List<BuildingType> sorted = new ArrayList<>(TYPES.values());
        Collections.sort(sorted, new Comparator<BuildingType>() {
            @Override
            public int compare(BuildingType a, BuildingType b) {
                if (a.getPriority() != b.getPriority()) {
                    return b.getPriority() - a.getPriority();
                }
                return a.getName().compareTo(b.getName());
            }
        });
        List<String> names = new ArrayList<>();
        for (BuildingType type : sorted) {
            if ("blocked".equals(type.getName()) || "building".equals(type.getName())) {
                continue;
            }
            if (type.isVisible() || "house".equals(type.getName()) || "big_house".equals(type.getName())) {
                names.add(type.getName());
            }
        }
        if (names.isEmpty()) {
            names.add("house");
        }
        return names;
    }

    /**
     * 供 BuildingPolymorph 界面使用：优先使用建筑当前匹配类型，没有匹配时返回可选类型列表。
     */
    public static List<String> getPolymorphChoices(Map<String, Integer> counts, String currentType) {
        List<String> choices = new ArrayList<>();
        if (currentType != null && !currentType.isEmpty() && !"blocked".equals(currentType)
                && !"building".equals(currentType) && getByName(currentType) != null) {
            choices.add(currentType);
        }
        for (String match : getMatchingTypes(counts)) {
            if (!choices.contains(match)) {
                choices.add(match);
            }
        }
        for (String selectable : getSelectableTypes()) {
            if (!choices.contains(selectable)) {
                choices.add(selectable);
            }
        }
        return choices;
    }

    private static synchronized void ensureInitialized() {
        if (initialized) {
            return;
        }
        initialized = true;
        loadExternalTypes();
        for (BuildingType type : TYPES.values()) {
            for (String requirement : type.getBlocks().keySet()) {
                if ("blocked".equals(requirement)) {
                    continue;
                }
                if (requirement.startsWith("#")) {
                    registerTagRequirement(requirement);
                } else {
                    Block block = resolveHighBlock(requirement);
                    if (block != null) {
                        addRequirement(block, requirement);
                    }
                }
            }
        }
    }

    /**
     * 从 config/mca/building_types/*.json 加载或覆盖建筑类型定义，格式与高版本数据包一致。
     */
    private static void loadExternalTypes() {
        File directory = new File("config/mca/building_types");
        if (!directory.isDirectory()) {
            return;
        }
        File[] files = directory.listFiles();
        if (files == null) {
            return;
        }
        Arrays.sort(files, new Comparator<File>() {
            @Override
            public int compare(File one, File two) {
                return one.getName().compareToIgnoreCase(two.getName());
            }
        });
        for (File file : files) {
            if (!file.isFile() || !file.getName().toLowerCase().endsWith(".json")) {
                continue;
            }
            FileInputStream stream = null;
            try {
                stream = new FileInputStream(file);
                InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8);
                JsonElement root = new JsonParser().parse(reader);
                if (root == null || !root.isJsonObject()) {
                    continue;
                }
                JsonObject obj = root.getAsJsonObject();
                String name = obj.has("name")
                        ? obj.get("name").getAsString()
                        : file.getName().substring(0, file.getName().length() - 5);
                Map<String, Integer> blocks = new LinkedHashMap<>();
                if (obj.has("blocks") && obj.get("blocks").isJsonObject()) {
                    for (Map.Entry<String, JsonElement> entry : obj.getAsJsonObject("blocks").entrySet()) {
                        if (!entry.getValue().isJsonPrimitive()) {
                            continue;
                        }
                        int count = entry.getValue().getAsInt();
                        if (count > 0) {
                            blocks.put(entry.getKey(), count);
                        }
                    }
                }
                BuildingType type = new BuildingType(
                        name,
                        getInt(obj, "margin", 0),
                        getString(obj, "color", "ffffffff"),
                        getInt(obj, "priority", 0),
                        getBoolean(obj, "visible", false),
                        getBoolean(obj, "noBeds", false),
                        getBoolean(obj, "icon", false),
                        getInt(obj, "iconU", 0),
                        getInt(obj, "iconV", 0),
                        getBoolean(obj, "grouped", false),
                        getInt(obj, "mergeRange", 0),
                        blocks);
                TYPES.put(name, type);
            } catch (Exception e) {
                MCA.getLog().error("Failed to load building type definition " + file.getName(), e);
            } finally {
                if (stream != null) {
                    try {
                        stream.close();
                    } catch (Exception ignored) {
                    }
                }
            }
        }
    }

    private static int getInt(JsonObject obj, String key, int fallback) {
        return obj.has(key) && obj.get(key).isJsonPrimitive() ? obj.get(key).getAsInt() : fallback;
    }

    private static boolean getBoolean(JsonObject obj, String key, boolean fallback) {
        return obj.has(key) && obj.get(key).isJsonPrimitive() ? obj.get(key).getAsBoolean() : fallback;
    }

    private static String getString(JsonObject obj, String key, String fallback) {
        return obj.has(key) && obj.get(key).isJsonPrimitive() ? obj.get(key).getAsString() : fallback;
    }

    private static void addRequirement(Block block, String requirement) {
        Set<String> keys = BLOCK_REQUIREMENTS.get(block);
        if (keys == null) {
            keys = new LinkedHashSet<>();
            BLOCK_REQUIREMENTS.put(block, keys);
        }
        keys.add(requirement);
    }

    private static void registerTagRequirement(String tag) {
        for (Block block : Block.REGISTRY) {
            if (matchesTag(tag, block)) {
                addRequirement(block, tag);
            }
        }
    }

    private static boolean matchesTag(String tag, Block block) {
        if ("#minecraft:beds".equals(tag)) {
            return block instanceof BlockBed;
        }
        if ("#minecraft:cauldrons".equals(tag)) {
            return block == Blocks.CAULDRON;
        }
        if ("#minecraft:flower_pots".equals(tag)) {
            return block == Blocks.FLOWER_POT;
        }
        if ("#mca:anvils".equals(tag)) {
            return block == Blocks.ANVIL;
        }
        if ("#mca:chests".equals(tag)) {
            return block == Blocks.CHEST || block == Blocks.TRAPPED_CHEST;
        }
        if ("#mca:iron_bars".equals(tag)) {
            return block == Blocks.IRON_BARS;
        }
        if ("#mca:iron_doors".equals(tag)) {
            return block == Blocks.IRON_DOOR;
        }
        if ("#mca:tombstones".equals(tag)) {
            if (block == BlocksMCA.TOMBSTONE) {
                return true;
            }
            for (BlockHeadstone headstone : BlocksMCA.getHeadstones().values()) {
                if (block == headstone) {
                    return true;
                }
            }
            return false;
        }
        if ("#mca:town_center".equals(tag)) {
            Block bell = resolveHighBlock("minecraft:bell");
            return block == Blocks.EMERALD_BLOCK || (bell != null && block == bell);
        }
        return false;
    }

    private static Block resolveHighBlock(String highId) {
        String name = highId.startsWith("#") ? highId.substring(1) : highId;
        int colon = name.indexOf(':');
        String path = colon >= 0 ? name.substring(colon + 1) : name;
        String namespace = colon >= 0 ? name.substring(0, colon) : "minecraft";
        if ("minecraft".equals(namespace) || "mca".equals(namespace)) {
            Block direct = lookup("minecraft", path);
            if (direct != null) {
                return direct;
            }
        }
        String[] namespaces = {"retrofuturevillageandpillage", "retrofuturecore", "futuremc", "retrofuture"};
        for (String candidate : namespaces) {
            Block block = lookup(candidate, path);
            if (block != null) {
                return block;
            }
        }
        if (!"minecraft".equals(namespace)) {
            Block exact = lookup(namespace, path);
            if (exact != null) {
                return exact;
            }
        }
        return fallbackBlock(path);
    }

    private static Block lookup(String namespace, String path) {
        return Block.REGISTRY.getObject(new ResourceLocation(namespace, path));
    }

    private static Block fallbackBlock(String path) {
        switch (path) {
            case "blast_furnace":
            case "smoker":
                return Blocks.FURNACE;
            case "smithing_table":
            case "grindstone":
                return Blocks.ANVIL;
            case "stonecutter":
            case "cartography_table":
            case "fletching_table":
            case "loom":
                return Blocks.CRAFTING_TABLE;
            case "lectern":
                return Blocks.BOOKSHELF;
            case "barrel":
                return Blocks.CHEST;
            case "bell":
                return Blocks.EMERALD_BLOCK;
            default:
                return null;
        }
    }
}
