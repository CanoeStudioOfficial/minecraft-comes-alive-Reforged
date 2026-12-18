package mca.entity.interaction.gifts;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mca.core.MCA;
import mca.entity.EntityVillagerMCA;
import mca.entity.ai.Traits;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.Loader;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 数据驱动的礼物偏好配置：默认读取 assets/mca/api/gift_preferences.json，
 * 服务器可通过 config/mca/gift_preferences.json 覆盖。
 */
public final class GiftPreferences {
    private static final String RESOURCE_PATH = "/assets/mca/api/gift_preferences.json";
    private static final String CONFIG_PATH = "mca/gift_preferences.json";

    private static final Map<String, List<String>> CATEGORIES = new HashMap<>();
    private static final Map<String, Map<String, String>> PROFESSIONS = new HashMap<>();
    private static final Map<String, Map<String, String>> TRAITS = new HashMap<>();
    private static final Map<String, Double> MULTIPLIERS = new HashMap<>();

    private static boolean loaded;

    private GiftPreferences() {
    }

    public static synchronized void reload() {
        loaded = false;
        ensureLoaded();
    }

    private static void ensureLoaded() {
        if (loaded) {
            return;
        }
        loaded = true;
        CATEGORIES.clear();
        PROFESSIONS.clear();
        TRAITS.clear();
        MULTIPLIERS.clear();
        MULTIPLIERS.put("loved", 1.6D);
        MULTIPLIERS.put("liked", 1.3D);
        MULTIPLIERS.put("neutral", 1.0D);
        MULTIPLIERS.put("disliked", 0.55D);
        MULTIPLIERS.put("hated", 0.3D);

        // 先加载内置资源，再尝试用服务器配置覆盖
        try (InputStream stream = GiftPreferences.class.getResourceAsStream(RESOURCE_PATH)) {
            if (stream != null) {
                readConfig(stream);
            }
        } catch (Exception e) {
            MCA.getLog().warn("Could not read default gift preferences", e);
        }
        File configFile = new File(Loader.instance().getConfigDir(), CONFIG_PATH);
        if (configFile.isFile()) {
            try (InputStream stream = new FileInputStream(configFile)) {
                readConfig(stream);
            } catch (Exception e) {
                MCA.getLog().warn("Could not read gift preferences override: " + configFile, e);
            }
        }
    }

    private static void readConfig(InputStream stream) throws Exception {
        JsonElement root = new JsonParser().parse(new InputStreamReader(stream, StandardCharsets.UTF_8));
        if (root == null || !root.isJsonObject()) {
            return;
        }
        JsonObject object = root.getAsJsonObject();
        if (object.has("multipliers") && object.get("multipliers").isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : object.getAsJsonObject("multipliers").entrySet()) {
                try {
                    MULTIPLIERS.put(entry.getKey().toLowerCase(Locale.ENGLISH), entry.getValue().getAsDouble());
                } catch (RuntimeException ignored) {
                }
            }
        }
        if (object.has("categories") && object.get("categories").isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : object.getAsJsonObject("categories").entrySet()) {
                CATEGORIES.put(entry.getKey().toLowerCase(Locale.ENGLISH), readStringList(entry.getValue()));
            }
        }
        readPreferenceMap(object, "professions", PROFESSIONS);
        readPreferenceMap(object, "traits", TRAITS);
    }

    private static void readPreferenceMap(JsonObject root, String key, Map<String, Map<String, String>> target) {
        if (!root.has(key) || !root.get(key).isJsonObject()) {
            return;
        }
        for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject(key).entrySet()) {
            if (!entry.getValue().isJsonObject()) {
                continue;
            }
            Map<String, String> preferences = new HashMap<>();
            for (Map.Entry<String, JsonElement> preference : entry.getValue().getAsJsonObject().entrySet()) {
                String level = preference.getKey().toLowerCase(Locale.ENGLISH);
                for (String category : readStringList(preference.getValue())) {
                    preferences.put(category.toLowerCase(Locale.ENGLISH), level);
                }
            }
            target.put(entry.getKey().toLowerCase(Locale.ENGLISH), preferences);
        }
    }

    private static List<String> readStringList(JsonElement element) {
        List<String> values = new ArrayList<>();
        if (element == null || element.isJsonNull()) {
            return values;
        }
        if (element.isJsonArray()) {
            JsonArray array = element.getAsJsonArray();
            for (JsonElement entry : array) {
                if (entry != null && entry.isJsonPrimitive()) {
                    values.add(entry.getAsString());
                }
            }
        } else if (element.isJsonPrimitive()) {
            values.add(element.getAsString());
        }
        return values;
    }

    /** 数据驱动入口：未加载到任何规则或物品为空时返回 -1，由调用方回退到内置逻辑。 */
    public static double getConfiguredMultiplier(EntityVillagerMCA villager, ItemStack stack) {
        ensureLoaded();
        if (stack == null || stack.isEmpty() || (CATEGORIES.isEmpty() && PROFESSIONS.isEmpty() && TRAITS.isEmpty())) {
            return -1.0D;
        }
        return getMultiplier(villager, stack);
    }

    /** 按数据配置计算礼物偏好倍率，找不到规则时返回中性倍率。 */
    public static double getMultiplier(EntityVillagerMCA villager, ItemStack stack) {
        ensureLoaded();
        if (stack.isEmpty()) {
            return 1.0D;
        }
        String category = resolveCategory(stack);
        String preference = "neutral";

        if (villager.isChild()) {
            if ("food".equals(category) || "flower".equals(category)) {
                preference = "liked";
            } else if ("junk".equals(category)) {
                preference = "hated";
            }
        } else {
            Map<String, String> professionPreferences = findProfessionPreferences(villager);
            if (professionPreferences != null && professionPreferences.containsKey(category)) {
                preference = professionPreferences.get(category);
            }
            // 特质偏好覆盖职业偏好
            if (villager.getTraits().hasTrait(Traits.SIRBEN)) {
                preference = applyTraitPreference("sirben", category, preference);
            }
            if (villager.getTraits().hasTrait(Traits.VEGETARIAN)) {
                preference = applyTraitPreference("vegetarian", category, preference);
            }
            if (villager.getTraits().hasTrait(Traits.ATHLETIC)) {
                preference = applyTraitPreference("athletic", category, preference);
            }
        }
        Double multiplier = MULTIPLIERS.get(preference);
        return multiplier == null ? 1.0D : multiplier;
    }

    private static String applyTraitPreference(String traitKey, String category, String current) {
        Map<String, String> traitPreferences = TRAITS.get(traitKey);
        if (traitPreferences == null || !traitPreferences.containsKey(category)) {
            return current;
        }
        // 特质偏好优先于职业偏好（data 中已按 JR 邪教徒/素食/健壮定义）
        return traitPreferences.get(category);
    }

    private static Map<String, String> findProfessionPreferences(EntityVillagerMCA villager) {
        if (villager.getProfessionForge() == null) {
            return null;
        }
        ResourceLocation registryName = villager.getProfessionForge().getRegistryName();
        if (registryName == null) {
            return null;
        }
        String full = registryName.toString().toLowerCase(Locale.ENGLISH);
        String path = registryName.getPath().toLowerCase(Locale.ENGLISH);
        for (Map.Entry<String, Map<String, String>> entry : PROFESSIONS.entrySet()) {
            String key = entry.getKey();
            if (key.equals(full) || key.equals(path) || key.equals("mca:" + path)) {
                return entry.getValue();
            }
        }
        return null;
    }

    private static String resolveCategory(ItemStack stack) {
        String full = stack.getItem().getRegistryName() == null ? ""
                : stack.getItem().getRegistryName().toString().toLowerCase(Locale.ENGLISH);
        String path = stack.getItem().getRegistryName() == null ? ""
                : stack.getItem().getRegistryName().getPath().toLowerCase(Locale.ENGLISH);
        for (Map.Entry<String, List<String>> entry : CATEGORIES.entrySet()) {
            for (String pattern : entry.getValue()) {
                if (matches(pattern, full, path)) {
                    return entry.getKey();
                }
            }
        }
        return GiftManager.categorize(stack).name().toLowerCase(Locale.ENGLISH);
    }

    private static boolean matches(String pattern, String full, String path) {
        if (pattern == null || pattern.isEmpty()) {
            return false;
        }
        String normalized = pattern.toLowerCase(Locale.ENGLISH);
        if (normalized.contains("*")) {
            String[] parts = normalized.split("\\*", -1);
            StringBuilder regex = new StringBuilder();
            for (int i = 0; i < parts.length; i++) {
                if (i > 0) {
                    regex.append(".*");
                }
                if (!parts[i].isEmpty()) {
                    regex.append(Pattern.quote(parts[i]));
                }
            }
            String expression = regex.toString();
            return full.matches(expression) || path.matches(expression);
        }
        return normalized.equals(path) || normalized.equals(full);
    }
}
