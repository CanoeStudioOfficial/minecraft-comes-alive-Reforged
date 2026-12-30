package mca.entity.ai;

import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * 26.2 StatusEffectDangerSet 的 1.12.2 移植：村民恢复进食时会避开带有危险效果的食物/药水。
 */
public final class StatusEffectDangerSet {
    public static final Set<Potion> IS_DANGER;

    static {
        Set<Potion> danger = new HashSet<>();
        add(danger, "slowness");
        add(danger, "mining_fatigue");
        add(danger, "instant_damage");
        add(danger, "nausea");
        add(danger, "blindness");
        add(danger, "hunger");
        add(danger, "weakness");
        add(danger, "poison");
        add(danger, "wither");
        add(danger, "unluck");
        add(danger, "speed");
        IS_DANGER = Collections.unmodifiableSet(danger);
    }

    private StatusEffectDangerSet() {
    }

    private static void add(Set<Potion> target, String name) {
        Potion potion = Potion.getPotionFromResourceLocation(name);
        if (potion != null) {
            target.add(potion);
        }
    }

    public static boolean isDangerous(PotionEffect effect) {
        return effect != null && effect.getPotion() != null && IS_DANGER.contains(effect.getPotion());
    }
}
