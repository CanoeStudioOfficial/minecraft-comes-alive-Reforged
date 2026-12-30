package mca.entity.ai;

import mca.entity.EntityVillagerMCA;
import mca.enums.EnumMoveState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;

/**
 * 26.2 DeliverMessageTask 的 1.12.2 移植：村民走到目标玩家面前并交付 ConversationManager 消息。
 */
public class EntityAIDeliverMessage extends EntityAIBase {
    private static final int TALKING_TIME_MIN = 100;
    private static final int TALKING_TIME_MAX = 500;
    private static final long MIN_TIME_BETWEEN_SOUND = 20L * 60L * 5L;

    private final EntityVillagerMCA villager;
    private ConversationManager.Message message;
    private Entity receiver;
    private int talked;
    private long lastInteraction = Long.MIN_VALUE;
    private double lastInteractionX;
    private double lastInteractionY;
    private double lastInteractionZ;
    private boolean hasLastInteractionPos;

    public EntityAIDeliverMessage(EntityVillagerMCA villager) {
        this.villager = villager;
        this.setMutexBits(3);
    }

    @Override
    public boolean shouldExecute() {
        if (villager.getAttackTarget() != null) {
            return false;
        }
        ConversationManager.Message current = villager.getConversationManager().getCurrentMessage();
        if (current == null) {
            return false;
        }
        Entity target = current.getReceiver();
        if (target == null || !target.isEntityAlive()) {
            return false;
        }
        if (villager.getDistanceSq(target) > 64.0D * 64.0D) {
            return false;
        }
        this.message = current;
        this.receiver = target;
        return true;
    }

    @Override
    public boolean shouldContinueExecuting() {
        if (message == null || receiver == null || !receiver.isEntityAlive()) {
            return false;
        }
        if (villager.getAttackTarget() != null || villager.isSleeping()
                || villager.get(EntityVillagerMCA.PANIC_TIMER) > 0) {
            return false;
        }
        return talked < getMaxTalkingTime();
    }

    private int getMaxTalkingTime() {
        if (hasLastInteractionPos && receiver != null
                && receiver.getDistanceSq(lastInteractionX, lastInteractionY, lastInteractionZ) < 1.0D) {
            return TALKING_TIME_MAX;
        }
        return TALKING_TIME_MIN;
    }

    @Override
    public void startExecuting() {
        talked = 0;
    }

    @Override
    public void resetTask() {
        message = null;
        receiver = null;
        villager.getNavigator().clearPath();
    }

    @Override
    public void updateTask() {
        if (receiver == null || message == null) {
            return;
        }
        if (receiver instanceof EntityLivingBase) {
            villager.faceEntity(receiver, 30.0F, 30.0F);
        }
        boolean staying = EnumMoveState.byId(villager.get(EntityVillagerMCA.MOVE_STATE)) == EnumMoveState.STAY;
        boolean closeEnough = staying || villager.getDistanceSq(receiver) <= 9.0D;
        if (!closeEnough) {
            double distance = villager.getDistance(receiver);
            if (distance > 10.0D && villager.getNavigator().noPath()) {
                if (!villager.attemptTeleport(receiver.posX, receiver.posY, receiver.posZ)) {
                    villager.getNavigator().tryMoveToEntityLiving(receiver, 0.5D);
                }
            } else {
                villager.getNavigator().tryMoveToEntityLiving(receiver, 0.5D);
            }
        }

        if (message.stillValid() && closeEnough) {
            long now = villager.world == null ? 0L : villager.world.getTotalWorldTime();
            if (now - lastInteraction > MIN_TIME_BETWEEN_SOUND) {
                villager.playWelcomeSound();
            }
            lastInteraction = now;
            lastInteractionX = receiver.posX;
            lastInteractionY = receiver.posY;
            lastInteractionZ = receiver.posZ;
            hasLastInteractionPos = true;
            message.deliver();
        } else if (!message.stillValid() && closeEnough) {
            talked++;
            ConversationManager.Message next = villager.getConversationManager().getCurrentMessage();
            if (next != null) {
                boolean sameReceiver = next.getReceiver() == receiver;
                message = next;
                receiver = next.getReceiver();
                if (sameReceiver) {
                    talked = 0;
                }
            }
        }
    }
}
