package mca.appearance;

import mca.entity.ai.Genetics;
import mca.entity.ai.Traits;

/**
 * 将遗传基因换算为外观颜色：肤色档位、发色与眼睛颜色。
 */
public final class GeneticAppearanceColors {
    private GeneticAppearanceColors() {
    }

    public static int resolveSkinTone(Genetics genetics, Traits traits, int toneCount) {
        if (traits.hasTrait(Traits.ALBINISM)) {
            return 0;
        }
        float value = 0.45F * genetics.getGene(Genetics.MELANIN)
                + 0.35F * genetics.getGene(Genetics.SKIN)
                + 0.20F * (1.0F - genetics.getGene(Genetics.HEMOGLOBIN));
        value = clamp01(value);
        int max = Math.max(1, toneCount) - 1;
        return Math.min(max, Math.round(value * max));
    }

    public static int resolveHairColor(Genetics genetics, Traits traits, int seed, long timeMillis) {
        if (traits.hasTrait(Traits.RAINBOW)) {
            float hue = (float) ((timeMillis / 60L + seed * 17L) % 360L);
            return hsvToRgb(hue, 0.72F, 0.95F);
        }
        if (traits.hasTrait(Traits.ALBINISM)) {
            return 0xFFF2EAD8;
        }
        float eu = genetics.getGene(Genetics.EUMELANIN);
        float ph = genetics.getGene(Genetics.PHEOMELANIN);
        float mel = genetics.getGene(Genetics.MELANIN);
        float light = clamp01(0.25F + (1.0F - eu) * 0.65F + (1.0F - mel) * 0.15F);
        int color = lerpColor(light, 0xFF2A1C14, 0xFFD9B36C);
        if (ph > 0.45F) {
            color = lerpColor(clamp01((ph - 0.45F) * 1.6F), color, 0xFF9C4A28);
        }
        return color;
    }

    public static int resolveEyeColor(Genetics genetics, Traits traits, int seed, boolean left, long timeMillis) {
        if (traits.hasTrait(Traits.RAINBOW_EYES)) {
            float hue = (float) ((timeMillis / 60L + seed * 23L + (left ? 0L : 120L)) % 360L);
            return hsvToRgb(hue, 0.78F, 1.0F);
        }
        return genetics.getNaturalEyeColor(left);
    }

    public static int lerpColor(float t, int from, int to) {
        t = clamp01(t);
        int a = lerpChannel(t, (from >>> 24) & 255, (to >>> 24) & 255);
        int r = lerpChannel(t, (from >> 16) & 255, (to >> 16) & 255);
        int g = lerpChannel(t, (from >> 8) & 255, (to >> 8) & 255);
        int b = lerpChannel(t, from & 255, to & 255);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int lerpChannel(float t, int from, int to) {
        return Math.round(from + (to - from) * t);
    }

    private static int hsvToRgb(float hueDegrees, float saturation, float value) {
        float h = (hueDegrees % 360.0F) / 60.0F;
        int sector = (int) Math.floor(h) % 6;
        float f = h - (float) Math.floor(h);
        float p = value * (1.0F - saturation);
        float q = value * (1.0F - saturation * f);
        float t = value * (1.0F - saturation * (1.0F - f));
        float r;
        float g;
        float b;
        switch (sector) {
            case 0: r = value; g = t; b = p; break;
            case 1: r = q; g = value; b = p; break;
            case 2: r = p; g = value; b = t; break;
            case 3: r = p; g = q; b = value; break;
            case 4: r = t; g = p; b = value; break;
            default: r = value; g = p; b = q; break;
        }
        return 0xFF000000 | (clamp((int) (r * 255.0F)) << 16) | (clamp((int) (g * 255.0F)) << 8) | clamp((int) (b * 255.0F));
    }

    private static float clamp01(float value) {
        return value < 0.0F ? 0.0F : Math.min(value, 1.0F);
    }

    private static int clamp(int value) {
        return value < 0 ? 0 : Math.min(value, 255);
    }
}
