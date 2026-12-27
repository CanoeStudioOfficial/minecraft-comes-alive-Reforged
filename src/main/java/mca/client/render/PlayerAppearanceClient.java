package mca.client.render;

import mca.appearance.AppearanceStyle;
import mca.appearance.PlayerAppearanceData;
import mca.enums.EnumGender;
import net.minecraft.entity.player.EntityPlayer;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 客户端玩家外观样式缓存（UUID -> packed AppearanceStyle + 性别）。
 */
public final class PlayerAppearanceClient {
    private static final Map<UUID, Integer> STYLES = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> GENDERS = new ConcurrentHashMap<>();

    private PlayerAppearanceClient() {
    }

    public static void setStyle(UUID uuid, int packed, int genderId) {
        if (uuid != null) {
            STYLES.put(uuid, packed);
            GENDERS.put(uuid, genderId);
        }
    }

    public static void setStyle(UUID uuid, int packed) {
        if (uuid != null) {
            int gender = GENDERS.getOrDefault(uuid, EnumGender.MALE.getId());
            setStyle(uuid, packed, gender);
        }
    }

    public static EnumGender getGender(UUID uuid) {
        Integer id = uuid == null ? null : GENDERS.get(uuid);
        return id == null ? EnumGender.MALE : EnumGender.byId(id);
    }

    public static boolean hasStyle(UUID uuid) {
        return uuid != null && STYLES.containsKey(uuid);
    }

    public static int getPacked(UUID uuid) {
        Integer packed = STYLES.get(uuid);
        return packed == null ? 0 : packed;
    }

    public static AppearanceStyle getStyle(EntityPlayer player) {
        if (player != null && STYLES.containsKey(player.getUniqueID())) {
            return AppearanceStyle.unpack(STYLES.get(player.getUniqueID()));
        }
        return player == null ? PlayerAppearanceData.defaultsFor(null)
                : PlayerAppearanceData.defaultsFor(player.getUniqueID());
    }
}
