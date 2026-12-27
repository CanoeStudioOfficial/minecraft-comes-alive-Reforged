package mca.client.gui;

import mca.client.gui.component.McaModernButton;
import mca.core.MCA;
import mca.core.forge.NetMCA;
import mca.entity.EntityVillagerMCA;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.List;

import static mca.entity.EntityVillagerMCA.*;

/**
 * 26.2 WhistleScreen 的现代版本：加载动画、家庭卡片轮播、3D 预览与拨号反馈。
 */
@SideOnly(Side.CLIENT)
public class GuiWhistle extends GuiScreen {
    private EntityVillagerMCA dummyHuman;
    private List<NBTTagCompound> villagerDataList;

    private McaModernButton selectionLeftButton;
    private McaModernButton selectionRightButton;
    private McaModernButton callButton;
    private McaModernButton exitButton;
    private int loadingAnimationTicks;
    private int selectedIndex;
    private long openedAt;
    private float previewYawOffset;
    private boolean draggingPreview;
    private int dragLastX;
    private long callStartAt;

    @Override
    public void updateScreen() {
        super.updateScreen();
        if (loadingAnimationTicks != -1) {
            loadingAnimationTicks++;
            if (loadingAnimationTicks >= 20) {
                loadingAnimationTicks = 0;
            }
        }
    }

    @Override
    public void initGui() {
        buttonList.clear();
        int cx = width / 2;
        int cy = height / 2;
        int panelW = Math.min(280, width - 16);
        int panelH = Math.min(218, height - 16);
        int left = cx - panelW / 2;
        int bottom = cy + panelH / 2;
        selectionLeftButton = new McaModernButton(1, left + 10, bottom - 72, 22, 18, "<").accent(McaUi.ACCENT_BLUE).compact(true);
        selectionRightButton = new McaModernButton(2, left + panelW - 32, bottom - 72, 22, 18, ">").accent(McaUi.ACCENT_BLUE).compact(true);
        callButton = new McaModernButton(4, cx - 72, bottom - 24, 70, 18, MCA.getLocalizer().localize("gui.button.call")).accent(McaUi.ACCENT_GREEN);
        exitButton = new McaModernButton(6, cx + 2, bottom - 24, 70, 18, MCA.getLocalizer().localize("gui.button.exit")).accent(McaUi.ACCENT_RED);
        selectionLeftButton.enabled = false;
        selectionRightButton.enabled = false;
        callButton.enabled = false;
        buttonList.add(selectionLeftButton);
        buttonList.add(selectionRightButton);
        buttonList.add(callButton);
        buttonList.add(exitButton);
        openedAt = System.currentTimeMillis();
        NetMCA.INSTANCE.sendToServer(new NetMCA.GetFamily());
        updateButtonStates();
    }

    private void updateButtonStates() {
        boolean hasData = villagerDataList != null && !villagerDataList.isEmpty();
        if (selectionLeftButton != null) {
            selectionLeftButton.enabled = hasData && villagerDataList.size() > 1;
            selectionRightButton.enabled = hasData && villagerDataList.size() > 1;
            callButton.enabled = hasData;
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    protected void actionPerformed(GuiButton guibutton) throws IOException {
        if (guibutton == exitButton || guibutton.id == 6) {
            mc.displayGuiScreen(null);
            return;
        }
        if (villagerDataList != null && !villagerDataList.isEmpty()) {
            if (guibutton.id == 1) {
                selectedIndex = selectedIndex <= 1 ? villagerDataList.size() : selectedIndex - 1;
                onSelectionChanged();
            } else if (guibutton.id == 2) {
                selectedIndex = selectedIndex >= villagerDataList.size() ? 1 : selectedIndex + 1;
                onSelectionChanged();
            } else if (guibutton.id == 4) {
                NBTTagCompound data = villagerDataList.get(selectedIndex - 1);
                NetMCA.INSTANCE.sendToServer(new NetMCA.CallToPlayer(data.getUniqueId("uuid")));
                callStartAt = System.currentTimeMillis();
            }
        }
    }

    private void onSelectionChanged() {
        if (villagerDataList == null || villagerDataList.isEmpty()) {
            return;
        }
        NBTTagCompound data = villagerDataList.get(Math.max(0, Math.min(villagerDataList.size() - 1, selectedIndex - 1)));
        if (dummyHuman != null) {
            updateDummyVillagerWithData(data);
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(null);
            return;
        }
        if ((keyCode == Keyboard.KEY_LEFT || keyCode == Keyboard.KEY_RIGHT) && villagerDataList != null && villagerDataList.size() > 1) {
            actionPerformed(keyCode == Keyboard.KEY_LEFT ? selectionLeftButton : selectionRightButton);
            return;
        }
        if (keyCode == Keyboard.KEY_RETURN && callButton != null && callButton.enabled) {
            actionPerformed(callButton);
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (mouseButton == 0 && dummyHuman != null && mouseX >= width / 2 - 70 && mouseX <= width / 2 + 70
                && mouseY >= height / 2 - 86 && mouseY <= height / 2 + 24) {
            draggingPreview = true;
            dragLastX = mouseX;
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        if (draggingPreview && clickedMouseButton == 0) {
            previewYawOffset += (mouseX - dragLastX) * 3.5F;
            dragLastX = mouseX;
        }
        super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        draggingPreview = false;
        super.mouseReleased(mouseX, mouseY, state);
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0 && villagerDataList != null && villagerDataList.size() > 1) {
            if (wheel > 0) {
                actionPerformed(selectionLeftButton);
            } else {
                actionPerformed(selectionRightButton);
            }
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        long now = System.currentTimeMillis();
        float appear = McaUi.easeOutCubic(Math.min(1.0F, (now - openedAt) / 280.0F));
        McaUi.gradientRect(0, 0, width, height, 0xEE141C25, 0xEE070B11);
        drawAmbient(now);
        McaUi.drawVignette(this, 0x99101820);

        int panelW = Math.min(280, width - 16);
        int panelH = Math.min(218, height - 16);
        int left = width / 2 - panelW / 2;
        int top = height / 2 - panelH / 2;
        int right = left + panelW;
        int bottom = top + panelH;
        int slide = (int) ((1.0F - appear) * 16);
        McaUi.panel(left, top + slide, right, bottom + slide, McaUi.ACCENT);
        McaUi.header(left, top + slide, right, 26, McaUi.ACCENT);
        McaUi.drawScaledCentered(fontRenderer, MCA.getLocalizer().localize("gui.title.whistle"), width / 2, top + slide + 8, 1.15F, 0xFFFFF4D6);

        if (loadingAnimationTicks != -1) {
            drawLoadingAnimation(now, top + slide + panelH / 2);
            drawCenteredString(fontRenderer, MCA.getLocalizer().localize("gui.whistle.loading"), width / 2,
                    top + slide + panelH / 2 + 32, 0xFFB9C8D6);
        } else if (villagerDataList == null || villagerDataList.isEmpty()) {
            drawCenteredString(fontRenderer, MCA.getLocalizer().localize("gui.whistle.nofamily"), width / 2,
                    top + slide + panelH / 2, 0xFF8FA8BD);
        } else {
            NBTTagCompound data = villagerDataList.get(Math.max(0, Math.min(villagerDataList.size() - 1, selectedIndex - 1)));
            // 名字卡片
            int nameLeft = left + 38;
            int nameRight = right - 38;
            int nameY = bottom - 76 + slide;
            McaUi.card(nameLeft, nameY, nameRight, nameY + 22, true, false, McaUi.ACCENT);
            String name = data.getString("name");
            if (name.isEmpty()) {
                name = MCA.getLocalizer().localize("gui.whistle.unknown");
            }
            fontRenderer.drawStringWithShadow(name, width / 2 - fontRenderer.getStringWidth(name) / 2, nameY + 7, 0xFFFFE9A8);

            // 预览
            if (dummyHuman != null) {
                drawDummyVillager(now, appear);
            }
            // 关系信息
            String sub = buildSubtitle(data);
            drawCenteredString(fontRenderer, fontRenderer.trimStringToWidth(sub, panelW - 30), width / 2,
                    top + slide + 36, 0xFF8FA8BD);

            // 页码点
            int pages = villagerDataList.size();
            int dots = Math.min(pages, 9);
            int dotX = width / 2 - (dots * 7) / 2;
            int dotY = bottom - 43 + slide;
            for (int i = 0; i < dots; i++) {
                boolean active = dots == pages ? i == selectedIndex - 1 : i == (selectedIndex - 1) * dots / pages;
                McaUi.roundedRect(dotX + i * 7, dotY, dotX + i * 7 + 4, dotY + 4, 2,
                        active ? McaUi.ACCENT : 0xFF3C4A58);
            }
            drawCenteredString(fontRenderer, selectedIndex + " / " + pages, width / 2, dotY - 11, 0xFF7C8A99);

            for (GuiButton button : buttonList) {
                button.y = bottom - 24 + slide;
            }
            selectionLeftButton.y = bottom - 72 + slide;
            selectionRightButton.y = bottom - 72 + slide;
        }
        if (callStartAt > 0 && now - callStartAt < 900) {
            float t = (now - callStartAt) / 900.0F;
            drawCenteredString(fontRenderer, MCA.getLocalizer().localize("gui.whistle.called"), width / 2,
                    bottom - 8, McaUi.alpha(0xFFD8F5E2, 1.0F - t));
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private String buildSubtitle(NBTTagCompound data) {
        String ageText = dummyHuman != null && dummyHuman.isChild()
                ? MCA.getLocalizer().localize("gui.label.child") : MCA.getLocalizer().localize("gui.label.adult");
        if (data.hasKey("spouseName") && !data.getString("spouseName").isEmpty()) {
            return ageText + "  ·  " + MCA.getLocalizer().localize("gui.label.married", data.getString("spouseName"));
        }
        return ageText;
    }

    private void drawAmbient(long now) {
        for (int i = 0; i < 32; i++) {
            float seed = i * 29.3F;
            int x = (int) ((Math.sin(seed) * 0.5F + 0.5F) * width);
            int base = (int) ((Math.cos(seed * 1.4F) * 0.5F + 0.5F) * height);
            int y = (base + (int) ((now / 70L + i * 15L) % (height + 16))) % Math.max(1, height);
            McaUi.roundedRect(x, y, x + 1, y + 1, 0,
                    McaUi.alpha(0xFFF0C462, 0.18F + 0.25F * (float) Math.sin(now / 500.0F + i)));
        }
    }

    private void drawLoadingAnimation(long now, int centerY) {
        int cx = width / 2;
        for (int ring = 0; ring < 3; ring++) {
            float progress = ((now / 900.0F) + ring / 3.0F) % 1.0F;
            int radius = 12 + Math.round(progress * 20);
            int alpha = (int) (160 * (1.0F - progress));
            McaUi.roundedRect(cx - radius, centerY - radius, cx + radius, centerY + radius, radius,
                    (alpha << 24) | (0xF0C462 & 0xFFFFFF));
            McaUi.roundedRect(cx - radius + 2, centerY - radius + 2, cx + radius - 2, centerY + radius - 2, radius,
                    0xFF1A222A);
        }
    }

    private void drawDummyVillager(long now, float appear) {
        int posX = width / 2;
        int posY = height / 2 + 36;
        float idle = 0.0F;
        GlStateManager.color(1.0F, 1.0F, 1.0F, Math.max(0.0F, appear));
        GlStateManager.pushMatrix();
        try {
            GuiInventory.drawEntityOnScreen(posX, posY, 58, Math.round(previewYawOffset) + 30, 0, dummyHuman);
        } catch (RuntimeException ignored) {
        }
        GlStateManager.popMatrix();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        // 底座光环
        int ring = (int) (2 + Math.sin(now / 400.0) * 1.5F);
        McaUi.roundedRect(posX - 30 - ring, posY - 2, posX + 30 + ring, posY + 2, 2, 0x44F0C462);
    }

    public void setVillagerDataList(List<NBTTagCompound> dataList) {
        this.villagerDataList = dataList;
        this.loadingAnimationTicks = -1;
        this.selectedIndex = 1;
        if (dataList != null && !dataList.isEmpty()) {
            try {
                NBTTagCompound firstData = dataList.get(0);
                dummyHuman = new EntityVillagerMCA(Minecraft.getMinecraft().world);
                updateDummyVillagerWithData(firstData);
            } catch (RuntimeException e) {
                dummyHuman = null;
            }
        }
        updateButtonStates();
    }

    private void updateDummyVillagerWithData(NBTTagCompound nbt) {
        dummyHuman.readEntityFromNBT(nbt);
        dummyHuman.setHealth(dummyHuman.getMaxHealth());
        dummyHuman.hurtTime = 0;
        dummyHuman.deathTime = 0;
        dummyHuman.motionX = dummyHuman.motionY = dummyHuman.motionZ = 0.0D;
    }
}
