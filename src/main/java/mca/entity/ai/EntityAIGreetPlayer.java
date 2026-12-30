package mca.entity.ai;

import com.google.common.base.Optional;
import mca.core.MCA;
import mca.entity.EntityVillagerMCA;
import mca.entity.data.PlayerHistory;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.player.EntityPlayer;

/**
 * Port of the high-version GreetPlayerTask: greets returning friends, family and spouses
 * after they have been away for a few days.
 */
public class EntityAIGreetPlayer extends EntityAIBase {
    private static final int MAX_COOLDOWN = 100;
    private final EntityVillagerMCA villager;
    private int cooldown;
    private EntityPlayer target;

    public EntityAIGreetPlayer(EntityVillagerMCA villager) {
        this.villager = villager;
        this.setMutexBits(0);
    }

    @Override
    public boolean shouldExecute() {
        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        if (villager.world == null || villager.world.isRemote) {
            return false;
        }
        if ((villager.ticksExisted & 0x1F) != 0) {
            return false;
        }
        if (villager.isSleeping() || villager.getAttackTarget() != null
                || villager.get(EntityVillagerMCA.IS_PROCREATING)
                || villager.get(EntityVillagerMCA.IS_INFECTED)) {
            return false;
        }
        for (EntityPlayer player : villager.world.playerEntities) {
            if (player == null || player.isSpectator()) {
                continue;
            }
            if (villager.getDistanceSq(player) > 32.0D * 32.0D) {
                continue;
            }
            if (shouldGreet(player)) {
                target = player;
                return true;
            }
        }
        return false;
    }

    private boolean shouldGreet(EntityPlayer player) {
        PlayerHistory history = villager.getPlayerHistoryFor(player.getUniqueID());
        int hearts = history.getHearts();
        boolean close = villager.isMarriedTo(player.getUniqueID())
                || villager.isEngagedTo(player.getUniqueID())
                || villager.isPromisedTo(player.getUniqueID())
                || villager.playerIsParent(player)
                || Math.abs(hearts) >= MCA.getConfig().greetHeartsThreshold;
        int day = (int) (villager.world.getTotalWorldTime() / 24000L);
        int lastSeen = history.getLastSeenDay();
        if (!close) {
            if (lastSeen != day) {
                history.setLastSeenDay(day);
            }
            return false;
        }
        if (lastSeen != day) {
            history.setLastSeenDay(day);
            return lastSeen > 0 && day - lastSeen > MCA.getConfig().greetAfterDays;
        }
        return false;
    }

    @Override
    public void startExecuting() {
        cooldown = MAX_COOLDOWN;
        if (target != null) {
            PlayerHistory history = villager.getPlayerHistoryFor(target.getUniqueID());
            int day = (int) (villager.world.getTotalWorldTime() / 24000L);
            history.setLastSeenDay(day);
            String phrase = history.getHearts() < 0 ? "welcomeFoe" : "welcome";
            // 26.2 GreetPlayerTask：通过 ConversationManager 投递，由 DeliverMessageTask 走近玩家后说出。
            villager.getConversationManager().addMessage(
                    new mca.entity.ai.ConversationManager.PhraseMessage(target, phrase));
        }
        target = null;
    }

    @Override
    public boolean shouldContinueExecuting() {
        return false;
    }
}
