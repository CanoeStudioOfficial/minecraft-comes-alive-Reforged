package mca.client.gui;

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

/** Multi-line inscription editor ported from the high-version tombstone screen. */
@SideOnly(Side.CLIENT)
public class GuiTombstoneEdit extends GuiScreen {
    private static final int MAX_TEXT_WIDTH = 224;

    private final BlockPos pos;
    private String text;
    private GuiButton doneButton;

    public GuiTombstoneEdit(BlockPos pos, String text) {
        this.pos = pos;
        this.text = text == null ? "" : text;
        if (this.text.length() > TileTombstone.MAX_TEXT_LENGTH) {
            this.text = this.text.substring(0, TileTombstone.MAX_TEXT_LENGTH);
        }
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        buttonList.clear();
        doneButton = new GuiButton(0, width / 2 - 60, height / 2 + 74, 120, 20, I18n.format("gui.done"));
        buttonList.add(doneButton);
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
    protected void actionPerformed(GuiButton button) {
        if (button.id == 0) {
            NetMCA.INSTANCE.sendToServer(new NetMCA.EditTombstone(pos, text));
            mc.displayGuiScreen(null);
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(null);
            return;
        }
        if (keyCode == Keyboard.KEY_BACK) {
            if (!text.isEmpty()) {
                text = text.substring(0, text.length() - 1);
            }
            return;
        }
        if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
            if (text.length() < TileTombstone.MAX_TEXT_LENGTH) {
                text += "\n";
            }
            return;
        }
        if (typedChar >= 32 && typedChar != 127 && text.length() < TileTombstone.MAX_TEXT_LENGTH) {
            text += typedChar;
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        int cx = width / 2;
        drawCenteredString(fontRenderer, MCA.getLocalizer().localize("gui.tombstone.title"), cx, height / 2 - 92, 0xFFFFFF);

        int left = cx - MAX_TEXT_WIDTH / 2 - 4;
        int right = cx + MAX_TEXT_WIDTH / 2 + 4;
        int top = height / 2 - 76;
        int bottom = height / 2 + 54;
        drawRect(left, top, right, bottom, 0x66000000);
        drawRect(left, top, right, top + 1, 0xFFA0A0A0);
        drawRect(left, bottom - 1, right, bottom, 0xFFA0A0A0);
        drawRect(left, top, left + 1, bottom, 0xFFA0A0A0);
        drawRect(right - 1, top, right, bottom, 0xFFA0A0A0);

        List<String> lines = wrapText(text, MAX_TEXT_WIDTH);
        int y = top + 6;
        int lastLineWidth = 0;
        for (String line : lines) {
            if (y > bottom - 12) {
                break;
            }
            fontRenderer.drawString(line, cx - MAX_TEXT_WIDTH / 2, y, 0xFFFFFF);
            lastLineWidth = fontRenderer.getStringWidth(line);
            y += 10;
        }
        if ((System.currentTimeMillis() / 500L) % 2L == 0L) {
            int cursorX = cx - MAX_TEXT_WIDTH / 2 + lastLineWidth;
            int cursorY = lines.isEmpty() ? top + 6 : Math.min(y, bottom - 12);
            fontRenderer.drawString("_", cursorX, cursorY, 0xFFFFFF);
        }

        String counter = text.length() + "/" + TileTombstone.MAX_TEXT_LENGTH;
        drawCenteredString(fontRenderer, counter, cx, bottom + 4, 0xAAAAAA);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private List<String> wrapText(String value, int maxWidth) {
        List<String> lines = new ArrayList<>();
        if (value == null || value.isEmpty()) {
            return lines;
        }
        for (String paragraph : value.split("\n", -1)) {
            if (paragraph.isEmpty()) {
                lines.add("");
            } else {
                lines.addAll(fontRenderer.listFormattedStringToWidth(paragraph, maxWidth));
            }
        }
        return lines;
    }
}
