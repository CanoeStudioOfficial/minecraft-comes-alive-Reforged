package mca.client.gui;

import mca.api.API;
import mca.client.gui.component.McaModernButton;
import mca.core.MCA;
import mca.core.forge.NetMCA;
import mca.entity.EntityVillagerMCA;
import mca.items.ItemBaby;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 26.2 风格的婴儿命名界面：3D 婴儿预览、推荐名字卡片、随机与确认动画。
 */
@SideOnly(Side.CLIENT)
public class GuiNameBaby extends GuiScreen {
    private final EntityPlayer player;
    private GuiTextField babyNameTextField;
    private McaModernButton doneButton;
    private McaModernButton randomButton;
    private McaModernButton cancelButton;
    private ItemBaby baby;
    private EntityVillagerMCA dummy;
    private final Random random = new Random();
    private final List<String> suggestions = new ArrayList<>();
    private long openedAt;
    private int suggestionHover = -1;

    public GuiNameBaby(EntityPlayer player, ItemStack babyStack) {
        super();
        this.player = player;
        if (babyStack != null && babyStack.getItem() instanceof ItemBaby) {
            this.baby = (ItemBaby) babyStack.getItem();
        }
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        if (babyNameTextField != null) {
            babyNameTextField.updateCursorCounter();
            if (doneButton != null) {
                doneButton.enabled = !babyNameTextField.getText().trim().isEmpty();
            }
            if (dummy != null) {
                dummy.set(EntityVillagerMCA.VILLAGER_NAME, babyNameTextField.getText());
            }
        }
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        buttonList.clear();
        int cx = width / 2;
        int panelW = Math.min(286, width - 16);
        int panelH = Math.min(206, height - 16);
        int left = cx - panelW / 2;
        int bottom = height / 2 + panelH / 2;
        if (babyNameTextField == null) {
            babyNameTextField = new GuiTextField(3, fontRenderer, cx - 88, height / 2 + 8, 176, 18);
            babyNameTextField.setMaxStringLength(32);
            babyNameTextField.setFocused(true);
        }
        babyNameTextField.x = cx - 88;
        babyNameTextField.width = 176;
        doneButton = new McaModernButton(1, cx - 96, bottom - 24, 88, 18, MCA.getLocalizer().localize("gui.button.done")).accent(McaUi.ACCENT_GREEN);
        randomButton = new McaModernButton(2, cx + 8, bottom - 24, 88, 18, MCA.getLocalizer().localize("gui.button.random")).accent(McaUi.ACCENT);
        cancelButton = new McaModernButton(0, left + 8, bottom - 24, 40, 18, "<").accent(McaUi.ACCENT_RED).compact(true);
        doneButton.enabled = babyNameTextField != null && !babyNameTextField.getText().trim().isEmpty();
        buttonList.add(doneButton);
        buttonList.add(randomButton);
        buttonList.add(cancelButton);
        suggestions.clear();
        if (baby != null) {
            for (int i = 0; i < 3; i++) {
                suggestions.add(API.getRandomName(baby.getGender()));
            }
            prepareDummy();
        }
        openedAt = System.currentTimeMillis();
    }

    private void prepareDummy() {
        if (mc.world == null || baby == null) {
            return;
        }
        try {
            dummy = new EntityVillagerMCA(mc.world);
            dummy.set(EntityVillagerMCA.GENDER, baby.getGender().getId());
            dummy.setGrowingAge(-24000);
            dummy.set(EntityVillagerMCA.STARTING_AGE, 0);
            dummy.set(EntityVillagerMCA.VILLAGER_NAME, babyNameTextField.getText());
            dummy.setLocationAndAngles(mc.player == null ? 0 : mc.player.posX,
                    mc.player == null ? 64 : mc.player.posY,
                    mc.player == null ? 0 : mc.player.posZ, 0.0F, 0.0F);
        } catch (RuntimeException e) {
            dummy = null;
        }
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id == 0) {
            mc.displayGuiScreen(null);
            return;
        }
        if (button.id == 1) {
            if (babyNameTextField != null && !babyNameTextField.getText().trim().isEmpty()) {
                NetMCA.INSTANCE.sendToServer(new NetMCA.BabyName(babyNameTextField.getText().trim()));
                mc.displayGuiScreen(null);
            }
            return;
        }
        if (button.id == 2) {
            if (babyNameTextField != null && baby != null) {
                babyNameTextField.setText(API.getRandomName(baby.getGender()));
            }
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(null);
            return;
        }
        if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
            if (doneButton != null && doneButton.enabled) {
                actionPerformed(doneButton);
            }
            return;
        }
        if (babyNameTextField != null && babyNameTextField.textboxKeyTyped(typedChar, keyCode)) {
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        if (mouseButton == 0) {
            if (babyNameTextField != null && babyNameTextField.mouseClicked(mouseX, mouseY, mouseButton)) {
                return;
            }
            int index = suggestionAt(mouseX, mouseY);
            if (index >= 0 && babyNameTextField != null) {
                babyNameTextField.setText(suggestions.get(index));
                babyNameTextField.setFocused(true);
            }
        }
    }

    private int suggestionAt(int mouseX, int mouseY) {
        int cy = height / 2;
        int chipW = 56;
        int total = suggestions.size() * chipW + Math.max(0, suggestions.size() - 1) * 4;
        int startX = width / 2 - total / 2;
        int y = cy + 38;
        for (int i = 0; i < suggestions.size(); i++) {
            int x = startX + i * (chipW + 4);
            if (mouseX >= x && mouseX <= x + chipW && mouseY >= y && mouseY <= y + 14) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        long now = System.currentTimeMillis();
        float appear = McaUi.easeOutCubic(Math.min(1.0F, (now - openedAt) / 260.0F));
        McaUi.gradientRect(0, 0, width, height, 0xEE141C25, 0xEE070B11);
        drawAmbient(now);
        McaUi.drawVignette(this, 0x99101820);

        int cx = width / 2;
        int panelW = Math.min(286, width - 16);
        int panelH = Math.min(206, height - 16);
        int left = cx - panelW / 2;
        int top = height / 2 - panelH / 2;
        int right = left + panelW;
        int bottom = top + panelH;
        int slide = (int) ((1.0F - appear) * 14);
        McaUi.panel(left, top + slide, right, bottom + slide, McaUi.ACCENT);
        McaUi.header(left, top + slide, right, 24, McaUi.ACCENT);
        McaUi.drawScaledCentered(fontRenderer, MCA.getLocalizer().localize("gui.title.namebaby"), cx, top + slide + 7, 1.1F, 0xFFFFF4D6);

        // 婴儿预览
        if (dummy != null) {
            GlStateManager.color(1.0F, 1.0F, 1.0F, Math.max(0.0F, appear));
            try {
                GuiInventory.drawEntityOnScreen(cx - 78, top + 82 + slide, 42, cx - 78 - mouseX, 0, dummy);
            } catch (RuntimeException ignored) {
            }
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        }
        // 性别标签
        String gender = baby == null ? "" : baby.getGender().toString();
        drawCenteredString(fontRenderer, fontRenderer.trimStringToWidth(gender, 110), cx - 78, top + 88 + slide, 0xFF8FA8BD);

        // 输入框与提示
        int fieldY = height / 2 + 8 + slide;
        fontRenderer.drawString(MCA.getLocalizer().localize("gui.namebaby.name"), cx - 88, fieldY - 12, 0xFFAAB7C4);
        babyNameTextField.y = fieldY;
        babyNameTextField.drawTextBox();
        if (babyNameTextField.getText().isEmpty()) {
            fontRenderer.drawString(MCA.getLocalizer().localize("gui.namebaby.placeholder"), cx - 84, fieldY + 5, 0xFF6F7F8F);
        }

        // 推荐名字
        int chipW = 56;
        int total = suggestions.size() * chipW + Math.max(0, suggestions.size() - 1) * 4;
        int startX = cx - total / 2;
        int chipY = height / 2 + 38 + slide;
        suggestionHover = suggestionAt(mouseX, mouseY);
        for (int i = 0; i < suggestions.size(); i++) {
            int x = startX + i * (chipW + 4);
            boolean hovered = i == suggestionHover;
            McaUi.card(x, chipY, x + chipW, chipY + 14, hovered, false, McaUi.ACCENT_BLUE);
            String label = fontRenderer.trimStringToWidth(suggestions.get(i), chipW - 6);
            fontRenderer.drawString(label, x + (chipW - fontRenderer.getStringWidth(label)) / 2, chipY + 4,
                    hovered ? 0xFFFFF4D6 : 0xFFB9C8D6);
        }

        for (GuiButton button : buttonList) {
            button.y = bottom - 24 + slide;
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void drawAmbient(long now) {
        for (int i = 0; i < 22; i++) {
            float seed = i * 21.7F;
            int x = (int) ((Math.sin(seed) * 0.5F + 0.5F) * width);
            int base = (int) ((Math.cos(seed * 1.3F) * 0.5F + 0.5F) * height);
            int y = (base + (int) ((now / 90L + i * 13L) % (height + 12))) % Math.max(1, height);
            McaUi.roundedRect(x, y, x + 1, y + 1, 0,
                    McaUi.alpha(0x9FD8FF, 0.2F + 0.25F * (float) Math.sin(now / 500.0F + i)));
        }
    }
}
