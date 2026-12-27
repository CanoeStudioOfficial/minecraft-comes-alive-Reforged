package mca.entity.ai;

import mca.core.minecraft.ProfessionsMCA;
import mca.entity.EntityVillagerMCA;

/**
 * 26.2 villager_schedules.json 的 1.12.2 等价实现。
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
        // 夜猫子：夜晚活动、白天休息
        if (villager.getTraits().hasTrait("night_owl")) {
            if (time < 12500L) return Activity.REST;
            if (time < 15000L) return Activity.IDLE;
            if (time < 18000L) return Activity.WORK;
            if (time < 19500L) return Activity.MEET;
            return Activity.IDLE;
        }
        // 守卫/弓箭手/佣兵：更晚休息
        if (ProfessionsMCA.isMilitaryProfession(villager.getProfessionForge())) {
            if (time < 9000L) return Activity.WORK;
            if (time < 11000L) return Activity.MEET;
            if (time < 14000L) return Activity.WORK;
            if (time < 15000L) return Activity.IDLE;
            return Activity.REST;
        }
        // 26.2 默认村民时间线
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
}
