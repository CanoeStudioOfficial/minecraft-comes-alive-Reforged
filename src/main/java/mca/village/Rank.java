package mca.village;

import java.util.Locale;

/**
 * 村庄等级，移植自高版本 Rank。
 */
public enum Rank {
    OUTLAW,
    PEASANT,
    MERCHANT,
    NOBLE,
    MAYOR,
    MONARCH;

    private static final Rank[] VALUES = values();

    public static Rank fromName(String name) {
        try {
            return valueOf(name.toUpperCase(Locale.ENGLISH));
        } catch (IllegalArgumentException ignored) {
        }
        return PEASANT;
    }

    public Rank promote() {
        if (ordinal() + 1 < VALUES.length) {
            return VALUES[ordinal() + 1];
        }
        return MONARCH;
    }

    public Rank degrade() {
        if (ordinal() - 1 >= 0) {
            return VALUES[ordinal() - 1];
        }
        return null;
    }

    public boolean isAtLeast(Rank rank) {
        return ordinal() >= rank.ordinal();
    }

    public String getTranslationKey() {
        return "gui.village.rank." + name().toLowerCase(Locale.ENGLISH);
    }
}
