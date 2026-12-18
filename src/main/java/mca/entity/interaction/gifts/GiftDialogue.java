package mca.entity.interaction.gifts;

import mca.core.MCA;
import net.minecraft.item.ItemStack;

/**
 * 礼物专属对话表现：在通用 gift.* 回复基础上，按礼物类别选择更具体的
 * gift.loved/liked/disliked/hated.<category> 文本；缺少语言键时回退通用文本。
 * （用户已确认接入送礼反馈流程）
 */
public final class GiftDialogue {
    private GiftDialogue() {
    }

    public static String responseKey(ItemStack stack, GiftManager.Feedback feedback) {
        if (feedback == null) {
            return "gift.fail";
        }
        String base = feedback.getResponseKey();
        if (base == null || "gift.fail".equals(base)) {
            return base == null ? "gift.fail" : base;
        }
        GiftManager.GiftCategory category = GiftManager.categorize(stack);
        String suffix = suffix(category);
        if (suffix == null) {
            return base;
        }
        String candidate = null;
        if ("gift.loved".equals(base)) {
            if ("map".equals(suffix) || "weapon".equals(suffix) || "book".equals(suffix)
                    || "food".equals(suffix) || "flower".equals(suffix)) {
                candidate = base + "." + suffix;
            }
        } else if ("gift.liked".equals(base)) {
            if ("food".equals(suffix) || "book".equals(suffix) || "weapon".equals(suffix)
                    || "map".equals(suffix) || "material".equals(suffix)) {
                candidate = base + "." + suffix;
            }
        } else if ("gift.disliked".equals(base)) {
            if ("junk".equals(suffix) || "flower".equals(suffix)) {
                candidate = base + "." + suffix;
            }
        } else if ("gift.hated".equals(base)) {
            if ("junk".equals(suffix)) {
                candidate = base + "." + suffix;
            }
        }
        if (candidate != null) {
            String localized = MCA.getLocalizer().localize(candidate);
            if (localized != null && !candidate.equals(localized)) {
                return candidate;
            }
        }
        return base;
    }

    private static String suffix(GiftManager.GiftCategory category) {
        if (category == null) {
            return null;
        }
        switch (category) {
            case MAP:
                return "map";
            case WEAPON:
                return "weapon";
            case BOOK:
                return "book";
            case FOOD:
                return "food";
            case FLOWER:
                return "flower";
            case MATERIAL:
                return "material";
            case JUNK:
                return "junk";
            default:
                return null;
        }
    }
}
