package mca.entity.ai;

import mca.core.MCA;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * High-version villager personality registry. Stable ids are persisted and synchronized with clients.
 */
public final class Personality {
    private static final Map<String, Personality> BY_ID = new HashMap<>();
    private static final List<Personality> ALL = new ArrayList<>();

    public static final Personality UNASSIGNED = register("unassigned");
    public static final Personality FRIENDLY = register("friendly");
    public static final Personality FLIRTY = register("flirty");
    public static final Personality PLAYFUL = register("playful");
    public static final Personality GLOOMY = register("gloomy");
    public static final Personality SENSITIVE = register("sensitive");
    public static final Personality GREEDY = register("greedy");
    public static final Personality ODD = register("odd");
    public static final Personality CRABBY = register("crabby");
    public static final Personality EXTROVERTED = register("extroverted");
    public static final Personality INTROVERTED = register("introverted");
    public static final Personality RELAXED = register("relaxed");
    public static final Personality ANXIOUS = register("anxious");
    public static final Personality PEACEFUL = register("peaceful");
    public static final Personality UPBEAT = register("upbeat");

    private final String id;

    private Personality(String id) {
        this.id = id;
    }

    private static Personality register(String id) {
        Personality personality = new Personality(id.toLowerCase(Locale.ENGLISH));
        BY_ID.put(personality.id, personality);
        ALL.add(personality);
        return personality;
    }

    public String getId() {
        return id;
    }

    public String getTranslationKey() {
        return "personality." + id;
    }

    public String getDescriptionKey() {
        return "personalityDescription." + id;
    }

    public String getLocalizedName() {
        return MCA.getLocalizer().localize(getTranslationKey());
    }

    public boolean isValidFor(boolean child) {
        return !child || this != FLIRTY;
    }

    public static Personality getById(@Nullable String id) {
        if (id == null) {
            return UNASSIGNED;
        }
        String normalized = id.toLowerCase(Locale.ENGLISH);
        int colon = normalized.indexOf(':');
        if (colon >= 0) {
            normalized = normalized.substring(colon + 1);
        }
        Personality personality = BY_ID.get(normalized);
        return personality == null ? UNASSIGNED : personality;
    }

    public static Personality getRandom(Random random, boolean child) {
        List<Personality> valid = new ArrayList<>();
        for (Personality personality : ALL) {
            if (personality != UNASSIGNED && personality.isValidFor(child)) {
                valid.add(personality);
            }
        }
        if (valid.isEmpty()) {
            return FRIENDLY;
        }
        return valid.get(random.nextInt(valid.size()));
    }

    public static List<Personality> all() {
        return Collections.unmodifiableList(ALL);
    }
}
