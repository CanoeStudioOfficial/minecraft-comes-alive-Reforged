package mca.entity.ai;

import mca.entity.EntityVillagerMCA;
import net.minecraft.entity.ai.EntityAIBase;

import java.util.function.Predicate;

/**
 * 26.2 SayTask 的 1.12.2 移植：满足条件时按间隔向周围玩家喊话。
 */
public class EntityAISay extends EntityAIBase {
    private final EntityVillagerMCA villager;
    private final String phrase;
    private final int interval;
    private final Predicate<EntityVillagerMCA> condition;
    private long lastShout = -1L;
    private boolean needsShout;

    public EntityAISay(EntityVillagerMCA villager, String phrase) {
        this(villager, phrase, 0, v -> true);
    }

    public EntityAISay(EntityVillagerMCA villager, String phrase, int interval, Predicate<EntityVillagerMCA> condition) {
        this.villager = villager;
        this.phrase = phrase;
        this.interval = interval;
        this.condition = condition == null ? v -> true : condition;
        this.setMutexBits(0);
    }

    @Override
    public boolean shouldExecute() {
        long gameTime = villager.world == null ? 0L : villager.world.getTotalWorldTime();
        if (lastShout >= 0L && gameTime - lastShout <= interval) {
            return false;
        }
        if (!condition.test(villager)) {
            return false;
        }
        needsShout = true;
        return true;
    }

    @Override
    public boolean shouldContinueExecuting() {
        return false;
    }

    @Override
    public void updateTask() {
        if (needsShout) {
            villager.sendChatToAllAround(phrase);
            lastShout = villager.world == null ? 0L : villager.world.getTotalWorldTime();
            needsShout = false;
        }
    }
}
