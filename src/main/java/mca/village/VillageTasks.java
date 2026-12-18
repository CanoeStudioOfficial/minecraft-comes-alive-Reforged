package mca.village;

import net.minecraft.entity.player.EntityPlayer;

/**
 * 高版本 Tasks 数据包内容的 1.12 内置移植。
 * 等级需求与高版本 tasks/*.json 保持一致。
 */
public final class VillageTasks {
    private VillageTasks() {
    }

    public static Rank getRank(Village village, EntityPlayer player) {
        if (village == null || player == null) {
            return Rank.OUTLAW;
        }
        if (player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG)
                .getBoolean("mca:override_village_requirements")) {
            return Rank.MONARCH;
        }
        int reputation = village.getReputation(player);
        if (reputation < 0) {
            return Rank.OUTLAW;
        }
        Rank rank = Rank.PEASANT;
        if (reputation < 400 || !village.hasBuilding("big_house") || !village.hasBuilding("storage")) {
            return rank;
        }
        rank = Rank.MERCHANT;
        if (reputation < 800 || !village.hasBuilding("graveyard") || !village.hasBuilding("inn")
                || !village.hasBuilding("infirmary")) {
            return rank;
        }
        rank = Rank.NOBLE;
        if (reputation < 1200 || village.getPopulation() < 20 || !village.hasBuilding("library")
                || !village.hasBuilding("armory")) {
            return rank;
        }
        rank = Rank.MAYOR;
        if (reputation >= 2500 && village.getPopulation() >= 30 && village.hasBuilding("prison")
                && village.hasBuilding("blacksmith") && hasKilledGrimReaper(player)) {
            rank = Rank.MONARCH;
        }
        return rank;
    }

    private static boolean hasKilledGrimReaper(EntityPlayer player) {
        return player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG)
                .getBoolean("mca:kill_grim_reaper");
    }
}
