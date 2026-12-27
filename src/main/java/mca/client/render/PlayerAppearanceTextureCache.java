package mca.client.render;

import mca.appearance.AppearanceStyle;
import mca.enums.EnumGender;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 玩家现代外观动态贴图缓存：使用外观目录的肤色/脸型/头发/分层发型/服装图层，
 * 合成 64x64 皮肤贴图供玩家渲染层叠加使用。
 */
public final class PlayerAppearanceTextureCache {
    private static final int SIZE = 64;
    private static final Map<String, ResourceLocation> CACHE = new HashMap<>();
    private static final Map<String, DynamicTexture> TEXTURES = new HashMap<>();
    private static int nextId = 0;

    private PlayerAppearanceTextureCache() {
    }

    public static ResourceLocation getTexture(UUID uuid, AppearanceStyle style) {
        mca.enums.EnumGender gender = PlayerAppearanceClient.getGender(uuid);
        String key = uuid + "|" + style.pack() + "|" + gender.getId();
        ResourceLocation cached = CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        try {
            BufferedImage image = compose(style, gender);
            if (image == null) {
                return null;
            }
            DynamicTexture dynamic = new DynamicTexture(image);
            ResourceLocation location = new ResourceLocation("mca", "player_appearance_" + (nextId++));
            Minecraft.getMinecraft().getTextureManager().loadTexture(location, dynamic);
            CACHE.put(key, location);
            TEXTURES.put(key, dynamic);
            return location;
        } catch (RuntimeException e) {
            return null;
        }
    }

    public static void clear() {
        for (Map.Entry<String, DynamicTexture> entry : TEXTURES.entrySet()) {
            ResourceLocation location = CACHE.get(entry.getKey());
            if (location != null) {
                Minecraft.getMinecraft().getTextureManager().deleteTexture(location);
            }
            entry.getValue().deleteGlTexture();
        }
        CACHE.clear();
        TEXTURES.clear();
    }

    private static BufferedImage compose(AppearanceStyle style, mca.enums.EnumGender gender) {
        BufferedImage canvas = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        String genderFolder = AppearanceCatalog.getGenderFolder(gender);
        int toneCount = Math.max(1, AppearanceCatalog.getSkinToneCount());
        int tone = style.getSkinOverride() > 0 ? style.getSkinOverride() - 1 : 0;
        tone = Math.max(0, Math.min(toneCount - 1, tone));
        BufferedImage skin = readLayer("skin/" + genderFolder + "/" + tone + ".png");
        if (skin == null) {
            skin = readLayer("skin/" + ("male".equals(genderFolder) ? "female" : "male") + "/" + tone + ".png");
        }
        if (skin == null) {
            return null;
        }
        drawPlain(canvas, skin);
        int faceCount = Math.max(1, AppearanceCatalog.getFaceCount());
        BufferedImage face = readLayer("face/normal/" + (style.getFace() % faceCount) + ".png");
        if (face != null) {
            drawPlain(canvas, face);
        }
        int hairCount = Math.max(1, AppearanceCatalog.getHairCount(gender));
        BufferedImage hair = readLayer("hair/" + genderFolder + "/" + (style.getHair() % hairCount) + ".png");
        if (hair != null) {
            drawColored(canvas, hair, 0x5A3A22);
        }
        int layeredIndex = style.getLayeredHair() + 1;
        for (String part : new String[]{"back", "base", "front", "bangs", "extra"}) {
            int count = AppearanceCatalog.getLayeredHairCount(part);
            if (count <= 0) {
                continue;
            }
            BufferedImage layer = readLayer("layered_hair/" + part + "/" + ((layeredIndex - 1) % count + 1) + ".png");
            if (layer != null) {
                drawColored(canvas, layer, 0x5A3A22);
            }
        }
        String clothingStyle = "normal";
        String clothingFolder = AppearanceCatalog.resolveClothingFolder(clothingStyle, genderFolder, "none");
        int clothingCount = Math.max(1, AppearanceCatalog.getClothingCount(clothingStyle, genderFolder, "none"));
        BufferedImage clothing = readLayer("clothing/" + clothingStyle + "/" + genderFolder + "/" + clothingFolder
                + "/" + (style.getClothing() % clothingCount) + ".png");
        if (clothing != null) {
            drawPlain(canvas, clothing);
        }
        return canvas;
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
        float pr = (((src >> 16) & 255) * srcA + ((dst >> 16) & 255) * dstA) / outA;
        float pg = (((src >> 8) & 255) * srcA + ((dst >> 8) & 255) * dstA) / outA;
        float pb = (((src & 255) * srcA + ((dst & 255) * dstA)) / outA);
        int r = clamp((int) pr);
        int g = clamp((int) pg);
        int b = clamp((int) pb);
        canvas.setRGB(x, y, (clamp((int) (outA * 255.0F)) << 24) | (r << 16) | (g << 8) | b);
    }

    private static BufferedImage readLayer(String relativePath) {
        try (net.minecraft.client.resources.IResource resource = Minecraft.getMinecraft()
                .getResourceManager().getResource(AppearanceCatalog.layer(relativePath))) {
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

    private static int clamp(int value) {
        return value < 0 ? 0 : Math.min(255, value);
    }
}
