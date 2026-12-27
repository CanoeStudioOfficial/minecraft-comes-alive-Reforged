package mca.client.gui;

import mca.adventurer.AdventurerQuestManager;
import mca.client.gui.component.McaModernButton;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;

import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * 冒险者日志：26.2 书册风格双页界面，支持分类标签、分页翻页动画、任务进度卡片与坐标复制。
 */
@SideOnly(Side.CLIENT)
public class GuiAdventurerJournal extends GuiScreen {
    private static final String[] TABS = {"active", "completed", "all"};
    private static final int ENTRIES_PER_PAGE = 3;

    private String tab = "active";
    private int page;
    private long openedAt;
    private long pageTurnAt;
    private int pageTurnDirection;
    private int hoveredEntry = -1;
    private int hoveredCoord = -1;
    private final List<NBTTagCompound> activeEntries = new ArrayList<>();
    private final List<NBTTagCompound> completedEntries = new ArrayList<>();
    private final List<NBTTagCompound> allEntries = new ArrayList<>();
    private int chain;
    private McaModernButton prevButton;
    private McaModernButton nextButton;
    private McaModernButton closeButton;

    // 布局
    private int pageLeft;
    private int pageRight;
    private int pageTop;
    private int pageBottom;
    private int spineX;
    private int rightPageLeft;
    private int rightPageRight;
    private int entryTop;
    private int entryCardHeight;

    public GuiAdventurerJournal() {
        this.openedAt = System.currentTimeMillis();
    }

    private void loadEntries() {
        activeEntries.clear();
        completedEntries.clear();
        allEntries.clear();
        NBTTagList log = mc.player == null ? new NBTTagList() : AdventurerQuestManager.getPlayerLog(mc.player);
        for (int i = log.tagCount() - 1; i >= 0; i--) {
            NBTTagCompound entry = log.getCompoundTagAt(i).copy();
            allEntries.add(entry);
            if ("completed".equals(entry.getString("state"))) {
                completedEntries.add(entry);
            } else {
                activeEntries.add(entry);
            }
        }
        chain = mc.player == null ? 0 : AdventurerQuestManager.getChain(mc.player);
    }

    private List<NBTTagCompound> currentEntries() {
        if ("completed".equals(tab)) {
            return completedEntries;
        }
        if ("all".equals(tab)) {
            return allEntries;
        }
        return activeEntries;
    }

    private int pageCount() {
        return Math.max(1, (currentEntries().size() + ENTRIES_PER_PAGE - 1) / ENTRIES_PER_PAGE);
    }

    private void computeLayout() {
        int pageW = Math.min(390, width - 16);
        int pageH = Math.min(222, height - 16);
        pageLeft = (width - pageW) / 2;
        pageRight = pageLeft + pageW;
        pageTop = (height - pageH) / 2;
        pageBottom = pageTop + pageH;
        spineX = (pageLeft + pageRight) / 2;
        rightPageLeft = spineX + 8;
        rightPageRight = pageRight - 8;
        entryTop = pageTop + 44;
        int footer = pageBottom - 26;
        int available = footer - entryTop;
        entryCardHeight = Math.max(32, (available - 8) / ENTRIES_PER_PAGE - 4);
    }

    @Override
    public void initGui() {
        loadEntries();
        computeLayout();
        buttonList.clear();
        int footerY = pageBottom - 22;
        prevButton = new McaModernButton(1, pageLeft + 12, footerY, 22, 16, "<").accent(McaUi.ACCENT_BLUE).compact(true);
        nextButton = new McaModernButton(2, pageRight - 34, footerY, 22, 16, ">").accent(McaUi.ACCENT_BLUE).compact(true);
        closeButton = new McaModernButton(0, spineX - 30, footerY, 60, 16, I18n.format("gui.done")).accent(McaUi.ACCENT_RED).compact(true);
        buttonList.add(prevButton);
        buttonList.add(nextButton);
        buttonList.add(closeButton);
        updatePageButtons();
    }

    private void updatePageButtons() {
        if (prevButton != null) {
            prevButton.enabled = page > 0;
            nextButton.enabled = page < pageCount() - 1;
        }
    }

    private void setPage(int nextPage, int direction) {
        int clamped = Math.max(0, Math.min(pageCount() - 1, nextPage));
        if (clamped != page) {
            page = clamped;
            pageTurnAt = System.currentTimeMillis();
            pageTurnDirection = direction;
            updatePageButtons();
        }
    }

    private void setTab(String nextTab) {
        if (!tab.equals(nextTab)) {
            tab = nextTab;
            page = 0;
            pageTurnAt = System.currentTimeMillis();
            pageTurnDirection = 1;
            updatePageButtons();
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id == 0) {
            mc.displayGuiScreen(null);
        } else if (button.id == 1) {
            setPage(page - 1, -1);
        } else if (button.id == 2) {
            setPage(page + 1, 1);
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE || keyCode == mc.gameSettings.keyBindInventory.getKeyCode()) {
            mc.displayGuiScreen(null);
            return;
        }
        if (keyCode == Keyboard.KEY_LEFT) {
            setPage(page - 1, -1);
            return;
        }
        if (keyCode == Keyboard.KEY_RIGHT) {
            setPage(page + 1, 1);
            return;
        }
        if (keyCode == Keyboard.KEY_1) {
            setTab("active");
            return;
        }
        if (keyCode == Keyboard.KEY_2) {
            setTab("completed");
            return;
        }
        if (keyCode == Keyboard.KEY_3) {
            setTab("all");
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    private int tabAt(int mouseX, int mouseY) {
        int tabWidth = Math.min(70, (pageRight - pageLeft) / 4);
        int total = TABS.length * tabWidth;
        int startX = width / 2 - total / 2;
        int y = pageTop - 14;
        if (mouseY < y || mouseY > y + 16) {
            return -1;
        }
        for (int i = 0; i < TABS.length; i++) {
            int x = startX + i * tabWidth;
            if (mouseX >= x && mouseX <= x + tabWidth - 2) {
                return i;
            }
        }
        return -1;
    }

    private int coordAt(int mouseX, int mouseY) {
        List<NBTTagCompound> entries = currentEntries();
        int start = page * ENTRIES_PER_PAGE;
        for (int i = 0; i < ENTRIES_PER_PAGE; i++) {
            int index = start + i;
            if (index >= entries.size()) {
                break;
            }
            int cardLeft = rightPageLeft;
            int cardRight = rightPageRight;
            int cardTop = entryTop + i * (entryCardHeight + 4);
            if (mouseX >= cardLeft && mouseX <= cardRight && mouseY >= cardTop + entryCardHeight - 12
                    && mouseY <= cardTop + entryCardHeight - 1) {
                return index;
            }
        }
        return -1;
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        if (mouseButton == 0) {
            int tabIndex = tabAt(mouseX, mouseY);
            if (tabIndex >= 0) {
                setTab(TABS[tabIndex]);
                return;
            }
            int index = coordAt(mouseX, mouseY);
            if (index >= 0) {
                NBTTagCompound entry = currentEntries().get(index);
                int x = entry.getInteger("x");
                int y = entry.getInteger("y");
                int z = entry.getInteger("z");
                if (x != 0 || y != 0 || z != 0) {
                    Toolkit.getDefaultToolkit().getSystemClipboard().setContents(
                            new StringSelection(x + ", " + y + ", " + z), null);
                    if (mc.player != null) {
                        mc.player.sendMessage(new net.minecraft.util.text.TextComponentTranslation(
                                "notify.adventurer.coords_copied", x, y, z));
                    }
                }
            }
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        long now = System.currentTimeMillis();
        float appear = McaUi.easeOutCubic(Math.min(1.0F, (now - openedAt) / 300.0F));
        computeLayout();
        McaUi.gradientRect(0, 0, width, height, 0xEE141C25, 0xEE070B11);
        McaUi.drawVignette(this, 0x99101820);

        int slide = (int) ((1.0F - appear) * 18);
        // 书脊阴影
        McaUi.roundedRect(pageLeft - 2, pageTop + slide + 4, pageRight + 2, pageBottom + slide + 6, 7, 0x77000000);
        McaUi.roundedRect(pageLeft, pageTop + slide, pageRight, pageBottom + slide, 6, 0xFF4E3520);
        // 左右纸页
        int paperLeft = pageLeft + 1;
        int paperRight = pageRight - 1;
        McaUi.gradientRounded(paperLeft, pageTop + 1 + slide, spineX, pageBottom - 1 + slide, 5, 0xFFF4E8CD, 0xFFE7D6B4);
        McaUi.gradientRounded(spineX, pageTop + 1 + slide, paperRight, pageBottom - 1 + slide, 5, 0xFFEFE0C2, 0xFFDFCB9F);
        // 书脊线
        McaUi.gradientRect(spineX - 4, pageTop + 4 + slide, spineX + 4, pageBottom - 4 + slide,
                McaUi.alpha(0xFF4A321C, 0.15F), McaUi.alpha(0xFF4A3218, 0.55F));
        McaUi.roundedRect(spineX - 1, pageTop + 2 + slide, spineX + 1, pageBottom - 2 + slide, 0, 0xFF8A6A42);

        drawTabs(mouseX, mouseY);

        // 左页：概览
        int leftTextX = pageLeft + 14;
        fontRenderer.drawStringWithShadow(I18n.format("gui.adventurer_journal.title"), leftTextX, pageTop + 12 + slide, 0xFF5A3E1B);
        McaUi.divider(leftTextX, spineX - 10, pageTop + 24 + slide, 0xFFB08A54);
        fontRenderer.drawString(I18n.format("gui.adventurer_journal.chain", chain), leftTextX, pageTop + 30 + slide, 0xFF6B4A22);
        float chainProgress = Math.min(1.0F, chain / 10.0F);
        McaUi.roundedRect(leftTextX, pageTop + 42 + slide, spineX - 12, pageTop + 48 + slide, 2, 0xFFD6BF92);
        if (chainProgress > 0.0F) {
            McaUi.progressBar(leftTextX, pageTop + 42 + slide, spineX - 12 - leftTextX, 6, chainProgress, 0xFFB07A34);
        }
        fontRenderer.drawString(I18n.format("gui.adventurer_journal.active", activeEntries.size()),
                leftTextX, pageTop + 56 + slide, 0xFF2E6B2E);
        fontRenderer.drawString(I18n.format("gui.adventurer_journal.completed", completedEntries.size()),
                leftTextX, pageTop + 68 + slide, 0xFF5A3E1B);
        fontRenderer.drawString(I18n.format("gui.adventurer_journal.total", allEntries.size()),
                leftTextX, pageTop + 80 + slide, 0xFF6B4A22);

        // 左页下方：封印装饰与提示
        int sealX = leftTextX + 12;
        int sealY = pageBottom - 52 + slide;
        McaUi.roundedRect(sealX, sealY, sealX + 26, sealY + 26, 13, 0xFF9E3A30);
        McaUi.roundedRect(sealX + 3, sealY + 3, sealX + 23, sealY + 23, 10, 0xFFC25245);
        McaUi.drawScaledCentered(fontRenderer, "\u2694", sealX + 13, sealY + 9, 1.0F, 0xFFF7E6C4);
        List<String> hints = McaUi.wrap(fontRenderer,
                "← / →  " + I18n.format("gui.adventurer_journal.hint.pages") + "\n"
                        + "1 / 2 / 3  " + I18n.format("gui.adventurer_journal.hint.tabs"), spineX - pageLeft - 60);
        int hintY = pageBottom - 44 + slide;
        for (String line : hints) {
            fontRenderer.drawString(line, sealX + 32, hintY, 0xFF8A6A42);
            hintY += 9;
        }

        // 右页：任务卡片
        drawEntries(mouseX, mouseY, slide, now);

        // 翻页动画
        if (now - pageTurnAt < 220 && pageTurnDirection != 0) {
            float t = (now - pageTurnAt) / 220.0F;
            float eased = McaUi.easeOutCubic(t);
            int overlayWidth = (int) ((spineX - leftTextX) * (1.0F - eased));
            int overlayColor = (int) ((1.0F - t) * 180);
            if (pageTurnDirection > 0) {
                McaUi.gradientRect(spineX, pageTop + 2 + slide, spineX + overlayWidth, pageBottom - 2 + slide,
                        (overlayColor << 24) | 0xF4E8CD, (overlayColor << 24) | 0xDFCB9F);
            }
        }
        // 页码
        String pageText = I18n.format("book.pageIndicator", page + 1, pageCount());
        fontRenderer.drawStringWithShadow(pageText, spineX - fontRenderer.getStringWidth(pageText) / 2,
                pageBottom - 18 + slide, 0xFF6B4A22);

        for (GuiButton button : buttonList) {
            button.y = pageBottom - 22 + slide;
        }
        closeButton.y = pageBottom - 22 + slide;
        super.drawScreen(mouseX, mouseY, partialTicks);

        if (hoveredCoord >= 0 && hoveredCoord < currentEntries().size()) {
            NBTTagCompound entry = currentEntries().get(hoveredCoord);
            if (entry.getInteger("x") != 0 || entry.getInteger("y") != 0 || entry.getInteger("z") != 0) {
                McaUi.tooltip(this, fontRenderer, java.util.Arrays.asList(
                        I18n.format("gui.adventurer_journal.click_copy"),
                        entry.getInteger("x") + ", " + entry.getInteger("y") + ", " + entry.getInteger("z")), mouseX, mouseY);
            }
        }
    }

    private void drawTabs(int mouseX, int mouseY) {
        int tabWidth = Math.min(70, (pageRight - pageLeft) / 4);
        int total = TABS.length * tabWidth;
        int startX = width / 2 - total / 2;
        int y = pageTop - 14;
        for (int i = 0; i < TABS.length; i++) {
            boolean active = TABS[i].equals(tab);
            boolean hovered = tabAt(mouseX, mouseY) == i;
            int x = startX + i * tabWidth;
            McaUi.roundedRect(x, y, x + tabWidth - 2, y + 20, 4, active ? 0xFFB89055 : hovered ? 0xFF8C6A3D : 0xFF6A4E2D);
            McaUi.roundedRect(x + 1, y + 1, x + tabWidth - 3, y + 19, 3, active ? 0xFFE7D2A8 : hovered ? 0xFFD7BE8F : 0xFFC9AE7E);
            String label = I18n.format("gui.adventurer_journal.tab." + TABS[i]);
            label = fontRenderer.trimStringToWidth(label, tabWidth - 8);
            fontRenderer.drawString(label, x + (tabWidth - 2 - fontRenderer.getStringWidth(label)) / 2, y + 6,
                    active ? 0xFF4E3520 : 0xFF5E4528);
        }
    }

    private void drawEntries(int mouseX, int mouseY, int slide, long now) {
        List<NBTTagCompound> entries = currentEntries();
        if (entries.isEmpty()) {
            String message = "active".equals(tab) ? I18n.format("gui.adventurer_journal.no_active")
                    : "completed".equals(tab) ? I18n.format("gui.adventurer_journal.no_completed")
                    : I18n.format("gui.adventurer_journal.empty");
            List<String> lines = McaUi.wrap(fontRenderer, message, rightPageRight - rightPageLeft - 20);
            int y = (pageTop + pageBottom) / 2 - lines.size() * 5;
            for (String line : lines) {
                fontRenderer.drawString(line, spineX + (pageRight - spineX - fontRenderer.getStringWidth(line)) / 2, y, 0xFF8A6A42);
                y += 11;
            }
            return;
        }
        hoveredEntry = -1;
        hoveredCoord = coordAt(mouseX, mouseY);
        int start = page * ENTRIES_PER_PAGE;
        for (int local = 0; local < ENTRIES_PER_PAGE; local++) {
            int index = start + local;
            if (index >= entries.size()) {
                break;
            }
            NBTTagCompound entry = entries.get(index);
            int cardLeft = rightPageLeft;
            int cardRight = rightPageRight;
            int cardTop = entryTop + local * (entryCardHeight + 4) + slide;
            int cardBottom = cardTop + entryCardHeight;
            boolean hovered = mouseX >= cardLeft && mouseX <= cardRight && mouseY >= cardTop && mouseY <= cardBottom;
            if (hovered) {
                hoveredEntry = index;
            }
            boolean completed = "completed".equals(entry.getString("state"));
            McaUi.roundedRect(cardLeft, cardTop, cardRight, cardBottom, 4,
                    completed ? 0xFF7E9B6B : hovered ? 0xFFB08A54 : 0xFFC6A772);
            McaUi.roundedRect(cardLeft + 1, cardTop + 1, cardRight - 1, cardBottom - 1, 3,
                    completed ? 0xFFE3ECD5 : hovered ? 0xFFF9F0DC : 0xFFF4E8CD);

            String state = entry.getString("state");
            String type = entry.getString("type");
            String typeName = I18n.format("adventurer.quest.type." + type);
            if (typeName.equals("adventurer.quest.type." + type)) {
                typeName = type;
            }
            fontRenderer.drawStringWithShadow(fontRenderer.trimStringToWidth(typeName, cardRight - cardLeft - 58),
                    cardLeft + 7, cardTop + 5, 0xFF4A321C);
            String stateText = I18n.format("gui.adventurer_journal.state." + state);
            stateText = fontRenderer.trimStringToWidth(stateText, 48);
            fontRenderer.drawString(stateText, cardRight - 6 - fontRenderer.getStringWidth(stateText), cardTop + 5,
                    completed ? 0xFF2E6B2E : 0xFF8A5A1E);

            String structure = entry.getString("structure");
            if (!structure.isEmpty()) {
                fontRenderer.drawString(fontRenderer.trimStringToWidth(structure, cardRight - cardLeft - 14),
                        cardLeft + 7, cardTop + 16, 0xFF7A5A34);
            }
            int progress = entry.getInteger("progress");
            int stages = Math.max(1, entry.getInteger("stages"));
            int barX = cardLeft + 7;
            int barY = cardBottom - 19;
            int barW = Math.max(20, cardRight - cardLeft - 54);
            McaUi.progressBar(barX, barY, barW, 5, progress / (float) stages, completed ? 0xFF5B9A5B : 0xFFC08A3E);
            String progressText = progress + "/" + stages;
            fontRenderer.drawString(progressText, cardRight - 6 - fontRenderer.getStringWidth(progressText), barY - 2, 0xFF7A5A34);

            int x = entry.getInteger("x");
            int y = entry.getInteger("y");
            int z = entry.getInteger("z");
            if (!completed && (x != 0 || y != 0 || z != 0)) {
                String coord = x + ", " + y + ", " + z;
                boolean coordHover = hoveredCoord == index;
                if (coordHover) {
                    McaUi.roundedRect(cardLeft + 5, cardBottom - 13, cardRight - 5, cardBottom - 2, 2, 0x33B08A54);
                }
                fontRenderer.drawString("\u2691 " + coord, cardLeft + 7, cardBottom - 11,
                        coordHover ? 0xFF4A321C : 0xFF8A6A42);
            }
        }
    }
}
