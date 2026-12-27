package mca.client.gui;

import mca.client.gui.component.McaModernButton;
import mca.core.MCA;
import mca.core.forge.NetMCA;
import mca.entity.EntityVillagerMCA;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 26.2 风格生命法杖界面：已保存村民轮播、3D 预览、信息卡片与复活动画。
 */
@SideOnly(Side.CLIENT)
public class GuiStaffOfLife extends GuiScreen {
    private Map<String, NBTTagCompound> villagerData;
    private McaModernButton reviveButton;
    private McaModernButton backButton;
    private McaModernButton nextButton;
    private McaModernButton closeButton;
    private EntityVillagerMCA dummy;
    private final EntityPlayer player;
    private int index;
    private final List<String> keys = new ArrayList<>();
    private long openedAt;
    private long selectedAt;
    private float yawOffset;
    private boolean dragging;
    private int dragLastX;
    private long reviveAt;

    public GuiStaffOfLife(EntityPlayer player) {
        super();
        this.player = player;
        this.openedAt = System.currentTimeMillis();
    }

    private int panelLeft() {
        return Math.max(8, width / 2 - Math.min(180, width / 2 - 8));
    }

    private int panelRight() {
        return width - panelLeft();
    }

    private int panelTop() {
        return 8;
    }

    private int panelBottom() {
        return height - 8;
    }

    @Override
    public void initGui() {
        NetMCA.INSTANCE.sendToServer(new NetMCA.SavedVillagersRequest());
        buttonList.clear();
        int left = panelLeft();
        int right = panelRight();
        int bottom = panelBottom();
        int navY = Math.max(panelTop() + 92, height / 2 + 46);
        backButton = new McaModernButton(1, left + 12, navY, 22, 18, "<").accent(McaUi.ACCENT_BLUE).compact(true);
        nextButton = new McaModernButton(2, right - 34, navY, 22, 18, ">").accent(McaUi.ACCENT_BLUE).compact(true);
        reviveButton = new McaModernButton(4, width / 2 - 72, bottom - 26, 68, 18, MCA.getLocalizer().localize("gui.button.revive")).accent(McaUi.ACCENT_GREEN);
        closeButton = new McaModernButton(5, width / 2 + 4, bottom - 26, 68, 18, MCA.getLocalizer().localize("gui.button.exit")).accent(McaUi.ACCENT_RED);
        buttonList.add(backButton);
        buttonList.add(nextButton);
        buttonList.add(reviveButton);
        buttonList.add(closeButton);
        updateButtons();
        openedAt = System.currentTimeMillis();
    }

    private void updateButtons() {
        if (villagerData == null) {
            if (reviveButton != null) {
                reviveButton.enabled = false;
                backButton.enabled = false;
                nextButton.enabled = false;
            }
            return;
        }
        boolean has = !keys.isEmpty();
        reviveButton.enabled = has;
        backButton.enabled = has && keys.size() > 1;
        nextButton.enabled = has && keys.size() > 1;
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id == 4) {
            if (!keys.isEmpty() && index >= 0 && index < keys.size()) {
                NetMCA.INSTANCE.sendToServer(new NetMCA.ReviveVillager(UUID.fromString(keys.get(index))));
                reviveAt = System.currentTimeMillis();
            }
        } else if (button.id == 1) {
            selectData(index - 1);
        } else if (button.id == 2) {
            selectData(index + 1);
        } else if (button.id == 5) {
            mc.displayGuiScreen(null);
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(null);
            return;
        }
        if (keys.size() > 1) {
            if (keyCode == Keyboard.KEY_LEFT) {
                selectData(index - 1);
                return;
            }
            if (keyCode == Keyboard.KEY_RIGHT) {
                selectData(index + 1);
                return;
            }
        }
        if (keyCode == Keyboard.KEY_RETURN && reviveButton != null && reviveButton.enabled) {
            actionPerformed(reviveButton);
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (mouseButton == 0 && dummy != null && mouseX >= width / 2 - 70 && mouseX <= width / 2 + 70
                && mouseY >= panelTop() + 30 && mouseY <= panelTop() + 120) {
            dragging = true;
            dragLastX = mouseX;
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        if (dragging && clickedMouseButton == 0) {
            yawOffset += (mouseX - dragLastX) * 3.5F;
            dragLastX = mouseX;
        }
        super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        dragging = false;
        super.mouseReleased(mouseX, mouseY, state);
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0 && keys.size() > 1) {
            selectData(index + (wheel > 0 ? -1 : 1));
        }
    }

    public void setVillagerData(Map<String, NBTTagCompound> data) {
        villagerData = data;
        keys.clear();
        if (data != null && !data.isEmpty()) {
            keys.addAll(data.keySet());
            if (dummy == null) {
                dummy = new EntityVillagerMCA(player.world);
            }
            selectData(0);
        } else {
            dummy = null;
        }
        updateButtons();
    }

    private void updateDummy(NBTTagCompound nbt) {
        dummy.readEntityFromNBT(nbt);
        dummy.setHealth(20.0F);
        dummy.hurtTime = 0;
        dummy.deathTime = 0;
    }

    private void selectData(int i) {
        if (keys.isEmpty()) {
            return;
        }
        if (i < 0) {
            i = keys.size() - 1;
        } else if (i > keys.size() - 1) {
            i = 0;
        }
        index = i;
        selectedAt = System.currentTimeMillis();
        updateDummy(villagerData.get(keys.get(index)));
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        long now = System.currentTimeMillis();
        float appear = McaUi.easeOutCubic(Math.min(1.0F, (now - openedAt) / 280.0F));
        McaUi.gradientRect(0, 0, width, height, 0xEE141C25, 0xEE070B11);
        drawAmbient(now);
        McaUi.drawVignette(this, 0x99101820);

        int left = panelLeft();
        int right = panelRight();
        int top = panelTop();
        int bottom = panelBottom();
        int slide = (int) ((1.0F - appear) * 16);
        McaUi.panel(left, top + slide, right, bottom + slide, McaUi.ACCENT_GREEN);
        McaUi.header(left, top + slide, right, 24, McaUi.ACCENT_GREEN);
        McaUi.drawScaledCentered(fontRenderer, MCA.getLocalizer().localize("gui.title.staffoflife"), width / 2,
                top + 7 + slide, 1.1F, 0xFFFFF4D6);

        if (villagerData == null) {
            drawLoading(now, top + slide, bottom + slide);
        } else if (keys.isEmpty() || dummy == null) {
            McaUi.roundedRect(left + 20, (top + bottom) / 2 - 16 + slide, right - 20, (top + bottom) / 2 + 16 + slide,
                    5, 0x661B232B);
            drawCenteredString(fontRenderer, MCA.getLocalizer().localize("gui.staffoflife.novillagers"),
                    width / 2, (top + bottom) / 2 - 4 + slide, 0xFF8FA8BD);
        } else {
            NBTTagCompound nbt = villagerData.get(keys.get(index));
            // 预览底座
            int posX = width / 2;
            int posY = top + 110 + slide;
            McaUi.roundedRect(posX - 38, posY - 3, posX + 38, posY + 3, 3, 0x77354B5E);
            if (dummy != null) {
                GlStateManager.color(1.0F, 1.0F, 1.0F, Math.max(0.0F, appear));
                try {
                    GuiInventory.drawEntityOnScreen(posX, posY, 56, Math.round(yawOffset) + 30, 0, dummy);
                } catch (RuntimeException ignored) {
                }
                GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            }
            int ring = (int) (2 + Math.sin(now / 380.0) * 1.5F);
            McaUi.roundedRect(posX - 36 - ring, posY - 2, posX + 36 + ring, posY + 2, 2, 0x44F0C462);

            // 名字卡片
            String name = dummy.getDisplayName().getUnformattedText();
            int cardLeft = left + 38;
            int cardRight = right - 38;
            int cardY = posY + 8;
            McaUi.card(cardLeft, cardY, cardRight, cardY + 24, true, false, McaUi.ACCENT);
            String trimmed = fontRenderer.trimStringToWidth(name, cardRight - cardLeft - 12);
            fontRenderer.drawStringWithShadow(trimmed, width / 2 - fontRenderer.getStringWidth(trimmed) / 2, cardY + 5, 0xFFFFE9A8);
            String sub = buildSubtitle(nbt);
            drawCenteredString(fontRenderer, fontRenderer.trimStringToWidth(sub, cardRight - cardLeft - 8),
                    width / 2, cardY + 15, 0xFF8FA8BD);

            // 页码点
            int pages = keys.size();
            int dots = Math.min(pages, 9);
            int dotX = width / 2 - (dots * 7) / 2;
            int dotY = cardY + 32;
            for (int i = 0; i < dots; i++) {
                boolean active = dots == pages ? i == index : i == index * dots / pages;
                McaUi.roundedRect(dotX + i * 7, dotY, dotX + i * 7 + 4, dotY + 4, 2,
                        active ? McaUi.ACCENT_GREEN : 0xFF3C4A58);
            }
            drawCenteredString(fontRenderer, (index + 1) + " / " + keys.size(), width / 2, dotY + 8, 0xFF7C8A99);

            // 按钮位置
            int navY = Math.max(top + 92, height / 2 + 46) + slide;
            backButton.y = navY;
            nextButton.y = navY;
            reviveButton.y = bottom - 26 + slide;
            closeButton.y = bottom - 26 + slide;
            if (now - reviveAt < 900 && reviveAt > 0) {
                float t = (now - reviveAt) / 900.0F;
                drawCenteredString(fontRenderer, MCA.getLocalizer().localize("gui.staffoflife.revived"), width / 2,
                        bottom - 10, McaUi.alpha(0xFFD8F5E2, 1.0F - t));
            }
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private String buildSubtitle(NBTTagCompound nbt) {
        StringBuilder builder = new StringBuilder();
        String profession = nbt == null ? "" : nbt.getString("profession");
        if (profession != null && !profession.isEmpty()) {
            builder.append(profession);
        }
        if (nbt != null && nbt.hasKey("gender")) {
            if (builder.length() > 0) {
                builder.append("  ·  ");
            }
            int gender = nbt.getInteger("gender");
            builder.append(gender == 1 ? MCA.getLocalizer().localize("gui.button.female")
                    : gender == 0 ? MCA.getLocalizer().localize("gui.button.male") : "");
        }
        if (builder.length() == 0) {
            builder.append(MCA.getLocalizer().localize("gui.staffoflife.ready"));
        }
        return builder.toString();
    }

    private void drawLoading(long now, int top, int bottom) {
        int cx = width / 2;
        int cy = (top + bottom) / 2;
        drawCenteredString(fontRenderer, MCA.getLocalizer().localize("gui.whistle.loading"), cx, cy - 14, 0xFFB9C8D6);
        int dots = (int) (now / 220L) % 4;
        StringBuilder spinner = new StringBuilder();
        for (int i = 0; i < 4; i++) {
            spinner.append(i < dots ? '\u25CF' : '\u25CB');
        }
        drawCenteredString(fontRenderer, spinner.toString(), cx, cy + 4, McaUi.ACCENT_GREEN);
    }

    private void drawAmbient(long now) {
        for (int i = 0; i < 28; i++) {
            float seed = i * 25.3F;
            int x = (int) ((Math.sin(seed) * 0.5F + 0.5F) * width);
            int base = (int) ((Math.cos(seed * 1.4F) * 0.5F + 0.5F) * height);
            int y = (base + (int) ((now / 76L + i * 14L) % (height + 14))) % Math.max(1, height);
            McaUi.roundedRect(x, y, x + 1, y + 1, 0,
                    McaUi.alpha(0xFF8EE0A6, 0.14F + 0.20F * (float) Math.sin(now / 560.0F + i)));
        }
    }
}
