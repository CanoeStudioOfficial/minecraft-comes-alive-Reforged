package mca.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/**
 * 1.12.2 现代风格 GUI 绘制工具：圆角面板、渐变、滚动条、裁剪与动画缓动。
 */
@SideOnly(Side.CLIENT)
public final class McaUi {
    public static final int PANEL_SHADOW = 0x66000000;
    public static final int PANEL_BG = 0xF01B222A;
    public static final int PANEL_BG_LIGHT = 0xF0242F3A;
    public static final int PANEL_BORDER = 0xFF4A5A68;
    public static final int PANEL_BORDER_LIGHT = 0xFF6F8799;
    public static final int ACCENT = 0xFFF0C462;
    public static final int ACCENT_BLUE = 0xFF62C6FF;
    public static final int ACCENT_GREEN = 0xFF74CC8A;
    public static final int ACCENT_RED = 0xFFE06C6C;
    public static final int TEXT = 0xFFFFFFFF;
    public static final int TEXT_DIM = 0xFFAAB7C4;
    public static final int TEXT_FAINT = 0xFF7C8A99;

    private McaUi() {
    }

    public static int alpha(int color, float alpha) {
        int a = (int) (((color >>> 24) & 0xFF) * Math.max(0.0F, Math.min(1.0F, alpha)));
        return (a << 24) | (color & 0xFFFFFF);
    }

    public static int mix(int from, int to, float t) {
        t = Math.max(0.0F, Math.min(1.0F, t));
        int a = lerpChannel(t, (from >>> 24) & 0xFF, (to >>> 24) & 0xFF);
        int r = lerpChannel(t, (from >>> 16) & 0xFF, (to >>> 16) & 0xFF);
        int g = lerpChannel(t, (from >>> 8) & 0xFF, (to >>> 8) & 0xFF);
        int b = lerpChannel(t, from & 0xFF, to & 0xFF);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int lerpChannel(float t, int from, int to) {
        return Math.round(from + (to - from) * t);
    }

    public static float easeOutCubic(float t) {
        t = Math.max(0.0F, Math.min(1.0F, t));
        float inv = 1.0F - t;
        return 1.0F - inv * inv * inv;
    }

    public static float easeInOut(float t) {
        t = Math.max(0.0F, Math.min(1.0F, t));
        return t < 0.5F ? 2.0F * t * t : 1.0F - (float) Math.pow(-2.0F * t + 2.0F, 2.0F) / 2.0F;
    }

    public static float easeOutBack(float t) {
        t = Math.max(0.0F, Math.min(1.0F, t));
        float c1 = 1.70158F;
        float c3 = c1 + 1.0F;
        float inv = t - 1.0F;
        return 1.0F + c3 * inv * inv * inv + c1 * inv * inv;
    }

    public static void gradientRect(int left, int top, int right, int bottom, int topColor, int bottomColor) {
        if (right <= left || bottom <= top) {
            return;
        }
        float ta = ((topColor >>> 24) & 0xFF) / 255.0F;
        float tr = ((topColor >>> 16) & 0xFF) / 255.0F;
        float tg = ((topColor >>> 8) & 0xFF) / 255.0F;
        float tb = (topColor & 0xFF) / 255.0F;
        float ba = ((bottomColor >>> 24) & 0xFF) / 255.0F;
        float br = ((bottomColor >>> 16) & 0xFF) / 255.0F;
        float bg = ((bottomColor >>> 8) & 0xFF) / 255.0F;
        float bb = (bottomColor & 0xFF) / 255.0F;
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.shadeModel(7425);
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(7, DefaultVertexFormats.POSITION_COLOR);
        buffer.pos(right, top, 0.0D).color(tr, tg, tb, ta).endVertex();
        buffer.pos(left, top, 0.0D).color(tr, tg, tb, ta).endVertex();
        buffer.pos(left, bottom, 0.0D).color(br, bg, bb, ba).endVertex();
        buffer.pos(right, bottom, 0.0D).color(br, bg, bb, ba).endVertex();
        tessellator.draw();
        GlStateManager.shadeModel(7424);
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.enableTexture2D();
    }

    /** 绘制真正的圆角矩形（按扫描带近似，兼容 1.12）。 */
    public static void roundedRect(int left, int top, int right, int bottom, int radius, int color) {
        if (right <= left || bottom <= top) {
            return;
        }
        int r = Math.max(0, Math.min(radius, Math.min((right - left) / 2, (bottom - top) / 2)));
        if (r == 0) {
            Gui.drawRect(left, top, right, bottom, color);
            return;
        }
        for (int dy = 0; dy < r; dy++) {
            int inset = r - (int) Math.round(Math.sqrt(r * r - (r - dy) * (r - dy)));
            Gui.drawRect(left + inset, top + dy, right - inset, top + dy + 1, color);
            Gui.drawRect(left + inset, bottom - dy - 1, right - inset, bottom - dy, color);
        }
        Gui.drawRect(left, top + r, right, bottom - r, color);
    }

    public static void gradientRounded(int left, int top, int right, int bottom, int radius, int topColor, int bottomColor) {
        roundedRect(left, top, right, bottom, radius, topColor);
        if (right > left + 2 && bottom > top + 2) {
            gradientRect(left + 1, top + Math.min(radius, (bottom - top) / 2), right - 1,
                    bottom - Math.min(radius, (bottom - top) / 2), topColor, bottomColor);
        }
    }

    public static void panel(int left, int top, int right, int bottom) {
        panel(left, top, right, bottom, ACCENT);
    }

    public static void panel(int left, int top, int right, int bottom, int accent) {
        roundedRect(left + 1, top + 3, right + 1, bottom + 4, 6, PANEL_SHADOW);
        roundedRect(left, top, right, bottom, 6, PANEL_BORDER);
        roundedRect(left + 1, top + 1, right - 1, bottom - 1, 5, PANEL_BG);
        gradientRect(left + 3, top + 2, right - 3, top + 22,
                mix(PANEL_BG_LIGHT, accent, 0.10F), mix(PANEL_BG, accent, 0.02F));
        Gui.drawRect(left + 7, top + 1, right - 7, top + 2, alpha(accent, 0.85F));
    }

    public static void header(int left, int top, int right, int height, int accent) {
        gradientRect(left + 1, top + 1, right - 1, top + height,
                mix(PANEL_BG_LIGHT, accent, 0.16F), mix(PANEL_BG, accent, 0.04F));
        Gui.drawRect(left + 6, top + height - 1, right - 6, top + height, alpha(accent, 0.55F));
    }

    public static void card(int left, int top, int right, int bottom, boolean hovered, boolean selected, int accent) {
        int border = selected ? accent : hovered ? mix(PANEL_BORDER, accent, 0.55F) : PANEL_BORDER;
        int bgTop = selected ? mix(PANEL_BG_LIGHT, accent, 0.18F) : hovered ? PANEL_BG_LIGHT : PANEL_BG;
        roundedRect(left, top, right, bottom, 4, border);
        roundedRect(left + 1, top + 1, right - 1, bottom - 1, 3, bgTop);
        if (selected) {
            Gui.drawRect(left + 3, top + 1, right - 3, top + 2, accent);
        } else if (hovered) {
            Gui.drawRect(left + 3, top + 1, right - 3, top + 2, alpha(accent, 0.4F));
        }
    }

    public static void divider(int left, int right, int y, int accent) {
        gradientRect(left, y, right, y + 1, alpha(accent, 0.0F), alpha(accent, 0.65F));
    }

    public static void progressBar(int left, int top, int width, int height, float progress, int color) {
        roundedRect(left, top, left + width, top + height, height / 2, 0xFF11161C);
        int fill = Math.round(width * Math.max(0.0F, Math.min(1.0F, progress)));
        if (fill > 1) {
            roundedRect(left + 1, top + 1, left + Math.max(2, fill - 1), top + height - 1, Math.max(0, (height - 2) / 2), color);
            Gui.drawRect(left + 2, top + 1, left + Math.max(3, fill - 2), top + 2, alpha(0xFFFFFFFF, 0.22F));
        }
    }

    public static void scrollbar(int x, int top, int bottom, float scroll, float view, float total) {
        int height = bottom - top;
        roundedRect(x, top, x + 3, bottom, 1, 0x55000000);
        if (total <= view || total <= 0) {
            return;
        }
        int thumb = Math.max(12, Math.round(height * (view / total)));
        int travel = height - thumb;
        int y = top + Math.round(travel * Math.max(0.0F, Math.min(1.0F, scroll / Math.max(1.0F, total - view))));
        roundedRect(x, y, x + 3, y + thumb, 1, PANEL_BORDER_LIGHT);
    }

    public static void drawScaledCentered(FontRenderer font, String text, int centerX, int y, float scale, int color) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(centerX, y, 0.0F);
        GlStateManager.scale(scale, scale, 1.0F);
        font.drawString(text, -font.getStringWidth(text) / 2, 0, color);
        GlStateManager.popMatrix();
    }

    public static void drawScaled(FontRenderer font, String text, int x, int y, float scale, int color) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0.0F);
        GlStateManager.scale(scale, scale, 1.0F);
        font.drawString(text, 0, 0, color);
        GlStateManager.popMatrix();
    }

    public static List<String> wrap(FontRenderer font, String text, int maxWidth) {
        List<String> lines = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return lines;
        }
        for (String paragraph : text.split("\n", -1)) {
            if (paragraph.isEmpty()) {
                lines.add("");
            } else {
                lines.addAll(font.listFormattedStringToWidth(paragraph, Math.max(10, maxWidth)));
            }
        }
        return lines;
    }

    /** 绘制现代风格悬浮提示卡片。 */
    public static void tooltip(GuiScreen screen, FontRenderer font, List<String> lines, int mouseX, int mouseY) {
        if (lines == null || lines.isEmpty()) {
            return;
        }
        int lineHeight = 10;
        int width = 0;
        for (String line : lines) {
            width = Math.max(width, font.getStringWidth(line));
        }
        width += 10;
        int height = lines.size() * lineHeight + 7;
        int x = mouseX + 10;
        int y = mouseY - 6;
        if (x + width > screen.width - 4) {
            x = screen.width - width - 4;
        }
        if (y + height > screen.height - 4) {
            y = screen.height - height - 4;
        }
        if (x < 4) {
            x = 4;
        }
        if (y < 4) {
            y = 4;
        }
        roundedRect(x + 1, y + 2, x + width + 1, y + height + 2, 4, PANEL_SHADOW);
        roundedRect(x, y, x + width, y + height, 4, PANEL_BORDER_LIGHT);
        roundedRect(x + 1, y + 1, x + width - 1, y + height - 1, 3, 0xF4182028);
        for (int i = 0; i < lines.size(); i++) {
            font.drawString(lines.get(i), x + 5, y + 4 + i * lineHeight, 0xFFF2F6FA);
        }
    }

    public static void enableScissor(int x, int y, int width, int height) {
        Minecraft mc = Minecraft.getMinecraft();
        ScaledResolution resolution = new ScaledResolution(mc);
        int scale = resolution.getScaleFactor();
        int displayHeight = mc.displayHeight;
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(x * scale, displayHeight - (y + height) * scale, width * scale, height * scale);
    }

    public static void disableScissor() {
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }

    public static void drawVignette(GuiScreen screen, int color) {
        gradientRect(0, 0, screen.width, 28, color, 0x00000000);
        gradientRect(0, screen.height - 28, screen.width, screen.height, 0x00000000, color);
        gradientRect(0, 0, 22, screen.height, color, 0x00000000);
        gradientRect(screen.width - 22, 0, screen.width, screen.height, 0x00000000, color);
    }
}
