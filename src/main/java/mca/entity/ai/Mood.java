package mca.entity.ai;

import mca.core.MCA;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.text.TextFormatting;

import java.util.Locale;

/**
 * High-version mood definition: ambient sound, particle effect, display color and favored building.
 */
public class Mood {
    private final String name;

    private final int soundInterval;
    private final SoundEvent soundMale;
    private final SoundEvent soundFemale;
    private final int particleInterval;
    private final EnumParticleTypes particle;
    private final TextFormatting color;
    private final String building;

    Mood(String name, int soundInterval, SoundEvent soundMale, SoundEvent soundFemale, int particleInterval,
         EnumParticleTypes particle, TextFormatting color, String building) {
        this.name = name;
        this.soundInterval = soundInterval;
        this.soundMale = soundMale;
        this.soundFemale = soundFemale;
        this.particleInterval = particleInterval;
        this.particle = particle;
        this.color = color;
        this.building = building;
    }

    public String getText() {
        return MCA.getLocalizer().localize("mood." + name.toLowerCase(Locale.ENGLISH));
    }

    public String getFormattedText() {
        return color + getText();
    }

    public String getName() {
        return name;
    }

    public int getSoundInterval() {
        return soundInterval;
    }

    public SoundEvent getSoundMale() {
        return soundMale;
    }

    public SoundEvent getSoundFemale() {
        return soundFemale;
    }

    public int getParticleInterval() {
        return particleInterval;
    }

    public EnumParticleTypes getParticle() {
        return particle;
    }

    public TextFormatting getColor() {
        return color;
    }

    public String getBuilding() {
        return building;
    }
}
