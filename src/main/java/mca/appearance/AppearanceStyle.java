package mca.appearance;

import mca.entity.EntityVillagerMCA;

/**
 * 现代外观目录中的可切换部件：肤色覆盖、脸型、发型、分层发型、服装款式。
 * 所有部件打包进单个整数 DataParameter，便于同步与保存。
 */
public final class AppearanceStyle {
    public static final int COMPONENT_SKIN = 0;
    public static final int COMPONENT_FACE = 1;
    public static final int COMPONENT_HAIR = 2;
    public static final int COMPONENT_LAYERED_HAIR = 3;
    public static final int COMPONENT_CLOTHING = 4;
    public static final int COMPONENT_COUNT = 5;

    public static final int SKIN_OPTION_COUNT = 6; // 0 = 继承基因，1..5 = 固定肤色 0..4
    public static final int FACE_COUNT = 12;
    public static final int HAIR_COUNT = 40;
    public static final int LAYERED_HAIR_COUNT = 16;
    public static final int CLOTHING_VARIANT_COUNT = 16;

    private static final int VALID_FLAG = 1 << 30;

    private final int skinOverride;
    private final int face;
    private final int hair;
    private final int layeredHair;
    private final int clothing;

    public AppearanceStyle(int skinOverride, int face, int hair, int layeredHair, int clothing) {
        this.skinOverride = clamp(skinOverride, 0, SKIN_OPTION_COUNT - 1);
        this.face = clamp(face, 0, FACE_COUNT - 1);
        this.hair = clamp(hair, 0, HAIR_COUNT - 1);
        this.layeredHair = clamp(layeredHair, 0, LAYERED_HAIR_COUNT - 1);
        this.clothing = clamp(clothing, 0, CLOTHING_VARIANT_COUNT - 1);
    }

    public int getSkinOverride() {
        return skinOverride;
    }

    public int getFace() {
        return face;
    }

    public int getHair() {
        return hair;
    }

    public int getLayeredHair() {
        return layeredHair;
    }

    public int getClothing() {
        return clothing;
    }

    public int getComponent(int component) {
        switch (component) {
            case COMPONENT_SKIN:
                return skinOverride;
            case COMPONENT_FACE:
                return face;
            case COMPONENT_HAIR:
                return hair;
            case COMPONENT_LAYERED_HAIR:
                return layeredHair;
            case COMPONENT_CLOTHING:
                return clothing;
            default:
                return 0;
        }
    }

    public AppearanceStyle withComponent(int component, int value) {
        switch (component) {
            case COMPONENT_SKIN:
                return new AppearanceStyle(value, face, hair, layeredHair, clothing);
            case COMPONENT_FACE:
                return new AppearanceStyle(skinOverride, value, hair, layeredHair, clothing);
            case COMPONENT_HAIR:
                return new AppearanceStyle(skinOverride, face, value, layeredHair, clothing);
            case COMPONENT_LAYERED_HAIR:
                return new AppearanceStyle(skinOverride, face, hair, value, clothing);
            case COMPONENT_CLOTHING:
                return new AppearanceStyle(skinOverride, face, hair, layeredHair, value);
            default:
                return this;
        }
    }

    public static int componentOptionCount(int component) {
        switch (component) {
            case COMPONENT_SKIN:
                return SKIN_OPTION_COUNT;
            case COMPONENT_FACE:
                return FACE_COUNT;
            case COMPONENT_HAIR:
                return HAIR_COUNT;
            case COMPONENT_LAYERED_HAIR:
                return LAYERED_HAIR_COUNT;
            case COMPONENT_CLOTHING:
                return CLOTHING_VARIANT_COUNT;
            default:
                return 1;
        }
    }

    public int pack() {
        int packed = VALID_FLAG;
        packed |= (skinOverride & 0x7);
        packed |= (face & 0xF) << 3;
        packed |= (hair & 0x3F) << 7;
        packed |= (layeredHair & 0xF) << 13;
        packed |= (clothing & 0x1F) << 17;
        return packed;
    }

    public static AppearanceStyle unpack(int packed) {
        int skin = packed & 0x7;
        int face = (packed >> 3) & 0xF;
        int hair = (packed >> 7) & 0x3F;
        int layered = (packed >> 13) & 0xF;
        int clothing = (packed >> 17) & 0x1F;
        return new AppearanceStyle(skin, face, hair, layered, clothing);
    }

    public static AppearanceStyle defaultsFor(EntityVillagerMCA villager) {
        long hash = villager.getUniqueID().getMostSignificantBits() ^ villager.getUniqueID().getLeastSignificantBits();
        if (hash == 0L) {
            hash = villager.getEntityId() * 0x9E3779B97F4A7C15L;
        }
        int face = (int) Math.floorMod(hash, FACE_COUNT);
        int hair = (int) Math.floorMod(hash >>> 8, HAIR_COUNT);
        int layered = (int) Math.floorMod(hash >>> 16, LAYERED_HAIR_COUNT);
        int clothing = (int) Math.floorMod(hash >>> 24, CLOTHING_VARIANT_COUNT);
        return new AppearanceStyle(0, face, hair, layered, clothing);
    }

    public static AppearanceStyle resolve(EntityVillagerMCA villager) {
        int raw = villager.getAppearanceStyle();
        if ((raw & VALID_FLAG) == 0) {
            return defaultsFor(villager);
        }
        return unpack(raw);
    }

    private static int clamp(int value, int min, int max) {
        return value < min ? min : Math.min(value, max);
    }
}
