package mca.dialogue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import mca.entity.EntityVillagerMCA;
import net.minecraft.entity.player.EntityPlayer;

import java.util.LinkedList;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * 对话问题节点，移植自高版本 Question。
 */
public class Question {
    private final String name;
    private final List<Answer> answers;
    private final boolean auto;
    private final boolean silent;
    private final Random random = new Random();

    public Question(String id, List<Answer> answers, boolean auto, boolean silent) {
        this.name = id;
        this.answers = answers == null ? new LinkedList<>() : answers;
        this.auto = auto;
        this.silent = silent;
    }

    public static Question fromJson(String id, JsonObject json) {
        boolean auto = json.has("auto") && json.get("auto").getAsBoolean();
        boolean silent = json.has("silent") && json.get("silent").getAsBoolean();

        List<Answer> answers = new LinkedList<>();
        if (json.has("answers") && json.get("answers").isJsonArray()) {
            for (JsonElement element : json.getAsJsonArray("answers")) {
                if (element.isJsonObject()) {
                    answers.add(Answer.fromJson(element.getAsJsonObject()));
                }
            }
        }

        // 高版本允许用 baseConditions 为所有回答的第 r 个结果统一附加条件
        if (json.has("baseConditions") && json.get("baseConditions").isJsonArray()) {
            int r = 0;
            for (JsonElement conditions : json.getAsJsonArray("baseConditions")) {
                if (!conditions.isJsonArray()) {
                    r++;
                    continue;
                }
                for (JsonElement element : conditions.getAsJsonArray()) {
                    InteractionPredicate predicate = InteractionPredicate.fromJson(element.getAsJsonObject());
                    int finalR = r;
                    for (Answer answer : answers) {
                        if (answer.getResults().size() > finalR) {
                            answer.getResults().get(finalR).getConditions().add(predicate);
                        }
                    }
                }
                r++;
            }
        }
        return new Question(id, answers, auto, silent);
    }

    public static String getTranslationKey(String question) {
        return "dialogue." + question;
    }

    public static String getTranslationKey(String question, String answer) {
        return "dialogue." + question + "." + answer;
    }

    public String getName() {
        return name;
    }

    public List<Answer> getAnswers() {
        return answers;
    }

    public boolean isCloseScreen() {
        return answers == null;
    }

    public Answer getAnswer(String answerName) {
        for (Answer answer : answers) {
            if (answer.getName().equals(answerName)) {
                return answer;
            }
        }
        return null;
    }

    public boolean isAuto() {
        return auto;
    }

    public boolean isSilent() {
        return silent;
    }

    public void merge(Question other) {
        if (other != null) {
            answers.addAll(other.getAnswers());
        }
    }

    public Answer getRandomAnswer() {
        if (answers.isEmpty()) {
            return null;
        }
        return answers.get(random.nextInt(answers.size()));
    }

    public List<String> getValidAnswers(EntityPlayer player, EntityVillagerMCA villager) {
        Set<Constraint> constraints = Constraint.allMatching(villager, player);
        List<String> valid = new LinkedList<>();
        for (Answer answer : answers) {
            if (answer.isValidForConstraint(constraints)) {
                valid.add(answer.getName());
            }
        }
        return valid;
    }
}
