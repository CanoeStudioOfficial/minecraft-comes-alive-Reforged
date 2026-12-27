package mca.client.render;

import mca.appearance.AppearanceStyle;
import mca.appearance.GeneticAppearanceColors;
import mca.core.MCA;
import mca.entity.EntityVillagerMCA;
import mca.entity.ai.Genetics;
import mca.entity.ai.Traits;
import mca.enums.EnumGender;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 遗传外观合成器：按基因生成肤色、眼睛颜色、发色，从现代外观目录拼合
 * 肤色/脸型/发型/分层发型/服装图层，并缓存为动态纹理。
 */
@SideOnly(Side.CLIENT)
public final class GeneticVillagerTextureCache {
    private static final int SIZE = 64;
    private static final int MAX_CACHE = 2048;
    private static final LinkedHashMap<String, ResourceLocation> CACHE = new LinkedHashMap<>(256, 0.75F, true);
    private static boolean reloadListenerRegistered;

    private GeneticVillagerTextureCache() {
    }

    public static ResourceLocation getTexture(EntityVillagerMCA villager) {
        ensureReloadListener();
        AppearanceStyle style = AppearanceStyle.resolve(villager);
        EnumGender gender = EnumGender.byId(villager.get(EntityVillagerMCA.GENDER));
        String genderFolder = AppearanceCatalog.getGenderFolder(gender);
        String profession = AppearanceCatalog.getProfessionFolder(villager);
        boolean blinking = isBlinking(villager);
        boolean winter = isWinterClothing(villager);
        // 寒冷群系/降雪使用独立生成的 winter 服装贴图目录
        String clothingStyle = winter ? "winter" : AppearanceCatalog.getClothingStyle(villager);
        String key = buildCacheKey(villager, style, gender, profession, clothingStyle, blinking, winter);

        ResourceLocation cached = CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        try {
            BufferedImage image = compose(villager, style, genderFolder, profession, clothingStyle, blinking, winter);
            if (image == null) {
                return villager.getTextureResourceLocation();
            }
            if (CACHE.size() >= MAX_CACHE) {
                retireOldTextures(128);
            }
            ResourceLocation generated = Minecraft.getMinecraft().getTextureManager()
                    .getDynamicTextureLocation("mca_villager_appearance", new DynamicTexture(image));
            CACHE.put(key, generated);
            return generated;
        } catch (RuntimeException e) {
            MCA.getLog().warn("Could not compose modern appearance for villager " + villager.getUniqueID(), e);
            return villager.getTextureResourceLocation();
        }
    }

    private static String buildCacheKey(EntityVillagerMCA villager, AppearanceStyle style, EnumGender gender,
                                        String profession, String clothingStyle, boolean blinking, boolean winter) {
        boolean rainbow = villager.getTraits().hasTrait(Traits.RAINBOW)
                || villager.getTraits().hasTrait(Traits.RAINBOW_EYES);
        return style.pack() + "|" + gender.getId() + "|" + profession + "|" + clothingStyle
                + "|b" + (blinking ? 1 : 0) + "|w" + (winter ? 1 : 0)
                + "|e:" + resolveExpression(villager, blinking)
                + "|" + quantize(villager.getGenetics().getGene(Genetics.MELANIN))
                + "|" + quantize(villager.getGenetics().getGene(Genetics.HEMOGLOBIN))
                + "|" + quantize(villager.getGenetics().getGene(Genetics.EUMELANIN))
                + "|" + quantize(villager.getGenetics().getGene(Genetics.PHEOMELANIN))
                + "|" + quantize(villager.getGenetics().getGene(Genetics.SKIN))
                + "|" + quantize(villager.getGenetics().getGene(Genetics.EYE_COLOR))
                + "|" + (rainbow ? (villager.getEntityId() % 12) : 0);
    }

    /** 眨眼与表情状态：每隔约 4 秒眨眼约 120ms。 */
    private static boolean isBlinking(EntityVillagerMCA villager) {
        if (villager.isDead || villager.isSleeping()) {
            return false;
        }
        long tick = System.currentTimeMillis() / 120L;
        int phase = (int) ((tick + villager.getEntityId() * 7L) % 35L);
        return phase == 0;
    }

    /** 根据眨眼与交互动画选择表情贴图层（blink/happy/sad/angry/blush）。 */
    private static String resolveExpression(EntityVillagerMCA villager, boolean blinking) {
        if (blinking) {
            return "blink";
        }
        int animation = villager.getInteractionAnimation();
        if (animation == EntityVillagerMCA.ANIMATION_KISS) {
            return "blush";
        }
        if (animation == EntityVillagerMCA.ANIMATION_HUG || animation == EntityVillagerMCA.ANIMATION_CHEER
                || animation == EntityVillagerMCA.ANIMATION_GIFT) {
            return "happy";
        }
        if (animation == EntityVillagerMCA.ANIMATION_SHAKE) {
            return "sad";
        }
        return "";
    }

    /** 寒冷生物群系（雪原、冰原、冻洋等）自动切换冬装。 */
    private static boolean isWinterClothing(EntityVillagerMCA villager) {
        if (villager.world == null) {
            return false;
        }
        float temperature = villager.world.getBiome(villager.getPosition()).getTemperature(villager.getPosition());
        return temperature < 0.15F || villager.world.isRainingAt(villager.getPosition());
    }

    private static BufferedImage compose(EntityVillagerMCA villager, AppearanceStyle style, String genderFolder,
                                         String profession, String clothingStyle, boolean blinking, boolean winter) {
        BufferedImage canvas = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        String expression = resolveExpression(villager, blinking);
        boolean infected = villager.get(EntityVillagerMCA.IS_INFECTED);
        int toneCount = AppearanceCatalog.getSkinToneCount();
        int tone = style.getSkinOverride() > 0
                ? style.getSkinOverride() - 1
                : GeneticAppearanceColors.resolveSkinTone(villager.getGenetics(), villager.getTraits(), toneCount);
        tone = Math.max(0, Math.min(toneCount - 1, tone));

        BufferedImage skin = readLayer("skin/" + genderFolder + "/" + tone + ".png");
        if (skin == null) {
            skin = readLayer("skin/" + ("male".equals(genderFolder) ? "female" : "male") + "/" + tone + ".png");
        }
        if (skin == null) {
            return null;
        }
        drawPlain(canvas, infected ? infectSkin(skin) : skin);

        int faceCount = Math.max(1, AppearanceCatalog.getFaceCount());
        // 优先使用表情层（blink/happy/sad/angry/blush），否则使用外观目录脸型
        BufferedImage face = expression != null && !expression.isEmpty()
                ? readLayer("face/normal/" + expression + ".png")
                : null;
        if (face == null) {
            face = readLayer("face/normal/" + (style.getFace() % faceCount) + ".png");
        }
        if (face == null) {
            face = readLayer("face/normal/0.png");
        }
        if (face != null) {
            long now = System.currentTimeMillis();
            int leftEye = GeneticAppearanceColors.resolveEyeColor(villager.getGenetics(), villager.getTraits(),
                    villager.getEntityId(), true, now);
            int rightEye = GeneticAppearanceColors.resolveEyeColor(villager.getGenetics(), villager.getTraits(),
                    villager.getEntityId(), false, now);
            drawFace(canvas, face, leftEye, rightEye);
        }

        long now = System.currentTimeMillis();
        int hairColor = GeneticAppearanceColors.resolveHairColor(villager.getGenetics(), villager.getTraits(),
                villager.getEntityId(), now);
        int hairCount = Math.max(1, AppearanceCatalog.getHairCount(EnumGender.byId(villager.get(EntityVillagerMCA.GENDER))));
        BufferedImage hairLayer = readLayer("hair/" + genderFolder + "/" + (style.getHair() % hairCount) + ".png");
        if (hairLayer != null) {
            drawColored(canvas, hairLayer, hairColor);
        }

        int layeredIndex = style.getLayeredHair() + 1;
        drawLayered(canvas, "back", layeredIndex, hairColor);
        drawLayered(canvas, "base", layeredIndex, hairColor);
        drawLayered(canvas, "front", layeredIndex, hairColor);
        drawLayered(canvas, "bangs", layeredIndex, hairColor);
        drawLayered(canvas, "extra", layeredIndex, hairColor);

        String clothingFolder = AppearanceCatalog.resolveClothingFolder(clothingStyle, genderFolder, profession);
        int clothingCount = Math.max(1, AppearanceCatalog.getClothingCount(clothingStyle, genderFolder, profession));
        BufferedImage clothing = readLayer("clothing/" + clothingStyle + "/" + genderFolder + "/" + clothingFolder
                + "/" + (style.getClothing() % clothingCount) + ".png");
        if (clothing == null) {
            clothing = readLayer("clothing/" + clothingStyle + "/" + genderFolder + "/none/0.png");
        }
        if (clothing == null && !"normal".equals(clothingStyle)) {
            String normalFolder = AppearanceCatalog.resolveClothingFolder("normal", genderFolder, profession);
            int normalCount = Math.max(1, AppearanceCatalog.getClothingCount("normal", genderFolder, profession));
            clothing = readLayer("clothing/normal/" + genderFolder + "/" + normalFolder + "/"
                    + (style.getClothing() % normalCount) + ".png");
        }
        if (clothing != null) {
            // winter 目录已包含独立冬装贴图；若回退到 normal 图层则叠加霜白冷色兜底
            if (winter && !"winter".equals(clothingStyle)) {
                drawWinterClothing(canvas, clothing);
            } else {
                drawPlain(canvas, clothing);
            }
        }
        return canvas;
    }

    /** 冬装：在服装图层上叠加霜白冷色与毛领高光，实现按生物群系/温度切换。 */
    private static void drawWinterClothing(BufferedImage canvas, BufferedImage clothing) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int src = clothing.getRGB(x, y);
                int alpha = src >>> 24;
                if (alpha < 8) {
                    continue;
                }
                int r = (src >> 16) & 255;
                int g = (src >> 8) & 255;
                int b = src & 255;
                int lum = (r + g + b) / 3;
                // 毛领高光：亮度越高越接近雪白
                boolean furTrim = lum > 185;
                float rF = furTrim ? 0.75F : 0.42F;
                float gF = furTrim ? 0.78F : 0.46F;
                float bF = furTrim ? 0.82F : 0.54F;
                int outR = clamp((int) (r * (1.0F - rF) + 238.0F * rF));
                int outG = clamp((int) (g * (1.0F - gF) + 244.0F * gF));
                int outB = clamp((int) (b * (1.0F - bF) + 255.0F * bF));
                blendPixel(canvas, x, y, (alpha << 24) | (outR << 16) | (outG << 8) | outB);
            }
        }
    }

    private static void drawLayered(BufferedImage canvas, String part, int layeredIndex, int hairColor) {
        int count = AppearanceCatalog.getLayeredHairCount(part);
        if (count <= 0) {
            return;
        }
        BufferedImage layer = readLayer("layered_hair/" + part + "/" + ((layeredIndex - 1) % count + 1) + ".png");
        if (layer != null) {
            drawColored(canvas, layer, hairColor);
        }
    }

    private static BufferedImage infectSkin(BufferedImage source) {
        BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int argb = source.getRGB(x, y);
                int alpha = argb >>> 24;
                if (alpha < 8) {
                    continue;
                }
                int r = (int) (((argb >> 16) & 255) * 0.55F + 82.0F * 0.45F);
                int g = (int) (((argb >> 8) & 255) * 0.55F + 128.0F * 0.45F);
                int b = (int) ((argb & 255) * 0.55F + 76.0F * 0.45F);
                image.setRGB(x, y, (alpha << 24) | (clamp(r) << 16) | (clamp(g) << 8) | clamp(b));
            }
        }
        return image;
    }

    private static void drawPlain(BufferedImage canvas, BufferedImage layer) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int src = layer.getRGB(x, y);
                int alpha = src >>> 24;
                if (alpha >= 8) {
                    blendPixel(canvas, x, y, (alpha << 24) | (src & 0x00FFFFFF));
                }
            }
        }
    }

    private static void drawColored(BufferedImage canvas, BufferedImage layer, int color) {
        int tintR = (color >> 16) & 255;
        int tintG = (color >> 8) & 255;
        int tintB = color & 255;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int src = layer.getRGB(x, y);
                int alpha = src >>> 24;
                if (alpha < 8) {
                    continue;
                }
                int gray = (((src >> 16) & 255) + ((src >> 8) & 255) + (src & 255)) / 3;
                int outR = clamp((int) (gray / 255.0F * tintR * 1.18F));
                int outG = clamp((int) (gray / 255.0F * tintG * 1.18F));
                int outB = clamp((int) (gray / 255.0F * tintB * 1.18F));
                blendPixel(canvas, x, y, (alpha << 24) | (outR << 16) | (outG << 8) | outB);
            }
        }
    }

    private static void drawFace(BufferedImage canvas, BufferedImage layer, int leftEyeColor, int rightEyeColor) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int src = layer.getRGB(x, y);
                int alpha = src >>> 24;
                if (alpha < 8) {
                    continue;
                }
                int r = (src >> 16) & 255;
                int g = (src >> 8) & 255;
                int b = src & 255;
                int lum = (r + g + b) / 3;
                int outR;
                int outG;
                int outB;
                if (lum >= 210) {
                    outR = r;
                    outG = g;
                    outB = b;
                } else {
                    int eye = x < 12 ? leftEyeColor : rightEyeColor;
                    float factor = Math.min(1.0F, lum / 160.0F) * 1.15F;
                    outR = clamp((int) (((eye >> 16) & 255) * factor));
                    outG = clamp((int) (((eye >> 8) & 255) * factor));
                    outB = clamp((int) ((eye & 255) * factor));
                }
                blendPixel(canvas, x, y, (alpha << 24) | (outR << 16) | (outG << 8) | outB);
            }
        }
    }

    private static void blendPixel(BufferedImage canvas, int x, int y, int src) {
        int dst = canvas.getRGB(x, y);
        int srcAlpha = (src >>> 24) & 255;
        if (srcAlpha >= 250) {
            canvas.setRGB(x, y, src);
            return;
        }
        float srcA = srcAlpha / 255.0F;
        float dstA = ((dst >>> 24) & 255) / 255.0F * (1.0F - srcA);
        float outA = srcA + dstA;
        if (outA <= 0.001F) {
            return;
        }
        int r = (int) ((((src >> 16) & 255) * srcA + ((dst >> 16) & 255) * dstA) / outA);
        int g = (int) ((((src >> 8) & 255) * srcA + ((dst >> 8) & 255) * dstA) / outA);
        int b = (int) (((src & 255) * srcA + (dst & 255) * dstA) / outA);
        canvas.setRGB(x, y, (clamp((int) (outA * 255.0F)) << 24) | (clamp(r) << 16) | (clamp(g) << 8) | clamp(b));
    }

    private static BufferedImage readLayer(String relativePath) {
        try (IResource resource = Minecraft.getMinecraft().getResourceManager().getResource(AppearanceCatalog.layer(relativePath))) {
            BufferedImage image = ImageIO.read(resource.getInputStream());
            if (image == null) {
                return null;
            }
            if (image.getWidth() == SIZE && image.getHeight() == SIZE) {
                return image;
            }
            BufferedImage scaled = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
            java.awt.Graphics2D graphics = scaled.createGraphics();
            graphics.drawImage(image, 0, 0, SIZE, SIZE, null);
            graphics.dispose();
            return scaled;
        } catch (IOException | RuntimeException ignored) {
            return null;
        }
    }

    private static int quantize(float value) {
        return Math.round(Math.max(0.0F, Math.min(1.0F, value)) * 16.0F);
    }

    private static int clamp(int value) {
        return value < 0 ? 0 : Math.min(value, 255);
    }

    private static void retireOldTextures(int count) {
        Iterator<Map.Entry<String, ResourceLocation>> iterator = CACHE.entrySet().iterator();
        int retired = 0;
        while (iterator.hasNext() && retired < count) {
            ResourceLocation location = iterator.next().getValue();
            iterator.remove();
            if (location != null) {
                Minecraft.getMinecraft().getTextureManager().deleteTexture(location);
            }
            retired++;
        }
    }

    public static void clearCache() {
        for (ResourceLocation location : CACHE.values()) {
            if (location != null) {
                Minecraft.getMinecraft().getTextureManager().deleteTexture(location);
            }
        }
        CACHE.clear();
    }

    private static void ensureReloadListener() {
        if (reloadListenerRegistered) {
            return;
        }
        IResourceManager resourceManager = Minecraft.getMinecraft().getResourceManager();
        if (resourceManager instanceof IReloadableResourceManager) {
            ((IReloadableResourceManager) resourceManager).registerReloadListener(new IResourceManagerReloadListener() {
                @Override
                public void onResourceManagerReload(IResourceManager manager) {
                    clearCache();
                    AppearanceCatalog.clearCache();
                    PlayerAppearanceTextureCache.clear();
                }
            });
        }
        reloadListenerRegistered = true;
    }
}
