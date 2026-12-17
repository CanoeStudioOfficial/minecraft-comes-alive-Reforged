package mca.items;

import java.util.Locale;

/** Color names in the same metadata order as {@link net.minecraft.item.EnumDyeColor}. */
public final class CribColor {
    private static final String[] NAMES = {
            "white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
            "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"
    };

    private CribColor() {
    }

    public static String name(int index) {
        return NAMES[Math.floorMod(index, NAMES.length)];
    }

    public static int indexOf(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        for (int i = 0; i < NAMES.length; i++) {
            if (NAMES[i].equals(lower)) {
                return i;
            }
        }
        return 0;
    }
}
