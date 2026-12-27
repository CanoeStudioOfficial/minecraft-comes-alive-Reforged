package mca.entity.interaction.gifts;

import mca.api.API;
import mca.core.MCA;
import mca.core.minecraft.ProfessionsMCA;
import mca.core.minecraft.SoundsMCA;
import mca.entity.EntityVillagerMCA;
import mca.entity.ai.Traits;
import mca.entity.data.PlayerHistory;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;

import com.google.common.base.Optional;

/**
 * 完整礼物评估系统：按职业与特质判断喜好，生成心情/好感反馈与特殊礼物链。
 */
public final class GiftManager {
    private GiftManager() {
    }

    public enum GiftCategory {
        CULT, BOOK, VALUABLE, FOOD, FLOWER, WEAPON, TOOL, MAP, MATERIAL, JUNK, OTHER
    }

    public static final class Feedback {
        private final int hearts;
        private final int mood;
        private final String responseKey;
        private final boolean consume;
        private final double multiplier;

        private Feedback(int hearts, int mood, String responseKey, boolean consume, double multiplier) {
            this.hearts = hearts;
            this.mood = mood;
            this.responseKey = responseKey;
            this.consume = consume;
            this.multiplier = multiplier;
        }

        public int getHearts() {
            return hearts;
        }

        public int getMood() {
            return mood;
        }

        public String getResponseKey() {
            return responseKey;
        }

        public boolean shouldConsume() {
            return consume;
        }

        public double getMultiplier() {
            return multiplier;
        }
    }

    public static GiftCategory categorize(ItemStack stack) {
        if (stack.isEmpty()) {
            return GiftCategory.OTHER;
        }
        String path = stack.getItem().getRegistryName() == null ? "" : stack.getItem().getRegistryName().getPath();
        if (path.contains("cult")) {
            return GiftCategory.CULT;
        }
        if (path.contains("book")) {
            return GiftCategory.BOOK;
        }
        if (path.contains("emerald") || path.contains("diamond") || path.contains("gold_ingot")
                || path.contains("iron_ingot") || path.contains("lapis") || path.contains("amethyst")
                || path.contains("raw_gold") || path.contains("raw_copper") || path.contains("rose_gold")
                || path.contains("netherite")) {
            return GiftCategory.VALUABLE;
        }
        if (stack.getItem() instanceof ItemFood || path.contains("cake") || path.contains("cookie")
                || path.contains("bread") || path.contains("potion")) {
            return GiftCategory.FOOD;
        }
        if (path.contains("flower") || path.contains("poppy") || path.contains("dandelion")
                || path.contains("tulip") || path.contains("orchid") || path.contains("daisy")
                || path.contains("rose") || path.contains("lily")) {
            return GiftCategory.FLOWER;
        }
        if (stack.getItem() instanceof ItemSword || path.contains("bow") || path.contains("crossbow")
                || path.contains("sword") || path.contains("axe") || path.contains("spear")
                || path.contains("trident")) {
            return GiftCategory.WEAPON;
        }
        if (stack.getItem() instanceof ItemTool || path.contains("shears") || path.contains("flint_and_steel")) {
            return GiftCategory.TOOL;
        }
        if (path.contains("map") || path.contains("compass") || path.contains("clock")
                || path.contains("blueprint") || path.contains("spyglass")) {
            return GiftCategory.MAP;
        }
        if (path.contains("rotten") || path.contains("poisonous") || path.contains("spider_eye")
                || path.contains("dirt") || path.contains("gravel") || path.contains("ash")) {
            return GiftCategory.JUNK;
        }
        if (path.contains("seed") || path.contains("sapling") || path.contains("log")
                || path.contains("plank") || path.contains("string") || path.contains("leather")
                || path.contains("wool") || path.contains("bone") || path.contains("feather")) {
            return GiftCategory.MATERIAL;
        }
        return GiftCategory.OTHER;
    }

    public static double preferenceMultiplier(EntityVillagerMCA villager, ItemStack stack) {
        // 用户已确认：优先读取数据驱动配置，配置不可用时回退到下方内置职业/特质规则
        double configured = GiftPreferences.getConfiguredMultiplier(villager, stack);
        if (configured > 0.0D) {
            return configured;
        }
        if (villager.isChild()) {
            GiftCategory category = categorize(stack);
            if (category == GiftCategory.FOOD || category == GiftCategory.FLOWER) {
                return 1.4D;
            }
            if (category == GiftCategory.JUNK) {
                return 0.4D;
            }
            return 1.0D;
        }

        String profession = villager.getProfessionForge() == null || villager.getProfessionForge().getRegistryName() == null
                ? "" : villager.getProfessionForge().getRegistryName().getPath();
        GiftCategory category = categorize(stack);
        double multiplier = 1.0D;

        if (villager.getProfessionForge() == ProfessionsMCA.adventurer) {
            if (category == GiftCategory.MAP || category == GiftCategory.WEAPON || category == GiftCategory.TOOL) {
                multiplier = 1.5D;
            } else if (category == GiftCategory.JUNK) {
                multiplier = 0.45D;
            }
        } else if (villager.getProfessionForge() == ProfessionsMCA.cultist) {
            if (category == GiftCategory.CULT || category == GiftCategory.BOOK) {
                multiplier = 1.6D;
            } else if (category == GiftCategory.FLOWER) {
                multiplier = 0.5D;
            }
        } else if (profession.equals("farmer") || profession.equals("baker") || profession.equals("butcher")
                || profession.equals("fisherman")) {
            if (category == GiftCategory.FOOD || category == GiftCategory.MATERIAL) {
                multiplier = 1.35D;
            }
        } else if (profession.equals("librarian") || profession.equals("cartographer") || profession.equals("cleric")) {
            if (category == GiftCategory.BOOK || category == GiftCategory.VALUABLE) {
                multiplier = 1.35D;
            }
        } else if (profession.equals("armorer") || profession.equals("weaponsmith") || profession.equals("toolsmith")
                || profession.equals("guard") || profession.equals("bandit") || profession.equals("miner")) {
            if (category == GiftCategory.WEAPON || category == GiftCategory.TOOL || category == GiftCategory.VALUABLE) {
                multiplier = 1.4D;
            }
        } else if (profession.equals("alchemist")) {
            if (category == GiftCategory.BOOK || category == GiftCategory.FLOWER || category == GiftCategory.VALUABLE) {
                multiplier = 1.35D;
            }
        }

        if (villager.getTraits().hasTrait(Traits.SIRBEN) && category == GiftCategory.CULT) {
            multiplier = Math.max(multiplier, 1.75D);
        }
        if (villager.getTraits().hasTrait(Traits.VEGETARIAN) && category == GiftCategory.FOOD) {
            multiplier *= 0.8D;
        }
        if (villager.getTraits().hasTrait(Traits.ATHLETIC)
                && (category == GiftCategory.WEAPON || category == GiftCategory.TOOL)) {
            multiplier *= 1.1D;
        }
        return multiplier;
    }

    public static Feedback evaluate(EntityVillagerMCA villager, PlayerHistory history, ItemStack stack) {
        ModernGiftPreferences.Analysis modern = ModernGiftPreferences.analyze(villager, stack);
        int baseValue = modern != null ? modern.getSatisfaction() : API.getGiftValueFromStack(stack);
        if (baseValue <= 0) {
            return new Feedback(0, -2, "gift.fail", false, 0.0D);
        }

        int occurrences = history.getGiftSaturation().get(stack);
        int penalty = (int) (occurrences * MCA.getConfig().giftDesaturationFactor
                * Math.pow(baseValue, MCA.getConfig().giftDesaturationExponent));
        int desaturated = baseValue - penalty;
        if (desaturated <= 0) {
            return new Feedback(0, 0, "gift.fail", false, 0.0D);
        }

        double multiplier = modern != null ? 1.0D : preferenceMultiplier(villager, stack);
        int adjusted = (int) Math.round(desaturated * multiplier);
        int hearts = (int) (adjusted * MCA.getConfig().giftSatisfactionFactor);
        int mood = Math.round(adjusted * MCA.getConfig().giftMoodEffect
                + Math.signum(adjusted) * MCA.getConfig().baseGiftMoodEffect);
        String response = modern != null ? modern.getResponseKey() : responseKey(stack, multiplier, adjusted);
        return new Feedback(hearts, mood, response, adjusted > 0, multiplier);
    }

    public static void apply(EntityVillagerMCA villager, EntityPlayer player, PlayerHistory history,
                             ItemStack stack, Feedback feedback) {
        if (feedback.getHearts() != 0) {
            history.changeHearts(feedback.getHearts(), "gift");
        }
        if (feedback.getMood() != 0) {
            villager.modifyMoodValue(feedback.getMood());
        }
        if (feedback.shouldConsume()) {
            history.getGiftSaturation().add(stack);
            villager.getLongTermMemory().remember("gifted.loved." + player.getUniqueID(), 24_000L * 7L);
        } else {
            villager.getLongTermMemory().remember("gifted." + player.getUniqueID(), 24_000L * 3L);
        }
        playGiftReaction(villager, feedback.getResponseKey());
    }

    /** 根据礼物反馈播放交互动画与音效。 */
    public static void playGiftReaction(EntityVillagerMCA villager, String responseKey) {
        if ("gift.loved".equals(responseKey)) {
            villager.playInteractionAnimation(EntityVillagerMCA.ANIMATION_CHEER);
            playSound(villager, SoundsMCA.gift_loved, 1.0F);
        } else if ("gift.liked".equals(responseKey)) {
            villager.playInteractionAnimation(EntityVillagerMCA.ANIMATION_NOD);
            playSound(villager, SoundsMCA.gift_loved, 0.8F);
        } else if ("gift.disliked".equals(responseKey)) {
            villager.playInteractionAnimation(EntityVillagerMCA.ANIMATION_SHAKE);
            playSound(villager, SoundsMCA.gift_disliked, 0.8F);
        } else if ("gift.hated".equals(responseKey)) {
            villager.playInteractionAnimation(EntityVillagerMCA.ANIMATION_SHAKE);
            playSound(villager, SoundsMCA.gift_disliked, 1.0F);
        } else {
            villager.playInteractionAnimation(EntityVillagerMCA.ANIMATION_GIFT);
        }
    }

    private static void playSound(EntityVillagerMCA villager, SoundEvent sound, float pitch) {
        if (sound != null && villager.world != null) {
            villager.world.playSound(null, villager.posX, villager.posY, villager.posZ,
                    sound, SoundCategory.NEUTRAL, 1.0F, pitch);
        }
    }

    /**
     * 特殊礼物链：邪教典籍与仪式类物品按村民身份给出不同反馈。
     * @return true 表示已作为特殊礼物处理（不进入普通礼物消耗流程）。
     */
    public static boolean handleSpecialCultGift(EntityVillagerMCA villager, EntityPlayer player, ItemStack stack) {
        GiftCategory category = categorize(stack);
        if (category != GiftCategory.CULT) {
            return false;
        }
        PlayerHistory history = villager.getPlayerHistoryFor(player.getUniqueID());
        if (villager.getProfessionForge() == ProfessionsMCA.cultist
                || villager.getTraits().hasTrait(Traits.SIRBEN)) {
            history.changeHearts(15, "gift.cult");
            villager.modifyMoodValue(15);
            villager.say(Optional.of(player), "gift.cult.loved");
            villager.getLongTermMemory().remember("gifted.cult." + player.getUniqueID(), 24_000L * 7L);
            playGiftReaction(villager, "gift.loved");
        } else {
            history.changeHearts(-4, "gift.cult");
            villager.modifyMoodValue(-8);
            villager.say(Optional.of(player), "gift.cult.disliked");
            playGiftReaction(villager, "gift.disliked");
        }
        return true;
    }

    private static String responseKey(ItemStack stack, double multiplier, int adjusted) {
        if (multiplier >= 1.45D) {
            return "gift.loved";
        }
        if (multiplier >= 1.15D) {
            return "gift.liked";
        }
        if (multiplier > 0.0D && multiplier <= 0.5D) {
            return "gift.hated";
        }
        if (multiplier > 0.5D && multiplier < 0.85D) {
            return "gift.disliked";
        }
        if (adjusted <= 0) {
            return "gift.fail";
        }
        return API.getResponseForGift(stack);
    }
}
