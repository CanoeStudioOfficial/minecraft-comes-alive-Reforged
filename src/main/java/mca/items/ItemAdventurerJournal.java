package mca.items;

import mca.core.MCA;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.world.World;

/**
 * 冒险者任务书：右键打开任务日志 GUI，查看已接取/完成的冒险者任务与任务链进度。
 */
public class ItemAdventurerJournal extends Item {
    public ItemAdventurerJournal() {
        setMaxStackSize(1);
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (world.isRemote) {
            MCA.proxy.openAdventurerJournal();
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }
}
