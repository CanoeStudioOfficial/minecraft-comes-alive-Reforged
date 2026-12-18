package mca.dialogue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import mca.core.MCA;
import mca.entity.EntityVillagerMCA;
import mca.entity.data.PlayerHistory;
import net.minecraft.entity.player.EntityPlayer;

import java.util.LinkedList;
import java.util.List;

/**
 * 对话结果，包含权重、条件与动作，移植自高版本 Result。
 */
public class Result {
    private final Actions actions;
    private final int baseChance;
    private final List<InteractionPredicate> conditions;
    private final boolean applyFatigue;

    public Result(Actions actions, int baseChance, List<InteractionPredicate> conditions, boolean applyFatigue) {
        this.actions = actions;
        this.baseChance = baseChance;
        this.conditions = conditions == null ? new LinkedList<>() : conditions;
        this.applyFatigue = applyFatigue;
    }

    public static Result fromJson(JsonObject json) {
        Actions actions = json.has("actions") && json.get("actions").isJsonObject()
                ? Actions.fromJson(json.getAsJsonObject("actions"))
                : Actions.empty();
        int baseChance = json.has("baseChance") ? json.get("baseChance").getAsInt() : 0;

        List<InteractionPredicate> conditions = new LinkedList<>();
        if (json.has("conditions") && json.get("conditions").isJsonArray()) {
            for (JsonElement element : json.getAsJsonArray("conditions")) {
                if (element.isJsonObject()) {
                    conditions.add(InteractionPredicate.fromJson(element.getAsJsonObject()));
                }
            }
        }
        boolean applyFatigue = json.has("applyFatigue") && json.get("applyFatigue").getAsBoolean();
        return new Result(actions, baseChance, conditions, applyFatigue);
    }

    public Actions getActions() {
        return actions;
    }

    public int getBaseChance() {
        return baseChance;
    }

    public boolean shouldApplyFatigue() {
        return applyFatigue;
    }

    public List<InteractionPredicate> getConditions() {
        return conditions;
    }

    public Analysis getChances(EntityVillagerMCA villager, EntityPlayer player) {
        Analysis analysis = new Analysis();
        PlayerHistory history = player == null ? null : villager.getPlayerHistoryFor(player.getUniqueID());
        if (getBaseChance() != 0) {
            analysis.add("base", getBaseChance());
        }
        if (shouldApplyFatigue() && history != null && MCA.getConfig().enableDiminishingReturns) {
            int fatigue = (int) (history.getInteractionFatigue() * 1.0F);
            if (fatigue > 0) {
                analysis.add("fatigue", fatigue);
            }
        }
        for (InteractionPredicate predicate : conditions) {
            int chance = (int) (predicate.getChance() * predicate.test(villager, player));
            if (chance != 0) {
                String key = predicate.getConditionKeys().isEmpty() ? "condition" : predicate.getConditionKeys().get(0);
                analysis.add(key, chance);
            }
        }
        return analysis;
    }
}
