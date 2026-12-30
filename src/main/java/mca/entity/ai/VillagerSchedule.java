package mca.entity.ai;

import mca.core.MCA;
import mca.core.minecraft.ProfessionsMCA;
import mca.entity.EntityVillagerMCA;
import net.minecraftforge.fml.common.registry.VillagerRegistry;

/**
 * 26.2 villager_schedules.json 的 1.12.2 等价实现。
 * 完整对应 5 条时间线：默认村民、夜猫子村民、守卫、夜班守卫、访客（冒险者/佣兵）。
 */
public final class VillagerSchedule {
    public enum Activity {
        IDLE, WORK, MEET, REST
    }

    private VillagerSchedule() {
    }

    public static Activity getActivity(EntityVillagerMCA villager) {
        if (villager == null || villager.world == null) {
            return Activity.IDLE;
        }
        long time = Math.floorMod(villager.world.getWorldTime(), 24000L);
        VillagerRegistry.VillagerProfession profession = villager.getProfessionForge();

        // 26.2 guard_villager_activity / night_guard_villager_activity
        if (profession == ProfessionsMCA.guard || profession == ProfessionsMCA.archer) {
            if (isNightOwl(villager)) {
                if (time < 8000L) return Activity.REST;
                if (time < 9000L) return Activity.IDLE;
                if (time < 14000L) return Activity.MEET;
                return Activity.WORK;
            }
            if (time < 9000L) return Activity.WORK;
            if (time < 11000L) return Activity.MEET;
            if (time < 14000L) return Activity.WORK;
            if (time < 15000L) return Activity.IDLE;
            return Activity.REST;
        }

        // 26.2 guest_villager_activity：无家可归的访客职业（冒险者、佣兵）
        if (profession == ProfessionsMCA.adventurer || profession == ProfessionsMCA.mercenary) {
            return time < 12500L ? Activity.IDLE : Activity.REST;
        }

        // 26.2 default_villager_activity / night_owl_villager_activity
        if (isNightOwl(villager)) {
            if (time < 12500L) return Activity.REST;
            if (time < 15000L) return Activity.IDLE;
            if (time < 18000L) return Activity.WORK;
            if (time < 19500L) return Activity.MEET;
            return Activity.IDLE;
        }
        if (time < 2000L) return Activity.IDLE;
        if (time < 9000L) return Activity.WORK;
        if (time < 11000L) return Activity.MEET;
        if (time < 12500L) return Activity.IDLE;
        return Activity.REST;
    }

    public static boolean isWorkTime(EntityVillagerMCA villager) {
        return getActivity(villager) == Activity.WORK;
    }

    public static boolean isMeetTime(EntityVillagerMCA villager) {
        return getActivity(villager) == Activity.MEET;
    }

    public static boolean isRestTime(EntityVillagerMCA villager) {
        return getActivity(villager) == Activity.REST;
    }

    public static boolean isIdleOrMeetTime(EntityVillagerMCA villager) {
        Activity activity = getActivity(villager);
        return activity == Activity.IDLE || activity == Activity.MEET;
    }

    /**
     * 26.2 SchedulesMCA.getTypeSchedule：按实体随机判定是否夜猫子。
     * 这里用 UUID 稳定散列代替每 tick 调用随机数，保证同一村民的时间线不抖动。
     */
    private static boolean isNightOwl(EntityVillagerMCA villager) {
        if (!MCA.getConfig().allowAnyNightOwl || villager.getUniqueID() == null) {
            return false;
        }
        if (MCA.getConfig().nightOwlChance <= 0.0F) {
            return false;
        }
        long hash = villager.getUniqueID().getMostSignificantBits() ^ villager.getUniqueID().getLeastSignificantBits();
        float roll = (Math.floorMod(hash, 1000)) / 1000.0F;
        return roll < MCA.getConfig().nightOwlChance;
    }
}
