package mca.client.gui.component;

import mca.client.gui.McaUi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * 现代扁平风格按钮，支持选中态、危险操作与悬停动画。
 */
@SideOnly(Side.CLIENT)
public class McaModernButton extends GuiButton {
    private int accent = McaUi.ACCENT;
    private boolean selected;
    private boolean danger;
    private String tooltipKey;
    private String subtitle;
    private boolean compact;

    public McaModernButton(int id, int x, int y, int width, int height, String text) {
        super(id, x, y, width, height, text);
    }

    public McaModernButton accent(int color) {
        this.accent = color;
        return this;
    }

    public McaModernButton selected(boolean value) {
        this.selected = value;
        return this;
    }

    public McaModernButton danger(boolean value) {
        this.danger = value;
        return this;
    }

    public McaModernButton tooltip(String key) {
        this.tooltipKey = key;
        return this;
    }

    public McaModernButton subtitle(String value) {
        this.subtitle = value;
        return this;
    }

    public McaModernButton compact(boolean value) {
        this.compact = value;
        return this;
    }

    public boolean isSelected() {
        return selected;
    }

    public String getTooltipKey() {
        return tooltipKey;
    }

    @Override
    public void drawButton(Minecraft mc, int mouseX, int mouseY, float partialTicks) {
        if (!visible) {
            return;
        }
        this.hovered = mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
        int tint = danger ? McaUi.ACCENT_RED : accent;
        int topColor;
        int bottomColor;
        int border;
        if (!enabled) {
            topColor = 0xFF1A2027;
            bottomColor = 0xFF161B21;
            border = 0xFF2C353F;
        } else if (selected) {
            topColor = McaUi.mix(McaUi.PANEL_BG_LIGHT, tint, 0.28F);
            bottomColor = McaUi.mix(McaUi.PANEL_BG, tint, 0.12F);
            border = tint;
        } else if (hovered) {
            topColor = McaUi.mix(McaUi.PANEL_BG_LIGHT, tint, 0.20F);
            bottomColor = McaUi.mix(McaUi.PANEL_BG, tint, 0.08F);
            border = McaUi.mix(McaUi.PANEL_BORDER_LIGHT, tint, 0.55F);
        } else {
            topColor = 0xFF2B3641;
            bottomColor = 0xFF202932;
            border = McaUi.PANEL_BORDER;
        }
        McaUi.roundedRect(x, y + 2, x + width, y + height + 2, 4, hovered && enabled ? 0x55000000 : 0x33000000);
        McaUi.roundedRect(x, y, x + width, y + height, 4, border);
        McaUi.gradientRounded(x + 1, y + 1, x + width - 1, y + height - 1, 3, topColor, bottomColor);
        if (selected && enabled) {
            mc.fontRenderer.drawStringWithShadow("", x, y, 0);
            McaUi.roundedRect(x + 5, y + height - 3, x + width - 5, y + height - 1, 1, tint);
        } else if (hovered && enabled) {
            McaUi.roundedRect(x + 6, y + 1, x + width - 6, y + 2, 0, McaUi.alpha(tint, 0.55F));
        }
        int textColor = !enabled ? 0xFF66717D : selected ? 0xFFFFF4D6 : 0xFFF2F6FA;
        String label = displayString == null ? "" : displayString;
        int maxTextWidth = Math.max(4, width - (compact ? 4 : 10));
        if (mc.fontRenderer.getStringWidth(label) > maxTextWidth) {
            label = mc.fontRenderer.trimStringToWidth(label, maxTextWidth - 6) + "...";
        }
        if (subtitle != null && !subtitle.isEmpty() && height >= 26) {
            mc.fontRenderer.drawStringWithShadow(label, x + (width - mc.fontRenderer.getStringWidth(label)) / 2, y + 5, textColor);
            String sub = mc.fontRenderer.trimStringToWidth(subtitle, maxTextWidth);
            mc.fontRenderer.drawStringWithShadow(sub, x + (width - mc.fontRenderer.getStringWidth(sub)) / 2, y + 16, 0xFF8FA1B3);
        } else {
            mc.fontRenderer.drawStringWithShadow(label,
                    x + (width - mc.fontRenderer.getStringWidth(label)) / 2,
                    y + (height - 8) / 2, textColor);
        }
    }
}
