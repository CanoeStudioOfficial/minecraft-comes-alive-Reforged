package mca.dialogue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import mca.advancement.MCACriterionTriggers;
import mca.core.Constants;
import mca.core.MCA;
import mca.core.minecraft.ItemsMCA;
import mca.core.minecraft.ProfessionsMCA;
import mca.core.minecraft.SoundsMCA;
import mca.entity.EntityVillagerMCA;
import mca.entity.data.PlayerHistory;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.fml.common.registry.VillagerRegistry;

import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

/**
 * 对话回答结果动作集合，移植自高版本 Actions。
 */
public class Actions {
    public static final Map<String, ActionFactory> TYPES = new HashMap<>();

    static {
        register("next", json -> {
            String id = asString(json);
            return (villager, player) -> Dialogues.getInstance().next(villager, player, id);
        });
        register("say", json -> {
            String id = asString(json);
            return (villager, player) -> Dialogues.getInstance().say(villager, player, id);
        });
        register("remember", json -> {
            JsonObject object = json != null && json.isJsonObject() ? json.getAsJsonObject() : null;
            return (villager, player) -> {
                if (object == null) {
                    return;
                }
                String id = mca.entity.ai.LongTermMemory.parseId(object, player);
                if (object.has("time")) {
                    villager.getLongTermMemory().remember(id, object.get("time").getAsLong());
                } else {
                    villager.getLongTermMemory().remember(id);
                }
            };
        });
        register("quit", json -> (villager, player) -> Dialogues.getInstance().stop(player));
        register("negative", json -> {
            int hearts = asInt(json);
            return (villager, player) -> {
                villager.modifyMoodValue(-hearts);
                PlayerHistory history = villager.getPlayerHistoryFor(player.getUniqueID());
                history.changeHearts(-hearts, "interaction");
            };
        });
        register("positive", json -> {
            int hearts = asInt(json);
            return (villager, player) -> {
                villager.modifyMoodValue(hearts);
                PlayerHistory history = villager.getPlayerHistoryFor(player.getUniqueID());
                history.changeHearts(hearts, "interaction");
            };
        });
        register("command", json -> {
            String command = asString(json);
            return (villager, player) -> VillagerCommandHandler.handle(villager, player, command);
        });
        register("hearts", json -> {
            int hearts = asInt(json);
            return (villager, player) -> villager.getPlayerHistoryFor(player.getUniqueID()).changeHearts(hearts, "dialogue");
        });
        register("mood", json -> {
            int delta = asInt(json);
            return (villager, player) -> villager.modifyMoodValue(delta);
        });
        register("toast", json -> {
            String id = asString(json);
            return (villager, player) -> {
                String localized = MCA.getLocalizer().localize(id);
                player.sendMessage(new TextComponentString(localized.equals(id) ? id : localized));
            };
        });
        register("advancement", json -> {
            String id = asString(json);
            return (villager, player) -> {
                if (id != null) {
                    MCACriterionTriggers.triggerGenericEvent(player, id);
                }
            };
        });
        register("sound", json -> {
            String id = asString(json);
            return (villager, player) -> {
                if (id != null) {
                    SoundEvent sound = SoundEvent.REGISTRY.getObject(new ResourceLocation(id));
                    if (sound != null) {
                        villager.world.playSound(null, villager.posX, villager.posY, villager.posZ,
                                sound, SoundCategory.NEUTRAL, 1.0F, 1.0F);
                    }
                }
            };
        });
        register("give", json -> {
            ItemStack parsed = parseItemStack(json);
            return (villager, player) -> {
                if (!parsed.isEmpty()) {
                    ItemStack given = parsed.copy();
                    if (!player.inventory.addItemStackToInventory(given)) {
                        player.entityDropItem(given, 0.5F);
                    }
                }
            };
        });
        register("take", json -> {
            ItemStack parsed = parseItemStack(json);
            return (villager, player) -> {
                if (!parsed.isEmpty()) {
                    removeFromInventory(player, parsed);
                }
            };
        });
        register("set_profession", json -> {
            String id = asString(json);
            return (villager, player) -> {
                if (id == null || villager.isChild()) {
                    return;
                }
                VillagerRegistry.VillagerProfession profession = resolveProfession(id);
                if (profession != null) {
                    villager.setProfession(profession);
                    villager.setVanillaCareer(profession.getRandomCareer(villager.world.rand));
                    villager.refreshSpecialAI();
                }
            };
        });
        register("marry", json -> (villager, player) -> {
            if (!villager.isChild() && !villager.isMarried()) {
                villager.marry(player);
            }
        });
        register("divorce", json -> (villager, player) -> {
            if (villager.isMarried()) {
                villager.endMarriage();
            }
        });
        register("engage", json -> (villager, player) -> {
            if (!villager.isChild() && !villager.isMarried()) {
                villager.engage(player);
            }
        });
        // 交互动作动画：nod/shake/hug/kiss/cheer/gift 或数字 1-6
        register("animation", json -> {
            int animation = parseAnimation(json);
            return (villager, player) -> {
                if (animation <= 0) {
                    return;
                }
                playAnimation(villager, animation);
            };
        });
        // 粒子动作：支持 EnumParticleTypes 名称
        register("particle", json -> {
            String name = asString(json);
            int count = 8;
            if (json != null && json.isJsonObject()) {
                JsonObject object = json.getAsJsonObject();
                name = object.has("type") ? object.get("type").getAsString() : name;
                count = object.has("count") ? Math.max(1, object.get("count").getAsInt()) : count;
            }
            final EnumParticleTypes particle = resolveParticle(name);
            final int particleCount = count;
            return (villager, player) -> {
                if (particle != null && villager.world instanceof net.minecraft.world.WorldServer) {
                    ((net.minecraft.world.WorldServer) villager.world).spawnParticle(particle,
                            villager.posX, villager.posY + 1.0D, villager.posZ, particleCount,
                            0.3D, 0.4D, 0.3D, 0.02D);
                }
            };
        });
        // 设置长期记忆标记，配合 if/flag 条件做剧情分支
        register("flag", json -> {
            String id;
            long ticks = 24_000L;
            if (json != null && json.isJsonObject()) {
                JsonObject object = json.getAsJsonObject();
                id = object.has("id") ? object.get("id").getAsString() : null;
                if (object.has("ticks")) {
                    ticks = object.get("ticks").getAsLong();
                }
            } else {
                id = asString(json);
            }
            final String flagId = id;
            final long flagTicks = ticks;
            return (villager, player) -> {
                if (flagId != null) {
                    String resolved = flagId.contains("%s") && player != null ? flagId.replace("%s", player.getUniqueID().toString()) : flagId;
                    villager.getLongTermMemory().remember(resolved, flagTicks);
                }
            };
        });
        // 顺序动作块：依次执行数组中的每个动作对象
        register("sequence", json -> {
            List<Actions> blocks = parseActionBlocks(json);
            return (villager, player) -> {
                for (Actions block : blocks) {
                    block.trigger(villager, player);
                }
            };
        });
        // 兼容别名
        register("actions", json -> {
            List<Actions> blocks = parseActionBlocks(json);
            return (villager, player) -> {
                for (Actions block : blocks) {
                    block.trigger(villager, player);
                }
            };
        });
        // 加权随机分支：数组元素可为 {weight, actions} 或直接动作对象
        register("random", json -> {
            final List<Actions> blocks = new LinkedList<>();
            final List<Integer> weights = new LinkedList<>();
            if (json != null && json.isJsonArray()) {
                for (JsonElement element : json.getAsJsonArray()) {
                    if (!element.isJsonObject()) {
                        continue;
                    }
                    JsonObject entry = element.getAsJsonObject();
                    int weight = 1;
                    if (entry.has("weight")) {
                        weight = Math.max(1, entry.get("weight").getAsInt());
                    }
                    Actions block = entry.has("actions")
                            ? parseActionsObject(entry.get("actions"))
                            : parseActionsObject(entry);
                    blocks.add(block);
                    weights.add(weight);
                }
            }
            return (villager, player) -> {
                if (blocks.isEmpty()) {
                    return;
                }
                int total = 0;
                for (int weight : weights) {
                    total += weight;
                }
                int roll = villager.getRNG().nextInt(Math.max(1, total));
                int cumulative = 0;
                for (int i = 0; i < blocks.size(); i++) {
                    cumulative += weights.get(i);
                    if (roll < cumulative) {
                        blocks.get(i).trigger(villager, player);
                        return;
                    }
                }
                blocks.get(blocks.size() - 1).trigger(villager, player);
            };
        });
        // 概率动作块：{chance: 35, actions: {...}, else: {...}}
        register("chance", json -> {
            JsonObject object = json != null && json.isJsonObject() ? json.getAsJsonObject() : new JsonObject();
            int percent = object.has("chance") ? object.get("chance").getAsInt() : 50;
            Actions thenBlock = parseActionsObject(object.has("actions") ? object.get("actions") : null);
            Actions elseBlock = parseActionsObject(object.has("else") ? object.get("else") : null);
            final int threshold = percent;
            return (villager, player) -> {
                if (villager.getRNG().nextInt(100) < threshold) {
                    thenBlock.trigger(villager, player);
                } else {
                    elseBlock.trigger(villager, player);
                }
            };
        });
        // 条件动作块：{condition: {...}, then: {...}, else: {...}}
        register("if", json -> {
            JsonObject object = json != null && json.isJsonObject() ? json.getAsJsonObject() : new JsonObject();
            JsonObject condition = object.has("condition") && object.get("condition").isJsonObject()
                    ? object.getAsJsonObject("condition") : new JsonObject();
            Actions thenBlock = parseActionsObject(object.has("then") ? object.get("then") : null);
            Actions elseBlock = parseActionsObject(object.has("else") ? object.get("else") : null);
            return (villager, player) -> {
                if (evaluateCondition(condition, villager, player)) {
                    thenBlock.trigger(villager, player);
                } else {
                    elseBlock.trigger(villager, player);
                }
            };
        });
        register("heal", json -> {
            float amount = json == null || json.isJsonNull() ? 4.0F : (float) json.getAsDouble();
            return (villager, player) -> villager.heal(amount);
        });
        // 遗忘长期记忆标记
        register("forget", json -> {
            String id = asString(json);
            if (json != null && json.isJsonObject()) {
                JsonObject object = json.getAsJsonObject();
                id = object.has("id") ? object.get("id").getAsString() : null;
            }
            final String flagId = id;
            return (villager, player) -> {
                if (flagId != null) {
                    String resolved = flagId.contains("%s") && player != null
                            ? flagId.replace("%s", player.getUniqueID().toString()) : flagId;
                    villager.getLongTermMemory().forget(resolved);
                }
            };
        });
        register("remove_flag", json -> {
            String id = asString(json);
            return (villager, player) -> {
                if (id != null) {
                    String resolved = id.contains("%s") && player != null
                            ? id.replace("%s", player.getUniqueID().toString()) : id;
                    villager.getLongTermMemory().forget(resolved);
                }
            };
        });
        // 给予玩家经验
        register("xp", json -> {
            int amount = asInt(json);
            if (json != null && json.isJsonObject() && json.getAsJsonObject().has("amount")) {
                amount = json.getAsJsonObject().get("amount").getAsInt();
            }
            final int xp = amount;
            return (villager, player) -> {
                if (player != null) {
                    player.addExperience(xp);
                }
            };
        });
        // 对村民造成伤害（下限保留 0.5 生命值，避免数据动作误杀）
        register("damage", json -> {
            float amount = json == null || json.isJsonNull() ? 2.0F : json.getAsFloat();
            return (villager, player) -> villager.setHealth(Math.max(0.5F, villager.getHealth() - amount));
        });
        // 村民丢出物品
        register("drop", json -> {
            ItemStack parsed = parseItemStack(json);
            return (villager, player) -> {
                if (!parsed.isEmpty()) {
                    villager.entityDropItem(parsed.copy(), 0.5F);
                }
            };
        });
        // 村民手持物品
        register("equip", json -> {
            ItemStack parsed = parseItemStack(json);
            return (villager, player) -> {
                if (!parsed.isEmpty()) {
                    villager.setHeldItem(net.minecraft.util.EnumHand.MAIN_HAND, parsed.copy());
                }
            };
        });
        // 传送：teleport: "player" 或 {x,y,z}
        register("teleport", json -> {
            String target = asString(json);
            final double[] coords = new double[3];
            final boolean fixed;
            if (json != null && json.isJsonObject()) {
                JsonObject object = json.getAsJsonObject();
                fixed = object.has("x") && object.has("y") && object.has("z");
                coords[0] = fixed ? object.get("x").getAsDouble() : 0;
                coords[1] = fixed ? object.get("y").getAsDouble() : 0;
                coords[2] = fixed ? object.get("z").getAsDouble() : 0;
            } else {
                fixed = false;
            }
            final String mode = target;
            return (villager, player) -> {
                if (fixed) {
                    villager.setPositionAndUpdate(coords[0], coords[1], coords[2]);
                } else if ("player".equalsIgnoreCase(mode) && player != null) {
                    villager.setPositionAndUpdate(player.posX, player.posY, player.posZ);
                }
            };
        });
    }

    private final List<Action> actions;
    private final boolean positive;
    private final boolean negative;

    public Actions(List<Action> actions, boolean positive, boolean negative) {
        this.actions = actions == null ? new LinkedList<>() : actions;
        this.positive = positive;
        this.negative = negative;
    }

    public static Actions empty() {
        return new Actions(new LinkedList<>(), false, false);
    }

    public static Actions fromJson(JsonObject json) {
        return parseActions(json, true);
    }

    private static Actions parseActions(JsonObject json, boolean autoQuit) {
        List<Action> actions = new LinkedList<>();
        boolean positive = false;
        boolean negative = false;

        if (json != null) {
            for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
                String key = entry.getKey();
                ActionFactory factory = TYPES.get(key);
                if (factory == null) {
                    MCA.getLog().debug("Unknown dialogue action '{}'", key);
                    continue;
                }
                Action action = factory.parse(entry.getValue());
                if (action != null) {
                    actions.add(action);
                }
                if ("positive".equals(key)) {
                    positive = true;
                } else if ("negative".equals(key)) {
                    negative = true;
                }
            }
        }
        if (autoQuit && (json == null || !json.has("next"))) {
            ActionFactory quit = TYPES.get("quit");
            if (quit != null) {
                Action action = quit.parse(null);
                if (action != null) {
                    actions.add(action);
                }
            }
        }
        return new Actions(actions, positive, negative);
    }

    private static List<Actions> parseActionBlocks(JsonElement json) {
        List<Actions> blocks = new LinkedList<>();
        if (json == null || json.isJsonNull()) {
            return blocks;
        }
        if (json.isJsonArray()) {
            for (JsonElement element : json.getAsJsonArray()) {
                Actions block = parseActionsObject(element);
                if (block != null) {
                    blocks.add(block);
                }
            }
        } else {
            Actions block = parseActionsObject(json);
            if (block != null) {
                blocks.add(block);
            }
        }
        return blocks;
    }

    private static Actions parseActionsObject(JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return Actions.empty();
        }
        if (element.isJsonArray()) {
            JsonObject wrapper = new JsonObject();
            wrapper.add("sequence", element);
            return parseActions(wrapper, false);
        }
        if (!element.isJsonObject()) {
            return Actions.empty();
        }
        JsonObject object = element.getAsJsonObject();
        if (object.has("actions") && object.get("actions").isJsonObject()) {
            return parseActions(object.getAsJsonObject("actions"), false);
        }
        return parseActions(object, false);
    }

    private static int parseAnimation(JsonElement json) {
        if (json == null || json.isJsonNull()) {
            return 0;
        }
        if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isNumber()) {
            return json.getAsInt();
        }
        String name = asString(json);
        if (name == null) {
            return 0;
        }
        if (name.equalsIgnoreCase("nod")) return EntityVillagerMCA.ANIMATION_NOD;
        if (name.equalsIgnoreCase("shake")) return EntityVillagerMCA.ANIMATION_SHAKE;
        if (name.equalsIgnoreCase("hug")) return EntityVillagerMCA.ANIMATION_HUG;
        if (name.equalsIgnoreCase("kiss")) return EntityVillagerMCA.ANIMATION_KISS;
        if (name.equalsIgnoreCase("cheer")) return EntityVillagerMCA.ANIMATION_CHEER;
        if (name.equalsIgnoreCase("gift")) return EntityVillagerMCA.ANIMATION_GIFT;
        return 0;
    }

    private static void playAnimation(EntityVillagerMCA villager, int animation) {
        villager.playInteractionAnimation(animation);
        if (animation == EntityVillagerMCA.ANIMATION_HUG) {
            villager.world.playSound(null, villager.posX, villager.posY, villager.posZ,
                    SoundsMCA.interaction_hug, SoundCategory.NEUTRAL, 1.0F, 1.0F);
        } else if (animation == EntityVillagerMCA.ANIMATION_KISS) {
            villager.world.playSound(null, villager.posX, villager.posY, villager.posZ,
                    SoundsMCA.interaction_kiss, SoundCategory.NEUTRAL, 1.0F, 1.0F);
        }
    }

    private static EnumParticleTypes resolveParticle(String name) {
        if (name == null) {
            return null;
        }
        try {
            return EnumParticleTypes.valueOf(name.toUpperCase(java.util.Locale.ENGLISH));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** 供 if 动作块使用的复合条件：多个字段按 AND 组合。 */
    private static boolean evaluateCondition(JsonObject condition, EntityVillagerMCA villager, EntityPlayerMP player) {
        if (condition == null || condition.size() == 0) {
            return true;
        }
        if (condition.has("chance")) {
            if (villager.getRNG().nextInt(100) >= condition.get("chance").getAsInt()) {
                return false;
            }
        }
        if (condition.has("flag") || condition.has("memory")) {
            String id = condition.has("flag") ? condition.get("flag").getAsString() : condition.get("memory").getAsString();
            if (id.contains("%s") && player != null) {
                id = id.replace("%s", player.getUniqueID().toString());
            }
            if (villager.getLongTermMemory().getMemory(id) <= 0L) {
                return false;
            }
        }
        if (condition.has("profession")) {
            String wanted = condition.get("profession").getAsString();
            String actual = villager.getProfessionForge() == null || villager.getProfessionForge().getRegistryName() == null
                    ? "" : villager.getProfessionForge().getRegistryName().getPath();
            String normalized = wanted.indexOf(':') >= 0 ? wanted.substring(wanted.indexOf(':') + 1) : wanted;
            if (!actual.equalsIgnoreCase(normalized)) {
                return false;
            }
        }
        if (condition.has("trait")) {
            mca.entity.ai.Traits.Trait trait = mca.entity.ai.Traits.get(condition.get("trait").getAsString());
            if (trait == null || !villager.getTraits().hasTrait(trait)) {
                return false;
            }
        }
        if (condition.has("hearts_min") && player != null) {
            if (villager.getPlayerHistoryFor(player.getUniqueID()).getHearts() < condition.get("hearts_min").getAsInt()) {
                return false;
            }
        }
        if (condition.has("mood")) {
            String wanted = condition.get("mood").getAsString();
            if (!villager.getMood().getName().equalsIgnoreCase(wanted)) {
                return false;
            }
        }
        if (condition.has("age_group")) {
            String wanted = condition.get("age_group").getAsString();
            boolean childWanted = wanted.equalsIgnoreCase("child") || wanted.equalsIgnoreCase("baby");
            if (villager.isChild() != childWanted) {
                return false;
            }
        }
        // 复合逻辑条件：not / all / any
        if (condition.has("not") && condition.get("not").isJsonObject()
                && evaluateCondition(condition.getAsJsonObject("not"), villager, player)) {
            return false;
        }
        if (condition.has("all") && condition.get("all").isJsonArray()) {
            for (JsonElement element : condition.getAsJsonArray("all")) {
                if (element.isJsonObject() && !evaluateCondition(element.getAsJsonObject(), villager, player)) {
                    return false;
                }
            }
        }
        if (condition.has("any") && condition.get("any").isJsonArray()) {
            boolean matched = false;
            for (JsonElement element : condition.getAsJsonArray("any")) {
                if (element.isJsonObject() && evaluateCondition(element.getAsJsonObject(), villager, player)) {
                    matched = true;
                    break;
                }
            }
            if (!matched) {
                return false;
            }
        }
        // 复用完整 InteractionPredicate 条件体系（profession/age_group/gender/min_health/is_married/has_home/has_village/mood/personality/is_pregnant/trait/hearts_min/hearts_max/memory/advancement/rank/time_min/time_max/biome/constraints/village_has_building 等）
        for (Map.Entry<String, JsonElement> entry : condition.entrySet()) {
            String key = entry.getKey();
            if ("chance".equals(key) || "flag".equals(key) || "memory".equals(key) || "profession".equals(key)
                    || "trait".equals(key) || "hearts_min".equals(key) || "mood".equals(key)
                    || "age_group".equals(key) || "not".equals(key) || "all".equals(key) || "any".equals(key)) {
                continue;
            }
            if (!InteractionPredicate.CONDITION_TYPES.containsKey(key)) {
                continue;
            }
            JsonObject single = new JsonObject();
            single.add(key, entry.getValue());
            InteractionPredicate predicate = InteractionPredicate.fromJson(single);
            if (predicate.test(villager, player) <= 0.0F) {
                return false;
            }
        }
        return true;
    }

    public void trigger(EntityVillagerMCA villager, EntityPlayerMP player) {
        for (Action action : actions) {
            action.trigger(villager, player);
        }
    }

    public boolean isPositive() {
        return positive;
    }

    public boolean isNegative() {
        return negative;
    }

    private static String asString(JsonElement value) {
        try {
            return value == null || value.isJsonNull() ? null : value.getAsString();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static int asInt(JsonElement value) {
        try {
            return value == null || value.isJsonNull() ? 0 : value.getAsInt();
        } catch (RuntimeException e) {
            return 0;
        }
    }

    private static ItemStack parseItemStack(JsonElement json) {
        if (json == null || json.isJsonNull()) {
            return ItemStack.EMPTY;
        }
        String id;
        int count = 1;
        if (json.isJsonPrimitive()) {
            id = json.getAsString();
        } else if (json.isJsonObject()) {
            JsonObject object = json.getAsJsonObject();
            id = object.has("item") ? object.get("item").getAsString()
                    : object.has("id") ? object.get("id").getAsString() : null;
            if (object.has("count")) {
                count = Math.max(1, object.get("count").getAsInt());
            }
        } else {
            return ItemStack.EMPTY;
        }
        if (id == null || id.isEmpty()) {
            return ItemStack.EMPTY;
        }
        Item item = Item.getByNameOrId(id);
        return item == null ? ItemStack.EMPTY : new ItemStack(item, count);
    }

    private static void removeFromInventory(EntityPlayerMP player, ItemStack target) {
        int remaining = target.getCount();
        for (int i = 0; i < player.inventory.mainInventory.size() && remaining > 0; i++) {
            ItemStack stack = player.inventory.mainInventory.get(i);
            if (!stack.isEmpty() && stack.isItemEqual(target) && ItemStack.areItemStackTagsEqual(stack, target)) {
                int take = Math.min(remaining, stack.getCount());
                stack.shrink(take);
                remaining -= take;
            }
        }
    }

    private static VillagerRegistry.VillagerProfession resolveProfession(String id) {
        String path = id.indexOf(':') >= 0 ? id : "mca:" + id;
        if (ProfessionsMCA.registry != null) {
            return ProfessionsMCA.registry.getValue(new ResourceLocation(path));
        }
        return null;
    }

    private static void register(String name, ActionFactory factory) {
        TYPES.put(name, factory);
    }

    public interface Action {
        void trigger(EntityVillagerMCA villager, EntityPlayerMP player);
    }

    public interface ActionFactory {
        Action parse(JsonElement json);
    }
}
