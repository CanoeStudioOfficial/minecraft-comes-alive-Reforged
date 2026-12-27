package mca.entity.interaction.gifts;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mca.core.MCA;
import mca.entity.EntityVillagerMCA;
import mca.entity.ai.Personality;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 26.2 数据驱动礼物偏好的 1.12.2 适配器。
 * 数据由 data/mca/gifts 转换为 assets/mca/api/modern_gifts.json。
 */
public final class ModernGiftPreferences {
    private static final String RESOURCE_PATH = "/assets/mca/api/modern_gifts.json";
    private static final List<GiftRule> RULES = new ArrayList<>();
    private static boolean loaded;

    private ModernGiftPreferences() {
    }

    public static final class Analysis {
        private final int satisfaction;
        private final String responseKey;

        private Analysis(int satisfaction, String responseKey) {
            this.satisfaction = satisfaction;
            this.responseKey = responseKey;
        }

        public int getSatisfaction() {
            return satisfaction;
        }

        public String getResponseKey() {
            return responseKey;
        }
    }

    private static final class GiftRule {
        private final String id;
        private final List<Condition> conditions;
        private final List<ItemValue> items;

        private GiftRule(String id, List<Condition> conditions, List<ItemValue> items) {
            this.id = id;
            this.conditions = conditions;
            this.items = items;
        }
    }

    private static final class Condition {
        private final String type;
        private final List<String> values;
        private final int boost;

        private Condition(String type, List<String> values, int boost) {
            this.type = type;
            this.values = values;
            this.boost = boost;
        }
    }

    private static final class ItemValue {
        private final String itemId;
        private final int meta;
        private final int value;

        private ItemValue(String itemId, int meta, int value) {
            this.itemId = itemId;
            this.meta = meta;
            this.value = value;
        }
    }

    private static synchronized void ensureLoaded() {
        if (loaded) {
            return;
        }
        loaded = true;
        RULES.clear();
        try (InputStream stream = ModernGiftPreferences.class.getResourceAsStream(RESOURCE_PATH)) {
            if (stream == null) {
                MCA.getLog().warn("Modern gift preference resource not found: " + RESOURCE_PATH);
                return;
            }
            JsonElement root = new JsonParser().parse(new InputStreamReader(stream, StandardCharsets.UTF_8));
            if (root == null || !root.isJsonObject()) {
                return;
            }
            JsonArray gifts = root.getAsJsonObject().getAsJsonArray("gifts");
            if (gifts == null) {
                return;
            }
            for (JsonElement giftElement : gifts) {
                if (!giftElement.isJsonObject()) {
                    continue;
                }
                JsonObject giftObj = giftElement.getAsJsonObject();
                String id = giftObj.has("id") ? giftObj.get("id").getAsString() : "";
                List<Condition> conditions = new ArrayList<>();
                if (giftObj.has("conditions") && giftObj.get("conditions").isJsonArray()) {
                    for (JsonElement condElement : giftObj.getAsJsonArray("conditions")) {
                        if (!condElement.isJsonObject()) {
                            continue;
                        }
                        JsonObject condObj = condElement.getAsJsonObject();
                        String type = condObj.has("type") ? condObj.get("type").getAsString() : "";
                        int boost = condObj.has("boost") ? condObj.get("boost").getAsInt() : 0;
                        List<String> values = new ArrayList<>();
                        if (condObj.has("values") && condObj.get("values").isJsonArray()) {
                            for (JsonElement value : condObj.getAsJsonArray("values")) {
                                if (value.isJsonPrimitive()) {
                                    values.add(value.getAsString().toLowerCase(Locale.ENGLISH));
                                }
                            }
                        }
                        if (!type.isEmpty() && !values.isEmpty()) {
                            conditions.add(new Condition(type, values, boost));
                        }
                    }
                }
                List<ItemValue> items = new ArrayList<>();
                if (giftObj.has("items") && giftObj.get("items").isJsonObject()) {
                    for (java.util.Map.Entry<String, JsonElement> entry : giftObj.getAsJsonObject("items").entrySet()) {
                        String key = entry.getKey();
                        int split = key.lastIndexOf(':');
                        if (split <= 0) {
                            continue;
                        }
                        String itemId = key.substring(0, split);
                        int meta;
                        int value;
                        try {
                            meta = Integer.parseInt(key.substring(split + 1));
                            value = entry.getValue().getAsInt();
                        } catch (RuntimeException ignored) {
                            continue;
                        }
                        items.add(new ItemValue(itemId, meta, value));
                    }
                }
                if (!items.isEmpty()) {
                    RULES.add(new GiftRule(id, conditions, items));
                }
            }
        } catch (Exception e) {
            MCA.getLog().warn("Failed to load modern gift preferences", e);
        }
    }

    public static Analysis analyze(EntityVillagerMCA villager, ItemStack stack) {
        ensureLoaded();
        if (villager == null || stack == null || stack.isEmpty() || RULES.isEmpty()) {
            return null;
        }
        ResourceLocation registryName = stack.getItem().getRegistryName();
        if (registryName == null) {
            return null;
        }
        String itemId = registryName.toString().toLowerCase(Locale.ENGLISH);
        int meta = stack.getMetadata();
        int best = Integer.MIN_VALUE;
        boolean matched = false;
        for (GiftRule rule : RULES) {
            int base = Integer.MIN_VALUE;
            for (ItemValue item : rule.items) {
                if (!item.itemId.equals(itemId)) {
                    continue;
                }
                if (item.meta != 32767 && item.meta != meta) {
                    continue;
                }
                base = Math.max(base, item.value);
            }
            if (base == Integer.MIN_VALUE) {
                continue;
            }
            matched = true;
            int total = base;
            for (Condition condition : rule.conditions) {
                if (matches(villager, condition)) {
                    total += condition.boost;
                }
            }
            if (total > best) {
                best = total;
            }
        }
        if (!matched) {
            return null;
        }
        String response;
        if (best <= 0) {
            response = "gift.fail";
        } else if (best <= 10) {
            response = "gift.liked";
        } else {
            response = "gift.loved";
        }
        return new Analysis(best, response);
    }

    private static boolean matches(EntityVillagerMCA villager, Condition condition) {
        String type = condition.type.toLowerCase(Locale.ENGLISH);
        if ("profession".equals(type)) {
            if (villager.getProfessionForge() == null || villager.getProfessionForge().getRegistryName() == null) {
                return false;
            }
            String path = villager.getProfessionForge().getRegistryName().getPath().toLowerCase(Locale.ENGLISH);
            return condition.values.contains(path);
        }
        if ("personality".equals(type)) {
            Personality personality = villager.getPersonality();
            return personality != null && condition.values.contains(personality.getId().toLowerCase(Locale.ENGLISH));
        }
        if ("trait".equals(type)) {
            for (String trait : condition.values) {
                if (villager.getTraits().hasTrait(trait)) {
                    return true;
                }
            }
            return false;
        }
        if ("age".equals(type)) {
            if (condition.values.contains("child")) {
                return villager.isChild();
            }
            if (condition.values.contains("adult")) {
                return !villager.isChild();
            }
        }
        return false;
    }
}
