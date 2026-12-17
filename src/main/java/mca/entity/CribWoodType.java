package mca.entity;

public enum CribWoodType {
    OAK, SPRUCE, ACACIA, BIRCH, CHERRY, CRIMSON, DARK_OAK, JUNGLE, MANGROVE, WARPED, BAMBOO;

    public String getId() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    public static CribWoodType byId(int id) {
        CribWoodType[] values = values();
        return values[Math.floorMod(id, values.length)];
    }
}
