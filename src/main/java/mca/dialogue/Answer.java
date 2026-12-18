package mca.dialogue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.LinkedList;
import java.util.List;
import java.util.Set;

/**
 * 对话回答，移植自高版本 Answer。
 */
public class Answer {
    private final String name;
    private final int priority;
    private final List<Constraint> constraints;
    private final List<Result> results;

    public Answer(String name, List<Constraint> constraints, List<Result> results, int priority) {
        this.name = name == null ? "" : name;
        this.constraints = constraints == null ? new LinkedList<>() : constraints;
        this.results = results == null ? new LinkedList<>() : results;
        this.priority = priority;
    }

    public static Answer fromJson(JsonObject json) {
        String name = json.has("name") ? json.get("name").getAsString() : "";
        int priority = json.has("priority") ? json.get("priority").getAsInt() : 0;
        List<Constraint> constraints = Constraint.fromStringList(
                json.has("constraints") ? json.get("constraints").getAsString() : ""
        );

        List<Result> results = new LinkedList<>();
        if (json.has("results") && json.get("results").isJsonArray()) {
            for (JsonElement element : json.getAsJsonArray("results")) {
                if (element.isJsonObject()) {
                    results.add(Result.fromJson(element.getAsJsonObject()));
                }
            }
        }
        return new Answer(name, constraints, results, priority);
    }

    public String getName() {
        return name;
    }

    public List<Result> getResults() {
        return results;
    }

    public int getPriority() {
        return priority;
    }

    public List<Constraint> getConstraints() {
        return constraints;
    }

    public boolean isValidForConstraint(Set<Constraint> activeConstraints) {
        return activeConstraints.containsAll(this.constraints);
    }
}
