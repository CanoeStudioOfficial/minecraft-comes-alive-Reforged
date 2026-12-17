package mca.client.gui;

import mca.api.API;
import mca.core.MCA;
import mca.core.forge.NetMCA;
import mca.entity.EntityVillagerMCA;
import mca.enums.EnumGender;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.ArrayList;
import java.util.List;

@SideOnly(Side.CLIENT)
public class GuiAppearanceEditor extends GuiScreen {
    private final EntityVillagerMCA villager;
    private final EntityPlayer player;
    private final boolean comb;
    private final List<String> skins = new ArrayList<>();
    private int index;

    public GuiAppearanceEditor(EntityVillagerMCA villager, EntityPlayer player, boolean comb) {
        this.villager = villager;
        this.player = player;
        this.comb = comb;
    }

    @Override
    public void initGui() {
        buttonList.clear();
        skins.clear();
        if (villager != null) {
            EnumGender gender = EnumGender.byId(villager.get(EntityVillagerMCA.GENDER));
            skins.addAll(API.getSkinsFor(gender));
            String current = villager.get(EntityVillagerMCA.TEXTURE);
            index = skins.indexOf(current);
            if (index < 0) {
                index = 0;
            }
        }
        buttonList.add(new GuiButton(1, width / 2 - 110, height / 2 + 30, 30, 20, "<"));
        buttonList.add(new GuiButton(2, width / 2 + 80, height / 2 + 30, 30, 20, ">"));
        buttonList.add(new GuiButton(3, width / 2 - 70, height / 2 + 60, 140, 20, MCA.getLocalizer().localize("gui.villager_editor.select")));
        buttonList.add(new GuiButton(0, width / 2 - 60, height / 2 + 90, 120, 20, MCA.getLocalizer().localize("gui.button.exit")));
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == 0) {
            mc.displayGuiScreen(null);
        } else if (button.id == 1 || button.id == 2) {
            if (!skins.isEmpty()) {
                index = Math.floorMod(index + (button.id == 2 ? 1 : -1), skins.size());
            }
        } else if (button.id == 3) {
            if (villager != null && !skins.isEmpty()) {
                NetMCA.INSTANCE.sendToServer(new NetMCA.SetTexture(villager.getUniqueID(), skins.get(index)));
                NetMCA.INSTANCE.sendToServer(new NetMCA.DamageHeldItem());
                mc.displayGuiScreen(null);
            }
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        String titleKey = comb ? "item.comb.name" : "item.needle_and_thread.name";
        String title = MCA.getLocalizer().localize(titleKey);
        if (title.equals(titleKey)) {
            title = MCA.getLocalizer().localize("gui.villager_editor.title");
        }
        drawCenteredString(fontRenderer, title, width / 2, 32, 0xFFFFFF);

        if (villager != null) {
            String name = villager.get(EntityVillagerMCA.VILLAGER_NAME);
            drawCenteredString(fontRenderer, name, width / 2, height / 2 - 40, 0xFFFF55);
            if (!skins.isEmpty()) {
                drawCenteredString(fontRenderer, (index + 1) + " / " + skins.size(), width / 2, height / 2 - 10, 0xAAAAAA);
                drawCenteredString(fontRenderer, skins.get(index), width / 2, height / 2 + 4, 0xFFFFFF);
            } else {
                drawCenteredString(fontRenderer, MCA.getLocalizer().localize("gui.family_tree.no_records"), width / 2, height / 2, 0xAAAAAA);
            }
        } else {
            drawCenteredString(fontRenderer, player.getName(), width / 2, height / 2 - 40, 0xFFFF55);
            drawCenteredString(fontRenderer, MCA.getLocalizer().localize("gui.villager_editor.customization_hint"), width / 2, height / 2 - 10, 0xAAAAAA);
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }
}
