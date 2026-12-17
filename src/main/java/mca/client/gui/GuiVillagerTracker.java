package mca.client.gui;

import mca.core.MCA;
import mca.core.forge.NetMCA;
import mca.entity.EntityVillagerMCA;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@SideOnly(Side.CLIENT)
public class GuiVillagerTracker extends GuiScreen {
    private final EntityPlayer player;
    private final List<EntityVillagerMCA> villagers = new ArrayList<>();
    private int selected = -1;
    private int listLeft;
    private int listTop;

    public GuiVillagerTracker(EntityPlayer player) {
        this.player = player;
    }

    @Override
    public void initGui() {
        villagers.clear();
        for (Entity entity : mc.world.loadedEntityList) {
            if (entity instanceof EntityVillagerMCA) {
                villagers.add((EntityVillagerMCA) entity);
            }
        }
        villagers.sort(Comparator.comparingDouble(v -> v.getDistanceSq(player)));
        listLeft = width / 2 - 120;
        listTop = 52;
        buttonList.clear();
        buttonList.add(new GuiButton(0, width / 2 - 60, height - 32, 120, 20, MCA.getLocalizer().localize("gui.button.exit")));
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == 0) {
            mc.displayGuiScreen(null);
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws java.io.IOException {
        if (mouseButton == 0 && mouseX >= listLeft && mouseX < listLeft + 240) {
            int index = (mouseY - listTop) / 14;
            if (index >= 0 && index < Math.min(villagers.size(), 12)) {
                selected = index;
                EntityVillagerMCA villager = villagers.get(selected);
                NetMCA.INSTANCE.sendToServer(new NetMCA.SetTrackerTarget(villager.getUniqueID(), villager.get(EntityVillagerMCA.VILLAGER_NAME)));
                mc.displayGuiScreen(null);
                return;
            }
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawCenteredString(fontRenderer, MCA.getLocalizer().localize("item.villager_tracker.name"), width / 2, 24, 0xFFFFFF);
        drawCenteredString(fontRenderer, MCA.getLocalizer().localize("item.villager_tracker.tooltip"), width / 2, 38, 0xAAAAAA);
        if (villagers.isEmpty()) {
            drawCenteredString(fontRenderer, MCA.getLocalizer().localize("item.villager_tracker.no_villagers"), width / 2, height / 2, 0xAAAAAA);
        } else {
            int count = Math.min(villagers.size(), 12);
            for (int i = 0; i < count; i++) {
                EntityVillagerMCA villager = villagers.get(i);
                int rowY = listTop + i * 14;
                boolean hover = mouseX >= listLeft && mouseX < listLeft + 240 && mouseY >= rowY && mouseY < rowY + 12;
                if (i == selected || hover) {
                    drawRect(listLeft - 2, rowY - 1, listLeft + 242, rowY + 12, 0x55FFFFFF);
                }
                String name = villager.get(EntityVillagerMCA.VILLAGER_NAME);
                int distance = (int) Math.sqrt(villager.getDistanceSq(player));
                String line = name + "  (" + distance + "m)";
                drawString(fontRenderer, line, listLeft + 2, rowY, 0xFFFFFF);
            }
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }
}
