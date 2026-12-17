package mca.items;

import mca.core.MCA;
import mca.entity.EntityVillagerMCA;
import mca.entity.data.PlayerSaveData;
import mca.enums.EnumGender;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.world.World;

public class ItemPotionOfMetamorphosis extends ItemTooltipped {
    private final EnumGender gender;

    public ItemPotionOfMetamorphosis(EnumGender gender) {
        this.gender = gender;
        setMaxStackSize(1);
    }

    public EnumGender getGender() {
        return gender;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (!world.isRemote) {
            PlayerSaveData data = PlayerSaveData.get(player);
            data.setGender(gender);
            common(world, player);
            if (!player.capabilities.isCreativeMode) {
                stack.shrink(1);
            }
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    public boolean applyToVillager(EntityPlayer player, EntityVillagerMCA villager, EnumHand hand) {
        if (villager.world.isRemote) {
            return true;
        }
        villager.setGender(gender);
        common(villager.world, villager);
        ItemStack stack = player.getHeldItem(hand);
        if (!player.capabilities.isCreativeMode) {
            stack.shrink(1);
        }
        return true;
    }

    private void common(World world, net.minecraft.entity.Entity entity) {
        world.playSound(null, entity.posX, entity.posY, entity.posZ, SoundEvents.ENTITY_ZOMBIE_VILLAGER_CONVERTED,
                SoundCategory.PLAYERS, 1.0F, 1.0F);
        world.playEvent(2005, entity.getPosition(), 0);
    }
}
