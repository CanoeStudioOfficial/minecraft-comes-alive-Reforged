package mca.client.gui;

import mca.client.gui.component.McaModernButton;
import mca.core.MCA;
import mca.core.forge.NetMCA;
import mca.tile.TileTombstone;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * 26.2 风格墓碑铭文编辑器：石碑实时雕刻预览、完整光标编辑、字数进度条与动画。
 */
@SideOnly(Side.CLIENT)
public class GuiTombstoneEdit extends GuiScreen {
    private final BlockPos pos;
    private String text;
    private int caret;
    private int caretBlink;
    private long openedAt;
    private McaModernButton doneButton;
    private McaModernButton cancelButton;

    // 每帧布局
    private int panelLeft;
    private int panelRight;
    private int panelTop;
    private int panelBottom;
    private int previewLeft;
    private int previewRight;
    private int previewTop;
    private int previewBottom;
    private int editorLeft;
    private int editorRight;
    private int editorTop;
    private int editorBottom;
    private final List<String> renderedLines = new ArrayList<>();
    private int caretLine;
    private int caretColumn;

    public GuiTombstoneEdit(BlockPos pos, String text) {
        this.pos = pos;
        this.text = text == null ? "" : text;
        if (this.text.length() > TileTombstone.MAX_TEXT_LENGTH) {
            this.text = this.text.substring(0, TileTombstone.MAX_TEXT_LENGTH);
        }
        this.caret = this.text.length();
    }

    private void computeLayout() {
        panelLeft = 8;
        panelRight = width - 8;
        panelTop = 8;
        panelBottom = height - 8;
        int innerWidth = panelRight - panelLeft - 12;
        int previewWidth = Math.max(88, Math.min(140, innerWidth * 38 / 100));
        previewLeft = panelLeft + 5;
        previewRight = previewLeft + previewWidth;
        previewTop = panelTop + 28;
        previewBottom = panelBottom - 32;
        editorLeft = previewRight + 5;
        editorRight = panelRight - 5;
        editorTop = panelTop + 28;
        editorBottom = panelBottom - 32;
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        computeLayout();
        buttonList.clear();
        int footerY = panelBottom - 24;
        doneButton = new McaModernButton(0, panelRight - 68, footerY, 60, 18, I18n.format("gui.done")).accent(McaUi.ACCENT_GREEN);
        cancelButton = new McaModernButton(1, panelRight - 68 - 56, footerY, 52, 18, I18n.format("gui.cancel")).accent(McaUi.ACCENT_RED);
        buttonList.add(doneButton);
        buttonList.add(cancelButton);
        openedAt = System.currentTimeMillis();
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id == 0) {
            NetMCA.INSTANCE.sendToServer(new NetMCA.EditTombstone(pos, text));
            mc.displayGuiScreen(null);
        } else if (button.id == 1) {
            mc.displayGuiScreen(null);
        }
    }

    private void insert(char c) {
        if (text.length() >= TileTombstone.MAX_TEXT_LENGTH) {
            return;
        }
        text = text.substring(0, caret) + c + text.substring(caret);
        caret++;
        caretBlink = 0;
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(null);
            return;
        }
        if (keyCode == Keyboard.KEY_LEFT) {
            caret = Math.max(0, caret - 1);
            caretBlink = 0;
            return;
        }
        if (keyCode == Keyboard.KEY_RIGHT) {
            caret = Math.min(text.length(), caret + 1);
            caretBlink = 0;
            return;
        }
        if (keyCode == Keyboard.KEY_HOME) {
            int newline = text.lastIndexOf('\n', Math.max(0, caret - 1));
            caret = newline < 0 ? 0 : newline + 1;
            caretBlink = 0;
            return;
        }
        if (keyCode == Keyboard.KEY_END) {
            int newline = text.indexOf('\n', caret);
            caret = newline < 0 ? text.length() : newline;
            caretBlink = 0;
            return;
        }
        if (keyCode == Keyboard.KEY_DELETE) {
            if (caret < text.length()) {
                text = text.substring(0, caret) + text.substring(caret + 1);
            }
            caretBlink = 0;
            return;
        }
        if (keyCode == Keyboard.KEY_BACK) {
            if (caret > 0) {
                text = text.substring(0, caret - 1) + text.substring(caret);
                caret--;
            }
            caretBlink = 0;
            return;
        }
        if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
            insert('\n');
            return;
        }
        if (keyCode == Keyboard.KEY_TAB) {
            return;
        }
        if (typedChar >= 32 && typedChar != 127) {
            insert(typedChar);
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        if (mouseButton == 0 && mouseY <= editorBottom) {
            caret = text.length();
        }
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        caretBlink++;
    }

    private void computeLines(int maxWidth) {
        renderedLines.clear();
        caretLine = 0;
        caretColumn = 0;
        StringBuilder current = new StringBuilder();
        int currentStart = 0;
        int lineIndex = 0;
        for (int i = 0; i <= text.length(); i++) {
            if (i == caret) {
                caretLine = lineIndex;
                caretColumn = i - currentStart;
            }
            if (i == text.length()) {
                renderedLines.add(current.toString());
                break;
            }
            char c = text.charAt(i);
            if (c == '\n') {
                renderedLines.add(current.toString());
                current.setLength(0);
                lineIndex++;
                currentStart = i + 1;
                continue;
            }
            String candidate = current.toString() + c;
            if (fontRenderer.getStringWidth(candidate) > maxWidth && current.length() > 0) {
                renderedLines.add(current.toString());
                current.setLength(0);
                lineIndex++;
                currentStart = i;
            }
            current.append(c);
        }
        if (renderedLines.isEmpty()) {
            renderedLines.add("");
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        long now = System.currentTimeMillis();
        float appear = McaUi.easeOutCubic(Math.min(1.0F, (now - openedAt) / 260.0F));
        computeLayout();

        McaUi.gradientRect(0, 0, width, height, 0xEE141C25, 0xEE070B11);
        McaUi.drawVignette(this, 0x99101820);
        McaUi.panel(panelLeft, panelTop, panelRight, panelBottom, McaUi.ACCENT);
        McaUi.header(panelLeft, panelTop, panelRight, 22, McaUi.ACCENT);
        fontRenderer.drawStringWithShadow(MCA.getLocalizer().localize("gui.tombstone.title"), panelLeft + 8, panelTop + 7, 0xFFFFF4D6);
        String hint = I18n.format("gui.tombstone.hint");
        fontRenderer.drawString(fontRenderer.trimStringToWidth(hint, Math.max(40, panelRight - panelLeft - 130)),
                panelRight - 8 - fontRenderer.getStringWidth(fontRenderer.trimStringToWidth(hint, Math.max(40, panelRight - panelLeft - 130))),
                panelTop + 7, 0xFF8FA8BD);

        int slide = (int) ((1.0F - appear) * 12);
        // 石碑预览
        drawTombstonePreview(now, slide, appear);
        // 编辑区
        drawEditorArea(slide);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void drawTombstonePreview(long now, int slide, float appear) {
        int widthStone = previewRight - previewLeft;
        int heightStone = previewBottom - previewTop;
        int cx = (previewLeft + previewRight) / 2;
        // 地面基座
        McaUi.roundedRect(previewLeft - 2, previewBottom - 8 + slide, previewRight + 2, previewBottom + slide, 3, 0x66344B5E);
        // 石碑圆拱
        int archRadius = Math.min(widthStone / 2, 22);
        int stoneLeft = previewLeft + 4;
        int stoneRight = previewRight - 4;
        int stoneTop = previewTop + 2 + slide;
        int stoneBottom = previewBottom - 6 + slide;
        McaUi.roundedRect(stoneLeft, stoneTop, stoneRight, stoneBottom, archRadius, 0xFF5C6670);
        McaUi.roundedRect(stoneLeft + 1, stoneTop + 1, stoneRight - 1, stoneBottom - 1, Math.max(0, archRadius - 1), 0xFF7D8A96);
        McaUi.gradientRect(stoneLeft + 3, stoneTop + 3, stoneRight - 3, stoneBottom - 3, McaUi.alpha(0xFFB5C0C9, appear), McaUi.alpha(0xFF6B7884, appear));
        // 裂纹装饰
        McaUi.roundedRect(stoneLeft + 5, stoneBottom - 5, stoneRight - 5, stoneBottom - 4, 0, 0x55000000);
        // 雕刻文字
        int maxWidth = stoneRight - stoneLeft - 12;
        computeLines(maxWidth);
        int textY = stoneTop + 18;
        int lineHeight = 10;
        for (String line : renderedLines) {
            if (textY > stoneBottom - 14) {
                break;
            }
            int lineWidth = fontRenderer.getStringWidth(line);
            int x = cx - lineWidth / 2;
            fontRenderer.drawStringWithShadow(line, x + 1, textY + 1, 0x88000000);
            fontRenderer.drawString(line, x, textY, 0xFFF2F6FA);
            textY += lineHeight;
        }
        // 编辑区中的光标在预览中不显示；空文本时显示提示
        if (text.isEmpty()) {
            String placeholder = MCA.getLocalizer().localize("gui.tombstone.empty");
            fontRenderer.drawString(fontRenderer.trimStringToWidth(placeholder, maxWidth - 4),
                    cx - fontRenderer.getStringWidth(fontRenderer.trimStringToWidth(placeholder, maxWidth - 4)) / 2,
                    stoneTop + 26, 0xAA35414D);
        }
    }

    private void drawEditorArea(int slide) {
        McaUi.card(editorLeft, editorTop, editorRight, editorBottom, false, false, McaUi.ACCENT);
        int maxWidth = editorRight - editorLeft - 14;
        computeLines(maxWidth);
        int x = editorLeft + 7;
        int y = editorTop + 8 + slide;
        int lineLimitY = editorBottom - 14;
        int lineH = 11;
        for (int i = 0; i < renderedLines.size(); i++) {
            if (y > lineLimitY) {
                break;
            }
            String line = renderedLines.get(i);
            fontRenderer.drawString(line, x, y, 0xFFE6EEF4);
            if (i == caretLine) {
                int caretX = x + fontRenderer.getStringWidth(line.substring(0, Math.min(caretColumn, line.length())));
                if ((caretBlink / 10) % 2 == 0) {
                    McaUi.roundedRect(caretX, y - 1, caretX + 1, y + 9, 0, 0xFFFFE9A8);
                }
            }
            y += lineH;
        }
        // 字数进度条
        float progress = text.length() / (float) Math.max(1, TileTombstone.MAX_TEXT_LENGTH);
        int barX = editorLeft + 7;
        int barY = editorBottom - 10;
        int barW = editorRight - editorLeft - 14;
        McaUi.progressBar(barX, barY, barW, 4, progress, progress > 0.9F ? McaUi.ACCENT_RED : McaUi.ACCENT);
        String counter = text.length() + "/" + TileTombstone.MAX_TEXT_LENGTH;
        fontRenderer.drawString(counter, editorRight - 7 - fontRenderer.getStringWidth(counter), barY - 9, 0xFF7C8A99);
        String navigation = I18n.format("gui.tombstone.navigation");
        fontRenderer.drawString(fontRenderer.trimStringToWidth(navigation, barW - 46), barX, barY - 9, 0xFF5F7082);
    }
}
