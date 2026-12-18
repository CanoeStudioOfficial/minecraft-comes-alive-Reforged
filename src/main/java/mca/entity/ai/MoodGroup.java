package mca.entity.ai;

import mca.core.minecraft.SoundsMCA;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.TextFormatting;

import java.util.Arrays;
import java.util.List;

public class MoodGroup {
    public static final MoodGroup INSTANCE = new MoodGroup(
            new MoodBuilder("depressed")
                    .sounds(4, SoundsMCA.villager_male_cry, SoundsMCA.villager_female_cry)
                    .particles(20, EnumParticleTypes.WATER_SPLASH)
                    .building("inn")
                    .color(TextFormatting.RED).build(),
            new MoodBuilder("sad")
                    .sounds(8, SoundsMCA.villager_male_cry, SoundsMCA.villager_female_cry)
                    .particles(50, EnumParticleTypes.WATER_SPLASH)
                    .building("inn")
                    .color(TextFormatting.GOLD).build(),
            new MoodBuilder("unhappy")
                    .building("music_store").build(),
            new MoodBuilder("passive").build(),
            new MoodBuilder("fine").build(),
            new MoodBuilder("happy")
                    .color(TextFormatting.DARK_GREEN).build(),
            new MoodBuilder("overjoyed")
                    .sounds(8, SoundsMCA.villager_male_laugh, SoundsMCA.villager_female_laugh)
                    .particles(50, EnumParticleTypes.VILLAGER_HAPPY)
                    .color(TextFormatting.GREEN).build());

    // -15 to 15 is the normal mood range.
    public static final int NORMAL_MIN_LEVEL = -15;
    public static final int MAX_LEVEL = 15;

    private final List<Mood> moods;

    MoodGroup(Mood... moods) {
        this.moods = Arrays.asList(moods);
    }

    public static int clampMood(int moodPoints) {
        return MathHelper.clamp(moodPoints, NORMAL_MIN_LEVEL, MAX_LEVEL);
    }

    private int getLevel(int moodPoints) {
        return MathHelper.clamp(
                (moodPoints - NORMAL_MIN_LEVEL) * moods.size() / (MAX_LEVEL - NORMAL_MIN_LEVEL),
                0,
                moods.size() - 1
        );
    }

    public Mood getMood(int moodPoints) {
        return moods.get(getLevel(moodPoints));
    }
}
