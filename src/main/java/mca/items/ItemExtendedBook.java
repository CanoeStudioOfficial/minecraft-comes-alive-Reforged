package mca.items;

import mca.books.Book;
import mca.books.Books;
import mca.core.MCA;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import vazkii.patchouli.api.PatchouliAPI;

import javax.annotation.Nullable;
import java.util.List;

public class ItemExtendedBook extends Item {
    private final Book book;

    public ItemExtendedBook(Book book) {
        this.book = book;
        setMaxStackSize(1);
    }

    public Book getTemplateBook() {
        return book;
    }

    public Book createBook(World world, EntityPlayer player) {
        Book copy = book.copy();
        ItemStack stack = player.getHeldItemMainhand();
        if (stack.getItem() != this) {
            stack = player.getHeldItemOffhand();
        }
        if (stack.getTagCompound() != null && stack.getTagCompound().hasKey("pages", 9)) {
            net.minecraft.nbt.NBTTagList pages = stack.getTagCompound().getTagList("pages", 8);
            for (int i = 0; i < pages.tagCount(); i++) {
                String page = pages.getStringTagAt(i);
                if (!page.isEmpty()) {
                    copy.addPage(mca.books.BookPage.textLiteral(page));
                }
            }
        }
        return copy;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (Books.isPatchouliNative(book.getBookName())) {
            if (!world.isRemote) {
                if (stack.getItem() == mca.core.minecraft.ItemsMCA.BOOK_CULT_ANCIENT) {
                    mca.advancement.MCACriterionTriggers.triggerGenericEvent(player, "ancient_cultists");
                }
                if (player instanceof EntityPlayerMP) {
                    PatchouliAPI.instance.openBookGUI((EntityPlayerMP) player,
                            new ResourceLocation(MCA.MODID, book.getBookName()));
                }
            }
            return new ActionResult<>(EnumActionResult.SUCCESS, stack);
        }
        if (world.isRemote) {
            Book open = createBook(world, player);
            MCA.proxy.openBookGui(open, stack);
        } else if (stack.getItem() == mca.core.minecraft.ItemsMCA.BOOK_CULT_ANCIENT) {
            mca.advancement.MCACriterionTriggers.triggerGenericEvent(player, "ancient_cultists");
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World worldIn, List<String> tooltip, ITooltipFlag flagIn) {
        super.addInformation(stack, worldIn, tooltip, flagIn);
        addTooltip(stack, worldIn, tooltip, flagIn);
    }

    @SideOnly(Side.CLIENT)
    protected void addTooltip(ItemStack stack, @Nullable World worldIn, List<String> tooltip, ITooltipFlag flagIn) {
        String authorKey = book.getAuthorKey();
        if (authorKey != null && !authorKey.isEmpty()) {
            String author = MCA.getLocalizer().localize(authorKey);
            if (!author.equals(authorKey)) {
                tooltip.add(TextFormatting.GRAY + author);
            }
        }
    }
}
