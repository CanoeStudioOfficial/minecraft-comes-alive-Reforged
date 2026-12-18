package mca.client.render;

import mca.appearance.AppearanceStyle;
import mca.appearance.PlayerAppearanceData;
import net.minecraft.entity.player.EntityPlayer;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 客户端玩家外观样式缓存（UUID -> packed AppearanceStyle）。
 */
public final class PlayerAppearanceClient {
    private static final Map<UUID, Integer> STYLES = new ConcurrentHashMap<>();

    private PlayerAppearanceClient() {
    }

    public static void setStyle(UUID uuid, int packed) {
        if (uuid != null) {
            STYLES.put(uuid, packed);
        }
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
