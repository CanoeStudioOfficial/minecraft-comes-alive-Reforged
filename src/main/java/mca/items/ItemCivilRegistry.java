package mca.items;

import mca.books.Book;
import mca.books.BookPage;
import mca.books.Books;
import mca.core.MCA;
import mca.entity.EntityVillagerMCA;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

public class ItemCivilRegistry extends ItemExtendedBook {
    public ItemCivilRegistry() {
        super(Books.CIVIL_REGISTRY);
    }

    @Override
    public Book createBook(World world, EntityPlayer player) {
        Book book = Books.CIVIL_REGISTRY.copy();
        List<String> entries = new ArrayList<>();
        for (Entity entity : world.loadedEntityList) {
            if (entity instanceof EntityVillagerMCA) {
                EntityVillagerMCA villager = (EntityVillagerMCA) entity;
                String name = villager.get(EntityVillagerMCA.VILLAGER_NAME);
                if (name == null || name.isEmpty()) {
                    name = "???";
                }
                String state = villager.isChild() ? MCA.getLocalizer().localize("civil_registry.child")
                        : MCA.getLocalizer().localize("civil_registry.adult");
                entries.add(name + " - " + state);
            }
        }
        if (entries.isEmpty()) {
            book.addPage(BookPage.list("civil_registry.title",
                    java.util.Collections.singletonList(MCA.getLocalizer().localize("civil_registry.empty")), TextFormatting.BLACK));
        } else {
            List<String> pageLines = new ArrayList<>();
            for (String entry : entries) {
                pageLines.add(entry);
                if (pageLines.size() == 14) {
                    book.addPage(BookPage.list("civil_registry.title", new ArrayList<>(pageLines), TextFormatting.BLACK));
                    pageLines.clear();
                }
            }
            if (!pageLines.isEmpty()) {
                book.addPage(BookPage.list("civil_registry.title", pageLines, TextFormatting.BLACK));
            }
        }
        return book;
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
