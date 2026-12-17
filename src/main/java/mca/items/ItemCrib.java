package mca.items;

import mca.entity.CribWoodType;
import mca.entity.EntityCribMCA;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

public class ItemCrib extends Item {
    private final CribWoodType wood;
    private final int color;

    public ItemCrib(CribWoodType wood, int color) {
        this.wood = wood;
        this.color = color;
        setMaxStackSize(1);
    }

    public CribWoodType getWood() {
        return wood;
    }

    public int getColor() {
        return color;
    }

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand,
                                      EnumFacing facing, float hitX, float hitY, float hitZ) {
        if (facing == EnumFacing.DOWN) {
            return EnumActionResult.FAIL;
        }

        BlockPos target = pos.offset(facing);
        AxisAlignedBB box = new AxisAlignedBB(
                target.getX() + 0.1D, target.getY(), target.getZ() + 0.1D,
                target.getX() + 0.9D, target.getY() + 1.0D, target.getZ() + 0.9D);
        if (!world.getCollisionBoxes(player, box).isEmpty() || !world.checkNoEntityCollision(box)) {
            return EnumActionResult.FAIL;
        }

        if (!world.isRemote) {
            ItemStack stack = player.getHeldItem(hand);
            EntityCribMCA crib = new EntityCribMCA(world);
            crib.setWood(wood);
            crib.setColor(color);
            float yaw = (float) (MathHelper.floor((player.rotationYaw + 22.5F) / 45.0F) * 45.0F);
            crib.setLocationAndAngles(target.getX() + 0.5D, target.getY(), target.getZ() + 0.5D, yaw, 0.0F);
            if (!world.spawnEntity(crib)) {
                return EnumActionResult.FAIL;
            }
            world.playSound(null, crib.posX, crib.posY, crib.posZ, SoundEvents.ENTITY_ARMORSTAND_PLACE,
                    SoundCategory.BLOCKS, 0.75F, 0.8F);
            if (!player.capabilities.isCreativeMode) {
                stack.shrink(1);
            }
        }
        return EnumActionResult.SUCCESS;
    }
}
