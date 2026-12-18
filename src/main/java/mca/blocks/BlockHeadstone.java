package mca.blocks;

import mca.core.MCA;
import mca.core.minecraft.BlocksMCA;
import mca.core.minecraft.ItemsMCA;
import mca.items.ItemScythe;
import mca.tile.TileTombstone;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.Random;

public class BlockHeadstone extends BlockContainer {
    public static final PropertyEnum<EnumFacing> FACING = PropertyEnum.create("facing", EnumFacing.class, EnumFacing.Plane.HORIZONTAL);

    private final AxisAlignedBB northShape;
    private final boolean requiresSolid;
    private final float textY;
    private final float textZ;
    private final int lineWidth;
    private final int maxTextHeight;

    public BlockHeadstone(AxisAlignedBB northShape, boolean requiresSolid, float textY, float textZ,
                          int lineWidth, int maxTextHeight) {
        super(Material.ROCK);
        this.northShape = northShape;
        this.requiresSolid = requiresSolid;
        this.textY = textY;
        this.textZ = textZ;
        this.lineWidth = lineWidth;
        this.maxTextHeight = maxTextHeight;
        setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH));
    }

    public float getTextY() {
        return textY;
    }

    public float getTextZ() {
        return textZ;
    }

    public int getLineWidth() {
        return lineWidth;
    }

    public int getMaxTextHeight() {
        return maxTextHeight;
    }

    @Override
    public IBlockState getStateForPlacement(World worldIn, BlockPos pos, EnumFacing facing, float hitX, float hitY, float hitZ,
                                            int meta, EntityLivingBase placer, EnumHand hand) {
        return getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite());
    }

    private static AxisAlignedBB rotate(AxisAlignedBB box, EnumFacing facing) {
        switch (facing) {
            case SOUTH:
                return new AxisAlignedBB(1.0D - box.maxX, box.minY, 1.0D - box.maxZ, 1.0D - box.minX, box.maxY, 1.0D - box.minZ);
            case EAST:
                return new AxisAlignedBB(box.minZ, box.minY, 1.0D - box.maxX, box.maxZ, box.maxY, 1.0D - box.minX);
            case WEST:
                return new AxisAlignedBB(1.0D - box.maxZ, box.minY, box.minX, 1.0D - box.minZ, box.maxY, box.maxX);
            case NORTH:
            default:
                return box;
        }
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return rotate(northShape, state.getValue(FACING));
    }

    @Override
    public AxisAlignedBB getCollisionBoundingBox(IBlockState blockState, IBlockAccess worldIn, BlockPos pos) {
        return rotate(northShape, blockState.getValue(FACING));
    }

    @Override
    public boolean isFullCube(IBlockState state) {
        return false;
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return false;
    }

    @Override
    public EnumBlockRenderType getRenderType(IBlockState state) {
        return EnumBlockRenderType.MODEL;
    }

    @Override
    public TileEntity createNewTileEntity(World worldIn, int meta) {
        return new TileTombstone();
    }

    @Override
    public boolean canPlaceBlockAt(World worldIn, BlockPos pos) {
        if (!super.canPlaceBlockAt(worldIn, pos)) {
            return false;
        }
        return !requiresSolid || worldIn.getBlockState(pos.down()).isTopSolid();
    }

    @Override
    public boolean canPlaceBlockOnSide(World worldIn, BlockPos pos, EnumFacing side) {
        return canPlaceBlockAt(worldIn, pos);
    }

    @Override
    public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, net.minecraft.block.Block blockIn, BlockPos fromPos) {
        if (requiresSolid && !worldIn.getBlockState(pos.down()).isTopSolid()) {
            TileEntity tile = worldIn.getTileEntity(pos);
            TileTombstone.dropTombstone(worldIn, pos, tile instanceof TileTombstone ? (TileTombstone) tile : null,
                    new ItemStack(Item.getItemFromBlock(this)));
            worldIn.setBlockToAir(pos);
        }
    }

    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return Item.getItemFromBlock(this);
    }

    @Override
    public ItemStack getItem(World worldIn, BlockPos pos, IBlockState state) {
        return new ItemStack(this);
    }

    @Override
    public void onBlockPlacedBy(World worldIn, BlockPos pos, IBlockState state, EntityLivingBase placer, ItemStack stack) {
        super.onBlockPlacedBy(worldIn, pos, state, placer, stack);
        TileEntity tile = worldIn.getTileEntity(pos);
        if (tile instanceof TileTombstone) {
            ((TileTombstone) tile).readFromItemStack(stack);
        }
    }

    @Override
    public void harvestBlock(World worldIn, EntityPlayer player, BlockPos pos, IBlockState state,
                             @Nullable TileEntity te, ItemStack stack) {
        if (!worldIn.isRemote) {
            TileTombstone tombstone = te instanceof TileTombstone ? (TileTombstone) te : null;
            int silkTouch = net.minecraft.enchantment.EnchantmentHelper.getEnchantmentLevel(
                    net.minecraft.init.Enchantments.SILK_TOUCH, stack);
            if (silkTouch > 0) {
                TileTombstone.dropTombstone(worldIn, pos, tombstone, new ItemStack(Item.getItemFromBlock(this)));
            } else {
                // 对齐高版本战利品表：无精准采集时掉落对应材料并有概率额外掉落骨头/骷髅。
                String id = getRegistryName() == null ? "" : getRegistryName().toString();
                ItemStack material;
                if (id.startsWith("mca:wooden_")) {
                    material = new ItemStack(net.minecraft.init.Blocks.PLANKS, 4, 0);
                } else if (id.startsWith("mca:golden_")) {
                    material = new ItemStack(Items.GOLD_NUGGET, 1);
                } else if (id.startsWith("mca:deepslate_")) {
                    material = new ItemStack(net.minecraft.init.Blocks.COBBLESTONE, 4);
                } else if (id.contains("gravelling") || id.contains("wall")) {
                    material = new ItemStack(net.minecraft.init.Blocks.COBBLESTONE, 3);
                } else {
                    material = new ItemStack(net.minecraft.init.Blocks.COBBLESTONE, 4);
                }
                spawnAsEntity(worldIn, pos, material);
                int fortune = net.minecraft.enchantment.EnchantmentHelper.getEnchantmentLevel(
                        net.minecraft.init.Enchantments.FORTUNE, stack);
                float chance = fortune >= 4 ? 1.0F
                        : new float[]{0.2F, 0.4F, 0.5F, 0.7F}[Math.max(0, fortune)];
                if (worldIn.rand.nextFloat() < chance) {
                    spawnAsEntity(worldIn, pos, new ItemStack(Items.SKULL, 3 + worldIn.rand.nextInt(6), 0));
                }
            }
        }
        worldIn.setBlockState(pos, net.minecraft.init.Blocks.AIR.getDefaultState(), 3);
    }

    @Override
    public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
                                    EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
        TileEntity tile = worldIn.getTileEntity(pos);
        if (tile instanceof TileTombstone) {
            return handleUse(worldIn, pos, (TileTombstone) tile, playerIn, hand);
        }
        return false;
    }

    /** Shared interaction for headstones and the legacy tombstone block. */
    public static boolean handleUse(World worldIn, BlockPos pos, TileTombstone grave, EntityPlayer playerIn, EnumHand hand) {
        ItemStack held = playerIn.getHeldItem(hand);

        if (held.getItem() == Items.BONE && TileTombstone.hasRemainsTag(held)) {
            if (!worldIn.isRemote && !grave.hasEntity() && !grave.isResurrecting()) {
                grave.buryFromRemains(held);
                if (!playerIn.capabilities.isCreativeMode) {
                    held.shrink(1);
                }
            }
            return true;
        }

        if (held.getItem() instanceof ItemScythe) {
            if (!grave.hasEntity()) {
                return false;
            }
            if (!worldIn.isRemote && !grave.isResurrecting() && ItemScythe.hasSoul(held)) {
                grave.startResurrecting(false);
                ItemScythe.setSoul(held, false);
                mca.advancement.MCACriterionTriggers.triggerGenericEvent(playerIn, "scytheRevive");
            }
            return true;
        }

        if (held.getItem() == ItemsMCA.STAFF_OF_LIFE) {
            if (!grave.hasEntity()) {
                return false;
            }
            if (!worldIn.isRemote && !grave.isResurrecting()) {
                if (!MCA.getConfig().enableRevivals) {
                    playerIn.sendMessage(new TextComponentTranslation("notify.revival.disabled"));
                    return true;
                }
                grave.startResurrecting(true);
                mca.advancement.MCACriterionTriggers.triggerGenericEvent(playerIn, "staffOfLife");
                if (!playerIn.capabilities.isCreativeMode) {
                    held.damageItem(1, playerIn);
                }
            }
            return true;
        }

        if (worldIn.isRemote) {
            MCA.proxy.openTombstoneEditor(pos, grave.getEditableText());
        }
        return true;
    }

    @Override
    public void randomDisplayTick(IBlockState stateIn, World worldIn, BlockPos pos, Random rand) {
        TileEntity tile = worldIn.getTileEntity(pos);
        if (tile instanceof TileTombstone && ((TileTombstone) tile).isResurrecting()) {
            for (int i = 0; i < rand.nextInt(4) + 1; i++) {
                worldIn.spawnParticle(rand.nextBoolean() ? EnumParticleTypes.SMOKE_LARGE : EnumParticleTypes.SMOKE_NORMAL,
                        pos.getX() + rand.nextFloat(), pos.getY() + rand.nextFloat(), pos.getZ() + rand.nextFloat(),
                        (rand.nextFloat() - 0.5F) / 10.0F, 0.0D, (rand.nextFloat() - 0.5F) / 10.0F);
            }
        }
    }

    @Override
    public boolean canProvidePower(IBlockState state) {
        return true;
    }

    @Override
    public int getWeakPower(IBlockState blockState, IBlockAccess blockAccess, BlockPos pos, EnumFacing side) {
        TileEntity tile = blockAccess.getTileEntity(pos);
        return tile instanceof TileTombstone && ((TileTombstone) tile).hasEntity() ? 15 : 0;
    }

    @Override
    public int getStrongPower(IBlockState blockState, IBlockAccess blockAccess, BlockPos pos, EnumFacing side) {
        return side == blockState.getValue(FACING) ? getWeakPower(blockState, blockAccess, pos, side) : 0;
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation rot) {
        return state.withProperty(FACING, rot.rotate(state.getValue(FACING)));
    }

    @Override
    public IBlockState withMirror(IBlockState state, Mirror mirrorIn) {
        return state.withProperty(FACING, mirrorIn.mirror(state.getValue(FACING)));
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        EnumFacing[] horizontals = {EnumFacing.NORTH, EnumFacing.EAST, EnumFacing.SOUTH, EnumFacing.WEST};
        return getDefaultState().withProperty(FACING, horizontals[meta & 3]);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        EnumFacing[] horizontals = {EnumFacing.NORTH, EnumFacing.EAST, EnumFacing.SOUTH, EnumFacing.WEST};
        EnumFacing facing = state.getValue(FACING);
        for (int i = 0; i < horizontals.length; i++) {
            if (horizontals[i] == facing) {
                return i;
            }
        }
        return 0;
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, new IProperty[] {FACING});
    }
}
