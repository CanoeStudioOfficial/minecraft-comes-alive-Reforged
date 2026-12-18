package mca.client.render;

import mca.appearance.AppearanceStyle;
import mca.core.MCA;
import mca.entity.EntityVillagerMCA;
import mca.enums.EnumGender;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.io.IOException;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 现代外观目录：索引 assets/mca/skins/layers 下的肤色、脸型、发型、分层发型与服装图层。
 */
@SideOnly(Side.CLIENT)
public final class AppearanceCatalog {
    private static final String LAYER_ROOT = "skins/layers/";
    private static final Map<String, Boolean> EXISTENCE_CACHE = new HashMap<>();
    private static final Map<String, Integer> COUNT_CACHE = new HashMap<>();

    private AppearanceCatalog() {
    }

    public static void clearCache() {
        EXISTENCE_CACHE.clear();
        COUNT_CACHE.clear();
    }

    public static ResourceLocation layer(String relativePath) {
        return new ResourceLocation(MCA.MODID, LAYER_ROOT + relativePath);
    }

    public static boolean layerExists(String relativePath) {
        Boolean cached = EXISTENCE_CACHE.get(relativePath);
        if (cached != null) {
            return cached;
        }
        boolean exists;
        IResourceManager manager = Minecraft.getMinecraft().getResourceManager();
        try (IResource ignored = manager.getResource(layer(relativePath))) {
            exists = true;
        } catch (IOException | RuntimeException ignored) {
            exists = false;
        }
        EXISTENCE_CACHE.put(relativePath, exists);
        return exists;
    }

    public static String getGenderFolder(EnumGender gender) {
        return gender == EnumGender.FEMALE ? "female" : "male";
    }

    public static int getFaceCount() {
        Integer cached = COUNT_CACHE.get("face");
        if (cached != null) {
            return cached;
        }
        int count = probeCount("face/normal/", ".png", 0, 32);
        if (count <= 0) {
            count = AppearanceStyle.FACE_COUNT;
        }
        COUNT_CACHE.put("face", count);
        return count;
    }

    public static int getSkinToneCount() {
        Integer cached = COUNT_CACHE.get("skin");
        if (cached != null) {
            return cached;
        }
        int count = probeCount("skin/male/", ".png", 0, 16);
        if (count <= 0) {
            count = 5;
        }
        COUNT_CACHE.put("skin", count);
        return count;
    }

    public static int getHairCount(EnumGender gender) {
        String folder = getGenderFolder(gender);
        String key = "hair:" + folder;
        Integer cached = COUNT_CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        int count = probeCount("hair/" + folder + "/", ".png", 0, 64);
        if (count <= 0) {
            count = AppearanceStyle.HAIR_COUNT;
        }
        COUNT_CACHE.put(key, count);
        return count;
    }

    public static int getLayeredHairCount(String part) {
        String key = "layered:" + part;
        Integer cached = COUNT_CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        int count = probeCount("layered_hair/" + part + "/", ".png", 1, 32);
        COUNT_CACHE.put(key, count);
        return count;
    }

    public static String getProfessionFolder(EntityVillagerMCA villager) {
        if (villager.isChild()) {
            return "child";
        }
        String candidate = "none";
        if (villager.getProfessionForge() != null && villager.getProfessionForge().getRegistryName() != null) {
            String path = villager.getProfessionForge().getRegistryName().getPath().toLowerCase(Locale.ROOT);
            switch (path) {
                case "bandit":
                case "sinister_merchant":
                    candidate = "none";
                    break;
                case "red_engineer":
                    candidate = "toolsmith";
                    break;
                case "alchemist":
                    candidate = "cleric";
                    break;
                case "adventurer":
                    candidate = "cartographer";
                    break;
                default:
                    candidate = path;
                    break;
            }
        }
        return candidate;
    }

    public static String getClothingStyle(EntityVillagerMCA villager) {
        return villager.get(EntityVillagerMCA.IS_INFECTED) ? "zombie" : "normal";
    }

    public static String resolveClothingFolder(String style, String genderFolder, String professionFolder) {
        if (hasClothing(style, genderFolder, professionFolder)) {
            return professionFolder;
        }
        if (hasClothing(style, genderFolder, "none")) {
            return "none";
        }
        if (hasClothing(style, "neutral", professionFolder)) {
            return "neutral";
        }
        return "none";
    }

    private static boolean hasClothing(String style, String genderFolder, String professionFolder) {
        return layerExists("clothing/" + style + "/" + genderFolder + "/" + professionFolder + "/0.png");
    }

    public static int getClothingCount(String style, String genderFolder, String professionFolder) {
        String folder = resolveClothingFolder(style, genderFolder, professionFolder);
        String key = "clothing:" + style + ":" + genderFolder + ":" + folder;
        Integer cached = COUNT_CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        int count = probeCount("clothing/" + style + "/" + genderFolder + "/" + folder + "/", ".png", 0, 64);
        COUNT_CACHE.put(key, count);
        return count;
    }

    public static int getClothingCountForVillager(EntityVillagerMCA villager) {
        EnumGender gender = EnumGender.byId(villager.get(EntityVillagerMCA.GENDER));
        String genderFolder = getGenderFolder(gender);
        String style = getClothingStyle(villager);
        String profession = getProfessionFolder(villager);
        return Math.max(1, getClothingCount(style, genderFolder, profession));
    }

    public static String getComponentTitle(int component) {
        String key = "gui.appearance.component." + componentNameKey(component);
        String localized = MCA.getLocalizer().localize(key);
        return localized.equals(key) ? componentNameKey(component) : localized;
    }

    public static String describeComponentValue(int component, int value) {
        if (component == AppearanceStyle.COMPONENT_SKIN && value == 0) {
            String key = "gui.appearance.skin.genetic";
            String localized = MCA.getLocalizer().localize(key);
            return localized.equals(key) ? "Genetic" : localized;
        }
        return String.valueOf(value);
    }

    private static String componentNameKey(int component) {
        switch (component) {
            case AppearanceStyle.COMPONENT_SKIN:
                return "skin";
            case AppearanceStyle.COMPONENT_FACE:
                return "face";
            case AppearanceStyle.COMPONENT_HAIR:
                return "hair";
            case AppearanceStyle.COMPONENT_LAYERED_HAIR:
                return "layered_hair";
            case AppearanceStyle.COMPONENT_CLOTHING:
                return "clothing";
            default:
                return "unknown";
        }
    }

    private static int probeCount(String prefix, String suffix, int start, int max) {
        int highest = start - 1;
        int consecutiveMisses = 0;
        for (int i = start; i < max; i++) {
            if (layerExists(prefix + i + suffix)) {
                highest = i;
                consecutiveMisses = 0;
            } else if (++consecutiveMisses >= 8) {
                break;
            }
        }
        return highest < start ? 0 : highest - start + 1;
    }
}
