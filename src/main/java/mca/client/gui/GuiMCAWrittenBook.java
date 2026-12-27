package mca.client.gui;

import mca.books.Book;
import mca.books.BookPage;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextFormatting;
import org.lwjgl.input.Keyboard;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class GuiMCAWrittenBook extends GuiScreen {
    private final Book book;
    private final ItemStack stack;
    private int pageIndex;
    private mca.client.gui.component.McaModernButton nextButton;
    private mca.client.gui.component.McaModernButton prevButton;
    private int left;
    private int top = 2;
    private long openedAt = System.currentTimeMillis();
    private long pageTurnAt;

    public GuiMCAWrittenBook(Book book, ItemStack stack) {
        this.book = book;
        this.stack = stack;
    }

    @Override
    public void initGui() {
        openedAt = System.currentTimeMillis();
        left = (width - 192) / 2;
        buttonList.clear();
        prevButton = new mca.client.gui.component.McaModernButton(1, left + 43, top + 157, 20, 20, "<").accent(McaUi.ACCENT_BLUE).compact(true);
        buttonList.add(prevButton);
        nextButton = new mca.client.gui.component.McaModernButton(2, left + 116, top + 157, 20, 20, ">").accent(McaUi.ACCENT_BLUE).compact(true);
        buttonList.add(nextButton);
        buttonList.add(new mca.client.gui.component.McaModernButton(0, width / 2 - 70, Math.min(height - 24, 214), 140, 20, I18n.format("gui.done")).accent(McaUi.ACCENT_GREEN));
        updateButtons();
    }

    private void updateButtons() {
        if (prevButton != null) {
            prevButton.visible = pageIndex > 0;
        }
        if (nextButton != null) {
            nextButton.visible = pageIndex < book.getPageCount() - 1;
        }
    }

    public void refreshBook() {
        int maxPage = Math.max(0, book.getPageCount() - 1);
        if (pageIndex > maxPage) {
            pageIndex = maxPage;
        }
        updateButtons();
    }

    public void receiveCivilRegistryResponse(mca.core.forge.NetMCA.CivilRegistryResponse response) {
        if (book instanceof CivilRegistryBook) {
            ((CivilRegistryBook) book).receive(response);
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id == 0) {
            mc.displayGuiScreen(null);
        } else if (button.id == 1 && pageIndex > 0) {
            pageIndex--;
            pageTurnAt = System.currentTimeMillis();
            updateButtons();
        } else if (button.id == 2 && pageIndex < book.getPageCount() - 1) {
            pageIndex++;
            pageTurnAt = System.currentTimeMillis();
            updateButtons();
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(null);
        } else if (keyCode == Keyboard.KEY_LEFT && pageIndex > 0) {
            pageIndex--;
            pageTurnAt = System.currentTimeMillis();
            updateButtons();
        } else if (keyCode == Keyboard.KEY_RIGHT && pageIndex < book.getPageCount() - 1) {
            pageIndex++;
            pageTurnAt = System.currentTimeMillis();
            updateButtons();
        } else {
            super.keyTyped(typedChar, keyCode);
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        long now = System.currentTimeMillis();
        float appear = McaUi.easeOutCubic(Math.min(1.0F, (now - openedAt) / 260.0F));
        McaUi.gradientRect(0, 0, width, height, McaUi.alpha(0xEE141C25, appear), McaUi.alpha(0xEE070B11, appear));
        McaUi.drawVignette(this, 0x99101820);
        GlStateManager.pushMatrix();
        float scale = 0.94F + 0.06F * appear;
        GlStateManager.translate(width / 2.0F, height / 2.0F, 0.0F);
        GlStateManager.scale(scale, scale, 1.0F);
        GlStateManager.translate(-width / 2.0F, -height / 2.0F, 0.0F);
        GlStateManager.color(1.0F, 1.0F, 1.0F, appear);
        mc.getTextureManager().bindTexture(book.getBackground());
        drawTexturedModalRect(left, top, 0, 0, 192, 192);

        if (book.showPageCount()) {
            String indicator = I18n.format("book.pageIndicator", pageIndex + 1, Math.max(book.getPageCount(), 1));
            fontRenderer.drawString(indicator, left + 192 - 44 - fontRenderer.getStringWidth(indicator), top + 16, 0x000000);
        }

        BookPage page = book.getPage(pageIndex);
        if (page != null) {
            renderPage(page);
        }
        if (now - pageTurnAt < 220) {
            float t = (now - pageTurnAt) / 220.0F;
            int alpha = (int) ((1.0F - t) * 90.0F);
            McaUi.gradientRect(left + 6, top + 6, left + 96, top + 186, (alpha << 24) | 0xFFFFFF, 0x00FFFFFF);
            McaUi.gradientRect(left + 96, top + 6, left + 186, top + 186, 0x00FFFFFF, (alpha << 24) | 0x000000);
        }
        GlStateManager.popMatrix();
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private int colorInt(TextFormatting formatting) {
        switch (formatting) {
            case BLACK: return 0x000000;
            case DARK_BLUE: return 0x0000AA;
            case DARK_GREEN: return 0x00AA00;
            case DARK_AQUA: return 0x00AAAA;
            case DARK_RED: return 0xAA0000;
            case DARK_PURPLE: return 0xAA00AA;
            case GOLD: return 0xFFAA00;
            case GRAY: return 0xAAAAAA;
            case DARK_GRAY: return 0x555555;
            case BLUE: return 0x5555FF;
            case GREEN: return 0x55FF55;
            case AQUA: return 0x55FFFF;
            case RED: return 0xFF5555;
            case LIGHT_PURPLE: return 0xFF55FF;
            case YELLOW: return 0xFFFF55;
            case WHITE: return 0xFFFFFF;
            default: return 0x000000;
        }
    }

    private String resolve(String key, boolean literal) {
        if (key == null) {
            return "";
        }
        String text = literal ? key : I18n.format(key);
        return text.replace("\\n", "\n");
    }

    private List<String> wrap(String text, int width) {
        List<String> lines = new ArrayList<>();
        for (String raw : text.split("\n")) {
            for (String line : fontRenderer.listFormattedStringToWidth(raw, width)) {
                lines.add(line);
            }
        }
        return lines;
    }

    private void renderPage(BookPage page) {
        switch (page.type) {
            case TEXT: {
                List<String> lines = wrap(resolve(page.key, page.literal), 114);
                int count = Math.min(14, lines.size());
                for (int i = 0; i < count; i++) {
                    drawBookString(lines.get(i), left + 36, top + 30 + i * 9, colorInt(book.getTextFormatting()));
                }
                break;
            }
            case CENTERED: {
                List<String> lines = wrap(resolve(page.key, page.literal), 114);
                int count = Math.min(14, lines.size());
                int startY = top + 90 - count * 9 / 2;
                for (int i = 0; i < count; i++) {
                    String line = lines.get(i);
                    int x = left + 96 - fontRenderer.getStringWidth(line) / 2;
                    drawBookString(line, x, startY + i * 9, colorInt(book.getTextFormatting()));
                }
                break;
            }
            case TITLE: {
                List<String> titleLines = wrap(resolve(page.key, false), 114);
                int y = top + 80 - 5 * titleLines.size();
                for (String line : titleLines) {
                    String bold = TextFormatting.BOLD.toString() + line;
                    int x = left + 96 - fontRenderer.getStringWidth(bold) / 2;
                    fontRenderer.drawStringWithShadow(bold, x, y, colorInt(page.color) | 0xFF000000);
                    y += 10;
                }
                if (page.secondKey != null && !page.secondKey.isEmpty()) {
                    String subtitle = resolve(page.secondKey, false);
                    if (!subtitle.equals(page.secondKey) && !subtitle.isEmpty()) {
                        String italic = TextFormatting.ITALIC.toString() + subtitle;
                        int sx = left + 96 - fontRenderer.getStringWidth(italic) / 2;
                        fontRenderer.drawStringWithShadow(italic, sx, top + 82 + 5 * titleLines.size(), colorInt(page.color) | 0xFF000000);
                    }
                }
                break;
            }
            case SCRIBBLE: {
                if (page.texture != null) {
                    mc.getTextureManager().bindTexture(page.texture);
                    GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
                    drawTexturedModalRect(left + 32, top + 30, 0, 0, 128, 128);
                }
                if (page.key != null && !page.key.isEmpty()) {
                    List<String> lines = wrap(resolve(page.key, false), 114);
                    int count = Math.min(10, lines.size());
                    for (int i = 0; i < count; i++) {
                        drawBookString(lines.get(i), left + 36, top + 32 + i * 9, colorInt(book.getTextFormatting()));
                    }
                }
                break;
            }
            case LIST: {
                String title = resolve(page.key, false);
                if (!title.isEmpty()) {
                    drawBookString(title, left + 36, top + 26, colorInt(page.color));
                }
                List<String> lines = page.lines;
                if (lines.isEmpty() && page.key != null && page.key.startsWith("mca.books.supporters.")) {
                    lines = loadSupporters(page.key.substring("mca.books.supporters.".length()));
                }
                int y = top + 38;
                for (String line : lines) {
                    if (y > top + 155) {
                        break;
                    }
                    drawBookString(line, left + 40, y, colorInt(page.color));
                    y += 9;
                }
                break;
            }
            default:
                break;
        }
    }

    private List<String> loadSupporters(String group) {
        List<String> result = new ArrayList<>();
        ResourceLocation location = new ResourceLocation("mca", "api/supporters/" + group + ".json");
        try (java.io.InputStream in = mc.getResourceManager().getResource(location).getInputStream();
             java.io.Reader reader = new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)) {
            com.google.gson.JsonArray array = new com.google.gson.JsonParser().parse(reader).getAsJsonArray();
            for (com.google.gson.JsonElement element : array) {
                result.add(element.getAsString());
            }
        } catch (Exception ignored) {
        }
        return result;
    }

    private void drawBookString(String text, int x, int y, int color) {
        if (book.hasTextShadow()) {
            fontRenderer.drawStringWithShadow(text, x, y, color | 0xFF000000);
        } else {
            fontRenderer.drawString(text, x, y, color | 0xFF000000);
        }
    }
}
