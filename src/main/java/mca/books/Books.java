package mca.books;

import net.minecraft.util.ResourceLocation;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public final class Books {
    /**
     * 这些书使用 Patchouli 原生数据驱动书本（assets/mca/patchouli_books/<id>）。
     * 对应的物品仍保留原注册名与模型，右键时委托 Patchouli 打开。
     */
    private static final Set<String> PATCHOULI_NATIVE = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "death",
            "romance",
            "family",
            "rose_gold",
            "infection",
            "blueprint",
            "supporters",
            "cult_0",
            "cult_1",
            "cult_2",
            "cult_ancient"
    )));

    public static final Book DEATH = new Book("death");
    public static final Book ROMANCE = new Book("romance");
    public static final Book FAMILY = new Book("family");
    public static final Book ROSE_GOLD = new Book("rose_gold");
    public static final Book INFECTION = new Book("infection");
    public static final Book BLUEPRINT = new Book("blueprint");
    public static final Book SUPPORTERS = new Book("supporters");
    public static final Book CULT_0 = new Book("cult_0");
    public static final Book CULT_1 = new Book("cult_1");
    public static final Book CULT_2 = new Book("cult_2");
    public static final Book CULT_ANCIENT = new Book("cult_ancient");

    public static final Book CIVIL_REGISTRY = new Book("civil_registry", "item.civil_registry.name", null)
            .setBackground(new ResourceLocation("mca", "textures/gui/books/supporters.png"))
            .setShowPageCount(false);

    public static final Book LETTER = new Book("letter", "item.letter.name", null)
            .setBackground(new ResourceLocation("mca", "textures/gui/books/paper.png"));

    private Books() {
    }

    public static boolean isPatchouliNative(String bookName) {
        return bookName != null && PATCHOULI_NATIVE.contains(bookName);
    }
}
