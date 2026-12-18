package mca.entity.ai;

import mca.core.MCA;
import mca.entity.EntityVillagerMCA;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.text.TextFormatting;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Port of the high-version trait registry and per-villager trait storage/effects.
 */
public class Traits {
    private static final Map<String, Trait> REGISTRY = new LinkedHashMap<>();
    private static final List<Trait> ALL = new ArrayList<>();

    public static final Trait LACTOSE_INTOLERANCE = register("lactose_intolerance", 1.0F, 1.0F, true);
    public static final Trait BISEXUAL = register("bisexual", 1.0F, 0.0F, true);
    public static final Trait ALBINISM = register("albinism", 1.0F, 1.0F, true);
    public static final Trait RAINBOW = register("rainbow", 0.05F, 0.0F, true);
    public static final Trait RAINBOW_EYES = register("rainbow_eyes", 0.05F, 0.0F, true);
    public static final Trait SIRBEN = register("sirben", 0.025F, 1.0F, true);
    public static final Trait DWARFISM = register("dwarfism", 1.0F, 1.0F, true);
    public static final Trait HOMOSEXUAL = register("homosexual", 1.0F, 0.0F, true);
    public static final Trait HETEROCHROMIA = register("heterochromia", 1.0F, 0.5F, true);
    public static final Trait ASEXUAL = register("asexual", 1.0F, 0.0F, true);
    public static final Trait COLOR_BLIND = register("color_blind", 1.0F, 0.5F, true);
    public static final Trait ATHLETIC = register("athletic", 1.0F, 0.5F, false);
    public static final Trait LEFT_HANDED = register("left_handed", 1.0F, 0.5F, false);
    public static final Trait WEAK = register("weak", 1.0F, 1.0F, false);
    public static final Trait TOUGH = register("tough", 1.0F, 1.0F, false);
    public static final Trait COELIAC_DISEASE = register("coeliac_disease", 1.0F, 1.0F, false);
    public static final Trait DIABETES = register("diabetes", 1.0F, 1.0F, false);
    public static final Trait VEGETARIAN = register("vegetarian", 1.0F, 1.0F, false);
    public static final Trait INFERTILE = register("infertile", 1.0F, 0.0F, true);
    public static final Trait ELECTRIFIED = register("electrified", 0.0F, 0.0F, false);
    public static final Trait NO_AGING = register("no_aging", 0.0F, 0.0F, false);

    private final EntityVillagerMCA entity;
    private Random random = new Random();

    public Traits(EntityVillagerMCA entity) {
        this.entity = entity;
    }

    private static Trait register(String name, float chance, float inherit, boolean usableOnPlayer) {
        Trait trait = new Trait(name, chance, inherit, usableOnPlayer);
        REGISTRY.put(trait.storageKey, trait);
        ALL.add(trait);
        return trait;
    }

    private static String normalizeId(String id) {
        if (id == null) {
            return "";
        }
        String normalized = id.toLowerCase(Locale.ENGLISH);
        int colon = normalized.indexOf(':');
        if (colon >= 0) {
            normalized = normalized.substring(colon + 1);
        }
        return normalized;
    }

    @Nullable
    public static Trait get(String id) {
        return REGISTRY.get("mca:" + normalizeId(id));
    }

    public static List<Trait> all() {
        return ALL;
    }

    public Set<Trait> getTraits() {
        Set<Trait> traits = new LinkedHashSet<>();
        for (String id : entity.get(EntityVillagerMCA.TRAITS).getKeySet()) {
            Trait trait = get(id);
            if (trait != null) {
                traits.add(trait);
            }
        }
        return traits;
    }

    public Set<Trait> getInheritedTraits() {
        Set<Trait> result = new LinkedHashSet<>();
        float inheritChance = MCA.getConfig().traitInheritChance;
        for (Trait trait : getTraits()) {
            if (random.nextFloat() < trait.inherit * inheritChance) {
                result.add(trait);
            }
        }
        return result;
    }

    public boolean hasTrait(@Nullable Trait trait) {
        return trait != null && entity.get(EntityVillagerMCA.TRAITS).getBoolean(trait.storageKey);
    }

    public boolean hasTrait(String id) {
        Trait trait = get(id);
        return trait != null && hasTrait(trait);
    }

    public boolean eitherHaveTrait(@Nullable Trait trait, @Nullable EntityVillagerMCA other) {
        return hasTrait(trait) || (other != null && other.getTraits().hasTrait(trait));
    }

    public boolean hasSameTrait(@Nullable Trait trait, @Nullable EntityVillagerMCA other) {
        return other != null && hasTrait(trait) && other.getTraits().hasTrait(trait);
    }

    public void addTrait(@Nullable Trait trait) {
        if (trait == null || hasTrait(trait)) {
            return;
        }
        NBTTagCompound traits = entity.get(EntityVillagerMCA.TRAITS).copy();
        traits.setBoolean(trait.storageKey, true);
        entity.set(EntityVillagerMCA.TRAITS, traits);
        entity.onTraitChanged(trait, true);
    }

    public void removeTrait(@Nullable Trait trait) {
        if (trait == null || !hasTrait(trait)) {
            return;
        }
        NBTTagCompound traits = entity.get(EntityVillagerMCA.TRAITS).copy();
        traits.removeTag(trait.storageKey);
        entity.set(EntityVillagerMCA.TRAITS, traits);
        entity.onTraitChanged(trait, false);
    }

    public void clearTraits() {
        entity.set(EntityVillagerMCA.TRAITS, new NBTTagCompound());
        entity.onTraitChanged(null, false);
    }

    public void randomize() {
        List<Trait> traits = all();
        float total = 0.0F;
        for (Trait trait : traits) {
            total += trait.chance;
        }
        if (total <= 0.0F) {
            return;
        }
        for (Trait trait : traits) {
            float chance = MCA.getConfig().traitChance / total * trait.chance;
            if (trait.isEnabled() && random.nextFloat() < chance) {
                addTrait(trait);
            }
        }
    }

    public void inherit(@Nullable Traits from) {
        if (from == null) {
            return;
        }
        for (Trait trait : from.getInheritedTraits()) {
            addTrait(trait);
        }
    }

    public void inherit(@Nullable Traits from, long seed) {
        Random old = random;
        random = new Random(seed);
        inherit(from);
        random = old;
    }

    public void inherit(@Nullable NBTTagCompound inheritedFrom, long seed) {
        if (inheritedFrom == null) {
            return;
        }
        Random old = random;
        random = new Random(seed);
        float inheritChance = MCA.getConfig().traitInheritChance;
        for (String key : inheritedFrom.getKeySet()) {
            if (!inheritedFrom.getBoolean(key)) {
                continue;
            }
            Trait trait = get(key);
            if (trait != null && random.nextFloat() < trait.inherit * inheritChance) {
                addTrait(trait);
            }
        }
        random = old;
    }

    public float getVerticalScaleFactor() {
        return hasTrait(DWARFISM) ? 0.65F : 1.0F;
    }

    public float getHorizontalScaleFactor() {
        return (hasTrait(DWARFISM) ? 0.85F : 1.0F)
                * (hasTrait(TOUGH) ? 1.2F : 1.0F)
                * (hasTrait(WEAK) ? 0.85F : 1.0F);
    }

    public static final class Trait {
        private final String name;
        private final String storageKey;
        private final float chance;
        private final float inherit;
        private final boolean usableOnPlayer;

        private Trait(String name, float chance, float inherit, boolean usableOnPlayer) {
            this.name = name;
            this.storageKey = "mca:" + name;
            this.chance = chance;
            this.inherit = inherit;
            this.usableOnPlayer = usableOnPlayer;
        }

        public String getId() {
            return storageKey;
        }

        public String getName() {
            return MCA.getLocalizer().localize("trait." + name);
        }

        public String getDescription() {
            return MCA.getLocalizer().localize("traitDescription." + name);
        }

        public String getFormattedName() {
            return TextFormatting.GREEN + getName();
        }

        public boolean isUsableOnPlayer() {
            return usableOnPlayer;
        }

        public boolean isEnabled() {
            String[] disabled = MCA.getConfig().disabledTraits;
            if (disabled == null) {
                return true;
            }
            for (String id : disabled) {
                if (id != null && (id.equalsIgnoreCase(storageKey) || id.equalsIgnoreCase(name))) {
                    return false;
                }
            }
            return true;
        }
    }
}
