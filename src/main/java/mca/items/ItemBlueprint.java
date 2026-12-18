package mca.items;

import mca.core.Constants;
import mca.core.MCA;
import mca.structure.McaBlueprintPlacer;
import mca.structure.McaStructure;
import mca.structure.McaStructureRegistry;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;

/**
 * 蓝图物品：右键打开结构目录选择结构；选择后右键方块可按玩家朝向旋转放置，
 * 潜行时镜像，并把撤销快照写入玩家数据供 /mca admin undo 使用。
 */
public class ItemBlueprint extends Item {
    public static final String TAG_STRUCTURE = "mca:blueprintId";

    public ItemBlueprint() {
        setMaxStackSize(1);
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (world.isRemote && !stack.hasTagCompound()) {
            player.openGui(MCA.getInstance(), Constants.GUI_ID_BLUEPRINT, world, 0, 0, 0);
        } else if (world.isRemote && stack.getTagCompound() != null && !stack.getTagCompound().hasKey(TAG_STRUCTURE)) {
            player.openGui(MCA.getInstance(), Constants.GUI_ID_BLUEPRINT, world, 0, 0, 0);
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand,
                                      EnumFacing facing, float hitX, float hitY, float hitZ) {
        ItemStack stack = player.getHeldItem(hand);
        NBTTagCompound tag = stack.getTagCompound();
        String structureId = tag == null ? null : tag.getString(TAG_STRUCTURE);
        if (structureId == null || structureId.isEmpty()) {
            return EnumActionResult.PASS;
        }
        if (world.isRemote) {
            return EnumActionResult.SUCCESS;
        }
        McaStructure structure = McaStructureRegistry.get(structureId);
        if (structure == null) {
            player.sendMessage(new TextComponentString("Unknown structure: " + structureId));
            return EnumActionResult.FAIL;
        }
        BlockPos anchor = pos.offset(facing);
        EnumFacing horizontal = player.getHorizontalFacing();
        McaBlueprintPlacer.Rotation rotation = horizontal == EnumFacing.EAST ? McaBlueprintPlacer.Rotation.CLOCKWISE
                : horizontal == EnumFacing.SOUTH ? McaBlueprintPlacer.Rotation.UPSIDE_DOWN
                : horizontal == EnumFacing.WEST ? McaBlueprintPlacer.Rotation.COUNTERCLOCKWISE
                : McaBlueprintPlacer.Rotation.NONE;
        boolean mirror = player.isSneaking();
        McaBlueprintPlacer.PlaceResult result = McaBlueprintPlacer.place(world, structure, anchor, rotation, mirror, true);
        NBTTagCompound persisted = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        persisted.setTag("mca:lastBlueprintUndo", McaBlueprintPlacer.writeUndo(result));
        player.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
        player.sendMessage(new TextComponentString(Constants.Color.GREEN + "Placed blueprint '" + structure.getId()
                + "' (" + result.getPlaced() + " blocks, rotation=" + rotation + ", mirror=" + mirror
                + "). Use /mca admin undo to revert."));
        return EnumActionResult.SUCCESS;
    }
}
