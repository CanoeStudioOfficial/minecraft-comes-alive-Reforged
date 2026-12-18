package mca.appearance;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;

import java.util.UUID;

/**
 * 玩家现代外观数据：将 AppearanceStyle 打包存入玩家持久化 NBT，
 * 并由网络包同步到客户端用于玩家皮肤渲染。（用户已确认修改玩家渲染层）
 */
public final class PlayerAppearanceData {
    public static final String KEY_STYLE = "mca:playerStyle";
    private static final int VALID_FLAG = 1 << 30;

    private PlayerAppearanceData() {
    }

    public static AppearanceStyle defaultsFor(UUID uuid) {
        long hash = uuid == null ? 0L : uuid.getMostSignificantBits() ^ uuid.getLeastSignificantBits();
        if (hash == 0L) {
            hash = 0x9E3779B97F4A7C15L;
        }
        int face = (int) Math.floorMod(hash, AppearanceStyle.FACE_COUNT);
        int hair = (int) Math.floorMod(hash >>> 8, AppearanceStyle.HAIR_COUNT);
        int layered = (int) Math.floorMod(hash >>> 16, AppearanceStyle.LAYERED_HAIR_COUNT);
        int clothing = (int) Math.floorMod(hash >>> 24, AppearanceStyle.CLOTHING_VARIANT_COUNT);
        return new AppearanceStyle(0, face, hair, layered, clothing);
    }

    /** 仅当玩家主动通过外观编辑器设置过现代外观时才返回 true；默认保留正版/原版皮肤。 */
    public static boolean hasCustomStyle(EntityPlayer player) {
        NBTTagCompound persisted = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        return persisted.hasKey(KEY_STYLE) && (persisted.getInteger(KEY_STYLE) & VALID_FLAG) != 0;
    }

    public static int getPacked(EntityPlayer player) {
        NBTTagCompound persisted = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        if (persisted.hasKey(KEY_STYLE) && (persisted.getInteger(KEY_STYLE) & VALID_FLAG) != 0) {
            return persisted.getInteger(KEY_STYLE);
        }
        return defaultsFor(player.getUniqueID()).pack();
    }

    public static AppearanceStyle getStyle(EntityPlayer player) {
        return AppearanceStyle.unpack(getPacked(player));
    }

    public static void setPacked(EntityPlayer player, int packed) {
        NBTTagCompound persisted = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        persisted.setInteger(KEY_STYLE, packed | VALID_FLAG);
        player.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
    }

    public static void setStyle(EntityPlayer player, AppearanceStyle style) {
        setPacked(player, style.pack());
    }
}
