package mca.entity.ai;

import mca.entity.EntityVillagerMCA;
import net.minecraft.entity.Entity;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * 26.2 ConversationManager 的 1.12.2 移植：村民待交付消息队列。
 * DeliverMessageTask（EntityAIDeliverMessage）会消费该队列并走到接收者面前发言。
 */
public class ConversationManager {
    private final EntityVillagerMCA entity;
    private final Queue<Message> pendingMessages = new ConcurrentLinkedQueue<>();

    public ConversationManager(EntityVillagerMCA entity) {
        this.entity = entity;
    }

    public void addMessage(Entity receiver, String message) {
        addMessage(new TextMessage(receiver, message));
    }

    public void addMessage(Entity receiver, String phraseId, Object... params) {
        addMessage(new PhraseMessage(receiver, phraseId, params));
    }

    public void addMessage(Message message) {
        if (message == null) {
            return;
        }
        pendingMessages.add(message);
        message.entity = entity;
    }

    /**
     * 取出最早仍有效的消息；无效或过期消息会被丢弃。
     */
    public Message getCurrentMessage() {
        Message message = pendingMessages.peek();
        if (message == null) {
            return null;
        }
        if (message.stillValid()) {
            return message;
        }
        pendingMessages.remove(message);
        return getCurrentMessage();
    }

    public void clear() {
        pendingMessages.clear();
    }

    public boolean isEmpty() {
        return pendingMessages.isEmpty();
    }

    public abstract static class Message {
        public static final int TIME_VALID = 20 * 60 * 5;
        public final int validUntil;
        private final Entity receiver;
        EntityVillagerMCA entity;
        private boolean delivered;

        protected Message(Entity receiver) {
            this.receiver = receiver;
            this.validUntil = receiver == null ? 0 : receiver.ticksExisted + TIME_VALID;
        }

        public Entity getReceiver() {
            return receiver;
        }

        public void deliver() {
            delivered = true;
        }

        public boolean stillValid() {
            return !delivered && receiver != null && !receiver.isDead
                    && receiver.ticksExisted < validUntil;
        }
    }

    public static class TextMessage extends Message {
        private final String text;

        public TextMessage(Entity receiver, String text) {
            super(receiver);
            this.text = text;
        }

        @Override
        public void deliver() {
            if (entity != null) {
                entity.sendChatToAllAroundText(text);
            }
            super.deliver();
        }
    }

    public static class PhraseMessage extends Message {
        private final String phraseId;
        private final Object[] params;

        public PhraseMessage(Entity receiver, String phraseId, Object... params) {
            super(receiver);
            this.phraseId = phraseId;
            this.params = params;
        }

        @Override
        public void deliver() {
            if (entity != null) {
                entity.sendChatToAllAround(phraseId, params);
            }
            super.deliver();
        }
    }
}
