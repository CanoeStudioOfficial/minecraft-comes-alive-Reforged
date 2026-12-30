package mca.entity.ai.pathfinding;

import mca.entity.EntityVillagerMCA;
import mca.entity.ai.VillagerSchedule;
import net.minecraft.util.math.BlockPos;

import javax.annotation.Nullable;

/**
 * 26.2 PersistentPathTarget 的 1.12.2 移植：标记需要扩展寻路、重试与绕路恢复的持久目的地。
 * 用任务阶段字符串替代 26.2 Activity，可绑定 GO_WORKPLACE/GO_HANGOUT/SLEEP/MOURN 等。
 */
public final class PersistentPathTarget {
    public static final String WORK = "work";
    public static final String HANGOUT = "hangout";
    public static final String SLEEP = "sleep";
    public static final String MOURN = "mourn";

    private final BlockPos target;
    @Nullable
    private final String requiredActivity;

    public PersistentPathTarget(BlockPos target) {
        this(target, null);
    }

    public PersistentPathTarget(BlockPos target, @Nullable String requiredActivity) {
        this.target = target.toImmutable();
        this.requiredActivity = requiredActivity;
    }

    public BlockPos getTarget() {
        return target;
    }

    @Nullable
    public String getRequiredActivity() {
        return requiredActivity;
    }

    public boolean isInactiveFor(EntityVillagerMCA villager) {
        if (requiredActivity == null || villager == null || villager.world == null) {
            return false;
        }
        switch (requiredActivity) {
            case WORK:
                return !VillagerSchedule.isWorkTime(villager);
            case HANGOUT:
                return VillagerSchedule.isWorkTime(villager) || VillagerSchedule.isRestTime(villager);
            case SLEEP:
                return !VillagerSchedule.isRestTime(villager);
            default:
                return false;
        }
    }

    public boolean isRequiredFor(String activity) {
        return requiredActivity != null && requiredActivity.equals(activity);
    }
}
