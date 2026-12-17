package mca.items;

import mca.entity.EntityVillagerMCA;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

public class ItemSirbenBaby extends ItemBaby {
    public ItemSirbenBaby(boolean isMale) {
        super(isMale);
    }

    @Override
    protected void configureChild(EntityVillagerMCA child) {
        child.set(EntityVillagerMCA.SIRBEN, true);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean hasEffect(ItemStack stack) {
        return true;
    }
}
