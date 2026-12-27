package mca.client.gui;

import mca.client.gui.component.McaModernButton;
import mca.core.MCA;
import mca.core.forge.NetMCA;
import mca.enums.EnumGender;
import mca.enums.EnumSetupType;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;

import java.io.IOException;

/**
 * 26.2 风格的角色创建向导：分步卡片、进度指示、键盘操作与过渡动画。
 */
@SideOnly(Side.CLIENT)
public class GuiSetup extends GuiScreen {
    private int page = 1;
    private EnumGender genderPreference = EnumGender.UNASSIGNED;
    private GuiTextField nameField;
    private long pageOpenedAt;

    public GuiSetup() {
        this.pageOpenedAt = System.currentTimeMillis();
    }

    private int panelLeft() {
        int w = Math.min(360, width - 16);
        return (width - w) / 2;
    }

    private int panelRight() {
        return width - panelLeft();
    }

    private int panelTop() {
        int h = Math.min(226, height - 16);
        return (height - h) / 2;
    }

    private int panelBottom() {
        return height - panelTop();
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        buttonList.clear();
        int cx = width / 2;
        int py = panelTop();

        if (page == 1) {
            add(new McaModernButton(1, cx - 150, py + 92, 140, 34, I18n.format("gui.button.male"))
                    .accent(McaUi.ACCENT_BLUE).subtitle(I18n.format("gui.setup.male.hint")));
            add(new McaModernButton(2, cx + 10, py + 92, 140, 34, I18n.format("gui.button.female"))
                    .accent(McaUi.ACCENT).subtitle(I18n.format("gui.setup.female.hint")));
        } else if (page == 2) {
            add(new McaModernButton(3, cx - 156, py + 92, 96, 34, I18n.format("gui.button.males"))
                    .accent(McaUi.ACCENT_BLUE).subtitle(I18n.format("gui.setup.prefer.male")));
            add(new McaModernButton(4, cx - 50, py + 92, 100, 34, I18n.format("gui.button.either"))
                    .accent(McaUi.ACCENT_GREEN).subtitle(I18n.format("gui.setup.prefer.any")));
            add(new McaModernButton(5, cx + 60, py + 92, 96, 34, I18n.format("gui.button.females"))
                    .accent(McaUi.ACCENT).subtitle(I18n.format("gui.setup.prefer.female")));
        } else if (page == 3) {
            if (nameField == null) {
                nameField = new GuiTextField(10, fontRenderer, cx - 110, py + 98, 220, 22);
                nameField.setMaxStringLength(32);
                nameField.setText(mc.player == null ? "" : mc.player.getName());
                nameField.setFocused(true);
            } else {
                nameField.x = cx - 110;
                nameField.y = py + 98;
            }
            McaModernButton continueButton = new McaModernButton(6, cx - 60, py + 130, 120, 24, I18n.format("gui.button.continue"))
                    .accent(McaUi.ACCENT_GREEN);
            continueButton.enabled = !nameField.getText().trim().isEmpty();
            add(continueButton);
        } else if (page == 4) {
            add(new McaModernButton(7, cx - 156, py + 68, 148, 32, I18n.format("gui.button.alone"))
                    .accent(McaUi.ACCENT_BLUE).subtitle(I18n.format("gui.setup.alone.hint")));
            add(new McaModernButton(8, cx + 8, py + 68, 148, 32, I18n.format("gui.button.family"))
                    .accent(McaUi.ACCENT).subtitle(I18n.format("gui.setup.family.hint")));
            add(new McaModernButton(9, cx - 156, py + 106, 148, 32, I18n.format("gui.button.village"))
                    .accent(McaUi.ACCENT_GREEN).subtitle(I18n.format("gui.setup.village.hint")));
            add(new McaModernButton(10, cx + 8, py + 106, 148, 32, I18n.format("gui.button.none"))
                    .accent(McaUi.PANEL_BORDER_LIGHT).subtitle(I18n.format("gui.setup.none.hint")));
            add(new McaModernButton(11, cx - 156, py + 154, 148, 22, I18n.format("gui.button.cancel"))
                    .accent(McaUi.ACCENT_RED));
            add(new McaModernButton(12, cx + 8, py + 154, 148, 22, I18n.format("gui.button.explore"))
                    .accent(McaUi.ACCENT));
        }
        if (page > 1) {
            add(new McaModernButton(20, panelLeft() + 10, panelBottom() - 28, 60, 20, I18n.format("gui.button.back"))
                    .accent(McaUi.ACCENT_BLUE));
        }
    }

    private McaModernButton add(McaModernButton button) {
        buttonList.add(button);
        return button;
    }

    private void goToPage(int next) {
        page = next;
        pageOpenedAt = System.currentTimeMillis();
        initGui();
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id == 20) {
            if (page > 1) {
                goToPage(page - 1);
            }
            return;
        }
        if (page == 1) {
            if (button.id == 1) {
                NetMCA.INSTANCE.sendToServer(new NetMCA.SetPlayerGender(EnumGender.MALE));
                goToPage(2);
            } else if (button.id == 2) {
                NetMCA.INSTANCE.sendToServer(new NetMCA.SetPlayerGender(EnumGender.FEMALE));
                goToPage(2);
            }
        } else if (page == 2) {
            if (button.id == 3) {
                genderPreference = EnumGender.MALE;
                goToPage(3);
            } else if (button.id == 4) {
                genderPreference = EnumGender.UNASSIGNED;
                goToPage(3);
            } else if (button.id == 5) {
                genderPreference = EnumGender.FEMALE;
                goToPage(3);
            }
        } else if (page == 3) {
            if (button.id == 6) {
                goToPage(4);
            }
        } else if (page == 4) {
            if (button.id == 7) {
                sendChoice(EnumSetupType.ALONE);
                mc.displayGuiScreen(null);
            } else if (button.id == 8) {
                sendChoice(EnumSetupType.FAMILY);
                mc.displayGuiScreen(null);
            } else if (button.id == 9) {
                sendChoice(EnumSetupType.VILLAGE);
                mc.displayGuiScreen(null);
            } else if (button.id == 10) {
                sendChoice(EnumSetupType.NONE);
                mc.displayGuiScreen(null);
            } else if (button.id == 11) {
                mc.displayGuiScreen(null);
            } else if (button.id == 12) {
                mc.displayGuiScreen(new GuiDestiny(nameField == null ? "" : nameField.getText(), genderPreference));
            }
        }
    }

    private void sendChoice(EnumSetupType type) {
        NetMCA.INSTANCE.sendToServer(new NetMCA.SetupComplete(type, nameField == null ? "" : nameField.getText(), genderPreference));
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (page == 3 && nameField != null) {
            if (keyCode == Keyboard.KEY_RETURN && !nameField.getText().trim().isEmpty()) {
                goToPage(4);
                return;
            }
            if (nameField.textboxKeyTyped(typedChar, keyCode)) {
                McaModernButton continueButton = null;
                for (GuiButton button : buttonList) {
                    if (button.id == 6 && button instanceof McaModernButton) {
                        continueButton = (McaModernButton) button;
                    }
                }
                if (continueButton != null) {
                    continueButton.enabled = !nameField.getText().trim().isEmpty();
                }
                return;
            }
        }
        if (keyCode == Keyboard.KEY_ESCAPE && page > 1) {
            goToPage(page - 1);
            return;
        }
        if (page == 1) {
            if (keyCode == Keyboard.KEY_1) {
                NetMCA.INSTANCE.sendToServer(new NetMCA.SetPlayerGender(EnumGender.MALE));
                goToPage(2);
                return;
            }
            if (keyCode == Keyboard.KEY_2) {
                NetMCA.INSTANCE.sendToServer(new NetMCA.SetPlayerGender(EnumGender.FEMALE));
                goToPage(2);
                return;
            }
        } else if (page == 2) {
            if (keyCode == Keyboard.KEY_1) {
                genderPreference = EnumGender.MALE;
                goToPage(3);
                return;
            }
            if (keyCode == Keyboard.KEY_2) {
                genderPreference = EnumGender.UNASSIGNED;
                goToPage(3);
                return;
            }
            if (keyCode == Keyboard.KEY_3) {
                genderPreference = EnumGender.FEMALE;
                goToPage(3);
                return;
            }
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        if (page == 3 && nameField != null) {
            nameField.mouseClicked(mouseX, mouseY, mouseButton);
        }
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        if (page == 3 && nameField != null) {
            nameField.updateCursorCounter();
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        long now = System.currentTimeMillis();
        float appear = McaUi.easeOutCubic(Math.min(1.0F, (now - pageOpenedAt) / 260.0F));
        McaUi.gradientRect(0, 0, width, height, 0xEC121922, 0xEC070B12);
        drawAmbient(now);

        int left = panelLeft();
        int right = panelRight();
        int top = panelTop();
        int bottom = panelBottom();
        McaUi.panel(left, top, right, bottom, McaUi.ACCENT);
        McaUi.header(left, top, right, 32, McaUi.ACCENT);
        drawCenteredString(fontRenderer, I18n.format("gui.title.setup"), width / 2, top + 8, 0xFFFFF4D6);
        drawCenteredString(fontRenderer, I18n.format("gui.setup.step", page, 4), width / 2, top + 21, 0xFF8FA8BD);

        // progress dots
        int dotsStart = width / 2 - 24;
        for (int i = 0; i < 4; i++) {
            int color = i < page ? McaUi.ACCENT : 0xFF3A4856;
            McaUi.roundedRect(dotsStart + i * 13, top + 39, dotsStart + i * 13 + 8, top + 42, 2, color);
        }

        String title;
        String subtitle;
        if (page == 1) {
            title = I18n.format("gui.label.choose_gender");
            subtitle = I18n.format("gui.setup.gender.hint");
        } else if (page == 2) {
            title = I18n.format("gui.label.choose_preference");
            subtitle = I18n.format("gui.setup.preference.hint");
        } else if (page == 3) {
            title = I18n.format("gui.label.choose_name");
            subtitle = I18n.format("gui.setup.name.hint");
        } else {
            title = I18n.format("gui.label.choose_destiny");
            subtitle = I18n.format("gui.setup.path.hint");
        }
        int slide = (int) ((1.0F - appear) * 14);
        McaUi.drawScaledCentered(fontRenderer, title, width / 2, top + 58 + slide, 1.0F + 0.15F * appear, 0xFFFFFFFF);
        drawCenteredString(fontRenderer, subtitle, width / 2, top + 76 + slide, 0xFF8FA8BD);

        if (page == 3 && nameField != null) {
            nameField.y = top + 98 + slide;
            nameField.drawTextBox();
            if (nameField.getText().isEmpty()) {
                fontRenderer.drawString(I18n.format("gui.setup.name.placeholder"), nameField.x + 4, nameField.y + 7, 0xFF7C8A99);
            }
        }
        if (page == 4) {
            drawCenteredString(fontRenderer, I18n.format("gui.setup.explore.hint"), width / 2, top + 148, 0xFF8FA8BD);
        }

        super.drawScreen(mouseX, mouseY, partialTicks);
        drawCenteredString(fontRenderer, I18n.format("gui.setup.hotkey.hint"), width / 2, bottom - 18, 0xFF5F7082);
    }

    private void drawAmbient(long now) {
        for (int i = 0; i < 28; i++) {
            float seed = i * 23.17F;
            int x = (int) ((Math.sin(seed) * 0.5F + 0.5F) * width);
            int base = (int) ((Math.cos(seed * 1.4F) * 0.5F + 0.5F) * height);
            int y = (base + (int) ((now / 80L + i * 17L) % (height + 16))) % Math.max(1, height);
            McaUi.roundedRect(x, y, x + 1, y + 1, 0, McaUi.alpha(0x9FD8FF, 0.25F + 0.25F * (float) Math.sin(now / 600.0F + i)));
        }
        McaUi.drawVignette(this, 0x99101820);
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
