package mca.compat;

import mca.core.MCA;
import mca.entity.EntityVillagerMCA;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import com.google.common.base.Optional;
import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * RetroFuture+ 统一兼容入口：
 * 1. 高版本（1.13+）方块/物品 ID 解析：优先调用 RetroFuture 各模块已注册的方块/物品，
 *    再回退到 1.12.2 原版方块及 meta / blockstate 映射，供蓝图建造、预览、需求展示使用；
 * 2. RetroFuture Village & Pillage 的 Java API：袭击、掠夺者、弩与灾厄村民。
 */
public final class RetroFutureCompat {
    public static final String MODID = "retrofuturevillageandpillage";

    /** 高版本方块/物品兼容解析（蓝图、建筑需求、材料列表共用）：RetroFuture 各模块及常见旧命名空间，按优先级查找。 */
    public static final String[] RETROFUTURE_NAMESPACES = {
            "retrofuturevillageandpillage",
            "retrofuturecore",
            "retrofuturenetherupdate",
            "retrofuturelushcave",
            "retrofuturetrailsandtales",
            "retrofuturethewildupdate",
            "retrofutureupdateaquatic",
            "retrofuturebuzzybees",
            "retrofuturegamedrops",
            "retrofuturetrickytrials",
            "futuremc",
            "retrofuture"
    };

    private static final String[] WOODS = {"oak", "spruce", "birch", "jungle", "acacia", "dark_oak"};
    private static final Block[] WOOD_FENCES = {
            Blocks.OAK_FENCE, Blocks.SPRUCE_FENCE, Blocks.BIRCH_FENCE,
            Blocks.JUNGLE_FENCE, Blocks.ACACIA_FENCE, Blocks.DARK_OAK_FENCE
    };
    private static final Block[] WOOD_FENCE_GATES = {
            Blocks.OAK_FENCE_GATE, Blocks.SPRUCE_FENCE_GATE, Blocks.BIRCH_FENCE_GATE,
            Blocks.JUNGLE_FENCE_GATE, Blocks.ACACIA_FENCE_GATE, Blocks.DARK_OAK_FENCE_GATE
    };
    private static final Block[] WOOD_DOORS = {
            Blocks.OAK_DOOR, Blocks.SPRUCE_DOOR, Blocks.BIRCH_DOOR,
            Blocks.JUNGLE_DOOR, Blocks.ACACIA_DOOR, Blocks.DARK_OAK_DOOR
    };
    private static final String[] COLORS = {
            "white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
            "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"
    };

    private static final Map<String, IBlockState> STATE_CACHE = new ConcurrentHashMap<>();


    /** 解析方块（仅返回方块类型）。 */
    public static Block resolveBlock(String rawId, int legacyMeta) {
        IBlockState state = resolveBlockState(rawId, legacyMeta);
        return state == null ? null : state.getBlock();
    }

    /** 解析方块（使用默认 meta 0）。 */
    public static Block resolveBlock(String rawId) {
        return resolveBlock(rawId, 0);
    }

    /**
     * 把调色板条目解析为 1.12.2 方块状态。
     * 支持 "minecraft:oak_stairs[facing=north,half=bottom]"、"white_wool"、
     * "#minecraft:planks"、"retrofuturecore:bell" 以及旧的 "minecraft:log" + meta。
     */
    public static IBlockState resolveBlockState(String rawId, int legacyMeta) {
        if (rawId == null) {
            return null;
        }
        String trimmed = rawId.trim();
        if (trimmed.isEmpty()) {
            return null;
        }

        String cacheKey = trimmed + '@' + legacyMeta;
        IBlockState cached = STATE_CACHE.get(cacheKey);
        if (cached != null) {
            return cached;
        }

        String base = trimmed;
        Map<String, String> props = Collections.emptyMap();
        int bracket = trimmed.indexOf('[');
        if (bracket >= 0) {
            base = trimmed.substring(0, bracket).trim();
            int end = trimmed.lastIndexOf(']');
            if (end < bracket) {
                end = trimmed.length();
            }
            props = parseProperties(trimmed.substring(bracket + 1, end));
        }
        if (base.isEmpty()) {
            return null;
        }

        if (base.startsWith("#")) {
            IBlockState tagged = resolveTag(base.substring(1).toLowerCase(Locale.ENGLISH), props, legacyMeta);
            if (tagged != null) {
                STATE_CACHE.put(cacheKey, tagged);
            }
            return tagged;
        }

        String namespace = "minecraft";
        String path = base.toLowerCase(Locale.ENGLISH);
        int colon = path.indexOf(':');
        if (colon >= 0) {
            namespace = path.substring(0, colon);
            path = path.substring(colon + 1);
        }

        IBlockState result = null;
        Block direct = lookupBlock(namespace, path);
        if (direct != null) {
            result = applyBaseState(direct, legacyMeta, props);
        } else {
            if ("minecraft".equals(namespace) || "mca".equals(namespace)) {
                Block retro = lookupRetroFutureBlock(path);
                if (retro != null) {
                    result = applyBaseState(retro, legacyMeta, props);
                }
                if (result == null) {
                    result = resolveModernMinecraft(path, props, legacyMeta);
                }
            } else {
                Block vanilla = lookupBlock("minecraft", path);
                if (vanilla != null) {
                    result = applyBaseState(vanilla, legacyMeta, props);
                }
                if (result == null) {
                    Block retro = lookupRetroFutureBlock(path);
                    if (retro != null) {
                        result = applyBaseState(retro, legacyMeta, props);
                    }
                }
                if (result == null) {
                    result = resolveModernMinecraft(path, props, legacyMeta);
                }
            }
        }

        if (result == null) {
            result = fallbackState(path, props);
        }
        if (result != null && result.getBlock() != Blocks.AIR) {
            STATE_CACHE.put(cacheKey, result);
            return result;
        }
        return null;
    }

    /**
     * 把高版本物品 ID 解析为 1.12.2/RetroFuture 的物品栈。
     * 蓝图材料目录、建筑需求展示等处统一走这里。
     */
    public static ItemStack resolveItemStack(String rawId) {
        if (rawId == null) {
            return null;
        }
        String trimmed = rawId.trim();
        if (trimmed.isEmpty() || trimmed.startsWith("#")) {
            return null;
        }

        int bracket = trimmed.indexOf('[');
        String idPart = bracket >= 0 ? trimmed.substring(0, bracket).trim() : trimmed;
        if (idPart.isEmpty()) {
            return null;
        }

        String namespace = "minecraft";
        String path = idPart.toLowerCase(Locale.ENGLISH);
        int colon = path.indexOf(':');
        if (colon >= 0) {
            namespace = path.substring(0, colon);
            path = path.substring(colon + 1);
        }

        ItemStack direct = lookupItem(namespace, path);
        if (direct != null) {
            return direct;
        }
        if ("minecraft".equals(namespace) || "mca".equals(namespace)) {
            ItemStack retro = lookupRetroFutureItem(path);
            if (retro != null) {
                return retro;
            }
            ItemStack vanillaItem = lookupItem("minecraft", path);
            if (vanillaItem != null) {
                return vanillaItem;
            }
        } else {
            ItemStack vanillaItem = lookupItem("minecraft", path);
            if (vanillaItem != null) {
                return vanillaItem;
            }
            ItemStack retro = lookupRetroFutureItem(path);
            if (retro != null) {
                return retro;
            }
        }

        ItemStack alias = resolveItemAlias(path);
        if (alias != null) {
            return alias;
        }

        IBlockState state = resolveBlockState(trimmed, 0);
        if (state != null && state.getBlock() != Blocks.AIR) {
            Item item = Item.getItemFromBlock(state.getBlock());
            if (item != Items.AIR) {
                int meta = state.getBlock().getMetaFromState(state) & 15;
                return new ItemStack(item, 1, meta);
            }
        }
        return null;
    }

    private static IBlockState resolveTag(String tag, Map<String, String> props, int legacyMeta) {
        String path = tag;
        int colon = tag.indexOf(':');
        if (colon >= 0) {
            path = tag.substring(colon + 1);
        }
        switch (path) {
            case "planks":
                return applyBaseState(Blocks.PLANKS, legacyMeta, props);
            case "logs":
            case "log":
                return applyBaseState(Blocks.LOG, legacyMeta, props);
            case "leaves":
                return applyBaseState(Blocks.LEAVES, legacyMeta, props);
            case "saplings":
                return applyBaseState(Blocks.SAPLING, legacyMeta, props);
            case "wool":
                return applyBaseState(Blocks.WOOL, legacyMeta, props);
            case "wool_carpets":
            case "carpets":
                return applyBaseState(Blocks.CARPET, legacyMeta, props);
            case "beds":
                return applyBaseState(Blocks.BED, legacyMeta, props);
            case "stone_bricks":
                return applyBaseState(Blocks.STONEBRICK, legacyMeta, props);
            case "slabs":
                return applyBaseState(Blocks.STONE_SLAB, legacyMeta, props);
            case "stairs":
                return applyBaseState(Blocks.STONE_STAIRS, legacyMeta, props);
            case "walls":
                return applyBaseState(Blocks.COBBLESTONE_WALL, legacyMeta, props);
            case "fences":
                return applyBaseState(Blocks.OAK_FENCE, legacyMeta, props);
            case "fence_gates":
                return applyBaseState(Blocks.OAK_FENCE_GATE, legacyMeta, props);
            case "doors":
                return applyBaseState(Blocks.OAK_DOOR, legacyMeta, props);
            case "trapdoors":
                return applyBaseState(Blocks.TRAPDOOR, legacyMeta, props);
            case "buttons":
                return applyBaseState(Blocks.STONE_BUTTON, legacyMeta, props);
            case "pressure_plates":
                return applyBaseState(Blocks.STONE_PRESSURE_PLATE, legacyMeta, props);
            case "signs":
                return applyBaseState(Blocks.STANDING_SIGN, legacyMeta, props);
            case "flowers":
            case "small_flowers":
                return applyBaseState(Blocks.YELLOW_FLOWER, legacyMeta, props);
            case "glass":
                return applyBaseState(Blocks.GLASS, legacyMeta, props);
            default:
                return null;
        }
    }

    private static IBlockState applyBaseState(Block block, int legacyMeta, Map<String, String> props) {
        if (props.isEmpty()) {
            return block.getStateFromMeta(legacyMeta & 15);
        }
        return applyProperties(block.getDefaultState(), props);
    }

    private static IBlockState applyLegacyAndProperties(Block block, int meta, Map<String, String> props) {
        IBlockState state = block.getStateFromMeta(meta & 15);
        return props.isEmpty() ? state : applyProperties(state, props);
    }

    private static IBlockState applyProperties(IBlockState start, Map<String, String> props) {
        IBlockState state = start;
        Block block = state.getBlock();
        for (Map.Entry<String, String> entry : props.entrySet()) {
            String key = entry.getKey();
            String value = entry.getValue();
            if (value == null || value.isEmpty()) {
                continue;
            }
            if ("type".equals(key) && ("top".equals(value) || "bottom".equals(value))
                    && block.getBlockState().getProperty("half") != null) {
                key = "half";
            }
            IProperty<?> property = block.getBlockState().getProperty(key);
            if (property == null) {
                continue;
            }
            state = withProperty(state, property, value);
        }
        return state;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static IBlockState withProperty(IBlockState state, IProperty property, String rawValue) {
        String value = rawValue.toLowerCase(Locale.ENGLISH);
        Optional parsed = property.parseValue(value);
        if (!parsed.isPresent()) {
            parsed = property.parseValue(rawValue);
        }
        if (!parsed.isPresent()) {
            parsed = property.parseValue(value.toUpperCase(Locale.ENGLISH));
        }
        if (parsed.isPresent()) {
            return state.withProperty(property, (Comparable) parsed.get());
        }
        return state;
    }

    private static Map<String, String> parseProperties(String text) {
        if (text == null || text.trim().isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, String> props = new LinkedHashMap<>();
        for (String part : text.split(",")) {
            int eq = part.indexOf('=');
            if (eq <= 0 || eq >= part.length() - 1) {
                continue;
            }
            String key = part.substring(0, eq).trim().toLowerCase(Locale.ENGLISH);
            String value = part.substring(eq + 1).trim().toLowerCase(Locale.ENGLISH);
            if (!key.isEmpty() && !value.isEmpty()) {
                props.put(key, value);
            }
        }
        return props;
    }

    private static Block lookupBlock(String namespace, String path) {
        try {
            Block block = Block.REGISTRY.getObject(new ResourceLocation(namespace, path));
            return block == Blocks.AIR ? null : block;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static Block lookupRetroFutureBlock(String path) {
        for (String namespace : RETROFUTURE_NAMESPACES) {
            Block block = lookupBlock(namespace, path);
            if (block != null) {
                return block;
            }
        }
        return null;
    }

    private static ItemStack lookupItem(String namespace, String path) {
        try {
            Item item = Item.REGISTRY.getObject(new ResourceLocation(namespace, path));
            if (item != null && item != Items.AIR) {
                return new ItemStack(item);
            }
        } catch (RuntimeException ignored) {
        }
        return null;
    }

    private static ItemStack lookupRetroFutureItem(String path) {
        for (String namespace : RETROFUTURE_NAMESPACES) {
            ItemStack stack = lookupItem(namespace, path);
            if (stack != null) {
                return stack;
            }
        }
        return null;
    }

    private static int colorIndex(String path) {
        for (int i = 0; i < COLORS.length; i++) {
            if (path.startsWith(COLORS[i] + "_")) {
                return i;
            }
        }
        return -1;
    }

    private static int slabHalfBit(Map<String, String> props) {
        String type = props.get("type");
        return "top".equals(type) ? 8 : 0;
    }

    private static int wallTorchMeta(Map<String, String> props) {
        String facing = props.get("facing");
        if ("north".equals(facing)) {
            return 4;
        }
        if ("south".equals(facing)) {
            return 3;
        }
        if ("east".equals(facing)) {
            return 1;
        }
        if ("west".equals(facing)) {
            return 2;
        }
        return 5;
    }

    /** 1.13+ 原版扁平化方块名 → 1.12.2 原版方块状态。 */
    private static IBlockState resolveModernMinecraft(String path, Map<String, String> props, int legacyMeta) {
        // 六种木材的扁平化名称
        for (int i = 0; i < WOODS.length; i++) {
            String wood = WOODS[i];
            String core = path.startsWith("stripped_") ? path.substring("stripped_".length()) : path;
            if (core.equals(wood + "_log") || core.equals(wood + "_wood")) {
                return applyLegacyAndProperties(Blocks.LOG, i, props);
            }
            if (path.equals(wood + "_planks")) {
                return applyLegacyAndProperties(Blocks.PLANKS, i, props);
            }
            if (path.equals(wood + "_leaves")) {
                return applyLegacyAndProperties(Blocks.LEAVES, i, props);
            }
            if (path.equals(wood + "_sapling")) {
                return applyLegacyAndProperties(Blocks.SAPLING, i, props);
            }
            if (path.equals(wood + "_slab")) {
                return applyLegacyAndProperties(Blocks.WOODEN_SLAB, i | slabHalfBit(props), props);
            }
            if (path.equals(wood + "_double_slab")) {
                return Blocks.DOUBLE_WOODEN_SLAB.getStateFromMeta(i);
            }
            if (path.equals(wood + "_fence")) {
                return applyLegacyAndProperties(WOOD_FENCES[i], 0, props);
            }
            if (path.equals(wood + "_fence_gate")) {
                return applyLegacyAndProperties(WOOD_FENCE_GATES[i], 0, props);
            }
            if (path.equals(wood + "_door")) {
                return applyLegacyAndProperties(WOOD_DOORS[i], 0, props);
            }
            if (path.equals(wood + "_trapdoor")) {
                return applyLegacyAndProperties(Blocks.TRAPDOOR, 0, props);
            }
            if (path.equals(wood + "_button")) {
                return applyLegacyAndProperties(Blocks.WOODEN_BUTTON, 0, props);
            }
            if (path.equals(wood + "_pressure_plate")) {
                return applyLegacyAndProperties(Blocks.WOODEN_PRESSURE_PLATE, 0, props);
            }
            if (path.equals(wood + "_sign")) {
                return applyLegacyAndProperties(Blocks.STANDING_SIGN, 0, props);
            }
            if (path.equals(wood + "_wall_sign")) {
                return applyLegacyAndProperties(Blocks.WALL_SIGN, 0, props);
            }
        }

        // 16 种颜色的扁平化名称
        int color = colorIndex(path);
        if (color >= 0) {
            if (path.endsWith("_wool")) {
                return applyLegacyAndProperties(Blocks.WOOL, color, props);
            }
            if (path.endsWith("_carpet")) {
                return applyLegacyAndProperties(Blocks.CARPET, color, props);
            }
            if (path.endsWith("_concrete_powder")) {
                return applyLegacyAndProperties(Blocks.CONCRETE_POWDER, color, props);
            }
            if (path.endsWith("_concrete")) {
                return applyLegacyAndProperties(Blocks.CONCRETE, color, props);
            }
            if (path.endsWith("_stained_glass_pane")) {
                return applyLegacyAndProperties(Blocks.STAINED_GLASS_PANE, color, props);
            }
            if (path.endsWith("_stained_glass")) {
                return applyLegacyAndProperties(Blocks.STAINED_GLASS, color, props);
            }
            if (path.endsWith("_terracotta")) {
                return applyLegacyAndProperties(Blocks.HARDENED_CLAY, color, props);
            }
            if (path.endsWith("_bed")) {
                return applyLegacyAndProperties(Blocks.BED, 0, props);
            }
        }

        switch (path) {
            case "grass_block":
                return Blocks.GRASS.getDefaultState();
            case "dirt_path":
                return Blocks.GRASS_PATH.getDefaultState();
            case "terracotta":
                return Blocks.HARDENED_CLAY.getDefaultState();
            case "granite":
                return Blocks.STONE.getStateFromMeta(1);
            case "polished_granite":
                return Blocks.STONE.getStateFromMeta(2);
            case "diorite":
                return Blocks.STONE.getStateFromMeta(3);
            case "polished_diorite":
                return Blocks.STONE.getStateFromMeta(4);
            case "andesite":
                return Blocks.STONE.getStateFromMeta(5);
            case "polished_andesite":
                return Blocks.STONE.getStateFromMeta(6);
            case "stone_bricks":
                return Blocks.STONEBRICK.getStateFromMeta(0);
            case "mossy_stone_bricks":
                return Blocks.STONEBRICK.getStateFromMeta(1);
            case "cracked_stone_bricks":
                return Blocks.STONEBRICK.getStateFromMeta(2);
            case "chiseled_stone_bricks":
                return Blocks.STONEBRICK.getStateFromMeta(3);
            case "mossy_cobblestone_wall":
                return applyLegacyAndProperties(Blocks.COBBLESTONE_WALL, 1, props);
            case "bricks":
                return Blocks.BRICK_BLOCK.getDefaultState();
            case "nether_bricks":
                return Blocks.NETHER_BRICK.getDefaultState();
            case "red_nether_bricks":
                return Blocks.RED_NETHER_BRICK.getDefaultState();
            case "end_stone_bricks":
                return Blocks.END_BRICKS.getDefaultState();
            case "chiseled_sandstone":
                return Blocks.SANDSTONE.getStateFromMeta(1);
            case "cut_sandstone":
                return Blocks.SANDSTONE.getStateFromMeta(2);
            case "chiseled_red_sandstone":
                return Blocks.RED_SANDSTONE.getStateFromMeta(1);
            case "cut_red_sandstone":
                return Blocks.RED_SANDSTONE.getStateFromMeta(2);
            case "chiseled_quartz_block":
                return Blocks.QUARTZ_BLOCK.getStateFromMeta(1);
            case "quartz_pillar":
                return applyLegacyAndProperties(Blocks.QUARTZ_BLOCK, 2, props);
            case "quartz_bricks":
                return Blocks.QUARTZ_BLOCK.getDefaultState();
            case "prismarine_bricks":
                return Blocks.PRISMARINE.getStateFromMeta(1);
            case "dark_prismarine":
                return Blocks.PRISMARINE.getStateFromMeta(2);
            case "petrified_oak_slab":
                return applyLegacyAndProperties(Blocks.STONE_SLAB, 2 | slabHalfBit(props), props);
            case "smooth_stone_slab":
                return applyLegacyAndProperties(Blocks.STONE_SLAB, slabHalfBit(props), props);
            case "smooth_sandstone_slab":
            case "sandstone_slab":
                return applyLegacyAndProperties(Blocks.STONE_SLAB, 1 | slabHalfBit(props), props);
            case "cobblestone_slab":
                return applyLegacyAndProperties(Blocks.STONE_SLAB, 3 | slabHalfBit(props), props);
            case "brick_slab":
                return applyLegacyAndProperties(Blocks.STONE_SLAB, 4 | slabHalfBit(props), props);
            case "stone_brick_slab":
                return applyLegacyAndProperties(Blocks.STONE_SLAB, 5 | slabHalfBit(props), props);
            case "nether_brick_slab":
                return applyLegacyAndProperties(Blocks.STONE_SLAB, 6 | slabHalfBit(props), props);
            case "quartz_slab":
                return applyLegacyAndProperties(Blocks.STONE_SLAB, 7 | slabHalfBit(props), props);
            case "red_sandstone_slab":
            case "cut_red_sandstone_slab":
                return applyLegacyAndProperties(Blocks.STONE_SLAB, 1 | slabHalfBit(props), props);
            case "cut_sandstone_slab":
                return applyLegacyAndProperties(Blocks.STONE_SLAB, 1 | slabHalfBit(props), props);
            case "cobweb":
                return Blocks.WEB.getDefaultState();
            case "dead_bush":
                return Blocks.DEADBUSH.getDefaultState();
            case "sugar_cane":
                return Blocks.REEDS.getDefaultState();
            case "lily_pad":
                return Blocks.WATERLILY.getDefaultState();
            case "spawner":
                return Blocks.MOB_SPAWNER.getDefaultState();
            case "magma_block":
                return Blocks.MAGMA.getDefaultState();
            case "nether_portal":
                return Blocks.PORTAL.getDefaultState();
            case "note_block":
                return Blocks.NOTEBLOCK.getDefaultState();
            case "repeater":
                return applyLegacyAndProperties(Blocks.UNPOWERED_REPEATER, 0, props);
            case "comparator":
                return applyLegacyAndProperties(Blocks.UNPOWERED_COMPARATOR, 0, props);
            case "wall_torch":
                return Blocks.TORCH.getStateFromMeta(wallTorchMeta(props));
            case "redstone_wall_torch":
                return applyLegacyAndProperties(Blocks.REDSTONE_TORCH, wallTorchMeta(props), props);
            case "short_grass":
                return Blocks.TALLGRASS.getStateFromMeta(1);
            case "fern":
                return Blocks.TALLGRASS.getStateFromMeta(2);
            case "tall_grass":
                return Blocks.DOUBLE_PLANT.getStateFromMeta(2);
            case "large_fern":
                return Blocks.DOUBLE_PLANT.getStateFromMeta(3);
            case "sunflower":
                return Blocks.DOUBLE_PLANT.getStateFromMeta(0);
            case "lilac":
                return Blocks.DOUBLE_PLANT.getStateFromMeta(1);
            case "rose_bush":
                return Blocks.DOUBLE_PLANT.getStateFromMeta(4);
            case "peony":
                return Blocks.DOUBLE_PLANT.getStateFromMeta(5);
            case "dandelion":
                return Blocks.YELLOW_FLOWER.getDefaultState();
            case "poppy":
                return Blocks.RED_FLOWER.getStateFromMeta(0);
            case "blue_orchid":
                return Blocks.RED_FLOWER.getStateFromMeta(1);
            case "allium":
                return Blocks.RED_FLOWER.getStateFromMeta(2);
            case "azure_bluet":
                return Blocks.RED_FLOWER.getStateFromMeta(3);
            case "red_tulip":
                return Blocks.RED_FLOWER.getStateFromMeta(4);
            case "orange_tulip":
                return Blocks.RED_FLOWER.getStateFromMeta(5);
            case "white_tulip":
                return Blocks.RED_FLOWER.getStateFromMeta(6);
            case "pink_tulip":
                return Blocks.RED_FLOWER.getStateFromMeta(7);
            case "oxeye_daisy":
                return Blocks.RED_FLOWER.getStateFromMeta(8);
            case "snow":
                if (props.containsKey("layers")) {
                    int layers = parseInt(props.get("layers"), 1);
                    return Blocks.SNOW_LAYER.getStateFromMeta(Math.max(0, Math.min(7, layers - 1)));
                }
                return Blocks.SNOW.getDefaultState();
            case "snow_block":
                return Blocks.SNOW.getDefaultState();
            default:
                break;
        }

        if (path.startsWith("potted_")) {
            return Blocks.FLOWER_POT.getDefaultState();
        }
        return null;
    }

    private static int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static ItemStack resolveItemAlias(String path) {
        switch (path) {
            case "sugar_cane":
                return new ItemStack(Items.REEDS);
            case "oak_boat":
                return new ItemStack(Items.BOAT);
            case "firework_rocket":
                return new ItemStack(Items.FIREWORKS);
            case "firework_star":
                return new ItemStack(Items.FIREWORK_CHARGE);
            case "melon_slice":
                return new ItemStack(Items.MELON);
            case "glistering_melon_slice":
                return new ItemStack(Items.SPECKLED_MELON);
            case "cocoa_beans":
                return new ItemStack(Items.DYE, 1, 3);
            case "redstone":
                return new ItemStack(Items.REDSTONE);
            case "glowstone_dust":
                return new ItemStack(Items.GLOWSTONE_DUST);
            default:
                return null;
        }
    }

    /**
     * 当 RetroFuture 与 1.12.2 原版都没有对应物时的安全回退，
     * 避免单个未知方块导致整个蓝图/结构加载失败。
     */
    private static IBlockState fallbackState(String path, Map<String, String> props) {
        switch (path) {
            case "blast_furnace":
            case "smoker":
                return Blocks.FURNACE.getDefaultState();
            case "smithing_table":
            case "grindstone":
                return Blocks.ANVIL.getDefaultState();
            case "stonecutter":
            case "cartography_table":
            case "fletching_table":
            case "loom":
                return Blocks.CRAFTING_TABLE.getDefaultState();
            case "lectern":
                return Blocks.BOOKSHELF.getDefaultState();
            case "barrel":
                return Blocks.CHEST.getDefaultState();
            case "bell":
                return Blocks.EMERALD_BLOCK.getDefaultState();
            default:
                break;
        }
        if (path.endsWith("_door")) {
            return applyLegacyAndProperties(Blocks.OAK_DOOR, 0, props);
        }
        if (path.endsWith("_trapdoor")) {
            return applyLegacyAndProperties(Blocks.TRAPDOOR, 0, props);
        }
        if (path.endsWith("_fence_gate")) {
            return Blocks.OAK_FENCE_GATE.getDefaultState();
        }
        if (path.endsWith("_fence")) {
            return Blocks.OAK_FENCE.getDefaultState();
        }
        if (path.endsWith("_sign")) {
            return Blocks.STANDING_SIGN.getDefaultState();
        }
        if (path.endsWith("_button")) {
            return Blocks.STONE_BUTTON.getDefaultState();
        }
        if (path.endsWith("_pressure_plate")) {
            return Blocks.STONE_PRESSURE_PLATE.getDefaultState();
        }
        if (path.endsWith("_slab")) {
            return Blocks.STONE_SLAB.getDefaultState();
        }
        if (path.endsWith("_stairs")) {
            return Blocks.STONE_STAIRS.getDefaultState();
        }
        if (path.endsWith("_wall")) {
            return Blocks.COBBLESTONE_WALL.getDefaultState();
        }
        if (path.endsWith("_planks")) {
            return Blocks.PLANKS.getDefaultState();
        }
        if (path.endsWith("_log") || path.endsWith("_wood") || path.endsWith("_stem") || path.endsWith("_hyphae")) {
            return Blocks.LOG.getDefaultState();
        }
        if (path.endsWith("_leaves")) {
            return Blocks.LEAVES.getDefaultState();
        }
        if (path.endsWith("_sapling")) {
            return Blocks.SAPLING.getDefaultState();
        }
        if (path.endsWith("_bed")) {
            return Blocks.BED.getDefaultState();
        }
        if (path.endsWith("_wool")) {
            return Blocks.WOOL.getDefaultState();
        }
        if (path.endsWith("_carpet")) {
            return Blocks.CARPET.getDefaultState();
        }
        if (path.endsWith("_stained_glass_pane") || path.endsWith("_glass_pane")) {
            return Blocks.GLASS_PANE.getDefaultState();
        }
        if (path.endsWith("_stained_glass") || path.endsWith("_glass")) {
            return Blocks.GLASS.getDefaultState();
        }
        if (path.endsWith("_terracotta")) {
            return Blocks.HARDENED_CLAY.getDefaultState();
        }
        if (path.endsWith("_bricks") || path.endsWith("_brick")) {
            return Blocks.BRICK_BLOCK.getDefaultState();
        }
        if (path.endsWith("_ore")) {
            return Blocks.STONE.getDefaultState();
        }
        if (path.endsWith("_block")) {
            return Blocks.STONE.getDefaultState();
        }
        return null;
    }

    private RetroFutureCompat() {
    }

    /** 蓝图材料/需求使用高版本物品 ID 时，优先解析到 RetroFuture 物品，再回退到 1.12.2 物品。 */
    public static ItemStack resolveItem(String highId) {
        ItemStack stack = resolveItemStack(highId);
        return stack == null ? ItemStack.EMPTY : stack;
    }

    public static boolean isLoaded() {
        return Loader.isModLoaded(MODID);
    }


    public static void postInit() {
        if (!isLoaded()) {
            return;
        }

        try {
            RetroFutureCompatCalls.postInit();
            MinecraftForge.EVENT_BUS.register(new RetroFutureCompat());
            MCA.getLog().info("Enabled RetroFuture Village & Pillage integration.");
        } catch (Throwable t) {
            MCA.getLog().error("Failed to initialize RetroFuture Village & Pillage integration.", t);
        }
    }

    public static boolean isGoat(Entity entity) {
        if (entity == null || !isLoaded()) {
            return false;
        }

        try {
            return RetroFutureCompatCalls.isGoat(entity);
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean isRaidEnemy(EntityLivingBase entity) {
        if (entity == null || !isLoaded()) {
            return false;
        }

        try {
            return RetroFutureCompatCalls.isRaider(entity);
        } catch (Throwable t) {
            return false;
        }
    }

    public static ItemStack getPillagerCrossbow(EntityLivingBase entity) {
        if (!isLoaded()) {
            return ItemStack.EMPTY;
        }

        try {
            return RetroFutureCompatCalls.getPillagerCrossbow(entity);
        } catch (Throwable t) {
            return ItemStack.EMPTY;
        }
    }

    public static boolean isCrossbow(ItemStack stack) {
        if (stack.isEmpty() || !isLoaded()) {
            return false;
        }

        try {
            return RetroFutureCompatCalls.isCrossbow(stack);
        } catch (Throwable t) {
            return false;
        }
    }

    public static void setCrossbowLoaded(ItemStack stack, boolean loaded) {
        if (stack.isEmpty() || !isLoaded()) {
            return;
        }

        try {
            RetroFutureCompatCalls.setCrossbowLoaded(stack, loaded);
        } catch (Throwable ignored) {
        }
    }

    public static boolean shootCrossbow(EntityVillagerMCA entity, ItemStack stack, EntityLivingBase target) {
        if (!isCrossbow(stack)) {
            return false;
        }

        try {
            return RetroFutureCompatCalls.shootCrossbow(entity, stack, target);
        } catch (Throwable t) {
            return false;
        }
    }

    public static void onLivingUpdate(EntityLivingBase entity) {
        if (entity == null || entity.world == null || entity.world.isRemote || !isLoaded()) {
            return;
        }

        try {
            RetroFutureCompatCalls.onLivingUpdate(entity);
        } catch (Throwable t) {
            MCA.getLog().error("RetroFuture integration failed while updating an entity.", t);
        }
    }

    @SubscribeEvent
    public void onEntityLivingUpdate(LivingEvent.LivingUpdateEvent event) {
        onLivingUpdate(event.getEntityLiving());
    }
}
