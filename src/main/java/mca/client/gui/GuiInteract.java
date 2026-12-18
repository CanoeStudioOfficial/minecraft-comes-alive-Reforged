package mca.client.gui;

import mca.api.API;
import mca.client.gui.component.GuiButtonEx;
import mca.core.Constants;
import mca.core.MCA;
import mca.core.forge.NetMCA;
import mca.entity.EntityVillagerMCA;
import mca.entity.ai.Traits;
import mca.entity.data.ParentData;
import mca.entity.data.PlayerHistory;
import mca.enums.EnumMarriageState;
import mca.enums.EnumMoveState;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@SideOnly(Side.CLIENT)
public class GuiInteract extends GuiScreen {
    private static final ResourceLocation ICON_TEXTURES = new ResourceLocation("mca:textures/gui.png");
    private static boolean displaySuccessChance;
    private final EntityVillagerMCA villager;
    private final EntityPlayer player;

    private boolean inGiftMode;

    private int timeSinceLastClick;

    private int marriedIconU = 0;
    private int engagedIconU = 64;
    private int notMarriedIconU = 16;
    private int parentsIconU = 32;
    private int giftIconU = 48;
    private int redHeartIconU = 80;
    private int blackHeartIconU = 96;
    private int goldHeartIconU = 112;

    private int mouseX;
    private int mouseY;

    // Tracks which page we're on in the GUI for sending button events
    private String activeKey;

    // 高版本风格动态对话状态
    private String dialogQuestionId;
    private List<String> dialogAnswers = new ArrayList<>();
    private List<String> dialogQuestionLines = new ArrayList<>();
    private String hoveredAnswer;

    public GuiInteract(EntityVillagerMCA villager, EntityPlayer player) {
        super();
        this.villager = villager;
        this.player = player;
        this.activeKey = "main";
    }

    @Override
    public void initGui() {
        drawMainButtonMenu();
    }

    @Override
    public void onGuiClosed() {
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
    public void drawScreen(int i, int j, float f) {
        mouseX = i;
        mouseY = j;
        super.drawScreen(i, j, f);
        drawIcons();
        drawDialogue();
        drawTextPopups();
    }

    /**
     * 高版本风格：居中绘制当前问题与动态答案列表。
     */
    private void drawDialogue() {
        hoveredAnswer = null;
        if (dialogQuestionLines.isEmpty() && dialogAnswers.isEmpty()) {
            return;
        }

        int centerX = width / 2;
        int answerStartY = height / 2 - 50;
        int lineStartY = height / 2 - 60 - dialogQuestionLines.size() * 10;

        if (!dialogQuestionLines.isEmpty()) {
            drawRect(centerX - 104, lineStartY - 4, centerX + 104, height / 2 - 52 + dialogAnswers.size() * 11, 0x44000000);
            for (int k = 0; k < dialogQuestionLines.size(); k++) {
                drawCenteredString(fontRenderer, dialogQuestionLines.get(k), centerX, lineStartY + k * 10, 0xFFFFFFFF);
            }
            drawRect(centerX - 100, height / 2 - 58, centerX + 100, height / 2 - 57, 0xFFFFFFFF);
        }

        for (int k = 0; k < dialogAnswers.size(); k++) {
            String answer = dialogAnswers.get(k);
            String label = MCA.getLocalizer().localize("dialogue." + dialogQuestionId + "." + answer);
            int answerY = answerStartY + k * 11;
            boolean hovered = mouseX >= centerX - 100 && mouseX <= centerX + 100
                    && mouseY >= answerY - 2 && mouseY <= answerY + 8;
            if (hovered) {
                hoveredAnswer = answer;
                drawRect(centerX - 100, answerY - 2, centerX + 100, answerY + 8, 0x22FFFFFF);
            }
            drawCenteredString(fontRenderer, label, centerX, answerY, hovered ? 0xFFD7D784 : 0xFFFFFFFF);
        }
    }

    private String findHoveredAnswer(int posX, int posY) {
        if (dialogQuestionId == null || dialogAnswers.isEmpty()) {
            return null;
        }
        int centerX = width / 2;
        int answerStartY = height / 2 - 50;
        if (posX < centerX - 100 || posX > centerX + 100) {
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

    /**
     * 由网络包驱动：更新当前问题与可选回答。
     */
    public void setDialogue(String question, List<String> answers) {
        if (question == null || question.isEmpty() || answers == null || answers.isEmpty()) {
            dialogQuestionId = null;
            dialogAnswers = new ArrayList<>();
            hoveredAnswer = null;
            return;
        }
        dialogQuestionId = question;
        dialogAnswers = new ArrayList<>(answers);
        hoveredAnswer = null;
    }

    /**
     * 由网络包驱动：更新村民当前说的话。
     */
    public void setLastPhrase(String text, boolean silent) {
        if (text == null) {
            return;
        }
        if (text.isEmpty()) {
            dialogQuestionLines = new ArrayList<>();
            return;
        }
        dialogQuestionLines = new ArrayList<>(fontRenderer.listFormattedStringToWidth(text, 180));
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();

        if (Mouse.getEventDWheel() < 0) {
            player.inventory.currentItem = player.inventory.currentItem == 8 ? 0 : player.inventory.currentItem + 1;
        } else if (Mouse.getEventDWheel() > 0) {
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
        }

        // Right mouse button
        if (inGiftMode && button == 1) NetMCA.INSTANCE.sendToServer(new NetMCA.ButtonAction(activeKey, "gui.button.gift", villager.getUniqueID()));
    }

    @Override
    protected void keyTyped(char keyChar, int keyCode) {
        // Hotkey to leave gift mode
        if (keyCode == Keyboard.KEY_ESCAPE) {
            if (inGiftMode) {
                inGiftMode = false;
                enableAllButtons();
            } else {
                this.mc.displayGuiScreen(null);
            }
        } else if (keyCode == Keyboard.KEY_LCONTROL) {
            displaySuccessChance = !displaySuccessChance;
        } else {
            try {
                int intInput = Integer.parseInt(String.valueOf(keyChar));

                if (intInput > 0) {
                    player.inventory.currentItem = intInput - 1;
                }
            } catch (NumberFormatException ignored) {
                // When a non numeric character is entered.
            }
        }
    }

    private void drawIcons() {
        PlayerHistory history = villager.getPlayerHistoryFor(player.getUniqueID());
        EnumMarriageState marriageState = EnumMarriageState.byId(villager.get(EntityVillagerMCA.MARRIAGE_STATE));
        int marriageIconU =
                marriageState == EnumMarriageState.MARRIED ? marriedIconU :
                        marriageState == EnumMarriageState.ENGAGED ? engagedIconU :
                                notMarriedIconU;
        int heartIconU =
                history.getHearts() < 0 ? blackHeartIconU :
                        history.getHearts() >= 100 ? goldHeartIconU :
                                redHeartIconU;

        GL11.glPushMatrix();
        {
            GL11.glColor3f(255.0F, 255.0F, 255.0F);
            GL11.glScalef(2.0F, 2.0F, 2.0F);

            this.mc.getTextureManager().bindTexture(ICON_TEXTURES);
            this.drawTexturedModalRect(5, 15, heartIconU, 0, 16, 16);
            this.drawTexturedModalRect(5, 30, marriageIconU, 0, 16, 16);

            if (canDrawParentsIcon()) this.drawTexturedModalRect(5, 45, parentsIconU, 0, 16, 16);

            if (canDrawGiftIcon()) this.drawTexturedModalRect(5, 60, giftIconU, 0, 16, 16);
        }
        GL11.glPopMatrix();
    }

    private void drawTextPopups() {
        EnumMarriageState marriageState = EnumMarriageState.byId(villager.get(EntityVillagerMCA.MARRIAGE_STATE));
        String marriageInfo;

        if (hoveringOverHeartsIcon()) {
            int hearts = villager.getPlayerHistoryFor(player.getUniqueID()).getHearts();
            String personalityDescription = MCA.getLocalizer().localize(villager.getPersonality().getDescriptionKey());
            List<String> lines = new ArrayList<>(Arrays.asList(
                    hearts + " hearts",
                    MCA.getLocalizer().localize("gui.interact.label.mood", villager.getMood().getFormattedText()),
                    MCA.getLocalizer().localize("gui.interact.label.personality", villager.getPersonality().getLocalizedName()),
                    TextFormatting.GRAY + personalityDescription
            ));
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
            this.drawHoveringText(lines, 35, 55);
        }

        if (hoveringOverMarriageIcon()) {
            String spouseName = villager.get(EntityVillagerMCA.SPOUSE_NAME);
            if (marriageState == EnumMarriageState.MARRIED) marriageInfo = MCA.getLocalizer().localize("gui.interact.label.married", spouseName);
            else if (marriageState == EnumMarriageState.ENGAGED) marriageInfo = MCA.getLocalizer().localize("gui.interact.label.engaged", spouseName);
            else marriageInfo = MCA.getLocalizer().localize("gui.interact.label.notmarried");

            this.drawHoveringText(marriageInfo, 35, 85);
        }
        if (canDrawParentsIcon() && hoveringOverParentsIcon()) {
            ParentData data = ParentData.fromNBT(villager.get(EntityVillagerMCA.PARENTS));
            this.drawHoveringText(MCA.getLocalizer().localize("gui.interact.label.parents", data.getParent1Name(), data.getParent2Name()), 35, 115);
        }

        if (canDrawGiftIcon() && hoveringOverGiftIcon()) this.drawHoveringText(MCA.getLocalizer().localize("gui.interact.label.gift"), 35, 145);
    }

    private boolean hoveringOverHeartsIcon() {
        return mouseX <= 32 && mouseX >= 16 && mouseY >= 32 && mouseY <= 48;
    }

    private boolean hoveringOverMarriageIcon() {
        return mouseX <= 32 && mouseX >= 16 && mouseY >= 66 && mouseY <= 81;
    }

    private boolean hoveringOverParentsIcon() {
        return mouseX <= 32 && mouseX >= 16 && mouseY >= 100 && mouseY <= 115;
    }

    private boolean hoveringOverGiftIcon() {
        return mouseX <= 32 && mouseX >= 16 && mouseY >= 124 && mouseY <= 148;
    }

    private boolean canDrawParentsIcon() {
        ParentData data = ParentData.fromNBT(villager.get(EntityVillagerMCA.PARENTS));
        return !data.getParent1UUID().equals(Constants.ZERO_UUID) &&
                !data.getParent2UUID().equals(Constants.ZERO_UUID);
    }

    private boolean canDrawGiftIcon() {
        return villager.getPlayerHistoryFor(player.getUniqueID()).isGiftPresent();
    }

    protected void actionPerformed(GuiButton button) {
        GuiButtonEx btn = (GuiButtonEx) button;
        String id = btn.getApiButton().getIdentifier();

        if (timeSinceLastClick <= 2) {
            return; /* Prevents click-throughs on Mojang's button system */
        }
        timeSinceLastClick = 0;

        /* 高版本风格对话入口 */
        if (id.equals("gui.button.talk")) {
            NetMCA.INSTANCE.sendToServer(new NetMCA.InteractionDialogueInit(villager.getUniqueID()));
            return;
        }

        /* Progression to different GUIs */
        if (id.equals("gui.button.interact")) {
            activeKey = "interact";
            drawInteractButtonMenu();
            return;
        } else if (id.equals("gui.button.work")) {
            activeKey = "work";
            drawWorkButtonMenu();
            return;
        } else if (id.equals("gui.button.backarrow")) {
            drawMainButtonMenu();
            activeKey = "main";
            return;
        } else if (id.equals("gui.button.location")) {
            activeKey = "location";
            drawLocationButtonMenu();
            return;
        }

        /* Anything that should notify the server is handled here */
        else if (btn.getApiButton().isNotifyServer()) {
            NetMCA.INSTANCE.sendToServer(new NetMCA.ButtonAction(activeKey, id, villager.getUniqueID()));
        } else if (id.equals("gui.button.gift")) {
            this.inGiftMode = true;
            disableAllButtons();
            return;
        }

        this.mc.displayGuiScreen(null);
    }

    private void drawMainButtonMenu() {
        buttonList.clear();
        API.addButtons("main", villager, player, this);

        EnumMoveState moveState = EnumMoveState.byId(villager.get(EntityVillagerMCA.MOVE_STATE));
        if (moveState == EnumMoveState.FOLLOW) disableButton("gui.button.follow");
        else if (moveState == EnumMoveState.STAY) disableButton("gui.button.stay");
        else if (moveState == EnumMoveState.MOVE) disableButton("gui.button.move");
    }

    private void drawInteractButtonMenu() {
        buttonList.clear();
        API.addButtons("interact", villager, player, this);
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

    private void enableAllButtons() {
        buttonList.forEach((b) -> b.enabled = true);
    }

    private void disableAllButtons() {
        buttonList.forEach((b) -> b.enabled = false);
    }
}