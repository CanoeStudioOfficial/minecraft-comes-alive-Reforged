package mca.dialogue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import mca.core.MCA;
import mca.core.minecraft.ProfessionsMCA;
import mca.entity.EntityVillagerMCA;
import mca.entity.data.PlayerHistory;
import mca.enums.EnumAgeState;
import mca.enums.EnumChore;
import mca.enums.EnumGender;
import mca.village.Rank;
import mca.village.Village;
import mca.village.VillageManager;
import mca.village.VillageTasks;
import mca.entity.data.PlayerSaveData;
import mca.entity.ai.Traits;
import net.minecraft.advancements.Advancement;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * 对话结果条件判定，移植自高版本 InteractionPredicate / GiftPredicate.Condition。
 */
public class InteractionPredicate {
    public static final Map<String, Factory> CONDITION_TYPES = new HashMap<>();

    static {
        register("profession", (json, name) -> {
            String id = asString(json);
            return (villager, player) -> matchesProfession(villager, id) ? 1.0F : 0.0F;
        });
        register("age_group", (json, name) -> {
            String value = asString(json).toUpperCase(Locale.ENGLISH);
            return (villager, player) -> {
                try {
                    return villager.getCurrentAgeStateForMCA() == EnumAgeState.valueOf(value) ? 1.0F : 0.0F;
                } catch (IllegalArgumentException e) {
                    return 0.0F;
                }
            };
        });
        register("gender", (json, name) -> {
            String value = asString(json).toUpperCase(Locale.ENGLISH);
            return (villager, player) -> {
                EnumGender gender = EnumGender.byId(villager.get(EntityVillagerMCA.GENDER));
                return gender.name().equals(value) ? 1.0F : 0.0F;
            };
        });
        register("min_health", (json, name) -> {
            float health = asFloat(json);
            return (villager, player) -> villager.getHealth() > health ? 1.0F : 0.0F;
        });
        register("is_married", (json, name) -> {
            boolean married = asBoolean(json);
            return (villager, player) -> villager.isMarried() == married ? 1.0F : 0.0F;
        });
        register("has_home", (json, name) -> {
            boolean hasHome = asBoolean(json);
            return (villager, player) -> hasHome(villager) == hasHome ? 1.0F : 0.0F;
        });
        register("has_village", (json, name) -> {
            boolean hasVillage = asBoolean(json);
            return (villager, player) -> (getVillage(villager) != null) == hasVillage ? 1.0F : 0.0F;
        });
        register("min_infection_progress", (json, name) -> {
            return (villager, player) -> 0.0F;
        });
        register("mood", (json, name) -> {
            String mood = asString(json).toLowerCase(Locale.ENGLISH);
            return (villager, player) -> villager.getMood().getName().toLowerCase(Locale.ENGLISH).equals(mood) ? 1.0F : 0.0F;
        });
        register("personality", (json, name) -> {
            String personality = asString(json).toLowerCase(Locale.ENGLISH);
            return (villager, player) -> villager.getPersonality().getId().equals(personality) ? 1.0F : 0.0F;
        });
        register("is_pregnant", (json, name) -> {
            boolean pregnant = asBoolean(json);
            return (villager, player) -> villager.getPregnancy().isPregnant() == pregnant ? 1.0F : 0.0F;
        });
        register("min_pregnancy_progress", (json, name) -> {
            int progress = asInt(json);
            return (villager, player) -> villager.getPregnancy().getBabyAge() > progress ? 1.0F : 0.0F;
        });
        register("pregnancy_child_gender", (json, name) -> {
            String value = asString(json).toUpperCase(Locale.ENGLISH);
            return (villager, player) -> villager.getPregnancy().getGender().name().equals(value) ? 1.0F : 0.0F;
        });
        register("current_chore", (json, name) -> {
            String value = asString(json).toUpperCase(Locale.ENGLISH);
            return (villager, player) -> {
                try {
                    return EnumChore.byId(villager.get(EntityVillagerMCA.ACTIVE_CHORE)) == EnumChore.valueOf(value) ? 1.0F : 0.0F;
                } catch (IllegalArgumentException e) {
                    return 0.0F;
                }
            };
        });
        register("item", (json, name) -> {
            // 对话条件不携带礼物物品栈，与高版本传入 ItemStack.EMPTY 的行为一致。
            return (villager, player) -> 0.0F;
        });
        register("tag", (json, name) -> (villager, player) -> 0.0F);
        register("trait", (json, name) -> {
            Traits.Trait trait = Traits.get(asString(json));
            return (villager, player) -> trait != null && villager.getTraits().hasTrait(trait) ? 1.0F : 0.0F;
        });
        register("hearts_min", (json, name) -> {
            int hearts = asInt(json);
            return (villager, player) -> getHearts(villager, player) >= hearts ? 1.0F : 0.0F;
        });
        register("hearts_max", (json, name) -> {
            int hearts = asInt(json);
            return (villager, player) -> getHearts(villager, player) <= hearts ? 1.0F : 0.0F;
        });
        register("hearts", (json, name) -> {
            JsonObject object = asObject(json);
            return (villager, player) -> divideAndAdd(object, getHearts(villager, player));
        });
        register("memory", (json, name) -> {
            JsonObject object = asObject(json);
            return (villager, player) -> {
                if (player == null) {
                    return 0.0F;
                }
                String id = mca.entity.ai.LongTermMemory.parseId(object, player);
                long ticks = villager.getLongTermMemory().getMemory(id);
                return divideAndAdd(object, ticks);
            };
        });
        register("emeralds", (json, name) -> {
            int amount = asInt(json);
            return (villager, player) -> countItem(player, Items.EMERALD) >= amount ? 1.0F : 0.0F;
        });
        register("village_has_building", (json, name) -> {
            String building = asString(json);
            return (villager, player) -> {
                Village village = getVillage(villager);
                return village != null && village.hasBuilding(building) ? 1.0F : 0.0F;
            };
        });
        register("rank", (json, name) -> {
            String rankName = asString(json);
            return (villager, player) -> {
                if (player == null) {
                    return 0.0F;
                }
                Village village = getVillage(villager);
                return village != null && VillageTasks.getRank(village, player) == Rank.fromName(rankName) ? 1.0F : 0.0F;
            };
        });
        register("time_min", (json, name) -> {
            long time = asLong(json);
            return (villager, player) -> villager.getWorld() != null && villager.getWorld().getWorldTime() % 24000L >= time ? 1.0F : 0.0F;
        });
        register("time_max", (json, name) -> {
            long time = asLong(json);
            return (villager, player) -> villager.getWorld() != null && villager.getWorld().getWorldTime() % 24000L <= time ? 1.0F : 0.0F;
        });
        register("biome", (json, name) -> {
            String biomeId = asString(json).toLowerCase(Locale.ENGLISH);
            return (villager, player) -> matchesBiome(villager, biomeId) ? 1.0F : 0.0F;
        });
        register("advancement", (json, name) -> {
            String advancementId = asString(json);
            return (villager, player) -> hasAdvancement(player, advancementId) ? 1.0F : 0.0F;
        });
        register("constraints", (json, name) -> {
            List<Constraint> constraints = Constraint.fromStringList(asString(json));
            return (villager, player) -> Constraint.allMatching(villager, player).containsAll(constraints) ? 1.0F : 0.0F;
        });
    }

    private final int chance;
    private final Condition condition;
    private final List<String> conditionKeys;

    public InteractionPredicate(int chance, Condition condition, List<String> conditionKeys) {
        this.chance = chance;
        this.condition = condition;
        this.conditionKeys = conditionKeys;
    }

    public static InteractionPredicate fromJson(JsonObject json) {
        int chance = 0;
        Condition condition = null;
        List<String> conditionKeys = new LinkedList<>();

        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            if ("chance".equals(entry.getKey())) {
                chance = asInt(entry.getValue());
            } else if (CONDITION_TYPES.containsKey(entry.getKey())) {
                Condition parsed = CONDITION_TYPES.get(entry.getKey()).parse(entry.getValue(), entry.getKey());
                conditionKeys.add(entry.getKey());
                condition = condition == null ? parsed : and(condition, parsed);
            } else {
                MCA.getLog().warn("Unknown interaction predicate '{}', ignored", entry.getKey());
            }
        }
        return new InteractionPredicate(chance, condition, conditionKeys);
    }

    private static Condition and(Condition a, Condition b) {
        return (villager, player) -> a.test(villager, player) * b.test(villager, player);
    }

    public float test(EntityVillagerMCA villager, EntityPlayer player) {
        try {
            return condition != null ? condition.test(villager, player) : 0.0F;
        } catch (RuntimeException e) {
            return 0.0F;
        }
    }

    public int getChance() {
        return chance;
    }

    public List<String> getConditionKeys() {
        return conditionKeys;
    }

    public static float divideAndAdd(JsonObject json, long value) {
        float dividend = has(json, "dividend") ? json.get("dividend").getAsFloat() : 1.0F;
        float add = has(json, "add") ? json.get("add").getAsFloat() : 0.0F;
        float max = has(json, "max") ? json.get("max").getAsFloat() : 1.0F;
        if (dividend == 0.0F) {
            dividend = 1.0F;
        }
        return MathHelper.clamp(value / dividend + add, 0.0F, max);
    }

    private static boolean matchesProfession(EntityVillagerMCA villager, String id) {
        String normalized = id.toLowerCase(Locale.ENGLISH);
        if (villager.getProfessionForge() == null) {
            return false;
        }
        boolean archer = ProfessionsMCA.isGuardArcherCareer(villager.getVanillaCareer());
        if ("mca:archer".equals(normalized) || "archer".equals(normalized)) {
            return villager.getProfessionForge() == ProfessionsMCA.guard && archer;
        }
        if ("mca:guard".equals(normalized) || "guard".equals(normalized)) {
            return villager.getProfessionForge() == ProfessionsMCA.guard && !archer;
        }
        if ("mca:adventurer".equals(normalized) || "adventurer".equals(normalized)) {
            return villager.getProfessionForge().getRegistryName() != null
                    && "adventurer".equals(villager.getProfessionForge().getRegistryName().getPath());
        }
        ResourceLocation name = villager.getProfessionForge().getRegistryName();
        if (name == null) {
            return false;
        }
        if (!normalized.contains(":")) {
            normalized = "minecraft:" + normalized;
        }
        return name.toString().equals(normalized);
    }

    private static boolean hasHome(EntityVillagerMCA villager) {
        BlockPos home = villager.getHomePosition();
        return home != null && !BlockPos.ORIGIN.equals(home);
    }

    private static Village getVillage(EntityVillagerMCA villager) {
        if (villager.getWorld() == null) {
            return null;
        }
        int id = villager.getVillageId();
        if (id == 0) {
            return null;
        }
        return VillageManager.get(villager.getWorld()).getVillage(id);
    }

    private static int getHearts(EntityVillagerMCA villager, EntityPlayer player) {
        if (player == null) {
            return 0;
        }
        PlayerHistory history = villager.getPlayerHistoryFor(player.getUniqueID());
        return history == null ? 0 : history.getHearts();
    }

    private static int countItem(EntityPlayer player, net.minecraft.item.Item item) {
        if (player == null) {
            return 0;
        }
        int count = 0;
        for (ItemStack stack : player.inventory.mainInventory) {
            if (!stack.isEmpty() && stack.getItem() == item) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private static boolean matchesBiome(EntityVillagerMCA villager, String id) {
        if (villager.getWorld() == null) {
            return false;
        }
        net.minecraft.world.biome.Biome biome = villager.getWorld().getBiome(villager.getPosition());
        ResourceLocation name = biome == null ? null : biome.getRegistryName();
        if (name == null) {
            return false;
        }
        String current = name.toString();
        if (current.equals(id) || ("minecraft:" + id).equals(current)) {
            return true;
        }
        // 高版本 1.18+ 重命名群系到 1.12.2 名称的兼容映射
        if ("minecraft:snowy_plains".equals(id)) {
            return "minecraft:ice_flats".equals(current) || "minecraft:frozen_plains".equals(current);
        }
        if ("minecraft:taiga".equals(id)) {
            return "minecraft:taiga".equals(current) || "minecraft:taiga_hills".equals(current);
        }
        return false;
    }

    private static boolean hasAdvancement(EntityPlayer player, String id) {
        if (!(player instanceof EntityPlayerMP)) {
            return false;
        }
        EntityPlayerMP serverPlayer = (EntityPlayerMP) player;
        if (serverPlayer.getServer() == null) {
            return false;
        }
        try {
            if (!id.contains(":")) {
                id = "minecraft:" + id;
            }
            ResourceLocation location = new ResourceLocation(id);
            Advancement advancement = serverPlayer.getServer().getAdvancementManager().getAdvancement(location);
            return advancement != null && serverPlayer.getAdvancements().getProgress(advancement).isDone();
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static boolean has(JsonObject json, String key) {
        return json.has(key) && !json.get(key).isJsonNull();
    }

    private static String asString(JsonElement element) {
        return element == null || element.isJsonNull() ? "" : element.getAsString();
    }

    private static int asInt(JsonElement element) {
        try {
            return element == null || element.isJsonNull() ? 0 : element.getAsInt();
        } catch (RuntimeException e) {
            return 0;
        }
    }

    private static int asInt(JsonObject json) {
        return asInt(json.get("value"));
    }

    private static long asLong(JsonElement element) {
        try {
            return element == null || element.isJsonNull() ? 0L : element.getAsLong();
        } catch (RuntimeException e) {
            return 0L;
        }
    }

    private static float asFloat(JsonElement element) {
        try {
            return element == null || element.isJsonNull() ? 0.0F : element.getAsFloat();
        } catch (RuntimeException e) {
            return 0.0F;
        }
    }

    private static boolean asBoolean(JsonElement element) {
        try {
            return element != null && !element.isJsonNull() && element.getAsBoolean();
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static JsonObject asObject(JsonElement element) {
        return element != null && element.isJsonObject() ? element.getAsJsonObject() : new JsonObject();
    }

    // asInt(JsonObject) 辅助：直接标量是在 register 时传入 JsonElement，
    // 这里提供 JsonElement 版本给标量条件使用。
    private static int asIntScalar(JsonElement element) {
        return asInt(element);
    }

    public interface Condition {
        float test(EntityVillagerMCA villager, EntityPlayer player);
    }

    public interface Factory {
        Condition parse(JsonElement json, String name);
    }

    private static void register(String name, Factory factory) {
        CONDITION_TYPES.put(name, factory);
    }
}
