package mca.core.minecraft;

import mca.books.Books;
import mca.core.MCA;
import mca.entity.CribWoodType;
import mca.enums.EnumGender;
import mca.items.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemModelMesher;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

public final class ItemsMCA {
    public static final ItemSpawnEgg EGG_MALE = new ItemSpawnEgg(true);
    public static final ItemSpawnEgg EGG_FEMALE = new ItemSpawnEgg(false);
    public static final ItemSpawnEgg EGG_MALE_ZOMBIE = new ItemSpawnEgg(true, true);
    public static final ItemSpawnEgg EGG_FEMALE_ZOMBIE = new ItemSpawnEgg(false, true);
    public static final ItemSpawnEgg EGG_GRIM_REAPER = new ItemSpawnEgg(ItemSpawnEgg.SpawnType.GRIM_REAPER);
    public static final Item WEDDING_RING = new ItemWeddingRing().setMaxStackSize(1);
    public static final Item WEDDING_RING_RG = new ItemWeddingRing().setMaxStackSize(1);
    public static final Item ENGAGEMENT_RING = new ItemEngagementRing().setMaxStackSize(1);
    public static final Item ENGAGEMENT_RING_RG = new ItemEngagementRing().setMaxStackSize(1);
    public static final Item MATCHMAKERS_RING = new ItemMatchmakersRing().setMaxStackSize(2);
    public static final Item BABY_BOY = new ItemBaby(true);
    public static final Item BABY_GIRL = new ItemBaby(false);
    public static final Item ROSE_GOLD_INGOT = new Item().setTranslationKey("rose_gold_ingot");
    public static final Item ROSE_GOLD_DUST = new Item().setTranslationKey("rose_gold_dust");
    public static final Item VILLAGER_EDITOR = new ItemVillagerEditor();
    public static final Item STAFF_OF_LIFE = new ItemStaffOfLife();
    public static final Item SCYTHE = new ItemScythe();
    public static final Item WHISTLE = new ItemWhistle();
    public static final Item CRYSTAL_BALL = new ItemCrystalBall();
    public static final Item BLUEPRINT = new ItemBlueprint();
    public static final Item BOOK_BLUEPRINT = new ItemBlueprintBook();
    public static final Item ADVENTURER_JOURNAL = new ItemAdventurerJournal();
    public static final ItemTombstone TOMBSTONE = new ItemTombstone();

    public static final Item SIRBEN_BABY_BOY = new ItemSirbenBaby(true);
    public static final Item SIRBEN_BABY_GIRL = new ItemSirbenBaby(false);
    public static final Item FAMILY_TREE = new ItemFamilyTree();
    public static final Item VILLAGER_TRACKER = new ItemVillagerTracker();
    public static final Item BOUQUET = new ItemBouquet();
    public static final Item POTION_OF_FEMININITY = new ItemPotionOfMetamorphosis(EnumGender.FEMALE);
    public static final Item POTION_OF_MASCULINITY = new ItemPotionOfMetamorphosis(EnumGender.MALE);
    public static final Item NEEDLE_AND_THREAD = new ItemNeedleAndThread();
    public static final Item COMB = new ItemComb();
    public static final Item BOOK_DEATH = new ItemExtendedBook(Books.DEATH);
    public static final Item BOOK_ROMANCE = new ItemExtendedBook(Books.ROMANCE);
    public static final Item BOOK_FAMILY = new ItemExtendedBook(Books.FAMILY);
    public static final Item BOOK_ROSE_GOLD = new ItemExtendedBook(Books.ROSE_GOLD);
    public static final Item BOOK_INFECTION = new ItemExtendedBook(Books.INFECTION);
    public static final Item BOOK_SUPPORTERS = new ItemExtendedBook(Books.SUPPORTERS);
    public static final Item BOOK_CULT_0 = new ItemExtendedBook(Books.CULT_0);
    public static final Item BOOK_CULT_1 = new ItemExtendedBook(Books.CULT_1);
    public static final Item BOOK_CULT_2 = new ItemExtendedBook(Books.CULT_2);
    public static final Item BOOK_CULT_ANCIENT = new ItemExtendedBook(Books.CULT_ANCIENT);
    public static final Item CIVIL_REGISTRY = new ItemCivilRegistry();
    public static final Item LETTER = new ItemLetter();
    public static final Item DIVORCE_PAPERS = new ItemDivorcePapers();

    private static final int COLOR_COUNT = 16;
    private static final CribWoodType[] WOODS = CribWoodType.values();
    public static final Item[][] CRIB_ITEMS = new Item[WOODS.length][COLOR_COUNT];

    static {
        for (int w = 0; w < WOODS.length; w++) {
            for (int c = 0; c < COLOR_COUNT; c++) {
                CRIB_ITEMS[w][c] = new ItemCrib(WOODS[w], c);
            }
        }
    }

    public static Item getCribItem(CribWoodType wood, int color) {
        if (wood == null) {
            return null;
        }
        return CRIB_ITEMS[wood.ordinal()][Math.floorMod(color, COLOR_COUNT)];
    }

    private static final List<Item> ITEMS = new ArrayList<>();

    public static void register(RegistryEvent.Register<Item> event) {
        for (Field f : ItemsMCA.class.getFields()) {
            try {
                Object instance = f.get(null);
                if (instance instanceof Item) {
                    Item item = (Item) instance;
                    setItemName(item, f.getName().toLowerCase());
                    event.getRegistry().register(item);
                    ITEMS.add(item);
                }
            } catch (Exception e) {
                MCA.getLog().error("Error while registering items: ", e);
            }
        }

        for (int w = 0; w < WOODS.length; w++) {
            for (int c = 0; c < COLOR_COUNT; c++) {
                Item item = CRIB_ITEMS[w][c];
                String name = CribColor.name(c) + "_" + WOODS[w].getId() + "_crib";
                setItemName(item, name);
                event.getRegistry().register(item);
                ITEMS.add(item);
            }
        }
    }

    public static void assignCreativeTabs() {
        ITEMS.stream().forEach(i -> i.setCreativeTab(MCA.creativeTab));
    }



    @SideOnly(Side.CLIENT)
    public static void registerModelMeshers() {
        ItemModelMesher mesher = Minecraft.getMinecraft().getRenderItem().getItemModelMesher();

        for (Item item : ITEMS) mesher.register(item, 0, new ModelResourceLocation(item.getRegistryName(), "inventory"));
    }

    private static void setItemName(Item item, String itemName) {
        item.setTranslationKey(itemName);
        item.setRegistryName(new ResourceLocation(MCA.MODID + ":" + itemName));
    }
}
