package mca.client.gui;

import mca.core.MCA;
import mca.core.forge.NetMCA;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.ArrayList;
import java.util.List;

@SideOnly(Side.CLIENT)
public class GuiFamilyTree extends GuiScreen {
    private final EntityPlayer player;
    private final List<NBTTagCompound> familyData = new ArrayList<>();

    public GuiFamilyTree(EntityPlayer player) {
        this.player = player;
    }

    public void setFamilyData(List<NBTTagCompound> data) {
        familyData.clear();
        if (data != null) {
            familyData.addAll(data);
        }
    }

    @Override
    public void initGui() {
        buttonList.clear();
        buttonList.add(new GuiButton(0, width / 2 - 60, height - 32, 120, 20, MCA.getLocalizer().localize("gui.button.exit")));
        NetMCA.INSTANCE.sendToServer(new NetMCA.GetFamily());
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
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawCenteredString(fontRenderer, MCA.getLocalizer().localize("gui.family_tree.title"), width / 2, 24, 0xFFFFFF);
        String title = MCA.getLocalizer().localize("gui.family_tree.formatted_title")
                .replace("%1$s", player.getName()).replace("%s", player.getName());
        drawCenteredString(fontRenderer, title, width / 2, 40, 0xAAAAAA);

        if (familyData.isEmpty()) {
            drawCenteredString(fontRenderer, MCA.getLocalizer().localize("gui.family_tree.no_records"), width / 2, height / 2, 0xAAAAAA);
        } else {
            int y = 66;
            for (NBTTagCompound tag : familyData) {
                if (y > height - 50) {
                    break;
                }
                String name = tag.getString("name");
                if (name.isEmpty()) {
                    name = MCA.getLocalizer().localize("gui.family_tree.unnamed_villager");
                }
                boolean partner = tag.hasUniqueId("spouseUUID") && player.getUniqueID().equals(tag.getUniqueId("spouseUUID"));
                String relation = partner ? MCA.getLocalizer().localize("gui.family_tree.relation.partner")
                        : MCA.getLocalizer().localize("gui.family_tree.relation.child");
                String line = name + "  -  " + relation;
                int x = width / 2 - 110;
                drawString(fontRenderer, line, x, y, 0xFFFFFF);
                y += 14;
            }
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }
}
