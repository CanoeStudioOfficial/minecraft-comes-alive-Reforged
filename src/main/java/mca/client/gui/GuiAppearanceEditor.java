package mca.client.gui;

import mca.appearance.AppearanceStyle;
import mca.client.render.AppearanceCatalog;
import mca.core.MCA;
import mca.core.forge.NetMCA;
import mca.entity.EntityVillagerMCA;
import mca.enums.EnumGender;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * 现代外观目录编辑器：切换肤色、脸型、发型、分层发型与服装款式。
 */
@SideOnly(Side.CLIENT)
public class GuiAppearanceEditor extends GuiScreen {
    private final EntityVillagerMCA villager;
    private final EntityPlayer player;
    private final boolean comb;
    private final boolean playerMode;
    private AppearanceStyle style;
    private int component = AppearanceStyle.COMPONENT_SKIN;

    public GuiAppearanceEditor(EntityVillagerMCA villager, EntityPlayer player, boolean comb) {
        this.villager = villager;
        this.player = player;
        this.comb = comb;
        this.playerMode = false;
    }

    public GuiAppearanceEditor(EntityPlayer player) {
        this.villager = null;
        this.player = player;
        this.comb = false;
        this.playerMode = true;
    }

    @Override
    public void initGui() {
        buttonList.clear();
        if (villager != null) {
            style = AppearanceStyle.resolve(villager);
        } else if (player != null) {
            // 玩家模式：优先读取客户端同步样式，未同步时使用确定性默认样式
            style = mca.client.render.PlayerAppearanceClient.getStyle(player);
        }
        buttonList.add(new GuiButton(4, width / 2 - 150, height / 2 + 20, 30, 20, "<"));
        buttonList.add(new GuiButton(5, width / 2 + 120, height / 2 + 20, 30, 20, ">"));
        buttonList.add(new GuiButton(1, width / 2 - 90, height / 2 + 50, 30, 20, "<"));
        buttonList.add(new GuiButton(2, width / 2 + 60, height / 2 + 50, 30, 20, ">"));
        buttonList.add(new GuiButton(3, width / 2 - 70, height / 2 + 80, 140, 20, MCA.getLocalizer().localize("gui.appearance.select")));
        buttonList.add(new GuiButton(0, width / 2 - 60, height / 2 + 110, 120, 20, MCA.getLocalizer().localize("gui.appearance.exit")));
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == 0) {
            mc.displayGuiScreen(null);
            return;
        }
        if (style == null) {
            return;
        }

        if (button.id == 4 || button.id == 5) {
            component = Math.floorMod(component + (button.id == 5 ? 1 : -1), AppearanceStyle.COMPONENT_COUNT);
        } else if (button.id == 1 || button.id == 2) {
            int count = getOptionCount();
            int current = style.getComponent(component) % count;
            int next = Math.floorMod(current + (button.id == 2 ? 1 : -1), count);
            style = style.withComponent(component, next);
            if (playerMode && player != null) {
                mca.client.render.PlayerAppearanceClient.setStyle(player.getUniqueID(), style.pack());
                NetMCA.INSTANCE.sendToServer(new NetMCA.SetPlayerAppearance(style.pack()));
            } else if (villager != null) {
                NetMCA.INSTANCE.sendToServer(new NetMCA.SetAppearance(villager.getUniqueID(), style.pack()));
            }
        } else if (button.id == 3) {
            if (playerMode && player != null) {
                mca.client.render.PlayerAppearanceClient.setStyle(player.getUniqueID(), style.pack());
                NetMCA.INSTANCE.sendToServer(new NetMCA.SetPlayerAppearance(style.pack()));
            } else if (villager != null) {
                NetMCA.INSTANCE.sendToServer(new NetMCA.SetAppearance(villager.getUniqueID(), style.pack()));
                NetMCA.INSTANCE.sendToServer(new NetMCA.DamageHeldItem());
            }
            mc.displayGuiScreen(null);
        }
    }

    private int getOptionCount() {
        if (villager == null) {
            switch (component) {
                case AppearanceStyle.COMPONENT_SKIN:
                    return AppearanceStyle.SKIN_OPTION_COUNT;
                case AppearanceStyle.COMPONENT_FACE:
                    return Math.max(1, AppearanceCatalog.getFaceCount());
                case AppearanceStyle.COMPONENT_HAIR:
                    return AppearanceStyle.HAIR_COUNT;
                case AppearanceStyle.COMPONENT_LAYERED_HAIR:
                    return AppearanceStyle.LAYERED_HAIR_COUNT;
                case AppearanceStyle.COMPONENT_CLOTHING:
                    return AppearanceStyle.CLOTHING_VARIANT_COUNT;
                default:
                    return 1;
            }
        }
        switch (component) {
            case AppearanceStyle.COMPONENT_SKIN:
                return AppearanceStyle.SKIN_OPTION_COUNT;
            case AppearanceStyle.COMPONENT_FACE:
                return Math.max(1, AppearanceCatalog.getFaceCount());
            case AppearanceStyle.COMPONENT_HAIR:
                return Math.max(1, AppearanceCatalog.getHairCount(
                        EnumGender.byId(villager.get(EntityVillagerMCA.GENDER))));
            case AppearanceStyle.COMPONENT_LAYERED_HAIR:
                return AppearanceStyle.LAYERED_HAIR_COUNT;
            case AppearanceStyle.COMPONENT_CLOTHING:
                return AppearanceCatalog.getClothingCountForVillager(villager);
            default:
                return 1;
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        String titleKey = playerMode ? "gui.appearance.player.title"
                : comb ? "item.comb.name" : "item.needle_and_thread.name";
        String title = MCA.getLocalizer().localize(titleKey);
        if (title.equals(titleKey)) {
            title = MCA.getLocalizer().localize("gui.appearance.title");
        }
        drawCenteredString(fontRenderer, title, width / 2, 28, 0xFFFFFF);

        if (style != null) {
            String name = villager != null ? villager.get(EntityVillagerMCA.VILLAGER_NAME) : player.getName();
            drawCenteredString(fontRenderer, name, width / 2, height / 2 - 60, 0xFFFF55);
            drawCenteredString(fontRenderer, AppearanceCatalog.getComponentTitle(component), width / 2, height / 2 - 30, 0xFFFFFF);
            int count = getOptionCount();
            int value = style.getComponent(component) % count;
            String valueText = AppearanceCatalog.describeComponentValue(component, value) + "  (" + (value + 1) + "/" + count + ")";
            drawCenteredString(fontRenderer, valueText, width / 2, height / 2, 0xAAAAAA);
            drawCenteredString(fontRenderer, MCA.getLocalizer().localize("gui.appearance.hint"), width / 2, height / 2 + 140, 0x888888);
        } else {
            drawCenteredString(fontRenderer, player.getName(), width / 2, height / 2 - 40, 0xFFFF55);
            drawCenteredString(fontRenderer, MCA.getLocalizer().localize("gui.appearance.customization_hint"), width / 2, height / 2 - 10, 0xAAAAAA);
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }
}
