package mca.client.gui;

import mca.api.API;
import mca.client.gui.component.GuiButtonEx;
import mca.client.gui.component.McaButtonEx;
import mca.client.gui.component.McaModernButton;
import mca.core.Constants;
import mca.core.MCA;
import mca.core.forge.NetMCA;
import mca.entity.EntityVillagerMCA;
import mca.entity.ai.Genetics;
import mca.entity.ai.Traits;
import mca.entity.data.ParentData;
import mca.entity.data.PlayerHistory;
import mca.enums.EnumMarriageState;
import mca.enums.EnumMoveState;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 26.2 InteractScreen 的完整 1.12.2 版本：图标面板、状态卡片、动态菜单、礼物模式、
 * 对话面板动画与快捷键。
 */
@SideOnly(Side.CLIENT)
public class GuiInteract extends GuiScreen {
    private static final ResourceLocation ICON_TEXTURES = new ResourceLocation("mca:textures/gui.png");
    private static final int ICON_SIZE = 24;
    private static final int ICON_SPACING = 28;
    private static final int[] HEART = {80, 0};
    private static final int[] BLACK_HEART = {96, 0};
    private static final int[] GOLD_HEART = {112, 0};
    private static final int[] MARRIED = {0, 0};
    private static final int[] ENGAGED = {64, 0};
    private static final int[] NOT_MARRIED = {16, 0};
    private static final int[] PARENTS = {32, 0};
    private static final int[] GIFT = {48, 0};
    private static final int[] GENES = {176, 0};

    private final EntityVillagerMCA villager;
    private final EntityPlayer player;

    private boolean inGiftMode;
    private int timeSinceLastClick;
    private int mouseX;
    private int mouseY;
    private String activeKey;
    private long menuChangedAt;

    private String dialogQuestionId;
    private final List<String> dialogAnswers = new ArrayList<>();
    private final List<String> dialogQuestionLines = new ArrayList<>();
    private String hoveredAnswer;
    private long dialogueChangedAt;

    private McaModernButton familyTreeButton;
    private int iconsX;
    private int iconsY;

    public GuiInteract(EntityVillagerMCA villager, EntityPlayer player) {
        super();
        this.villager = villager;
        this.player = player;
        this.activeKey = "main";
        this.menuChangedAt = System.currentTimeMillis();
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        drawMainButtonMenu();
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
    public void updateScreen() {
        if (timeSinceLastClick < 100) {
            timeSinceLastClick++;
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        long now = System.currentTimeMillis();

        // 世界仍然可见，只叠加现代风格的暗角与左右面板
        McaUi.drawVignette(this, inGiftMode ? 0xAA3A2A0A : 0x99101820);
        if (inGiftMode) {
            float pulse = 0.45F + 0.25F * (float) Math.sin(now / 260.0);
            McaUi.gradientRect(0, 0, 70, height, McaUi.alpha(0xFFE0B050, 0.20F), 0x00000000);
            McaUi.gradientRect(width - 70, 0, width, height, 0x00000000, McaUi.alpha(0xFFE0B050, 0.20F));
            McaUi.roundedRect(width / 2 - 90, 8, width / 2 + 90, 26, 5, McaUi.alpha(0xFFE0B050, pulse));
            drawCenteredString(fontRenderer, I18n.format("gui.interact.label.giveGift"), width / 2, 13, 0xFFFFF0C0);
        }

        drawLeftIconsPanel(now);
        drawInfoCard(now);
        drawMenuBackdrop(now);
        super.drawScreen(mouseX, mouseY, partialTicks);
        drawDialogue(now);
        drawTooltips(now);
        drawButtonTooltip();
    }

    private void drawLeftIconsPanel(long now) {
        iconsX = 8;
        iconsY = height / 2 - 66;
        int panelH = ICON_SPACING * 4 + 14;
        float appear = McaUi.easeOutCubic(Math.min(1.0F, (now - menuChangedAt) / 240.0F));
        McaUi.roundedRect(iconsX - 1 + 1, iconsY - 6 + 2, iconsX + ICON_SIZE + 5, iconsY + panelH + 2, 6, 0x55000000);
        McaUi.roundedRect(iconsX - 1, iconsY - 6, iconsX + ICON_SIZE + 4, iconsY + panelH, 6, McaUi.alpha(McaUi.PANEL_BORDER, appear));
        McaUi.roundedRect(iconsX, iconsY - 5, iconsX + ICON_SIZE + 3, iconsY + panelH - 1, 5, McaUi.alpha(McaUi.PANEL_BG, 0.92F * appear));

        PlayerHistory history = villager.getPlayerHistoryFor(player.getUniqueID());
        EnumMarriageState marriageState = EnumMarriageState.byId(villager.get(EntityVillagerMCA.MARRIAGE_STATE));
        int[] marriageIcon = marriageState == EnumMarriageState.MARRIED ? MARRIED
                : marriageState == EnumMarriageState.ENGAGED ? ENGAGED : NOT_MARRIED;
        int[] heartIcon = history.getHearts() < 0 ? BLACK_HEART : history.getHearts() >= 100 ? GOLD_HEART : HEART;

        int y = iconsY;
        drawIcon(heartIcon, iconsX + 2, y, now, 0);
        y += ICON_SPACING;
        drawIcon(marriageIcon, iconsX + 2, y, now, 1);
        y += ICON_SPACING;
        if (canDrawParentsIcon()) {
            drawIcon(PARENTS, iconsX + 2, y, now, 2);
        }
        y += ICON_SPACING;
        if (canDrawGiftIcon()) {
            drawIcon(GIFT, iconsX + 2, y, now, 3);
        }
        y += ICON_SPACING;
        drawIcon(GENES, iconsX + 2, y, now, 4);
    }

    private void drawIcon(int[] uv, int x, int y, long now, int index) {
        boolean hovered = mouseX >= x && mouseX < x + ICON_SIZE && mouseY >= y && mouseY < y + ICON_SIZE;
        float pulse = hovered ? 1.0F + 0.05F * (float) Math.sin(now / 180.0) : 1.0F;
        if (hovered) {
            McaUi.roundedRect(x - 2, y - 2, x + ICON_SIZE + 2, y + ICON_SIZE + 2, 4, 0x44F0C462);
        }
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        mc.getTextureManager().bindTexture(ICON_TEXTURES);
        int size = Math.round(ICON_SIZE * pulse);
        Gui.drawModalRectWithCustomSizedTexture(x + (ICON_SIZE - size) / 2, y + (ICON_SIZE - size) / 2,
                uv[0], uv[1], size, size, 256.0F, 256.0F);
    }

    private void drawInfoCard(long now) {
        int left = iconsX + ICON_SIZE + 12;
        int right = Math.min(width - 8, left + 186);
        if (right <= left + 70) {
            return;
        }
        float appear = McaUi.easeOutCubic(Math.min(1.0F, (now - menuChangedAt) / 260.0F));
        int top = 8;
        int lineH = 10;
        List<String> lines = new ArrayList<>();
        String name = inGiftMode ? I18n.format("gui.interact.label.giveGift") : villager.get(EntityVillagerMCA.VILLAGER_NAME);
        lines.add(name);
        if (villager.isChild()) {
            lines.add(I18n.format("gui.interact.label.child"));
        } else if (villager.getProfessionForge() != null) {
            lines.add(professionName());
        } else {
            lines.add(I18n.format("gui.interact.label.adult"));
        }
        lines.add(I18n.format("gui.interact.label.mood", villager.getMood().getFormattedText()));
        lines.add(I18n.format("gui.interact.label.personality", villager.getPersonality().getLocalizedName()));
        Set<Traits.Trait> traits = villager.getTraits().getTraits();
        if (!traits.isEmpty() && height >= 260) {
            StringBuilder builder = new StringBuilder();
            for (Traits.Trait trait : traits) {
                if (builder.length() > 0) {
                    builder.append(", ");
                }
                builder.append(trait.getFormattedName());
            }
            lines.add(I18n.format("gui.interact.label.traits", builder.toString()));
        }
        int cardH = 8 + lines.size() * lineH;
        McaUi.roundedRect(left + 1, top + 2, right + 1, top + cardH + 2, 5, 0x55000000);
        McaUi.roundedRect(left, top, right, top + cardH, 5, McaUi.alpha(McaUi.PANEL_BORDER, appear));
        McaUi.roundedRect(left + 1, top + 1, right - 1, top + cardH - 1, 4, McaUi.alpha(0xE6141B22, appear));
        int y = top + 5;
        for (int i = 0; i < lines.size(); i++) {
            String line = fontRenderer.trimStringToWidth(lines.get(i), right - left - 10);
            int color = i == 0 ? 0xFFFFE9A8 : i == 2 ? 0xFFB8D8F0 : 0xFFB9C8D6;
            fontRenderer.drawStringWithShadow(line, left + 5, y, McaUi.alpha(color, appear));
            y += lineH;
        }
    }

    private String professionName() {
        try {
            String name = villager.getProfessionForge().getRegistryName() == null ? ""
                    : villager.getProfessionForge().getRegistryName().getPath();
            String key = "entity.Villager." + name;
            String localized = net.minecraft.util.text.translation.I18n.translateToLocal(key);
            return localized.equals(key) ? name : localized;
        } catch (RuntimeException e) {
            return "";
        }
    }

    private void drawMenuBackdrop(long now) {
        if (buttonList.isEmpty()) {
            return;
        }
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        for (GuiButton button : buttonList) {
            if (!button.visible) {
                continue;
            }
            minX = Math.min(minX, button.x);
            minY = Math.min(minY, button.y);
            maxX = Math.max(maxX, button.x + button.width);
            maxY = Math.max(maxY, button.y + button.height);
        }
        if (minX == Integer.MAX_VALUE || maxX <= minX) {
            return;
        }
        float appear = McaUi.easeOutCubic(Math.min(1.0F, (now - menuChangedAt) / 220.0F));
        int left = Math.max(2, minX - 6);
        int top = Math.max(2, minY - 6);
        int right = Math.min(width - 2, maxX + 6);
        int bottom = Math.min(height - 2, maxY + 6);
        if (right - left > 12 && bottom - top > 12 && !inGiftMode) {
            McaUi.roundedRect(left + 1, top + 2, right + 1, bottom + 2, 6, McaUi.alpha(0x55000000, appear));
            McaUi.roundedRect(left, top, right, bottom, 6, McaUi.alpha(McaUi.PANEL_BORDER, appear));
            McaUi.roundedRect(left + 1, top + 1, right - 1, bottom - 1, 5, McaUi.alpha(0xE0141B22, appear));
        }
    }

    private void drawDialogue(long now) {
        hoveredAnswer = null;
        if (dialogQuestionLines.isEmpty() && dialogAnswers.isEmpty()) {
            return;
        }
        float appear = McaUi.easeOutCubic(Math.min(1.0F, (now - dialogueChangedAt) / 220.0F));
        int centerX = width / 2;
        int answerStartY = height / 2 - 38;
        int lineStartY = height / 2 - 58;
        int answerBlock = Math.max(10, dialogAnswers.size() * 11);
        int panelLeft = Math.max(6, centerX - 102);
        int panelRight = Math.min(width - 6, centerX + 102);
        int panelTop = Math.max(64, lineStartY - dialogQuestionLines.size() * 10 - 8);
        int panelBottom = Math.min(height - 8, answerStartY + answerBlock + 4);
        int slide = (int) ((1.0F - appear) * 10);
        McaUi.roundedRect(panelLeft + 1, panelTop + slide + 2, panelRight + 1, panelBottom + slide + 2, 6, 0x55000000);
        McaUi.roundedRect(panelLeft, panelTop + slide, panelRight, panelBottom + slide, 6, McaUi.alpha(0xFFF0C462, appear));
        McaUi.roundedRect(panelLeft + 1, panelTop + slide + 1, panelRight - 1, panelBottom + slide - 1, 5, McaUi.alpha(0xE6121921, appear));
        if (!dialogQuestionLines.isEmpty()) {
            int y = lineStartY + slide;
            for (String line : dialogQuestionLines) {
                int widthLine = fontRenderer.getStringWidth(line);
                fontRenderer.drawStringWithShadow(line, centerX - widthLine / 2, y, McaUi.alpha(0xFFFFFFFF, appear));
                y += 10;
            }
            McaUi.divider(panelLeft + 10, panelRight - 10, height / 2 - 46 + slide, McaUi.ACCENT);
        }
        for (int k = 0; k < dialogAnswers.size(); k++) {
            String answer = dialogAnswers.get(k);
            String label = MCA.getLocalizer().localize("dialogue." + dialogQuestionId + "." + answer);
            int answerY = answerStartY + k * 11 + slide;
            boolean hovered = mouseX >= panelLeft + 3 && mouseX <= panelRight - 3
                    && mouseY >= answerY - 2 && mouseY <= answerY + 8;
            if (hovered) {
                hoveredAnswer = answer;
                McaUi.roundedRect(panelLeft + 5, answerY - 2, panelRight - 5, answerY + 9, 3, 0x44F0C462);
            }
            String prefix = (k < 9 ? (k + 1) + ". " : "");
            String text = prefix + label;
            int widthText = fontRenderer.getStringWidth(text);
            fontRenderer.drawStringWithShadow(text, centerX - widthText / 2, answerY,
                    hovered ? 0xFFFFF0B8 : 0xFFE2EAF2);
        }
    }

    private void drawTooltips(long now) {
        if (dialogQuestionLines.isEmpty() && dialogAnswers.isEmpty()) {
            // 状态图标悬浮提示
            int y = iconsY;
            if (mouseX >= iconsX && mouseX < iconsX + ICON_SIZE + 2) {
                if (mouseY >= y && mouseY < y + ICON_SIZE) {
                    showHeartTooltip();
                    return;
                }
                y += ICON_SPACING;
                if (mouseY >= y && mouseY < y + ICON_SIZE) {
                    showMarriageTooltip();
                    return;
                }
                y += ICON_SPACING;
                if (canDrawParentsIcon()) {
                    if (mouseY >= y && mouseY < y + ICON_SIZE) {
                        showParentsTooltip();
                        return;
                    }
                }
                y += ICON_SPACING;
                if (canDrawGiftIcon()) {
                    if (mouseY >= y && mouseY < y + ICON_SIZE) {
                        McaUi.tooltip(this, fontRenderer, Arrays.asList(MCA.getLocalizer().localize("gui.interact.label.gift")), mouseX, mouseY);
                        return;
                    }
                }
                y += ICON_SPACING;
                if (mouseY >= y && mouseY < y + ICON_SIZE) {
                    showGenesTooltip();
                }
            }
        }
    }

    private void showHeartTooltip() {
        int hearts = villager.getPlayerHistoryFor(player.getUniqueID()).getHearts();
        List<String> lines = new ArrayList<>();
        lines.add(hearts + " \u2665");
        lines.add(MCA.getLocalizer().localize("gui.interact.label.mood", villager.getMood().getFormattedText()));
        lines.add(MCA.getLocalizer().localize("gui.interact.label.personality", villager.getPersonality().getLocalizedName()));
        lines.add(TextFormatting.GRAY + MCA.getLocalizer().localize(villager.getPersonality().getDescriptionKey()));
        Set<Traits.Trait> activeTraits = villager.getTraits().getTraits();
        if (!activeTraits.isEmpty()) {
            StringBuilder traitNames = new StringBuilder();
            for (Traits.Trait trait : activeTraits) {
                if (traitNames.length() > 0) {
                    traitNames.append(", ");
                }
                traitNames.append(trait.getFormattedName());
            }
            lines.add(MCA.getLocalizer().localize("gui.interact.label.traits", traitNames.toString()));
        }
        McaUi.tooltip(this, fontRenderer, lines, mouseX, mouseY);
    }

    private void showMarriageTooltip() {
        EnumMarriageState marriageState = EnumMarriageState.byId(villager.get(EntityVillagerMCA.MARRIAGE_STATE));
        String spouseName = villager.get(EntityVillagerMCA.SPOUSE_NAME);
        String info;
        if (marriageState == EnumMarriageState.MARRIED) {
            info = MCA.getLocalizer().localize("gui.interact.label.married", spouseName);
        } else if (marriageState == EnumMarriageState.ENGAGED) {
            info = MCA.getLocalizer().localize("gui.interact.label.engaged", spouseName);
        } else {
            info = MCA.getLocalizer().localize("gui.interact.label.notmarried");
        }
        McaUi.tooltip(this, fontRenderer, Arrays.asList(info), mouseX, mouseY);
    }

    private void showParentsTooltip() {
        ParentData data = ParentData.fromNBT(villager.get(EntityVillagerMCA.PARENTS));
        McaUi.tooltip(this, fontRenderer,
                Arrays.asList(MCA.getLocalizer().localize("gui.interact.label.parents", data.getParent1Name(), data.getParent2Name())),
                mouseX, mouseY);
    }

    private void showGenesTooltip() {
        List<String> lines = new ArrayList<>();
        lines.add(I18n.format("gui.interact.label.genes"));
        Genetics genetics = villager.getGenetics();
        Genetics.GeneType[] types = {Genetics.SIZE, Genetics.WIDTH, Genetics.BREAST, Genetics.MELANIN,
                Genetics.HEMOGLOBIN, Genetics.EUMELANIN, Genetics.PHEOMELANIN, Genetics.EYE_COLOR,
                Genetics.SKIN, Genetics.EYE_BRIGHTNESS, Genetics.VOICE, Genetics.VOICE_TONE};
        for (Genetics.GeneType type : types) {
            lines.add(TextFormatting.GRAY + I18n.format(type.getTranslationKey()) + ": "
                    + Math.round(genetics.getGene(type) * 100.0F) + "%");
        }
        McaUi.tooltip(this, fontRenderer, lines, mouseX, mouseY);
    }

    private void drawButtonTooltip() {
        if (hoveredAnswer != null) {
            return;
        }
        for (GuiButton button : buttonList) {
            if (!button.visible || !button.isMouseOver()) {
                continue;
            }
            String identifier = null;
            if (button instanceof GuiButtonEx) {
                identifier = ((GuiButtonEx) button).getApiButton().getIdentifier();
            } else if (button.id == 900) {
                identifier = "gui.button.familyTree";
            }
            if (identifier == null) {
                continue;
            }
            String key = identifier + ".tooltip";
            String localized = I18n.format(key);
            if (!localized.equals(key)) {
                McaUi.tooltip(this, fontRenderer, McaUi.wrap(fontRenderer, localized, 180), mouseX, mouseY);
            }
            return;
        }
    }

    private String findHoveredAnswer(int posX, int posY) {
        if (dialogQuestionId == null || dialogAnswers.isEmpty()) {
            return null;
        }
        int centerX = width / 2;
        int answerStartY = height / 2 - 38;
        if (posX < centerX - 102 || posX > centerX + 102) {
            return null;
        }
        for (int k = 0; k < dialogAnswers.size(); k++) {
            int answerY = answerStartY + k * 11;
            if (posY >= answerY - 2 && posY <= answerY + 8) {
                return dialogAnswers.get(k);
            }
        }
        return null;
    }

    public void setDialogue(String question, List<String> answers) {
        if (question == null || question.isEmpty() || answers == null || answers.isEmpty()) {
            dialogQuestionId = null;
            dialogAnswers.clear();
            hoveredAnswer = null;
            return;
        }
        dialogQuestionId = question;
        dialogAnswers.clear();
        dialogAnswers.addAll(answers);
        hoveredAnswer = null;
        dialogueChangedAt = System.currentTimeMillis();
    }

    public void setLastPhrase(String text, boolean silent) {
        if (text == null) {
            return;
        }
        dialogQuestionLines.clear();
        if (!text.isEmpty()) {
            dialogQuestionLines.addAll(fontRenderer.listFormattedStringToWidth(text, 184));
        }
        dialogueChangedAt = System.currentTimeMillis();
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel < 0) {
            player.inventory.currentItem = player.inventory.currentItem == 8 ? 0 : player.inventory.currentItem + 1;
        } else if (wheel > 0) {
            player.inventory.currentItem = player.inventory.currentItem == 0 ? 8 : player.inventory.currentItem - 1;
        }
    }

    @Override
    protected void mouseClicked(int posX, int posY, int button) throws IOException {
        super.mouseClicked(posX, posY, button);
        if (button == 0) {
            String selected = findHoveredAnswer(posX, posY);
            if (selected != null) {
                NetMCA.INSTANCE.sendToServer(new NetMCA.InteractionDialogueMessage(villager.getUniqueID(), dialogQuestionId, selected));
                return;
            }
            if (inGiftMode) {
                // 点击空白处不关闭，保留礼物模式
                return;
            }
        }
        if (inGiftMode && button == 1) {
            NetMCA.INSTANCE.sendToServer(new NetMCA.ButtonAction(activeKey, "gui.button.gift", villager.getUniqueID()));
        }
    }

    @Override
    protected void keyTyped(char keyChar, int keyCode) {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            if (inGiftMode) {
                inGiftMode = false;
                setMenu("interact");
            } else {
                this.mc.displayGuiScreen(null);
            }
            return;
        }
        if (inGiftMode && (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER)) {
            timeSinceLastClick = 0;
            NetMCA.INSTANCE.sendToServer(new NetMCA.ButtonAction(activeKey, "gui.button.gift", villager.getUniqueID()));
            return;
        }
        if (!dialogAnswers.isEmpty() && keyCode >= Keyboard.KEY_1 && keyCode <= Keyboard.KEY_9) {
            int index = keyCode - Keyboard.KEY_1;
            if (index < dialogAnswers.size()) {
                NetMCA.INSTANCE.sendToServer(new NetMCA.InteractionDialogueMessage(villager.getUniqueID(),
                        dialogQuestionId, dialogAnswers.get(index)));
                return;
            }
        }
        if (keyCode == Keyboard.KEY_LCONTROL) {
            displaySuccessChance = !displaySuccessChance;
            return;
        }
        if (keyCode >= Keyboard.KEY_1 && keyCode <= Keyboard.KEY_9 && dialogAnswers.isEmpty()) {
            int intInput = keyCode - Keyboard.KEY_1 + 1;
            if (intInput > 0) {
                player.inventory.currentItem = intInput - 1;
            }
            return;
        }
        try {
            int intInput = Integer.parseInt(String.valueOf(keyChar));
            if (intInput > 0) {
                player.inventory.currentItem = intInput - 1;
            }
        } catch (NumberFormatException ignored) {
        }
    }

    private boolean canDrawParentsIcon() {
        ParentData data = ParentData.fromNBT(villager.get(EntityVillagerMCA.PARENTS));
        return !data.getParent1UUID().equals(Constants.ZERO_UUID) &&
                !data.getParent2UUID().equals(Constants.ZERO_UUID);
    }

    private boolean canDrawGiftIcon() {
        return villager.getPlayerHistoryFor(player.getUniqueID()).isGiftPresent();
    }

    private static boolean displaySuccessChance;

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id == 900) {
            mc.displayGuiScreen(new GuiFamilyTree(player));
            return;
        }
        if (!(button instanceof GuiButtonEx)) {
            super.actionPerformed(button);
            return;
        }
        GuiButtonEx btn = (GuiButtonEx) button;
        String id = btn.getApiButton().getIdentifier();

        if (timeSinceLastClick <= 2) {
            return;
        }
        timeSinceLastClick = 0;

        if (id.equals("gui.button.talk")) {
            NetMCA.INSTANCE.sendToServer(new NetMCA.InteractionDialogueInit(villager.getUniqueID()));
            return;
        }
        if (id.equals("gui.button.interact")) {
            setMenu("interact");
            return;
        } else if (id.equals("gui.button.work")) {
            setMenu("work");
            return;
        } else if (id.equals("gui.button.backarrow")) {
            if (inGiftMode) {
                inGiftMode = false;
                setMenu("interact");
                return;
            }
            setMenu("main");
            return;
        } else if (id.equals("gui.button.location")) {
            setMenu("location");
            return;
        } else if (id.equals("gui.button.gift")) {
            this.inGiftMode = true;
            disableAllButtons();
            enableButton("gui.button.backarrow");
            return;
        } else if (btn.getApiButton().isNotifyServer()) {
            NetMCA.INSTANCE.sendToServer(new NetMCA.ButtonAction(activeKey, id, villager.getUniqueID()));
        }
    }

    private void setMenu(String menu) {
        this.activeKey = menu;
        this.menuChangedAt = System.currentTimeMillis();
        if (menu.equals("main")) {
            drawMainButtonMenu();
        } else if (menu.equals("interact")) {
            drawInteractButtonMenu();
        } else if (menu.equals("work")) {
            drawWorkButtonMenu();
        } else if (menu.equals("location")) {
            drawLocationButtonMenu();
        }
    }

    private void drawMainButtonMenu() {
        buttonList.clear();
        API.addButtons("main", villager, player, this);
        EnumMoveState moveState = EnumMoveState.byId(villager.get(EntityVillagerMCA.MOVE_STATE));
        if (moveState == EnumMoveState.FOLLOW) disableButton("gui.button.follow");
        else if (moveState == EnumMoveState.STAY) disableButton("gui.button.stay");
        else if (moveState == EnumMoveState.MOVE) disableButton("gui.button.move");
        // 现代版本主菜单中的家族树入口
        int maxY = -115;
        for (GuiButton button : buttonList) {
            maxY = Math.max(maxY, button.y + button.height);
        }
        int familyButtonX = Math.max(4, Math.min(width - 71, width / 2 + 140));
        familyTreeButton = new McaModernButton(900, familyButtonX, maxY + 4, 65, 20, I18n.format("gui.button.familyTree"));
        familyTreeButton.accent(McaUi.ACCENT_GREEN);
        familyTreeButton.compact(true);
        buttonList.add(familyTreeButton);
    }

    private void drawInteractButtonMenu() {
        buttonList.clear();
        API.addButtons("interact", villager, player, this);
        if (inGiftMode) {
            disableAllButtons();
            enableButton("gui.button.backarrow");
        }
    }

    private void drawWorkButtonMenu() {
        buttonList.clear();
        API.addButtons("work", villager, player, this);
    }

    private void drawLocationButtonMenu() {
        buttonList.clear();
        API.addButtons("location", villager, player, this);
    }

    private void disableButton(String id) {
        Optional<GuiButtonEx> b = API.getButton(id, this);
        b.ifPresent(guiButtonEx -> guiButtonEx.enabled = false);
    }

    private void enableButton(String id) {
        Optional<GuiButtonEx> b = API.getButton(id, this);
        b.ifPresent(guiButtonEx -> guiButtonEx.enabled = true);
    }

    private void enableAllButtons() {
        buttonList.forEach((b) -> b.enabled = true);
    }

    private void disableAllButtons() {
        for (GuiButton button : buttonList) {
            button.enabled = false;
        }
    }
}
