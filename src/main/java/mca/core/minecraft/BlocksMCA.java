package mca.core.minecraft;

import mca.blocks.BlockHeadstone;
import mca.blocks.BlockInfernalFlame;
import mca.blocks.BlockTombstone;
import mca.blocks.BlockVillagerSpawner;
import mca.core.MCA;
import net.minecraft.block.Block;
import net.minecraft.block.BlockOre;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemModelMesher;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.registries.IForgeRegistry;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

public final class BlocksMCA {
    public static final Block ROSE_GOLD_BLOCK = new BlockOre();
    public static final BlockVillagerSpawner VILLAGER_SPAWNER = new BlockVillagerSpawner();
    public static final BlockTombstone TOMBSTONE = new BlockTombstone();
    public static final BlockInfernalFlame INFERNAL_FLAME = new BlockInfernalFlame();

    public static final BlockHeadstone GRAVELLING_HEADSTONE = headstone("gravelling_headstone",
            new AxisAlignedBB(0.25D, 0.0D, 0.25D, 0.75D, 0.45D, 0.75D), true, 0.3F, 0.47F, 100, 90);
    public static final BlockHeadstone UPRIGHT_HEADSTONE = headstone("upright_headstone",
            new AxisAlignedBB(0.2D, 0.0D, 0.25D, 0.8D, 0.9D, 0.75D), true, 0.55F, 0.47F, 70, 70);
    public static final BlockHeadstone SLANTED_HEADSTONE = headstone("slanted_headstone",
            new AxisAlignedBB(0.15D, 0.0D, 0.15D, 0.85D, 0.65D, 0.85D), true, 0.4F, 0.46F, 90, 55);
    public static final BlockHeadstone CROSS_HEADSTONE = headstone("cross_headstone",
            new AxisAlignedBB(0.3D, 0.0D, 0.3D, 0.7D, 0.95D, 0.7D), true, 0.64F, 0.47F, 80, 55);
    public static final BlockHeadstone WALL_HEADSTONE = headstone("wall_headstone",
            new AxisAlignedBB(0.2D, 0.0D, 0.35D, 0.8D, 0.6D, 0.65D), false, 0.35F, 0.47F, 100, 55);
    public static final BlockHeadstone COBBLESTONE_UPRIGHT_HEADSTONE = headstone("cobblestone_upright_headstone",
            new AxisAlignedBB(0.2D, 0.0D, 0.25D, 0.8D, 0.85D, 0.75D), true, 0.52F, 0.47F, 70, 70);
    public static final BlockHeadstone COBBLESTONE_SLANTED_HEADSTONE = headstone("cobblestone_slanted_headstone",
            new AxisAlignedBB(0.15D, 0.0D, 0.15D, 0.85D, 0.6D, 0.85D), true, 0.38F, 0.46F, 90, 55);
    public static final BlockHeadstone WOODEN_UPRIGHT_HEADSTONE = headstone("wooden_upright_headstone",
            new AxisAlignedBB(0.15D, 0.0D, 0.25D, 0.85D, 0.95D, 0.75D), true, 0.58F, 0.47F, 70, 70);
    public static final BlockHeadstone WOODEN_SLANTED_HEADSTONE = headstone("wooden_slanted_headstone",
            new AxisAlignedBB(0.15D, 0.0D, 0.15D, 0.85D, 0.7D, 0.85D), true, 0.44F, 0.46F, 90, 55);
    public static final BlockHeadstone GOLDEN_UPRIGHT_HEADSTONE = headstone("golden_upright_headstone",
            new AxisAlignedBB(0.18D, 0.0D, 0.25D, 0.82D, 0.95D, 0.75D), true, 0.58F, 0.47F, 70, 70);
    public static final BlockHeadstone GOLDEN_SLANTED_HEADSTONE = headstone("golden_slanted_headstone",
            new AxisAlignedBB(0.15D, 0.0D, 0.15D, 0.85D, 0.7D, 0.85D), true, 0.44F, 0.46F, 90, 55);
    public static final BlockHeadstone DEEPSLATE_UPRIGHT_HEADSTONE = headstone("deepslate_upright_headstone",
            new AxisAlignedBB(0.2D, 0.0D, 0.25D, 0.8D, 0.9D, 0.75D), true, 0.55F, 0.47F, 70, 70);
    public static final BlockHeadstone DEEPSLATE_SLANTED_HEADSTONE = headstone("deepslate_slanted_headstone",
            new AxisAlignedBB(0.15D, 0.0D, 0.15D, 0.85D, 0.65D, 0.85D), true, 0.4F, 0.46F, 90, 55);

    private static final ArrayList<Block> BLOCKS = new ArrayList<>();
    private static final Map<String, BlockHeadstone> HEADSTONES = new LinkedHashMap<>();

    private static BlockHeadstone headstone(String name, AxisAlignedBB shape, boolean requiresSolid, float textY, float textZ,
                                            int lineWidth, int maxTextHeight) {
        BlockHeadstone block = new BlockHeadstone(shape, requiresSolid, textY, textZ, lineWidth, maxTextHeight);
        HEADSTONES.put(name, block);
        return block;
    }

    public static Map<String, BlockHeadstone> getHeadstones() {
        return HEADSTONES;
    }

    public static void register(RegistryEvent.Register<Block> event) {
        ROSE_GOLD_BLOCK.setHardness(3.0F).setResistance(5.0F).setCreativeTab(MCA.creativeTab);
        ROSE_GOLD_BLOCK.setHarvestLevel("pickaxe", 2);
        VILLAGER_SPAWNER.setCreativeTab(MCA.creativeTab);
        TOMBSTONE.setCreativeTab(MCA.creativeTab);

        Block[] blocks = {
                ROSE_GOLD_BLOCK,
                VILLAGER_SPAWNER,
                TOMBSTONE,
                INFERNAL_FLAME
        };

        setBlockName(ROSE_GOLD_BLOCK, "rose_gold_block");
        setBlockName(VILLAGER_SPAWNER, "villager_spawner");
        setBlockName(TOMBSTONE, "tombstone");
        setBlockName(INFERNAL_FLAME, "infernal_flame");

        for (Block block : blocks) {
            event.getRegistry().register(block);
            BLOCKS.add(block);
        }

        for (Map.Entry<String, BlockHeadstone> entry : HEADSTONES.entrySet()) {
            BlockHeadstone block = entry.getValue();
            block.setHardness(3.0F).setResistance(6.0F);
            block.setHarvestLevel("pickaxe", 1);
            block.setCreativeTab(MCA.creativeTab);
            setBlockName(block, entry.getKey());
            event.getRegistry().register(block);
            BLOCKS.add(block);
        }
    }

    public static void registerItemBlocks(RegistryEvent.Register<Item> event) {
        IForgeRegistry<Item> registry = event.getRegistry();
        ItemBlock[] items = {
                new ItemBlock(ROSE_GOLD_BLOCK),
                new ItemBlock(VILLAGER_SPAWNER)
        };

        for (ItemBlock item : items) {
            Block block = item.getBlock();
            ResourceLocation registryName = block.getRegistryName();
            registry.register(item.setRegistryName(registryName));
        }

        for (Map.Entry<String, BlockHeadstone> entry : HEADSTONES.entrySet()) {
            ItemBlock item = new ItemBlock(entry.getValue());
            item.setRegistryName(MCA.MODID, entry.getKey());
            item.setCreativeTab(MCA.creativeTab);
            registry.register(item);
        }
    }

    private static void setBlockName(Block block, String blockName) {
        block.setRegistryName(MCA.MODID, blockName);
        block.setTranslationKey(block.getRegistryName().toString());
    }

    @SideOnly(Side.CLIENT)
    public static void registerModelMeshers() {
        ItemModelMesher mesher = Minecraft.getMinecraft().getRenderItem().getItemModelMesher();

        for (Block block : BLOCKS) {
            Item item = Item.getItemFromBlock(block);
            if (item != null) {
                mesher.register(item, 0, new ModelResourceLocation(block.getRegistryName(), "inventory"));
            }
        }
    }
}
