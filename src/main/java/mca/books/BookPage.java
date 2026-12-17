package mca.books;

import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextFormatting;

import java.util.ArrayList;
import java.util.List;

public class BookPage {
    public enum Type {
        TEXT, CENTERED, TITLE, SCRIBBLE, LIST
    }

    public final Type type;
    public String key;
    public boolean literal;
    public String secondKey;
    public ResourceLocation texture;
    public TextFormatting color = TextFormatting.BLACK;
    public final List<String> lines = new ArrayList<>();

    private BookPage(Type type) {
        this.type = type;
    }

    public static BookPage text(String bookName, int index) {
        BookPage page = new BookPage(Type.TEXT);
        page.key = "mca.books." + bookName + "." + index;
        return page;
    }

    public static BookPage textLiteral(String text) {
        BookPage page = new BookPage(Type.TEXT);
        page.key = text;
        page.literal = true;
        return page;
    }

    public static BookPage centered(String bookName, int index) {
        BookPage page = new BookPage(Type.CENTERED);
        page.key = "mca.books." + bookName + "." + index;
        return page;
    }

    public static BookPage centeredLiteral(String text) {
        BookPage page = new BookPage(Type.CENTERED);
        page.key = text;
        page.literal = true;
        return page;
    }

    public static BookPage title(String titleKey, String subtitleKey, TextFormatting color) {
        BookPage page = new BookPage(Type.TITLE);
        page.key = titleKey;
        page.secondKey = subtitleKey;
        page.color = color;
        return page;
    }

    public static BookPage scribble(ResourceLocation texture, String bookName, int index) {
        BookPage page = new BookPage(Type.SCRIBBLE);
        page.texture = texture;
        page.key = bookName == null ? null : "mca.books." + bookName + "." + index;
        return page;
    }

    public static BookPage scribbleEmpty(ResourceLocation texture) {
        BookPage page = new BookPage(Type.SCRIBBLE);
        page.texture = texture;
        return page;
    }

    public static BookPage list(String titleKey, List<String> lines, TextFormatting color) {
        BookPage page = new BookPage(Type.LIST);
        page.key = titleKey;
        page.color = color;
        if (lines != null) {
            page.lines.addAll(lines);
        }
        return page;
    }
}
