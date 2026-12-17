package mca.items;

import mca.core.MCA;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import javax.annotation.Nullable;
import java.util.List;

/** Item that shows a tooltip from item.&lt;id&gt;.tooltip in the language file. */
public class ItemTooltipped extends Item {
    protected String pathId(ItemStack stack) {
        ResourceLocation name = stack.getItem().getRegistryName();
        return name == null ? "" : name.getPath();
    }

    protected String tooltipText(String key, String... args) {
        String text = MCA.getLocalizer().localize(key, args);
        return text.equals(key) ? null : text;
    }

    @SideOnly(Side.CLIENT)
    @Override
    public void addInformation(ItemStack stack, @Nullable World worldIn, List<String> tooltip, ITooltipFlag flagIn) {
        super.addInformation(stack, worldIn, tooltip, flagIn);
        addTooltip(stack, worldIn, tooltip, flagIn);
    }

    @SideOnly(Side.CLIENT)
    protected void addTooltip(ItemStack stack, @Nullable World worldIn, List<String> tooltip, ITooltipFlag flagIn) {
        String text = tooltipText("item." + pathId(stack) + ".tooltip");
        if (text != null) {
            tooltip.add(TextFormatting.GRAY + text);
        }
    }
}
