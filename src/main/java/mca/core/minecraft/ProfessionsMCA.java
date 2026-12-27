package mca.core.minecraft;

import mca.core.MCA;
import mca.util.ItemStackCache;
import net.minecraft.entity.IMerchant;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.village.MerchantRecipe;
import net.minecraft.village.MerchantRecipeList;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;
import net.minecraftforge.fml.common.registry.VillagerRegistry.VillagerCareer;
import net.minecraftforge.fml.common.registry.VillagerRegistry.VillagerProfession;
import net.minecraftforge.registries.IForgeRegistry;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class ProfessionsMCA {
    public static final VillagerProfession guard = new VillagerProfession("mca:guard", "minecraft:textures/entity/villager/villager.png", "minecraft:textures/entity/zombie_villager/zombie_villager.png");
    public static final VillagerProfession outlaw = new VillagerProfession("mca:outlaw", "minecraft:textures/entity/villager/villager.png", "minecraft:textures/entity/zombie_villager/zombie_villager.png");
    /** 旧版 bandit 引用统一指向 26.2 的 outlaw。 */
    public static final VillagerProfession bandit = outlaw;
    public static final VillagerProfession archer = new VillagerProfession("mca:archer", "minecraft:textures/entity/villager/smith.png", "minecraft:textures/entity/zombie_villager/zombie_smith.png");
    public static final VillagerProfession mercenary = new VillagerProfession("mca:mercenary", "minecraft:textures/entity/villager/smith.png", "minecraft:textures/entity/zombie_villager/zombie_smith.png");
    public static final VillagerProfession child = new VillagerProfession("mca:child", "minecraft:textures/entity/villager/villager.png", "minecraft:textures/entity/zombie_villager/zombie_villager.png");
    public static final VillagerProfession baker = new VillagerProfession("mca:baker", "minecraft:textures/entity/villager/farmer.png", "minecraft:textures/entity/zombie_villager/zombie_farmer.png");
    public static final VillagerProfession miner = new VillagerProfession("mca:miner", "minecraft:textures/entity/villager/smith.png", "minecraft:textures/entity/zombie_villager/zombie_smith.png");
    public static final VillagerProfession red_engineer = new VillagerProfession("mca:red_engineer", "minecraft:textures/entity/villager/priest.png", "minecraft:textures/entity/zombie_villager/zombie_priest.png");
    public static final VillagerProfession sinister_merchant = new VillagerProfession("mca:sinister_merchant", "minecraft:textures/entity/villager/villager.png", "minecraft:textures/entity/zombie_villager/zombie_villager.png");
    public static final VillagerProfession alchemist = new VillagerProfession("mca:alchemist", "minecraft:textures/entity/villager/priest.png", "minecraft:textures/entity/zombie_villager/zombie_priest.png");
    public static final VillagerProfession adventurer = new VillagerProfession("mca:adventurer", "minecraft:textures/entity/villager/villager.png", "minecraft:textures/entity/zombie_villager/zombie_villager.png");
    public static final VillagerProfession cultist = new VillagerProfession("mca:cultist", "minecraft:textures/entity/villager/priest.png", "minecraft:textures/entity/zombie_villager/zombie_priest.png");

    public static VillagerCareer guard_warrior;
    public static VillagerCareer guard_archer;
    public static VillagerCareer guard_hero;
    public static VillagerCareer archer_archer;
    public static VillagerCareer mercenary_mercenary;
    public static VillagerCareer bandit_marauder;
    public static VillagerCareer bandit_outlaw;
    public static VillagerCareer bandit_pillager;
    public static VillagerCareer child_child;
    public static VillagerCareer baker_baker;
    public static VillagerCareer miner_miner;
    public static VillagerCareer red_engineer_career;
    public static VillagerCareer sinister_merchant_career;
    public static VillagerCareer alchemist_career;
    public static VillagerCareer adventurer_adventurer;
    public static VillagerCareer cultist_cultist;

    public static IForgeRegistry<VillagerProfession> registry;

    private static final VillagerProfession[] FORBIDDEN_RANDOM_PROFESSIONS = {
            child, cultist, baker, miner, red_engineer, sinister_merchant, alchemist
    };

    public static void registerCareers() {
        guard_warrior = new VillagerCareer(guard, "warrior");
        guard_archer = new VillagerCareer(guard, "archer");
        guard_hero = new VillagerCareer(guard, "hero");
        archer_archer = new VillagerCareer(archer, "archer");
        mercenary_mercenary = new VillagerCareer(mercenary, "mercenary");
        bandit_marauder = new VillagerCareer(bandit, "marauder");
        bandit_outlaw = new VillagerCareer(bandit, "outlaw");
        bandit_pillager = new VillagerCareer(bandit, "pillager");
        child_child = new VillagerCareer(child, "child");
        baker_baker = new VillagerCareer(baker, "baker");
        miner_miner = new VillagerCareer(miner, "miner");
        red_engineer_career = new VillagerCareer(red_engineer, "red_engineer");
        sinister_merchant_career = new VillagerCareer(sinister_merchant, "sinister_merchant");
        alchemist_career = new VillagerCareer(alchemist, "alchemist");
        adventurer_adventurer = new VillagerCareer(adventurer, "adventurer");
        cultist_cultist = new VillagerCareer(cultist, "cultist");

        baker_baker.addTrade(1, new BakerTradesLvl1());
        baker_baker.addTrade(2, new BakerTradesLvl2());
        baker_baker.addTrade(3, new BakerTradesLvl3());

        miner_miner.addTrade(1, new MinerTradesLvl1());
        miner_miner.addTrade(2, new MinerTradesLvl2());
        miner_miner.addTrade(3, new MinerTradesLvl3());

        red_engineer_career.addTrade(1, new RedEngineerTradesLvl1());
        red_engineer_career.addTrade(2, new RedEngineerTradesLvl2());

        sinister_merchant_career.addTrade(1, new SinisterMerchantTradesLvl1());

        alchemist_career.addTrade(1, new AlchemistTradesLvl1());
        alchemist_career.addTrade(2, new AlchemistTradesLvl2());

        adventurer_adventurer.addTrade(1, new AdventurerTradesLvl1());
        adventurer_adventurer.addTrade(2, new AdventurerTradesLvl2());
        adventurer_adventurer.addTrade(3, new AdventurerTradesLvl3());

        cultist_cultist.addTrade(1, new CultistTradesLvl1());
        cultist_cultist.addTrade(2, new CultistTradesLvl2());
        cultist_cultist.addTrade(3, new CultistTradesLvl3());
    }

    public static ItemStack getDefaultHeldItem(VillagerProfession profession, VillagerCareer career) {
        if (profession == ProfessionsMCA.guard) return isGuardArcherCareer(career) ? ItemStackCache.get(Items.BOW) : ItemStackCache.get(Items.IRON_SWORD);
        else if (profession == ProfessionsMCA.archer) return ItemStackCache.get(Items.BOW);
        else if (profession == ProfessionsMCA.mercenary) return ItemStackCache.get(Items.IRON_SWORD);
        else if (profession == ProfessionsMCA.bandit) return isBanditPillagerCareer(career) ? ItemStackCache.get(Items.BOW) : ItemStackCache.get(Items.IRON_SWORD);
        else if (profession == ProfessionsMCA.adventurer) return ItemStackCache.get(Items.COMPASS);
        return ItemStack.EMPTY;
    }

    public static boolean isMilitaryProfession(VillagerProfession profession) {
        return profession == guard || profession == archer || profession == mercenary;
    }

    public static boolean isGuardArcherCareer(VillagerCareer career) {
        return career != null && (career == guard_archer || "archer".equals(career.getName()));
    }

    public static boolean isBanditPillagerCareer(VillagerCareer career) {
        return career != null && (career == bandit_pillager || "pillager".equals(career.getName()));
    }

    public static VillagerProfession randomProfession() {
        if (registry == null || registry.getKeys().isEmpty()) {
            MCA.getLog().error("Villager profession registry is not initialized or empty; falling back to guard.");
            return guard;

        }

        List<VillagerProfession> candidates = new ArrayList<>();
        for (ResourceLocation key : registry.getKeys()) {
            VillagerProfession profession = registry.getValue(key);
            if (profession != null && !key.getPath().contains("nitwit") && !inForbiddenProfessions(profession)) {
                candidates.add(profession);
            }
        }

        if (candidates.isEmpty()) {
            MCA.getLog().error("Villager profession registry contains no usable professions; falling back to guard.");
            return guard;
        }

        return candidates.get(new Random().nextInt(candidates.size()));
    }

    @Mod.EventBusSubscriber(modid = MCA.MODID)
    public static class RegistrationHandler {
        /**
         * Register this mod's {@link VillagerProfession}s.
         *
         * @param event The event
         */
        @SubscribeEvent
        public static void onEvent(final RegistryEvent.Register<VillagerProfession> event) {
            registry = event.getRegistry();
            registry.register(guard);
            // bandit 槽位由 outlaw 接替，保持旧存档职业数字 ID 不偏移
            registry.register(outlaw);
            registry.register(child);
            registry.register(baker);
            registry.register(miner);
            registry.register(red_engineer);
            registry.register(sinister_merchant);
            registry.register(alchemist);
            registry.register(adventurer);
            registry.register(cultist);
            // 26.2 新职业追加到末尾，避免影响旧世界已保存的职业 ID
            registry.register(archer);
            registry.register(mercenary);

            // Important: Register careers immediately after professions are registered
            registerCareers();
        }
    }

    public static class BakerTradesLvl1 implements EntityVillager.ITradeList {

        @Override
        public void addMerchantRecipe(IMerchant merchant, MerchantRecipeList recipeList, Random random) {
            recipeList.add(new MerchantRecipe(new ItemStack(Items.EMERALD, 1), new ItemStack(Items.WHEAT, 6)));
            recipeList.add(new MerchantRecipe(new ItemStack(Items.MILK_BUCKET, 1), new ItemStack(Items.BREAD, 2)));
        }
    }

    public static class BakerTradesLvl2 implements EntityVillager.ITradeList {

        @Override
        public void addMerchantRecipe(IMerchant merchant, MerchantRecipeList recipeList, Random random) {
            recipeList.add(new MerchantRecipe(new ItemStack(Items.EMERALD, 2), new ItemStack(Items.EGG, 12)));
            recipeList.add(new MerchantRecipe(new ItemStack(Items.SUGAR, 2), new ItemStack(Items.CAKE, 1)));
            recipeList.add(new MerchantRecipe(new ItemStack(Items.STONE_HOE, 1), new ItemStack(Items.WHEAT, 10)));
        }
    }

    public static class BakerTradesLvl3 implements EntityVillager.ITradeList {

        @Override
        public void addMerchantRecipe(IMerchant merchant, MerchantRecipeList recipeList, Random random) {
            recipeList.add(new MerchantRecipe(new ItemStack(Items.CAKE, 1), new ItemStack(Items.EMERALD, 5)));
            recipeList.add(new MerchantRecipe(new ItemStack(Items.EMERALD, 2), new ItemStack(Items.BREAD, 4)));
            recipeList.add(new MerchantRecipe(new ItemStack(Items.EMERALD, 3), new ItemStack(Items.COOKIE, 6)));
            recipeList.add(new MerchantRecipe(new ItemStack(Blocks.PUMPKIN, 1), new ItemStack(Items.PUMPKIN_PIE, 1)));
        }
    }

    public static class MinerTradesLvl1 implements EntityVillager.ITradeList {

        @Override
        public void addMerchantRecipe(IMerchant merchant, MerchantRecipeList recipeList, Random random) {
            recipeList.add(new MerchantRecipe(new ItemStack(Blocks.COBBLESTONE, 8), new ItemStack(Blocks.STONE, 4)));
            recipeList.add(new MerchantRecipe(new ItemStack(Items.EMERALD, 1), new ItemStack(Blocks.TORCH, 8)));
        }
    }

    public static class MinerTradesLvl2 implements EntityVillager.ITradeList {

        @Override
        public void addMerchantRecipe(IMerchant merchant, MerchantRecipeList recipeList, Random random) {
            recipeList.add(new MerchantRecipe(new ItemStack(Items.GOLD_INGOT, 3), new ItemStack(Items.EMERALD, 2)));
            recipeList.add(new MerchantRecipe(new ItemStack(Items.EMERALD, 1), new ItemStack(Items.COAL, 3)));
        }
    }

    public static class MinerTradesLvl3 implements EntityVillager.ITradeList {

        @Override
        public void addMerchantRecipe(IMerchant merchant, MerchantRecipeList recipeList, Random random) {
            recipeList.add(new MerchantRecipe(new ItemStack(Items.EMERALD, 4), new ItemStack(Items.IRON_PICKAXE, 1)));
            recipeList.add(new MerchantRecipe(new ItemStack(Blocks.EMERALD_BLOCK, 1), new ItemStack(Items.DIAMOND_PICKAXE, 1)));
            recipeList.add(new MerchantRecipe(new ItemStack(Items.IRON_INGOT, 8), new ItemStack(Items.DIAMOND, 1)));
        }
    }

    public static class RedEngineerTradesLvl1 implements EntityVillager.ITradeList {
        @Override
        public void addMerchantRecipe(IMerchant merchant, MerchantRecipeList recipeList, Random random) {
            recipeList.add(new MerchantRecipe(new ItemStack(Items.EMERALD, 1), new ItemStack(Items.REDSTONE, 16)));
            recipeList.add(new MerchantRecipe(new ItemStack(Items.EMERALD, 2), new ItemStack(Blocks.PISTON, 1)));
        }
    }

    public static class RedEngineerTradesLvl2 implements EntityVillager.ITradeList {
        @Override
        public void addMerchantRecipe(IMerchant merchant, MerchantRecipeList recipeList, Random random) {
            recipeList.add(new MerchantRecipe(new ItemStack(Items.EMERALD, 4), new ItemStack(Blocks.STICKY_PISTON, 1)));
            recipeList.add(new MerchantRecipe(new ItemStack(Items.EMERALD, 3), new ItemStack(Items.REPEATER, 1)));
            recipeList.add(new MerchantRecipe(new ItemStack(Items.EMERALD, 3), new ItemStack(Items.COMPARATOR, 1)));
        }
    }

    public static class SinisterMerchantTradesLvl1 implements EntityVillager.ITradeList {
        @Override
        public void addMerchantRecipe(IMerchant merchant, MerchantRecipeList recipeList, Random random) {
            recipeList.add(new MerchantRecipe(new ItemStack(Items.EMERALD, 10), new ItemStack(Items.SKULL, 1, 1))); // Wither Skeleton Skull
            recipeList.add(new MerchantRecipe(new ItemStack(Items.EMERALD, 64), new ItemStack(Items.NETHER_STAR, 1)));
        }
    }

    public static class AlchemistTradesLvl1 implements EntityVillager.ITradeList {
        @Override
        public void addMerchantRecipe(IMerchant merchant, MerchantRecipeList recipeList, Random random) {
            recipeList.add(new MerchantRecipe(new ItemStack(Items.EMERALD, 1), new ItemStack(Items.GLASS_BOTTLE, 8)));
            recipeList.add(new MerchantRecipe(new ItemStack(Items.EMERALD, 2), new ItemStack(Items.NETHER_WART, 4)));
        }
    }

    public static class AlchemistTradesLvl2 implements EntityVillager.ITradeList {
        @Override
        public void addMerchantRecipe(IMerchant merchant, MerchantRecipeList recipeList, Random random) {
            recipeList.add(new MerchantRecipe(new ItemStack(Items.EMERALD, 4), new ItemStack(Items.BLAZE_POWDER, 2)));
            recipeList.add(new MerchantRecipe(new ItemStack(Items.EMERALD, 3), new ItemStack(Items.GHAST_TEAR, 1)));
            recipeList.add(new MerchantRecipe(new ItemStack(Items.EMERALD, 5), new ItemStack(Items.BREWING_STAND, 1)));
        }
    }

    public static class AdventurerTradesLvl1 implements EntityVillager.ITradeList {
        @Override
        public void addMerchantRecipe(IMerchant merchant, MerchantRecipeList recipeList, Random random) {
            recipeList.add(modernTrade(new ItemStack(Items.BREAD, 10), new ItemStack(Items.EMERALD, 1), 10));
            recipeList.add(modernTrade(new ItemStack(Items.EMERALD, 10), new ItemStack(Items.DIAMOND, 1), 8));
            recipeList.add(modernTrade(new ItemStack(Items.EMERALD, 15), new ItemStack(Items.DIAMOND_HORSE_ARMOR, 1), 1));
            recipeList.add(modernTrade(new ItemStack(Items.EMERALD, 32), new ItemStack(Items.GOLDEN_APPLE, 1, 1), 3));
            recipeList.add(modernTrade(new ItemStack(Items.EMERALD, 5), new ItemStack(Items.GOLDEN_APPLE, 1), 8));
            recipeList.add(modernTrade(new ItemStack(Items.EMERALD, 10), new ItemStack(Items.GOLDEN_HORSE_ARMOR, 1), 3));
            recipeList.add(modernTrade(new ItemStack(Items.EMERALD, 5), new ItemStack(Items.IRON_HORSE_ARMOR, 1), 2));
            recipeList.add(modernTrade(new ItemStack(Items.EMERALD, 4), new ItemStack(Items.SADDLE, 1), 3));
            recipeList.add(modernTrade(new ItemStack(Items.EMERALD, 1), new ItemStack(Items.SLIME_BALL, 1), 16));
        }
    }

    public static class AdventurerTradesLvl2 implements EntityVillager.ITradeList {
        @Override
        public void addMerchantRecipe(IMerchant merchant, MerchantRecipeList recipeList, Random random) {
            // 26.2 冒险家只定义了 level_1 交易表
        }
    }

    public static class AdventurerTradesLvl3 implements EntityVillager.ITradeList {
        @Override
        public void addMerchantRecipe(IMerchant merchant, MerchantRecipeList recipeList, Random random) {
            // 26.2 冒险家只定义了 level_1 交易表
        }
    }

    public static class CultistTradesLvl1 implements EntityVillager.ITradeList {
        @Override
        public void addMerchantRecipe(IMerchant merchant, MerchantRecipeList recipeList, Random random) {
            recipeList.add(modernTrade(new ItemStack(mca.core.minecraft.ItemsMCA.BABY_BOY, 1), new ItemStack(Items.EMERALD, 1), 1));
            recipeList.add(modernTrade(new ItemStack(mca.core.minecraft.ItemsMCA.BABY_GIRL, 1), new ItemStack(Items.EMERALD, 1), 1));
            recipeList.add(modernTrade(new ItemStack(Items.EMERALD, 1), new ItemStack(mca.core.minecraft.ItemsMCA.BOOK_CULT_0, 1), 1));
            recipeList.add(modernTrade(new ItemStack(Items.EMERALD, 1), new ItemStack(mca.core.minecraft.ItemsMCA.BOOK_CULT_0, 1), 1));
            recipeList.add(modernTrade(new ItemStack(Items.EMERALD, 1), new ItemStack(mca.core.minecraft.ItemsMCA.BOOK_CULT_1, 1), 1));
            recipeList.add(modernTrade(new ItemStack(Items.EMERALD, 1), new ItemStack(mca.core.minecraft.ItemsMCA.BOOK_CULT_1, 1), 1));
            recipeList.add(modernTrade(new ItemStack(Items.EMERALD, 1), new ItemStack(mca.core.minecraft.ItemsMCA.BOOK_CULT_2, 1), 1));
            recipeList.add(modernTrade(new ItemStack(Items.EMERALD, 1), new ItemStack(mca.core.minecraft.ItemsMCA.BOOK_CULT_2, 1), 1));
            recipeList.add(modernTrade(new ItemStack(Items.EMERALD, 1), new ItemStack(mca.core.minecraft.ItemsMCA.BOOK_DEATH, 1), 1));
            recipeList.add(modernTrade(new ItemStack(Items.EMERALD, 1), new ItemStack(mca.core.minecraft.ItemsMCA.BOOK_INFECTION, 1), 1));
            recipeList.add(modernTrade(new ItemStack(Items.EMERALD, 1), new ItemStack(mca.core.minecraft.ItemsMCA.BOOK_SUPPORTERS, 1), 1));
            recipeList.add(modernTrade(new ItemStack(Items.EMERALD, 5), new ItemStack(mca.core.minecraft.ItemsMCA.SIRBEN_BABY_BOY, 1), 1));
            recipeList.add(modernTrade(new ItemStack(Items.EMERALD, 5), new ItemStack(mca.core.minecraft.ItemsMCA.SIRBEN_BABY_GIRL, 1), 1));
        }
    }

    public static class CultistTradesLvl2 implements EntityVillager.ITradeList {
        @Override
        public void addMerchantRecipe(IMerchant merchant, MerchantRecipeList recipeList, Random random) {
            // 26.2 邪教徒只定义了 level_1 交易表
        }
    }

    public static class CultistTradesLvl3 implements EntityVillager.ITradeList {
        @Override
        public void addMerchantRecipe(IMerchant merchant, MerchantRecipeList recipeList, Random random) {
            // 26.2 邪教徒只定义了 level_1 交易表
        }
    }

    private static MerchantRecipe modernTrade(ItemStack buy, ItemStack sell, int maxUses) {
        return new MerchantRecipe(buy, ItemStack.EMPTY, sell, 0, maxUses);
    }

    private static boolean inForbiddenProfessions(VillagerProfession profIn) {
        for (VillagerProfession profession : FORBIDDEN_RANDOM_PROFESSIONS) {
            if (profession == profIn) {
                return true;
            }
        }
        return false;
    }
}
