package mca.client.gui.component;

import mca.client.gui.McaUi;
import mca.entity.EntityVillagerMCA;
import mca.enums.EnumConstraint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * 交互界面 API 按钮的现代绘制版本。
 */
@SideOnly(Side.CLIENT)
public class McaButtonEx extends GuiButtonEx {
    private final boolean backArrow;
    private final boolean gift;
    private final boolean interaction;

    public McaButtonEx(GuiScreen gui, mca.api.types.APIButton apiButton, EntityVillagerMCA villager, net.minecraft.entity.player.EntityPlayer player) {
        super(gui, apiButton);
        String id = apiButton.getIdentifier();
        this.backArrow = id.equals("gui.button.backarrow");
        this.gift = id.equals("gui.button.gift");
        this.interaction = apiButton.isInteraction();
        if (backArrow) {
            this.displayString = "<";
        }
        if (gift) {
            this.displayString = "\u2726 " + this.displayString;
        }
        if (villager != null && player != null && !apiButton.isValidForConstraint(villager, player)) {
            this.enabled = false;
        }
    }

    public boolean isBackArrow() {
        return backArrow;
    }

    public boolean isGift() {
        return gift;
    }

    public boolean isInteraction() {
        return interaction;
    }

    @Override
    public void drawButton(Minecraft mc, int mouseX, int mouseY, float partialTicks) {
        if (!visible) {
            return;
        }
        this.hovered = mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
        int tint = backArrow ? McaUi.ACCENT_BLUE : gift ? McaUi.ACCENT_GREEN : interaction ? McaUi.ACCENT : McaUi.ACCENT_BLUE;
        int border;
        int top;
        int bottom;
        if (!enabled) {
            border = 0xFF2A333D;
            top = 0xFF1B2229;
            bottom = 0xFF171C22;
        } else if (hovered) {
            border = tint;
            top = McaUi.mix(McaUi.PANEL_BG_LIGHT, tint, 0.30F);
            bottom = McaUi.mix(McaUi.PANEL_BG, tint, 0.10F);
        } else {
            border = McaUi.PANEL_BORDER;
            top = 0xFF2A3641;
            bottom = 0xFF202932;
        }
        if (hovered && enabled) {
            McaUi.roundedRect(x - 1, y, x + width + 1, y + height + 2, 4, 0x44000000);
        }
        McaUi.roundedRect(x, y, x + width, y + height, 4, border);
        McaUi.gradientRounded(x + 1, y + 1, x + width - 1, y + height - 1, 3, top, bottom);
        if (hovered && enabled) {
            McaUi.roundedRect(x + 4, y + 1, x + width - 4, y + 2, 0, McaUi.alpha(tint, 0.70F));
        }
        String label = displayString == null ? "" : displayString;
        int maxWidth = Math.max(4, width - 6);
        if (mc.fontRenderer.getStringWidth(label) > maxWidth) {
            label = mc.fontRenderer.trimStringToWidth(label, maxWidth - 6) + "..";
        }
        int color = !enabled ? 0xFF66717D : hovered ? 0xFFFFF4D6 : 0xFFF2F6FA;
        mc.fontRenderer.drawStringWithShadow(label,
                x + (width - mc.fontRenderer.getStringWidth(label)) / 2,
                y + (height - 8) / 2, color);
    }
}
