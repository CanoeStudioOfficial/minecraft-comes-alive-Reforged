package mca.entity.ai;

import mca.core.MCA;
import mca.entity.EntityVillagerMCA;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * Simplified 1.12 port of the high-version genetic system: twelve inheritable scalar genes,
 * environmental initialisation, dimensions and eye colour resolution.
 */
public class Genetics {
    public static final GeneType SIZE = new GeneType("Size");
    public static final GeneType WIDTH = new GeneType("Width");
    public static final GeneType BREAST = new GeneType("Breast");
    public static final GeneType MELANIN = new GeneType("Melanin");
    public static final GeneType HEMOGLOBIN = new GeneType("Hemoglobin");
    public static final GeneType EUMELANIN = new GeneType("Eumelanin");
    public static final GeneType PHEOMELANIN = new GeneType("Pheomelanin");
    public static final GeneType EYE_COLOR = new GeneType("EyeColor");
    public static final GeneType SKIN = new GeneType("Skin");
    public static final GeneType EYE_BRIGHTNESS = new GeneType("EyeBrightness");
    public static final GeneType VOICE = new GeneType("Voice");
    public static final GeneType VOICE_TONE = new GeneType("VoiceTone");

    private static final List<GeneType> GENOMES = Arrays.asList(
            SIZE, WIDTH, BREAST, MELANIN, HEMOGLOBIN, EUMELANIN, PHEOMELANIN,
            EYE_COLOR, SKIN, EYE_BRIGHTNESS, VOICE, VOICE_TONE);

    private static final float DEFAULT_GENE = 0.5F;

    private final EntityVillagerMCA entity;
    private Random random = new Random();

    public Genetics(EntityVillagerMCA entity) {
        this.entity = entity;
    }

    public NBTTagCompound getCompound() {
        return entity.get(EntityVillagerMCA.GENETICS).copy();
    }

    public void setCompound(NBTTagCompound compound) {
        entity.set(EntityVillagerMCA.GENETICS, compound == null ? new NBTTagCompound() : compound.copy());
    }

    public boolean isInitialized() {
        return !entity.get(EntityVillagerMCA.GENETICS).getKeySet().isEmpty();
    }

    public void saveInheritance(NBTTagCompound tag) {
        if (tag == null) {
            return;
        }
        NBTTagCompound compound = getCompound();
        for (GeneType type : GENOMES) {
            tag.setFloat(type.key, compound.hasKey(type.key) ? compound.getFloat(type.key) : DEFAULT_GENE);
        }
    }

    public void loadInheritance(NBTTagCompound tag) {
        if (tag == null) {
            return;
        }
        NBTTagCompound compound = new NBTTagCompound();
        for (GeneType type : GENOMES) {
            if (tag.hasKey(type.key)) {
                compound.setFloat(type.key, MathHelper.clamp(tag.getFloat(type.key), 0.0F, 1.0F));
            }
        }
        if (!compound.getKeySet().isEmpty()) {
            setCompound(compound);
            entity.onGeneticsChanged();
        }
    }

    public float getGene(GeneType type) {
        NBTTagCompound compound = entity.get(EntityVillagerMCA.GENETICS);
        return compound.hasKey(type.key) ? compound.getFloat(type.key) : DEFAULT_GENE;
    }

    public void setGene(GeneType type, float value) {
        NBTTagCompound compound = entity.get(EntityVillagerMCA.GENETICS).copy();
        compound.setFloat(type.key, MathHelper.clamp(value, 0.0F, 1.0F));
        setCompound(compound);
        entity.onGeneticsChanged();
    }

    public float getVerticalScaleFactor() {
        return 0.75F + getGene(SIZE) / 2.0F;
    }

    public float getHorizontalScaleFactor() {
        return 0.75F + getGene(WIDTH) / 2.0F;
    }

    public float getBreastSize() {
        return getGene(BREAST);
    }

    public int getNaturalEyeColor(boolean left) {
        if (entity.getTraits().hasTrait(Traits.ALBINISM)) {
            return 0xFFE8A0A0;
        }
        float value = getGene(EYE_COLOR);
        if (left && entity.getTraits().hasTrait(Traits.HETEROCHROMIA)) {
            value = (value + 0.43F) % 1.0F;
        }
        if (value < 0.35F) {
            return lerpColor(value / 0.35F, 0xFF3A98E8, 0xFF4CB346);
        }
        if (value < 0.70F) {
            return lerpColor((value - 0.35F) / 0.35F, 0xFF4CB346, 0xFFC29B35);
        }
        return lerpColor((value - 0.70F) / 0.30F, 0xFFC29B35, 0xFF7C4825);
    }

    private static int lerpColor(float t, int from, int to) {
        t = MathHelper.clamp(t, 0.0F, 1.0F);
        int a = lerpChannel(t, (from >> 24) & 0xFF, (to >> 24) & 0xFF);
        int r = lerpChannel(t, (from >> 16) & 0xFF, (to >> 16) & 0xFF);
        int g = lerpChannel(t, (from >> 8) & 0xFF, (to >> 8) & 0xFF);
        int b = lerpChannel(t, from & 0xFF, to & 0xFF);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int lerpChannel(float t, int from, int to) {
        return Math.round(from + (to - from) * t);
    }

    public void randomize() {
        NBTTagCompound compound = new NBTTagCompound();
        for (GeneType type : GENOMES) {
            compound.setFloat(type.key, random.nextFloat());
        }

        // Size is more centered.
        compound.setFloat(SIZE.key, centeredRandom());
        compound.setFloat(WIDTH.key, centeredRandom());

        float temperature = 0.5F;
        float height = 0.0F;
        if (entity.world != null) {
            BlockPos position = new BlockPos(entity.posX, entity.posY, entity.posZ);
            if (entity.world.isBlockLoaded(position)) {
                temperature = entity.world.getBiome(position).getDefaultTemperature();
            }
            if (random.nextFloat() < MCA.getConfig().geneticImmigrantChance) {
                temperature = random.nextFloat() * 2.0F - 0.5F;
            }
            height = (MathHelper.floor(entity.posY) - 63) / 128.0F;
        }

        compound.setFloat(MELANIN.key, MathHelper.clamp(temperatureBaseRandom(temperature) - height * 0.2F, 0.0F, 1.0F));
        compound.setFloat(HEMOGLOBIN.key, MathHelper.clamp(temperatureBaseRandom(temperature) * 0.5F + height * 0.5F, 0.0F, 1.0F));
        compound.setFloat(EUMELANIN.key, random.nextFloat());
        compound.setFloat(PHEOMELANIN.key, random.nextFloat());
        setCompound(compound);
        entity.onGeneticsChanged();
    }

    private float centeredRandom() {
        return MathHelper.clamp((random.nextFloat() - 0.5F) * (random.nextFloat() - 0.5F) + 0.5F, 0.0F, 1.0F);
    }

    private float temperatureBaseRandom(float temperature) {
        return (random.nextFloat() - 0.5F) * 0.35F + temperature * 0.4F + 0.1F;
    }

    public void combine(@Nullable Genetics mother, @Nullable Genetics father) {
        combine(mother == null ? null : mother.getCompound(), father == null ? null : father.getCompound(),
                random.nextLong());
    }

    public void combine(@Nullable Genetics mother, @Nullable Genetics father, long seed) {
        combine(mother == null ? null : mother.getCompound(), father == null ? null : father.getCompound(), seed);
    }

    public void combine(@Nullable NBTTagCompound mother, @Nullable NBTTagCompound father, long seed) {
        Random old = random;
        random = new Random(seed);
        NBTTagCompound child = new NBTTagCompound();
        for (GeneType type : GENOMES) {
            float m = mother != null && mother.hasKey(type.key) ? mother.getFloat(type.key) : DEFAULT_GENE;
            float f = father != null && father.hasKey(type.key) ? father.getFloat(type.key) : DEFAULT_GENE;
            float interpolation = random.nextFloat();
            float mutation = (random.nextFloat() - 0.5F) * 0.2F;
            float value = m * interpolation + f * (1.0F - interpolation) + mutation;
            child.setFloat(type.key, MathHelper.clamp(value, 0.0F, 1.0F));
        }
        random = old;
        setCompound(child);
        entity.onGeneticsChanged();
    }

    public static final class GeneType implements Comparable<GeneType> {
        private final String key;

        private GeneType(String key) {
            this.key = key;
        }

        public String key() {
            return key;
        }

        public String getTranslationKey() {
            return "gene." + key.toLowerCase(Locale.ROOT);
        }

        @Override
        public int compareTo(GeneType other) {
            return key.compareTo(other.key);
        }

        @Override
        public int hashCode() {
            return key.hashCode();
        }

        @Override
        public boolean equals(Object object) {
            return object instanceof GeneType && ((GeneType) object).key.equals(key);
        }
    }
}
