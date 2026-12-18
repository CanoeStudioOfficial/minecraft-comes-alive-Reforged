package mca.entity.ai.relationship;

/**
 * High-version relationship state. The legacy 1.12 marriage enum maps onto these values.
 */
public enum RelationshipState {
    SINGLE("notMarried"),
    PROMISED("promised"),
    ENGAGED("engaged"),
    MARRIED_TO_VILLAGER("married"),
    MARRIED_TO_PLAYER("marriedToPlayer"),
    WIDOW("widow");

    private static final RelationshipState[] VALUES = values();

    private final String icon;

    RelationshipState(String icon) {
        this.icon = icon;
    }

    public static RelationshipState byId(int id) {
        if (id < 0 || id >= VALUES.length) {
            return SINGLE;
        }
        return VALUES[id];
    }

    public boolean isMarried() {
        return this == MARRIED_TO_PLAYER || this == MARRIED_TO_VILLAGER;
    }

    public RelationshipState base() {
        return this == MARRIED_TO_PLAYER ? MARRIED_TO_VILLAGER : this;
    }

    public String getIcon() {
        return icon;
    }
}
