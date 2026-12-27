package mca.client.gui;

import mca.client.gui.component.McaModernButton;
import mca.core.MCA;
import mca.core.forge.NetMCA;
import mca.enums.EnumGender;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * 26.2 DestinyScreen 的完整 1.12.2 版本：角色确认 -> 目的地卡片 -> 逐段命运故事动画。
 */
@SideOnly(Side.CLIENT)
public class GuiDestiny extends GuiScreen {
    private static final ResourceLocation LOGO_TEXTURE = new ResourceLocation("mca:textures/banner.png");

    private static final Destination[] DESTINATIONS = {
            new Destination("village", new ItemStack(Items.EMERALD), "gui.destiny.village.desc"),
            new Destination("stronghold", new ItemStack(Items.ENDER_EYE), "gui.destiny.stronghold.desc"),
            new Destination("temple", new ItemStack(Items.GOLD_INGOT), "gui.destiny.temple.desc"),
            new Destination("mineshaft", new ItemStack(Items.IRON_PICKAXE), "gui.destiny.mineshaft.desc"),
            new Destination("mansion", new ItemStack(Items.IRON_SWORD), "gui.destiny.mansion.desc"),
            new Destination("monument", new ItemStack(Items.PRISMARINE_SHARD), "gui.destiny.monument.desc")
    };

    private String playerName;
    private EnumGender genderPreference;
    private GuiTextField nameField;
    private McaModernButton maleButton;
    private McaModernButton femaleButton;
    private McaModernButton anyButton;
    private McaModernButton acceptButton;
    private McaModernButton nextButton;
    private McaModernButton backButton;
    private String page = "intro";
    private int hoverDestination = -1;
    private Destination chosen;
    private final List<String> story = new ArrayList<>();
    private int storyIndex;
    private long pageOpenedAt;
    private long storyLineAt;
    private boolean teleported;
    private float introX;
    private float introY;

    private static final class Destination {
        final String key;
        final ItemStack icon;
        final String descKey;

        Destination(String key, ItemStack icon, String descKey) {
            this.key = key;
            this.icon = icon;
            this.descKey = descKey;
        }
    }

    public GuiDestiny(String playerName, EnumGender genderPreference) {
        this.playerName = playerName == null ? "" : playerName;
        this.genderPreference = genderPreference == null ? EnumGender.UNASSIGNED : genderPreference;
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        buttonList.clear();
        if (nameField == null) {
            nameField = new GuiTextField(0, fontRenderer, width / 2 - 92, height / 2 - 18, 184, 20);
            nameField.setMaxStringLength(32);
            nameField.setText(playerName);
            nameField.setFocused(true);
        } else {
            nameField.x = width / 2 - 92;
            nameField.y = height / 2 - 18;
        }
        rebuildForPage();
    }

    private void rebuildForPage() {
        buttonList.clear();
        if (page.equals("intro")) {
            maleButton = new McaModernButton(10, width / 2 - 136, height / 2 + 12, 86, 20, I18n.format("gui.button.male"));
            femaleButton = new McaModernButton(11, width / 2 - 43, height / 2 + 12, 86, 20, I18n.format("gui.button.female"));
            anyButton = new McaModernButton(12, width / 2 + 50, height / 2 + 12, 86, 20, I18n.format("gui.label.destiny.any"));
            maleButton.accent(McaUi.ACCENT_BLUE);
            femaleButton.accent(McaUi.ACCENT);
            anyButton.accent(McaUi.ACCENT_GREEN);
            buttonList.add(maleButton);
            buttonList.add(femaleButton);
            buttonList.add(anyButton);
            acceptButton = new McaModernButton(13, width / 2 - 48, height / 2 + 48, 96, 22, I18n.format("gui.button.accept"));
            acceptButton.accent(McaUi.ACCENT_GREEN);
            acceptButton.enabled = !nameField.getText().trim().isEmpty();
            buttonList.add(acceptButton);
            McaModernButton close = new McaModernButton(100, width / 2 - 48, height / 2 + 76, 96, 20, I18n.format("gui.button.cancel"));
            close.accent(McaUi.ACCENT_RED);
            buttonList.add(close);
        } else if (page.equals("destiny")) {
            backButton = new McaModernButton(101, panelLeft() + 10, panelBottom() - 28, 60, 20, I18n.format("gui.button.back"));
            backButton.accent(McaUi.ACCENT_BLUE);
            buttonList.add(backButton);
        } else if (page.equals("story")) {
            nextButton = new McaModernButton(20, width / 2 - 54, panelBottom() - 32, 108, 22, I18n.format("gui.destiny.next"));
            nextButton.accent(McaUi.ACCENT_GREEN);
            buttonList.add(nextButton);
            backButton = new McaModernButton(101, panelLeft() + 10, panelBottom() - 28, 60, 20, I18n.format("gui.button.back"));
            backButton.accent(McaUi.ACCENT_BLUE);
            buttonList.add(backButton);
        }
    }

    private int panelLeft() {
        return Math.max(8, width / 2 - Math.min(210, width / 2 - 12));
    }

    private int panelRight() {
        return width - panelLeft();
    }

    private int panelTop() {
        return Math.max(8, height / 2 - Math.min(122, height / 2 - 8));
    }

    private int panelBottom() {
        return height - panelTop();
    }

    private void setPage(String next) {
        this.page = next;
        this.pageOpenedAt = System.currentTimeMillis();
        rebuildForPage();
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id == 100) {
            mc.displayGuiScreen(null);
            return;
        }
        if (button.id == 10) {
            genderPreference = EnumGender.MALE;
            return;
        }
        if (button.id == 11) {
            genderPreference = EnumGender.FEMALE;
            return;
        }
        if (button.id == 12) {
            genderPreference = EnumGender.UNASSIGNED;
            return;
        }
        if (button.id == 13) {
            playerName = nameField.getText().trim();
            setPage("destiny");
            return;
        }
        if (button.id == 101) {
            if (page.equals("story")) {
                setPage("destiny");
            } else if (page.equals("destiny")) {
                setPage("intro");
            }
            return;
        }
        if (button.id == 20) {
            storyIndex++;
            storyLineAt = System.currentTimeMillis();
            if (storyIndex < story.size()) {
                rebuildForPage();
            } else {
                if (!teleported && chosen != null) {
                    NetMCA.INSTANCE.sendToServer(new NetMCA.DestinyTeleport(chosen.key, playerName, genderPreference.getId()));
                    teleported = true;
                }
                mc.displayGuiScreen(null);
            }
            return;
        }
        if (button.id >= 0 && button.id < DESTINATIONS.length) {
            chooseDestination(button.id);
        }
    }

    private String formatOr(String key, String fallbackKey) {
        String localized = I18n.format(key);
        if (localized.equals(key)) {
            return I18n.format(fallbackKey);
        }
        return localized;
    }

    private void chooseDestination(int index) {
        if (index < 0 || index >= DESTINATIONS.length) {
            return;
        }
        chosen = DESTINATIONS[index];
        story.clear();
        story.add(formatOr("destiny.story.reason/1", "gui.destiny.story.reason"));
        story.add(formatOr("destiny.story.travelling/1", "gui.destiny.story.travel"));
        String key = "destiny.story." + chosen.key + "/1";
        String localized = formatOr(key, chosen.descKey);
        story.add(localized);
        storyIndex = 0;
        storyLineAt = System.currentTimeMillis();
        setPage("story");
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        if (nameField != null) {
            nameField.updateCursorCounter();
            if (acceptButton != null) {
                acceptButton.enabled = !nameField.getText().trim().isEmpty();
            }
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            if (page.equals("story")) {
                setPage("destiny");
            } else if (page.equals("destiny")) {
                setPage("intro");
            } else {
                mc.displayGuiScreen(null);
            }
            return;
        }
        if (page.equals("intro") && nameField != null) {
            if (keyCode == Keyboard.KEY_RETURN && acceptButton != null && acceptButton.enabled) {
                actionPerformed(acceptButton);
                return;
            }
            if (nameField.textboxKeyTyped(typedChar, keyCode)) {
                playerName = nameField.getText();
                return;
            }
        }
        if (page.equals("story")) {
            if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_SPACE) {
                if (nextButton != null) {
                    actionPerformed(nextButton);
                }
                return;
            }
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        if (mouseButton == 0) {
            if (page.equals("intro") && nameField != null) {
                nameField.mouseClicked(mouseX, mouseY, mouseButton);
            } else if (page.equals("destiny")) {
                int index = destinationAt(mouseX, mouseY);
                if (index >= 0) {
                    chooseDestination(index);
                }
            }
        }
    }

    private int destinationAt(int mouseX, int mouseY) {
        int columns = 3;
        int rows = 2;
        int gap = 8;
        int innerLeft = panelLeft() + 14;
        int innerRight = panelRight() - 14;
        int top = panelTop() + 44;
        int bottom = panelBottom() - 38;
        int cardW = (innerRight - innerLeft - gap * (columns - 1)) / columns;
        int cardH = (bottom - top - gap * (rows - 1)) / rows;
        for (int i = 0; i < DESTINATIONS.length; i++) {
            int col = i % columns;
            int row = i / columns;
            int x = innerLeft + col * (cardW + gap);
            int y = top + row * (cardH + gap);
            if (mouseX >= x && mouseX < x + cardW && mouseY >= y && mouseY < y + cardH) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        long now = System.currentTimeMillis();
        float elapsed = Math.min(1.0F, (now - pageOpenedAt) / 280.0F);
        float appear = McaUi.easeOutCubic(elapsed);
        drawAtmosphere(now, partialTicks);
        if (page.equals("intro")) {
            drawIntro(mouseX, mouseY, appear);
            introX = mouseX;
            introY = mouseY;
        } else if (page.equals("destiny")) {
            drawDestinationPage(mouseX, mouseY, appear);
        } else {
            drawStoryPage(appear);
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void drawAtmosphere(long now, float partialTicks) {
        McaUi.gradientRect(0, 0, width, height, 0xF0141C26, 0xF0060A12);
        int glow = 0x3358A8D8;
        int centerX = width / 2;
        int centerY = height / 2;
        for (int ring = 0; ring < 3; ring++) {
            float p = ((now / 14000.0F) + ring / 3.0F) % 1.0F;
            int radius = 70 + ring * 46;
            int alpha = (int) (38 * (1.0F - p));
            McaUi.roundedRect(centerX - radius, centerY - radius / 2, centerX + radius, centerY + radius / 2,
                    radius / 2, (alpha << 24) | 0x62C6FF);
        }
        for (int i = 0; i < 46; i++) {
            float seed = i * 37.71F;
            int x = (int) ((Math.sin(seed) * 0.5F + 0.5F) * width);
            int baseY = (int) ((Math.cos(seed * 1.73F) * 0.5F + 0.5F) * height);
            int drift = (int) ((now / 62L + i * 13L) % (height + 20)) - 10;
            int y = (baseY + drift) % Math.max(1, height);
            float twinkle = 0.55F + 0.45F * (float) Math.sin(now / 380.0F + i);
            int star = McaUi.alpha(0x9FD8FF, 0.25F + twinkle * 0.55F);
            int size = (i % 5 == 0) ? 2 : 1;
            McaUi.roundedRect(x, y, x + size, y + size, 0, star);
        }
        McaUi.drawVignette(this, 0x99101820);
    }

    private void drawIntro(int mouseX, int mouseY, float appear) {
        int panelW = Math.min(320, width - 24);
        int panelH = Math.min(214, height - 20);
        int left = (width - panelW) / 2;
        int top = (height - panelH) / 2;
        int slide = (int) ((1.0F - appear) * 20);
        McaUi.panel(left, top + slide, left + panelW, top + panelH + slide, McaUi.ACCENT);

        if (fontRenderer != null) {
            try {
                mc.getTextureManager().bindTexture(LOGO_TEXTURE);
                GlStateManager.enableBlend();
                GlStateManager.color(1.0F, 1.0F, 1.0F, 0.95F * appear);
                drawScaledModalTexturedRect(left + panelW / 2 - 110, top + slide - 22, 220, 110, 1024, 512);
                GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
                GlStateManager.disableBlend();
            } catch (RuntimeException ignored) {
            }
        }

        drawCenteredString(fontRenderer, I18n.format("gui.destiny.whoareyou"), width / 2, top + slide + 20, 0xFFFFF4D6);
        drawCenteredString(fontRenderer, I18n.format("gui.title.destiny"), width / 2, top + slide + 34, 0xFF8FA8BD);

        nameField.y = height / 2 - 18 + slide;
        nameField.drawTextBox();
        if (nameField.getText().isEmpty()) {
            fontRenderer.drawString(I18n.format("gui.setup.name.placeholder"), nameField.x + 4, nameField.y + 6, 0xFF7C8A99);
        }

        drawCenteredString(fontRenderer, I18n.format("gui.label.choose_preference"), width / 2, height / 2 + 2 + slide, 0xFFB9C8D6);
        if (maleButton != null) {
            maleButton.y = height / 2 + 14 + slide;
            femaleButton.y = maleButton.y;
            anyButton.y = maleButton.y;
            maleButton.selected(genderPreference == EnumGender.MALE);
            femaleButton.selected(genderPreference == EnumGender.FEMALE);
            anyButton.selected(genderPreference == EnumGender.UNASSIGNED);
            acceptButton.y = height / 2 + 50 + slide;
        }
        if (acceptButton != null) {
            acceptButton.x = width / 2 - 48;
            acceptButton.y = height / 2 + 50 + slide;
        }
        for (GuiButton button : buttonList) {
            if (button.id == 100) {
                button.x = width / 2 - 48;
                button.y = height / 2 + 78 + slide;
            }
        }
        drawCenteredString(fontRenderer, I18n.format("gui.destiny.intro.hint"), width / 2, top + panelH + slide - 16, 0xFF7C8A99);
    }

    private void drawScaledModalTexturedRect(int x, int y, int width, int height, int textureWidth, int textureHeight) {
        float f = 1.0F / textureWidth;
        float f1 = 1.0F / textureHeight;
        net.minecraft.client.renderer.Tessellator tessellator = net.minecraft.client.renderer.Tessellator.getInstance();
        net.minecraft.client.renderer.BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(7, net.minecraft.client.renderer.vertex.DefaultVertexFormats.POSITION_TEX);
        buffer.pos(x, y + height, 0.0D).tex(0.0F, 1.0F).endVertex();
        buffer.pos(x + width, y + height, 0.0D).tex(1.0F, 1.0F).endVertex();
        buffer.pos(x + width, y, 0.0D).tex(1.0F, 0.0F).endVertex();
        buffer.pos(x, y, 0.0D).tex(0.0F, 0.0F).endVertex();
        tessellator.draw();
    }

    private void drawDestinationPage(int mouseX, int mouseY, float appear) {
        int left = panelLeft();
        int right = panelRight();
        int top = panelTop();
        int bottom = panelBottom();
        McaUi.panel(left, top, right, bottom, McaUi.ACCENT_BLUE);
        McaUi.header(left, top, right, 32, McaUi.ACCENT_BLUE);
        McaUi.drawScaledCentered(fontRenderer, I18n.format("gui.destiny.journey"), width / 2, top + 10, 1.25F, 0xFFFFF4D6);
        drawCenteredString(fontRenderer, I18n.format("gui.label.destiny"), width / 2, top + 34, 0xFF8FA8BD);

        int columns = 3;
        int rows = 2;
        int gap = 8;
        int innerLeft = left + 14;
        int innerRight = right - 14;
        int gridTop = top + 46;
        int gridBottom = bottom - 38;
        int cardW = (innerRight - innerLeft - gap * (columns - 1)) / columns;
        int cardH = (gridBottom - gridTop - gap * (rows - 1)) / rows;
        hoverDestination = destinationAt(mouseX, mouseY);
        float pulse = 0.82F + 0.18F * (float) Math.sin(System.currentTimeMillis() / 360.0F);

        for (int i = 0; i < DESTINATIONS.length; i++) {
            Destination destination = DESTINATIONS[i];
            int col = i % columns;
            int row = i / columns;
            float stagger = McaUi.easeOutCubic(Math.min(1.0F, Math.max(0.0F, (appear * 1.6F) - i * 0.08F)));
            int x = innerLeft + col * (cardW + gap);
            int y = gridTop + row * (cardH + gap) + (int) ((1.0F - stagger) * 12);
            boolean hovered = i == hoverDestination;
            McaUi.roundedRect(x, y, x + cardW, y + cardH, 5, hovered ? McaUi.ACCENT_BLUE : McaUi.PANEL_BORDER);
            McaUi.roundedRect(x + 1, y + 1, x + cardW - 1, y + cardH - 1, 4,
                    hovered ? McaUi.mix(McaUi.PANEL_BG_LIGHT, McaUi.ACCENT_BLUE, 0.22F) : McaUi.PANEL_BG_LIGHT);
            if (hovered) {
                McaUi.roundedRect(x + 5, y + 1, x + cardW - 5, y + 2, 0, McaUi.alpha(McaUi.ACCENT_BLUE, 0.7F * pulse));
            }
            RenderHelper.enableGUIStandardItemLighting();
            mc.getRenderItem().renderItemAndEffectIntoGUI(destination.icon, x + cardW / 2 - 8, y + 8);
            RenderHelper.disableStandardItemLighting();
            String label = I18n.format("gui.button.destiny." + destination.key);
            drawCenteredString(fontRenderer, fontRenderer.trimStringToWidth(label, cardW - 8), x + cardW / 2, y + 28,
                    hovered ? 0xFFFFF4D6 : 0xFFE6EEF4);
            List<String> descLines = McaUi.wrap(fontRenderer, I18n.format(destination.descKey), cardW - 10);
            int descY = y + 40;
            for (int line = 0; line < Math.min(2, descLines.size()); line++) {
                drawCenteredString(fontRenderer, descLines.get(line), x + cardW / 2, descY, hovered ? 0xFFA9CCE0 : 0xFF7C8A99);
                descY += 9;
            }
        }

        if (hoverDestination >= 0) {
            Destination destination = DESTINATIONS[hoverDestination];
            List<String> tooltip = new ArrayList<>();
            tooltip.add(I18n.format("gui.button.destiny." + destination.key));
            tooltip.addAll(McaUi.wrap(fontRenderer, I18n.format(destination.descKey), 180));
            tooltip.add(I18n.format("gui.destiny.select.hint"));
            McaUi.tooltip(this, fontRenderer, tooltip, mouseX, mouseY);
        }
        drawCenteredString(fontRenderer, I18n.format("gui.label.destiny"), width / 2, bottom - 19, 0xFF607080);
    }

    private void drawStoryPage(float appear) {
        int left = panelLeft();
        int right = panelRight();
        int top = panelTop();
        int bottom = panelBottom();
        McaUi.panel(left, top, right, bottom, McaUi.ACCENT);
        McaUi.header(left, top, right, 28, McaUi.ACCENT);
        drawCenteredString(fontRenderer, I18n.format("gui.button.destiny." + (chosen == null ? "village" : chosen.key)),
                width / 2, top + 10, 0xFFFFF4D6);

        if (storyIndex < story.size()) {
            String text = story.get(storyIndex);
            long elapsed = System.currentTimeMillis() - storyLineAt;
            int visibleChars = (int) Math.min(text.length(), elapsed / 22L);
            String visible = text.substring(0, Math.max(0, visibleChars));
            List<String> wrapped = McaUi.wrap(fontRenderer, visible + (visibleChars < text.length() ? "_" : ""), right - left - 36);
            int textY = top + 52;
            McaUi.roundedRect(left + 14, top + 36, right - 14, bottom - 46, 4, 0x66101820);
            for (String line : wrapped) {
                drawCenteredString(fontRenderer, line, width / 2, textY, 0xFFF2F6FA);
                textY += 12;
            }
        }

        int dots = story.size();
        int dotStart = width / 2 - (dots * 10) / 2;
        for (int i = 0; i < dots; i++) {
            int color = i <= storyIndex ? McaUi.ACCENT : 0xFF40505F;
            McaUi.roundedRect(dotStart + i * 10, bottom - 16, dotStart + i * 10 + 6, bottom - 12, 2, color);
        }
        if (nextButton != null) {
            boolean last = storyIndex >= story.size() - 1;
            nextButton.displayString = last ? I18n.format("gui.destiny.begin") : I18n.format("gui.destiny.next");
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return true;
    }
}
