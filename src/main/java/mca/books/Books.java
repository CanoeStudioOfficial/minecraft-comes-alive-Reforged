package mca.books;

import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextFormatting;

import java.util.Collections;

public final class Books {
    public static final Book DEATH = new Book("death")
            .setTitleKey("item.book_death.name")
            .setBackground(new ResourceLocation("mca", "textures/gui/books/death.png"))
            .setTextFormatting(TextFormatting.WHITE)
            .setTextShadow(true)
            .addPage(BookPage.title("item.book_death.name", "mca.books.death.author", TextFormatting.GRAY))
            .addSimplePages(3, 0)
            .addPage(BookPage.scribble(new ResourceLocation("mca", "textures/gui/scribbles/test.png"), "death", 3))
            .addSimplePages(9, 4);

    public static final Book ROMANCE = new Book("romance")
            .setTitleKey("item.book_romance.name")
            .setBackground(new ResourceLocation("mca", "textures/gui/books/romance.png"))
            .addPage(BookPage.title("item.book_romance.name", "mca.books.romance.author", TextFormatting.BLACK))
            .addSimplePages(10);

    public static final Book FAMILY = new Book("family")
            .setTitleKey("item.book_family.name")
            .setBackground(new ResourceLocation("mca", "textures/gui/books/family.png"))
            .addPage(BookPage.title("item.book_family.name", "mca.books.family.author", TextFormatting.BLACK))
            .addSimplePages(6);

    public static final Book ROSE_GOLD = new Book("rose_gold")
            .setTitleKey("item.book_rose_gold.name")
            .setBackground(new ResourceLocation("mca", "textures/gui/books/rose_gold.png"))
            .addPage(BookPage.title("item.book_rose_gold.name", "mca.books.rose_gold.author", TextFormatting.BLACK))
            .addSimplePages(4);

    public static final Book INFECTION = new Book("infection")
            .setTitleKey("item.book_infection.name")
            .setBackground(new ResourceLocation("mca", "textures/gui/books/infection.png"))
            .addPage(BookPage.title("item.book_infection.name", "mca.books.infection.author", TextFormatting.BLACK))
            .addSimplePages(6);

    public static final Book BLUEPRINT = new Book("blueprint")
            .setTitleKey("item.book_blueprint.name")
            .setBackground(new ResourceLocation("mca", "textures/gui/books/blueprint.png"))
            .setTextFormatting(TextFormatting.WHITE)
            .setTextShadow(true)
            .addPage(BookPage.title("item.book_blueprint.name", "mca.books.blueprint.author", TextFormatting.WHITE))
            .addSimplePages(6);

    public static final Book SUPPORTERS = new Book("supporters")
            .setTitleKey("item.book_supporters.name")
            .setBackground(new ResourceLocation("mca", "textures/gui/books/supporters.png"))
            .addPage(BookPage.title("item.book_supporters.name", "mca.books.supporters.author", TextFormatting.BLACK))
            .addPage(BookPage.list("mca.books.supporters.contributors", Collections.emptyList(), TextFormatting.DARK_GREEN))
            .addPage(BookPage.list("mca.books.supporters.wiki", Collections.emptyList(), TextFormatting.GOLD))
            .addPage(BookPage.list("mca.books.supporters.patrons", Collections.emptyList(), TextFormatting.RED))
            .addPage(BookPage.list("mca.books.supporters.translators", Collections.emptyList(), TextFormatting.DARK_BLUE))
            .addPage(BookPage.list("mca.books.supporters.old", Collections.emptyList(), TextFormatting.BLACK))
            .addPage(BookPage.title("mca.books.supporters.thanks", "", TextFormatting.BLACK));

    public static final Book CULT_0 = cultBook("cult_0");
    public static final Book CULT_1 = cultBook("cult_1");
    public static final Book CULT_2 = cultBook("cult_2");

    public static final Book CULT_ANCIENT = new Book("cult_ancient")
            .setTitleKey("item.book_cult_ancient.name")
            .setBackground(new ResourceLocation("mca", "textures/gui/books/cult.png"))
            .setTextFormatting(TextFormatting.DARK_RED)
            .addPage(BookPage.title("item.book_cult_ancient.name", "mca.books.cult_ancient.author", TextFormatting.DARK_RED))
            .addPage(BookPage.centeredLiteral(
                    "We are the universe. We are everything you think isn't you. You are looking at us now, through your skin and your eyes. And why does the universe touch your skin, and throw light on you? To see you, player. To know you. And to be known. I shall tell you a story."));

    public static final Book CIVIL_REGISTRY = new Book("civil_registry", "item.civil_registry.name", null)
            .setBackground(new ResourceLocation("mca", "textures/gui/books/supporters.png"))
            .setShowPageCount(false);

    public static final Book LETTER = new Book("letter", "item.letter.name", null)
            .setBackground(new ResourceLocation("mca", "textures/gui/books/paper.png"));

    private Books() {
    }

    private static Book cultBook(String name) {
        return new Book(name)
                .setTitleKey("item.book_" + name + ".name")
                .setBackground(new ResourceLocation("mca", "textures/gui/books/cult.png"))
                .setTextFormatting(TextFormatting.DARK_RED)
                .addPage(BookPage.title("item.book_" + name + ".name", "mca.books." + name + ".author", TextFormatting.DARK_RED))
                .addPage(BookPage.centered(name, 0))
                .addPage(BookPage.centered(name, 1))
                .addPage(BookPage.centered(name, 2))
                .addPage(BookPage.centered(name, 3))
                .addPage(BookPage.scribbleEmpty(new ResourceLocation("mca", "textures/gui/scribbles/goat.png")));
    }
}
