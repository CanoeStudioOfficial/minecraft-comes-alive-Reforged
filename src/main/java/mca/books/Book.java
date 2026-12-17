package mca.books;

import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextFormatting;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

public class Book {
    private final String bookName;
    private String titleKey;
    private final String authorKey;
    private final List<BookPage> pages = new LinkedList<>();
    private ResourceLocation background = new ResourceLocation("textures/gui/book.png");
    private TextFormatting textFormatting = TextFormatting.BLACK;
    private boolean textShadow;
    private boolean pageTurnSound = true;
    private boolean showPageCount = true;

    public Book(String bookName) {
        this(bookName, "item.book_" + bookName + ".name", "mca.books." + bookName + ".author");
    }

    public Book(String bookName, String titleKey, String authorKey) {
        this.bookName = bookName;
        this.titleKey = titleKey;
        this.authorKey = authorKey;
    }

    public Book setBackground(ResourceLocation background) {
        this.background = background;
        return this;
    }

    public Book setTextFormatting(TextFormatting format) {
        this.textFormatting = format;
        return this;
    }

    public Book setTextShadow(boolean shadow) {
        this.textShadow = shadow;
        return this;
    }

    public Book setPageTurnSound(boolean sound) {
        this.pageTurnSound = sound;
        return this;
    }

    public Book setShowPageCount(boolean show) {
        this.showPageCount = show;
        return this;
    }

    public Book addPage(BookPage page) {
        pages.add(page);
        return this;
    }

    public Book addSimplePages(int count) {
        return addSimplePages(count, 0);
    }

    public Book addSimplePages(int count, int start) {
        for (int i = 0; i < count; i++) {
            addPage(BookPage.text(getBookName(), start + i));
        }
        return this;
    }

    public String getBookName() {
        return bookName;
    }

    public String getTitleKey() {
        return titleKey;
    }

    public Book setTitleKey(String titleKey) {
        this.titleKey = titleKey;
        return this;
    }

    public String getAuthorKey() {
        return authorKey;
    }

    public List<BookPage> getPages() {
        return pages;
    }

    public int getPageCount() {
        return pages.size();
    }

    public BookPage getPage(int index) {
        return index >= 0 && index < pages.size() ? pages.get(index) : null;
    }

    public ResourceLocation getBackground() {
        return background;
    }

    public TextFormatting getTextFormatting() {
        return textFormatting;
    }

    public boolean hasTextShadow() {
        return textShadow;
    }

    public boolean hasPageTurnSound() {
        return pageTurnSound;
    }

    public boolean showPageCount() {
        return showPageCount && pages.size() > 1;
    }

    public Book copy() {
        Book copy = new Book(bookName, titleKey, authorKey)
                .setBackground(background).setTextFormatting(textFormatting)
                .setTextShadow(textShadow).setPageTurnSound(pageTurnSound).setShowPageCount(showPageCount);
        for (BookPage page : pages) {
            copy.pages.add(page);
        }
        return copy;
    }
}
