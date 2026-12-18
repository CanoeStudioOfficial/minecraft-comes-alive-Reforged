package mca.client.gui;

import mca.adventurer.AdventurerQuestManager;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * 冒险者任务书 GUI：显示任务链进度以及进行中/已完成任务列表。
 */
public class GuiAdventurerJournal extends GuiScreen {
    private static final int PANEL_WIDTH = 280;
    private static final int PANEL_HEIGHT = 180;

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        int left = (width - PANEL_WIDTH) / 2;
        int top = (height - PANEL_HEIGHT) / 2;
        drawRect(left - 2, top - 2, left + PANEL_WIDTH + 2, top + PANEL_HEIGHT + 2, 0xFF2B2118);
        drawRect(left, top, left + PANEL_WIDTH, top + PANEL_HEIGHT, 0xFFF2E6C9);

        int y = top + 8;
        fontRenderer.drawString(I18n.format("gui.adventurer_journal.title"), left + 8, y, 0x5A3E1B);
        y += 12;
        int chain = mc.player == null ? 0 : AdventurerQuestManager.getChain(mc.player);
        fontRenderer.drawString(I18n.format("gui.adventurer_journal.chain", chain), left + 8, y, 0x6B4A22);
        y += 14;

        NBTTagList log = mc.player == null ? new NBTTagList() : AdventurerQuestManager.getPlayerLog(mc.player);
        List<NBTTagCompound> entries = new ArrayList<>();
        for (int i = 0; i < log.tagCount(); i++) {
            entries.add(log.getCompoundTagAt(i));
        }
        if (entries.isEmpty()) {
            fontRenderer.drawString(I18n.format("gui.adventurer_journal.empty"), left + 12, y + 8, 0x777777);
        } else {
            int shown = 0;
            for (int i = entries.size() - 1; i >= 0 && shown < 8; i--) {
                NBTTagCompound entry = entries.get(i);
                String state = entry.getString("state");
                String type = entry.getString("type");
                String structure = entry.getString("structure");
                int progress = entry.getInteger("progress");
                int stages = Math.max(1, entry.getInteger("stages"));
                String line = I18n.format("adventurer.quest.type." + type) + " [" + progress + "/" + stages + "] "
                        + (structure.isEmpty() ? "" : structure) + " - "
                        + I18n.format("gui.adventurer_journal.state." + state);
                int color = "completed".equals(state) ? 0x2E6B2E : 0x5A3E1B;
                fontRenderer.drawString(line, left + 12, y, color);
                if (!"completed".equals(state) && entry.getInteger("x") != 0) {
                    y += 10;
                    fontRenderer.drawString("  " + entry.getInteger("x") + ", " + entry.getInteger("y")
                            + ", " + entry.getInteger("z"), left + 12, y, 0x777777);
                }
                y += 12;
                shown++;
            }
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == 1 || keyCode == mc.gameSettings.keyBindInventory.getKeyCode()) {
            mc.displayGuiScreen(null);
        }
    }
}
