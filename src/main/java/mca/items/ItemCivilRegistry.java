package mca.items;

import mca.books.Book;
import mca.books.Books;
import mca.core.MCA;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import javax.annotation.Nullable;
import java.util.List;

public class ItemCivilRegistry extends ItemExtendedBook {
    public ItemCivilRegistry() {
        super(Books.CIVIL_REGISTRY);
    }

    @Override
    public Book createBook(World world, EntityPlayer player) {
        Book dynamic = MCA.proxy.createCivilRegistryBook();
        return dynamic != null ? dynamic : Books.CIVIL_REGISTRY.copy();
    }

    @SideOnly(Side.CLIENT)
    @Override
    protected void addTooltip(ItemStack stack, @Nullable World worldIn, List<String> tooltip, ITooltipFlag flagIn) {
        String text = MCA.getLocalizer().localize("item.civil_registry.tooltip");
        if (!text.equals("item.civil_registry.tooltip")) {
            tooltip.add(TextFormatting.GRAY + text);
        }
    }
}
