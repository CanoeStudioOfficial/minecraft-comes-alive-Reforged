package mca.entity.ai;

import mca.core.MCA;
import mca.dialogue.Dialogues;
import mca.entity.EntityVillagerMCA;
import mca.entity.data.PlayerHistory;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;

import java.util.ArrayList;
import java.util.Collections;

/**
 * 26.2 Messenger 的 1.12.2 移植：集中处理村民聊天、翻译前缀和感染/幼儿语言变形。
 */
public interface Messenger {
    EntityVillagerMCA asMessenger();

    default boolean isSpeechImpaired() {
        return asMessenger().get(EntityVillagerMCA.IS_INFECTED);
    }

    default boolean isTooYoungToSpeak() {
        return asMessenger().isChild();
    }

    default void playSpeechEffect() {
        // 1.12 没有独立对话音效通道，保留扩展点。
    }

    default String getName(EntityPlayer target) {
        return target == null ? "" : target.getName();
    }

    /**
     * 解析带玩家/职业/人格前缀的对话文本。参数会依次替换 %s、%1$s 等占位符。
     */
    default String getTranslatable(EntityPlayer target, String phraseId, Object... params) {
        EntityVillagerMCA entity = asMessenger();
        String resolved = Dialogues.getInstance().resolveText(entity, target, phraseId);
        if (target != null) {
            PlayerHistory history = entity.getPlayerHistoryFor(target.getUniqueID());
            String dialogueType = history == null ? "adult" : history.getDialogueType().getId();
            if (resolved == null || resolved.equals(phraseId)) {
                ArrayList<String> values = new ArrayList<>();
                if (params != null) {
                    Collections.addAll(values, toStringArray(params));
                }
                values.add(0, getName(target));
                String localized = MCA.getLocalizer().localize(dialogueType + "." + phraseId, values);
                if (localized != null && !localized.equals(dialogueType + "." + phraseId)) {
                    resolved = localized;
                }
            }
        }
        if (resolved == null) {
            resolved = phraseId;
        }
        if (params != null && params.length > 0) {
            try {
                resolved = String.format(resolved, params);
            } catch (RuntimeException ignored) {
                // 非格式化文本忽略参数差异。
            }
        }
        return resolved;
    }

    default String transformMessage(String message) {
        if (isSpeechImpaired()) {
            return "???";
        }
        if (isTooYoungToSpeak()) {
            return message;
        }
        return message;
    }

    default void sendChatToAllAround(String phrase, Object... params) {
        EntityVillagerMCA entity = asMessenger();
        if (entity.world == null) {
            return;
        }
        for (EntityPlayer player : entity.world.getEntitiesWithinAABB(EntityPlayer.class,
                entity.getEntityBoundingBox().grow(20.0D))) {
            float distance = player.getDistance(entity);
            String text = getTranslatable(player, phrase, params);
            sendChatMessage(player, text, distance < 10.0F);
        }
    }

    default void sendChatToAllAroundText(String text) {
        EntityVillagerMCA entity = asMessenger();
        if (entity.world == null) {
            return;
        }
        for (EntityPlayer player : entity.world.getEntitiesWithinAABB(EntityPlayer.class,
                entity.getEntityBoundingBox().grow(20.0D))) {
            sendChatMessage(player, text, player.getDistance(entity) < 10.0F);
        }
    }

    default void sendChatMessage(EntityPlayer target, String phraseId, Object... params) {
        if (target == null) {
            return;
        }
        sendChatMessage(target, getTranslatable(target, phraseId, params), true);
    }

    default String sendChatMessage(EntityPlayer target, String rawMessage, boolean nearby) {
        if (target == null) {
            return rawMessage;
        }
        String message = transformMessage(rawMessage == null ? "" : rawMessage);
        String prefix = MCA.getConfig().villagerChatPrefix == null ? "" : MCA.getConfig().villagerChatPrefix;
        String line = String.format("%1$s%2$s: %3$s", prefix, asMessenger().getDisplayName().getFormattedText(), message);
        if (!nearby) {
            line = TextFormatting.GRAY + line + TextFormatting.RESET;
        }
        target.sendMessage(new TextComponentString(line));
        playSpeechEffect();
        return message;
    }

    default void sendEventMessage(String message) {
        EntityVillagerMCA entity = asMessenger();
        if (entity.world == null) {
            return;
        }
        for (EntityPlayer player : entity.world.playerEntities) {
            player.sendMessage(new TextComponentString(message));
        }
    }

    static String[] toStringArray(Object[] values) {
        String[] result = new String[values.length];
        for (int i = 0; i < values.length; i++) {
            result[i] = String.valueOf(values[i]);
        }
        return result;
    }
}
