package mca.client.gui;

import mca.appearance.AppearanceStyle;
import mca.client.gui.component.McaModernButton;
import mca.client.render.AppearanceCatalog;
import mca.core.MCA;
import mca.core.forge.NetMCA;
import mca.entity.EntityVillagerMCA;
import mca.entity.ai.Genetics;
import mca.entity.ai.Personality;
import mca.entity.ai.Traits;
import mca.enums.EnumGender;
import mca.entity.ai.MoodGroup;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * 26.2 VillagerEditorScreen 的完整 1.12.2 版本：
 * 左侧 3D 实时预览，右侧通用/基因/特质/性格/外观分页，底部保存/随机/复制 UUID。
 */
@SideOnly(Side.CLIENT)
public class GuiVillagerEditor extends GuiScreen {
    private static final String[] TAB_KEYS = {
            "gui.editor.tab.general", "gui.editor.tab.body", "gui.editor.tab.traits",
            "gui.editor.tab.personality", "gui.editor.tab.appearance"
    };
    private static final Genetics.GeneType[] GENES = {
            Genetics.SIZE, Genetics.WIDTH, Genetics.BREAST, Genetics.MELANIN,
            Genetics.HEMOGLOBIN, Genetics.EUMELANIN, Genetics.PHEOMELANIN,
            Genetics.EYE_COLOR, Genetics.SKIN, Genetics.EYE_BRIGHTNESS,
            Genetics.VOICE, Genetics.VOICE_TONE
    };

    private final EntityVillagerMCA villager;
    private final EntityPlayer player;
    private final Random random = new Random();

    private int tab;
    private long openedAt;
    private GuiTextField nameField;
    private GuiTextField professionField;
    private GuiTextField textureField;
    private GuiTextField focusedField;

    private String workingName;
    private String workingProfession;
    private String workingTexture;
    private int workingGender;
    private boolean workingInfected;
    private int workingGrowingAge;
    private int workingStyle;
    private NBTTagCompound workingGenetics;
    private NBTTagCompound workingTraits;
    private String workingPersonality;
    private int workingMood;
    private int traitPage;

    private EntityVillagerMCA dummy;
    private boolean draggingPreview;
    private int dragLastX;
    private int dragLastY;
    private int previewYawOffset;
    private int previewPitchOffset;
    private float previewZoom = 1.0F;
    private int draggingGene = -1;
    private boolean draggingMood;
    private int hoveredTrait = -1;
    private int hoveredPersonality = -1;
    private String hoveredTraitName;

    // 布局
    private int panelLeft;
    private int panelRight;
    private int panelTop;
    private int panelBottom;
    private int contentTop;
    private int contentBottom;
    private int previewLeft;
    private int previewRight;
    private int previewTop;
    private int previewBottom;
    private int detailLeft;
    private int detailRight;
    private int detailTop;
    private int detailBottom;
    private int traitColumns;
    private int traitRows;
    private int personalityColumns;
    private int personalityRows;

    public GuiVillagerEditor(EntityVillagerMCA villager, EntityPlayer player) {
        this.villager = villager;
        this.player = player;
        this.workingName = villager.get(EntityVillagerMCA.VILLAGER_NAME);
        this.workingProfession = villager.getVanillaCareer() == null ? "" : villager.getVanillaCareer().getName();
        this.workingTexture = villager.get(EntityVillagerMCA.TEXTURE);
        this.workingGender = villager.get(EntityVillagerMCA.GENDER);
        this.workingInfected = villager.get(EntityVillagerMCA.IS_INFECTED);
        this.workingGrowingAge = villager.getGrowingAge();
        this.workingStyle = AppearanceStyle.resolve(villager).pack();
        this.workingGenetics = villager.get(EntityVillagerMCA.GENETICS).copy();
        this.workingTraits = villager.get(EntityVillagerMCA.TRAITS).copy();
        this.workingPersonality = villager.getPersonality().getId();
        this.workingMood = villager.getMoodValue();
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        computeLayout();
        nameField = new GuiTextField(1, fontRenderer, detailLeft + 8, detailTop + 16, detailRight - detailLeft - 16, 16);
        nameField.setMaxStringLength(32);
        nameField.setText(workingName);
        professionField = new GuiTextField(2, fontRenderer, detailLeft + 8, detailTop + 48, detailRight - detailLeft - 16, 16);
        professionField.setMaxStringLength(64);
        professionField.setText(workingProfession);
        textureField = new GuiTextField(3, fontRenderer, detailLeft + 8, detailTop + 80, detailRight - detailLeft - 16, 16);
        textureField.setMaxStringLength(128);
        textureField.setText(workingTexture);
        prepareDummy();
        openedAt = System.currentTimeMillis();
        rebuildButtons();
    }

    /** 从完整外观编辑器返回时同步外观值，避免保存时覆盖新外观。 */
    public void onAppearanceSaved(int packedStyle) {
        this.workingStyle = packedStyle;
    }

    private void prepareDummy() {
        if (mc.world == null || dummy != null) {
            return;
        }
        try {
            dummy = new EntityVillagerMCA(mc.world);
            dummy.setLocationAndAngles(mc.player == null ? 0 : mc.player.posX,
                    mc.player == null ? 64 : mc.player.posY,
                    mc.player == null ? 0 : mc.player.posZ, 0.0F, 0.0F);
            dummy.onGround = true;
        } catch (RuntimeException e) {
            dummy = null;
        }
    }

    private void computeLayout() {
        panelLeft = 6;
        panelRight = width - 6;
        panelTop = 6;
        panelBottom = height - 6;
        contentTop = panelTop + 46;
        contentBottom = panelBottom - 28;
        int innerWidth = panelRight - panelLeft - 8;
        int previewWidth = Math.max(92, Math.min(150, innerWidth * 40 / 100));
        previewLeft = panelLeft + 4;
        previewRight = previewLeft + previewWidth;
        previewTop = contentTop;
        previewBottom = contentBottom;
        detailLeft = previewRight + 5;
        detailRight = panelRight - 4;
        detailTop = contentTop;
        detailBottom = contentBottom;
        int traitHeight = Math.max(40, detailBottom - detailTop - 20);
        traitColumns = traitHeight >= 120 ? 2 : 1;
        traitRows = Math.max(2, traitHeight / 15);
        personalityColumns = 3;
        personalityRows = Math.max(2, (detailBottom - detailTop - 34) / 24);
    }

    private void rebuildButtons() {
        computeLayout();
        buttonList.clear();
        int tabGap = 3;
        int tabsWidth = panelRight - panelLeft - 10;
        int tabCount = TAB_KEYS.length;
        int tabW = Math.min(74, (tabsWidth - tabGap * (tabCount - 1)) / tabCount);
        int total = tabW * tabCount + tabGap * (tabCount - 1);
        int x = width / 2 - total / 2;
        int y = panelTop + 24;
        for (int i = 0; i < tabCount; i++) {
            McaModernButton button = new McaModernButton(100 + i, x + i * (tabW + tabGap), y, tabW, 18, I18n.format(TAB_KEYS[i]));
            button.accent(i == 4 ? McaUi.ACCENT_GREEN : McaUi.ACCENT);
            button.selected(tab == i);
            button.compact(true);
            buttonList.add(button);
        }

        int footerY = panelBottom - 22;
        int btnW = 52;
        buttonList.add(new McaModernButton(50, panelRight - 4 - 60, footerY, 60, 18, I18n.format("gui.button.done"))
                .accent(McaUi.ACCENT_GREEN).compact(true));
        buttonList.add(new McaModernButton(0, panelRight - 4 - 60 - 4 - btnW, footerY, btnW, 18, I18n.format("gui.button.cancel"))
                .accent(McaUi.ACCENT_RED).compact(true));
        buttonList.add(new McaModernButton(51, panelRight - 4 - 60 - 4 - btnW - 4 - 64, footerY, 64, 18,
                I18n.format("gui.editor.random")).accent(McaUi.ACCENT).compact(true));
        buttonList.add(new McaModernButton(52, panelLeft + 6, footerY, 68, 18, I18n.format("gui.button.copyuuid"))
                .accent(McaUi.ACCENT_BLUE).compact(true));

        if (tab == 2) {
            List<Traits.Trait> traits = Traits.all();
            int perPage = traitColumns * traitRows;
            int pages = Math.max(1, (traits.size() + perPage - 1) / perPage);
            traitPage = Math.max(0, Math.min(traitPage, pages - 1));
            McaModernButton prev = new McaModernButton(61, detailLeft + 4, detailBottom - 13, 18, 12, "<")
                    .accent(McaUi.ACCENT_BLUE).compact(true);
            McaModernButton next = new McaModernButton(62, detailLeft + 26, detailBottom - 13, 18, 12, ">")
                    .accent(McaUi.ACCENT_BLUE).compact(true);
            prev.enabled = traitPage > 0;
            next.enabled = traitPage < pages - 1;
            buttonList.add(prev);
            buttonList.add(next);
        }
        if (tab == 4) {
            buttonList.add(new McaModernButton(60, detailLeft + (detailRight - detailLeft) / 2 - 60,
                    detailBottom - 30, 120, 20, I18n.format("gui.editor.openAppearance"))
                    .accent(McaUi.ACCENT_GREEN).compact(true));
        }
    }

    private void applyWorkingToDummy() {
        if (dummy == null) {
            return;
        }
        dummy.set(EntityVillagerMCA.VILLAGER_NAME, workingName == null ? "" : workingName);
        dummy.set(EntityVillagerMCA.GENDER, workingGender);
        dummy.set(EntityVillagerMCA.TEXTURE, workingTexture == null ? "" : workingTexture);
        dummy.set(EntityVillagerMCA.IS_INFECTED, workingInfected);
        dummy.set(EntityVillagerMCA.APPEARANCE_STYLE, workingStyle);
        dummy.set(EntityVillagerMCA.GENETICS, workingGenetics == null ? new NBTTagCompound() : workingGenetics.copy());
        dummy.set(EntityVillagerMCA.TRAITS, workingTraits == null ? new NBTTagCompound() : workingTraits.copy());
        dummy.setGrowingAge(workingGrowingAge);
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        if (nameField != null && nameField.isFocused()) {
            nameField.updateCursorCounter();
            workingName = nameField.getText();
        }
        if (professionField != null && professionField.isFocused()) {
            professionField.updateCursorCounter();
            workingProfession = professionField.getText();
        }
        if (textureField != null && textureField.isFocused()) {
            textureField.updateCursorCounter();
            workingTexture = textureField.getText();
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
        if (button.id >= 100 && button.id < 100 + TAB_KEYS.length) {
            tab = button.id - 100;
            if (tab == 2) {
                traitPage = 0;
            }
            rebuildButtons();
            return;
        }
        if (button.id == 61) {
            traitPage = Math.max(0, traitPage - 1);
            rebuildButtons();
            return;
        }
        if (button.id == 62) {
            traitPage++;
            rebuildButtons();
            return;
        }
        if (button.id == 50) {
            save();
            return;
        }
        if (button.id == 52) {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(villager.getUniqueID().toString()), null);
            if (player != null) {
                player.sendMessage(new net.minecraft.util.text.TextComponentTranslation("notify.editor.uuidcopied"));
            }
            return;
        }
        if (button.id == 51) {
            randomizeCurrentTab();
            return;
        }
        if (button.id == 60) {
            mc.displayGuiScreen(new GuiAppearanceEditor(villager, this));
        }
    }

    private void randomizeCurrentTab() {
        if (tab == 0) {
            workingTexture = mca.api.API.getRandomSkin(villager);
            if (textureField != null) {
                textureField.setText(workingTexture);
            }
        } else if (tab == 1) {
            NBTTagCompound compound = new NBTTagCompound();
            for (Genetics.GeneType type : GENES) {
                compound.setFloat(type.key(), random.nextFloat());
            }
            workingGenetics = compound;
        } else if (tab == 2) {
            NBTTagCompound compound = new NBTTagCompound();
            for (Traits.Trait trait : Traits.all()) {
                if (trait.isEnabled() && random.nextFloat() < 0.18F) {
                    compound.setBoolean(trait.getId(), true);
                }
            }
            workingTraits = compound;
        } else if (tab == 3) {
            List<Personality> list = Personality.all();
            workingPersonality = list.get(random.nextInt(list.size())).getId();
        }
    }

    private void save() {
        String name = nameField == null ? workingName : nameField.getText().trim();
        if (name.isEmpty()) {
            name = workingName;
        }
        String profession = professionField == null ? workingProfession : professionField.getText().trim();
        String texture = textureField == null ? workingTexture : textureField.getText();
        NetMCA.INSTANCE.sendToServer(new NetMCA.EditorUpdate(
                villager.getUniqueID(), name, workingGender, workingInfected, texture, profession,
                workingStyle, workingGenetics, workingTraits, workingPersonality, workingMood, workingGrowingAge));
        mc.displayGuiScreen(null);
    }

    private float geneValue(int index) {
        String key = GENES[Math.floorMod(index, GENES.length)].key();
        return workingGenetics != null && workingGenetics.hasKey(key) ? workingGenetics.getFloat(key) : 0.5F;
    }

    private void setGene(int index, float value) {
        if (workingGenetics == null) {
            workingGenetics = new NBTTagCompound();
        }
        String key = GENES[Math.floorMod(index, GENES.length)].key();
        workingGenetics.setFloat(key, Math.max(0.0F, Math.min(1.0F, value)));
    }

    private boolean traitEnabled(Traits.Trait trait) {
        return workingTraits != null && workingTraits.getBoolean(trait.getId());
    }

    private void toggleTrait(Traits.Trait trait) {
        if (workingTraits == null) {
            workingTraits = new NBTTagCompound();
        }
        if (workingTraits.getBoolean(trait.getId())) {
            workingTraits.removeTag(trait.getId());
        } else {
            workingTraits.setBoolean(trait.getId(), true);
        }
    }

    private int geneBarAt(int mouseX, int mouseY) {
        if (tab != 1) {
            return -1;
        }
        int colW = (detailRight - detailLeft - 16) / 2;
        int rowH = Math.max(14, (detailBottom - detailTop - 18) / 6);
        for (int i = 0; i < GENES.length; i++) {
            int col = i / 6;
            int row = i % 6;
            int x = detailLeft + 8 + col * (colW + 4);
            int y = detailTop + 14 + row * rowH;
            if (mouseX >= x && mouseX <= x + colW - 4 && mouseY >= y && mouseY <= y + rowH - 3) {
                return i;
            }
        }
        return -1;
    }

    private void updateGeneFromMouse(int index, int mouseX) {
        int colW = (detailRight - detailLeft - 16) / 2;
        int col = index / 6;
        int x = detailLeft + 8 + col * (colW + 4);
        float value = (mouseX - (x + 2)) / (float) Math.max(1, colW - 8);
        setGene(index, value);
    }

    private Traits.Trait traitAt(int mouseX, int mouseY) {
        if (tab != 2) {
            return null;
        }
        int perPage = traitColumns * traitRows;
        int start = traitPage * perPage;
        int colW = (detailRight - detailLeft - 16) / traitColumns;
        for (int local = 0; local < perPage; local++) {
            int index = start + local;
            if (index >= Traits.all().size()) {
                break;
            }
            int col = local % traitColumns;
            int row = local / traitColumns;
            int x = detailLeft + 8 + col * colW;
            int y = detailTop + 14 + row * 15;
            if (mouseX >= x && mouseX < x + colW - 4 && mouseY >= y && mouseY <= y + 14) {
                return Traits.all().get(index);
            }
        }
        return null;
    }

    private int personalityAt(int mouseX, int mouseY) {
        if (tab != 3) {
            return -1;
        }
        List<Personality> list = Personality.all();
        int gridTop = detailTop + 14;
        int cellW = (detailRight - detailLeft - 16) / personalityColumns;
        for (int i = 0; i < list.size(); i++) {
            int col = i % personalityColumns;
            int row = i / personalityColumns;
            if (row >= personalityRows) {
                break;
            }
            int x = detailLeft + 8 + col * cellW;
            int y = gridTop + row * 24;
            if (mouseX >= x && mouseX < x + cellW - 4 && mouseY >= y && mouseY <= y + 20) {
                return i;
            }
        }
        return -1;
    }

    private boolean moodBarHovered(int mouseX, int mouseY) {
        if (tab != 3) {
            return false;
        }
        int barX = detailLeft + 8;
        int barY = detailBottom - 24;
        return mouseX >= barX && mouseX <= detailRight - 8 && mouseY >= barY && mouseY <= barY + 10;
    }

    private void updateMoodFromMouse(int mouseX) {
        int barX = detailLeft + 8;
        int widthBar = detailRight - detailLeft - 16;
        float ratio = (mouseX - barX) / (float) Math.max(1, widthBar);
        int clamped = Math.round(ratio * (MoodGroup.MAX_LEVEL - MoodGroup.NORMAL_MIN_LEVEL)) + MoodGroup.NORMAL_MIN_LEVEL;
        workingMood = MoodGroup.clampMood(clamped);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (mouseButton == 0) {
            if (tab == 0 && nameField != null) {
                int infoY = detailBottom - 16;
                int toggleW = (detailRight - detailLeft - 20) / 3;
                int toggleY = infoY - 20;
                if (mouseY >= toggleY && mouseY <= toggleY + 14) {
                    if (mouseX >= detailLeft + 8 && mouseX < detailLeft + 8 + toggleW) {
                        workingGender = workingGender == EnumGender.FEMALE.getId() ? EnumGender.MALE.getId()
                                : EnumGender.FEMALE.getId();
                        return;
                    }
                    if (mouseX >= detailLeft + 12 + toggleW && mouseX < detailLeft + 12 + toggleW * 2) {
                        workingGrowingAge = workingGrowingAge < 0 ? 0 : -12000;
                        return;
                    }
                    if (mouseX >= detailLeft + 16 + toggleW * 2 && mouseX <= detailRight - 8) {
                        workingInfected = !workingInfected;
                        return;
                    }
                }
                nameField.mouseClicked(mouseX, mouseY, mouseButton);
                professionField.mouseClicked(mouseX, mouseY, mouseButton);
                textureField.mouseClicked(mouseX, mouseY, mouseButton);
            }
            int gene = geneBarAt(mouseX, mouseY);
            if (gene >= 0) {
                draggingGene = gene;
                updateGeneFromMouse(gene, mouseX);
                return;
            }
            Traits.Trait trait = traitAt(mouseX, mouseY);
            if (trait != null) {
                toggleTrait(trait);
                return;
            }
            int personalityIndex = personalityAt(mouseX, mouseY);
            if (personalityIndex >= 0) {
                workingPersonality = Personality.all().get(personalityIndex).getId();
                return;
            }
            if (moodBarHovered(mouseX, mouseY)) {
                draggingMood = true;
                updateMoodFromMouse(mouseX);
                return;
            }
            if (mouseX >= previewLeft && mouseX <= previewRight && mouseY >= previewTop && mouseY < previewBottom - 22) {
                draggingPreview = true;
                dragLastX = mouseX;
                dragLastY = mouseY;
                return;
            }
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        if (clickedMouseButton == 0) {
            if (draggingGene >= 0) {
                updateGeneFromMouse(draggingGene, mouseX);
                return;
            }
            if (draggingMood) {
                updateMoodFromMouse(mouseX);
                return;
            }
            if (draggingPreview) {
                previewYawOffset += (mouseX - dragLastX) * 4;
                previewPitchOffset = Math.max(-40, Math.min(40, previewPitchOffset - (mouseY - dragLastY) * 2));
                dragLastX = mouseX;
                dragLastY = mouseY;
            }
        }
        super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        draggingPreview = false;
        draggingGene = -1;
        draggingMood = false;
        super.mouseReleased(mouseX, mouseY, state);
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel == 0) {
            return;
        }
        int mouseX = Mouse.getEventX() * width / mc.displayWidth;
        int mouseY = height - Mouse.getEventY() * height / mc.displayHeight - 1;
        if (mouseX >= previewLeft && mouseX <= previewRight && mouseY >= previewTop && mouseY <= previewBottom) {
            previewZoom = Math.max(0.65F, Math.min(1.5F, previewZoom + (wheel > 0 ? 0.08F : -0.08F)));
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(null);
            return;
        }
        if (tab == 0 && (nameField.isFocused() || professionField.isFocused() || textureField.isFocused())) {
            if (keyCode == Keyboard.KEY_RETURN) {
                save();
                return;
            }
            if (keyCode == Keyboard.KEY_TAB) {
                if (nameField.isFocused()) {
                    nameField.setFocused(false);
                    professionField.setFocused(true);
                } else if (professionField.isFocused()) {
                    professionField.setFocused(false);
                    textureField.setFocused(true);
                } else {
                    textureField.setFocused(false);
                    nameField.setFocused(true);
                }
                return;
            }
            nameField.textboxKeyTyped(typedChar, keyCode);
            professionField.textboxKeyTyped(typedChar, keyCode);
            textureField.textboxKeyTyped(typedChar, keyCode);
            workingName = nameField.getText();
            workingProfession = professionField.getText();
            workingTexture = textureField.getText();
            return;
        }
        if (keyCode == Keyboard.KEY_RETURN) {
            save();
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        long now = System.currentTimeMillis();
        float appear = McaUi.easeOutCubic(Math.min(1.0F, (now - openedAt) / 260.0F));
        computeLayout();
        applyWorkingToDummy();

        McaUi.gradientRect(0, 0, width, height, 0xEE121A23, 0xEE070B11);
        McaUi.drawVignette(this, 0x88101820);
        McaUi.panel(panelLeft, panelTop, panelRight, panelBottom, McaUi.ACCENT);
        McaUi.header(panelLeft, panelTop, panelRight, 20, McaUi.ACCENT);
        fontRenderer.drawStringWithShadow(I18n.format("gui.title.editor"), panelLeft + 8, panelTop + 6, 0xFFFFF4D6);
        String hint = I18n.format("gui.editor.hint");
        fontRenderer.drawString(hint, panelRight - 8 - fontRenderer.getStringWidth(hint), panelTop + 6, 0xFF8FA8BD);

        drawPreview(mouseX, mouseY, partialTicks, appear);

        McaUi.card(detailLeft, detailTop, detailRight, detailBottom, false, false, McaUi.ACCENT);
        if (tab == 0) {
            drawGeneralTab(mouseX, mouseY);
        } else if (tab == 1) {
            drawBodyTab(mouseX, mouseY);
        } else if (tab == 2) {
            drawTraitsTab(mouseX, mouseY, now);
        } else if (tab == 3) {
            drawPersonalityTab(mouseX, mouseY);
        } else {
            drawAppearanceTab();
        }
        super.drawScreen(mouseX, mouseY, partialTicks);

        if (hoveredTraitName != null && hoveredTrait >= 0 && tab == 2) {
            Traits.Trait trait = Traits.all().get(hoveredTrait);
            McaUi.tooltip(this, fontRenderer, Arrays.asList(trait.getName(), trait.getDescription()), mouseX, mouseY);
        }
        if (hoveredPersonality >= 0 && hoveredPersonality < Personality.all().size()) {
            Personality personality = Personality.all().get(hoveredPersonality);
            McaUi.tooltip(this, fontRenderer,
                    Arrays.asList(personality.getLocalizedName(), MCA.getLocalizer().localize(personality.getDescriptionKey())),
                    mouseX, mouseY);
        }
    }

    private void drawPreview(int mouseX, int mouseY, float partialTicks, float appear) {
        McaUi.card(previewLeft, previewTop, previewRight, previewBottom, false, true, McaUi.ACCENT);
        String name = fontRenderer.trimStringToWidth(workingName == null ? "" : workingName, previewRight - previewLeft - 8);
        fontRenderer.drawStringWithShadow(name, previewLeft + (previewRight - previewLeft - fontRenderer.getStringWidth(name)) / 2,
                previewTop + 6, 0xFFFFE9A8);
        int centerX = (previewLeft + previewRight) / 2;
        int pedestalY = previewBottom - 26;
        McaUi.roundedRect(centerX - (previewRight - previewLeft) / 3, pedestalY - 3,
                centerX + (previewRight - previewLeft) / 3, pedestalY + 3, 3, 0x66354B5E);
        if (dummy != null) {
            int boxHeight = previewBottom - previewTop - 44;
            float baseScale = Math.max(28.0F, Math.min(74.0F, boxHeight * 0.70F));
            int scale = Math.max(14, Math.round(baseScale * previewZoom));
            GlStateManager.color(1.0F, 1.0F, 1.0F, Math.max(0.0F, appear));
            try {
                GuiInventory.drawEntityOnScreen(centerX + previewYawOffset * 3, pedestalY, scale,
                        mouseX + previewYawOffset * 2, mouseY + previewPitchOffset * 2, dummy);
            } catch (RuntimeException ignored) {
            }
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    private void drawGeneralTab(int mouseX, int mouseY) {
        drawSectionTitle("gui.editor.tab.general");
        int top = detailTop + 14;
        fontRenderer.drawString(I18n.format("gui.editor.name"), detailLeft + 8, top + 2, 0xFFAAB7C4);
        nameField.y = top + 14;
        nameField.x = detailLeft + 8;
        nameField.width = detailRight - detailLeft - 16;
        nameField.drawTextBox();
        int top2 = top + 34;
        fontRenderer.drawString(I18n.format("gui.editor.profession"), detailLeft + 8, top2 + 2, 0xFFAAB7C4);
        professionField.y = top2 + 14;
        professionField.x = detailLeft + 8;
        professionField.width = detailRight - detailLeft - 16;
        professionField.drawTextBox();
        int top3 = top2 + 34;
        fontRenderer.drawString(I18n.format("gui.editor.texture"), detailLeft + 8, top3 + 2, 0xFFAAB7C4);
        textureField.y = top3 + 14;
        textureField.x = detailLeft + 8;
        textureField.width = detailRight - detailLeft - 16;
        textureField.drawTextBox();

        int infoY = detailBottom - 16;
        String genderName = workingGender == EnumGender.FEMALE.getId() ? I18n.format("gui.button.female")
                : workingGender == EnumGender.MALE.getId() ? I18n.format("gui.button.male") : I18n.format("gui.label.destiny.any");
        String age = workingGrowingAge < 0 ? I18n.format("gui.editor.child") : I18n.format("gui.editor.adult");
        String infected = workingInfected ? I18n.format("gui.editor.infected") : I18n.format("gui.editor.healthy");
        String summary = genderName + "  ·  " + age + "  ·  " + infected;
        fontRenderer.drawString(fontRenderer.trimStringToWidth(summary, detailRight - detailLeft - 16),
                detailLeft + 8, infoY, 0xFF8FA8BD);
        // 点击切换性别/感染/年龄
        int toggleW = (detailRight - detailLeft - 20) / 3;
        int toggleY = infoY - 20;
        drawToggle(detailLeft + 8, toggleY, toggleW, 14, I18n.format("gui.editor.toggleGender"), workingGender == EnumGender.FEMALE.getId(), mouseX, mouseY, "gender");
        drawToggle(detailLeft + 12 + toggleW, toggleY, toggleW, 14, I18n.format("gui.editor.toggleAge"), workingGrowingAge < 0, mouseX, mouseY, "age");
        drawToggle(detailLeft + 16 + toggleW * 2, toggleY, Math.max(24, detailRight - 8 - (detailLeft + 16 + toggleW * 2)),
                14, I18n.format("gui.editor.toggleInfected"), workingInfected, mouseX, mouseY, "infected");
    }

    private void drawToggle(int x, int y, int w, int h, String label, boolean active, int mouseX, int mouseY, String action) {
        boolean hovered = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        McaUi.roundedRect(x, y, x + w, y + h, 3, active ? McaUi.ACCENT_GREEN : hovered ? McaUi.PANEL_BORDER_LIGHT : McaUi.PANEL_BORDER);
        McaUi.roundedRect(x + 1, y + 1, x + w - 1, y + h - 1, 2, active ? 0xFF2A4A38 : hovered ? 0xFF28333E : 0xFF1B222A);
        String trimmed = fontRenderer.trimStringToWidth(label, w - 4);
        fontRenderer.drawString(trimmed, x + (w - fontRenderer.getStringWidth(trimmed)) / 2, y + (h - 7) / 2,
                active ? 0xFFD8F5E2 : 0xFFB9C8D6);
    }

    private void drawSectionTitle(String key) {
        String title = I18n.format(key);
        fontRenderer.drawStringWithShadow(title, detailLeft + 6, detailTop + 4, 0xFFFFE9A8);
        McaUi.divider(detailLeft + 5, detailRight - 5, detailTop + 13, McaUi.ACCENT);
    }

    private void drawBodyTab(int mouseX, int mouseY) {
        drawSectionTitle("gui.editor.tab.body");
        int colW = (detailRight - detailLeft - 16) / 2;
        int rowH = Math.max(14, (detailBottom - detailTop - 18) / 6);
        for (int i = 0; i < GENES.length; i++) {
            int col = i / 6;
            int row = i % 6;
            int x = detailLeft + 8 + col * (colW + 4);
            int y = detailTop + 14 + row * rowH;
            String label = I18n.format(GENES[i].getTranslationKey());
            int percent = Math.round(geneValue(i) * 100.0F);
            String full = fontRenderer.trimStringToWidth(label, colW - 34) + " " + percent + "%";
            fontRenderer.drawString(full, x, y, 0xFFB9C8D6);
            int barX = x;
            int barY = y + 10;
            int barW = Math.max(10, colW - 8);
            McaUi.progressBar(barX, barY, barW, 5, geneValue(i), geneColor(i));
            boolean hovered = mouseX >= x && mouseX <= x + colW - 4 && mouseY >= y && mouseY <= y + rowH - 3;
            if (hovered) {
                McaUi.roundedRect(barX - 1, barY - 2, barX + barW + 1, barY + 7, 2, 0x44F0C462);
            }
        }
    }

    private int geneColor(int index) {
        switch (index) {
            case 0:
            case 1:
            case 2:
                return McaUi.ACCENT_BLUE;
            case 3:
            case 4:
            case 5:
            case 6:
            case 7:
            case 8:
                return McaUi.ACCENT;
            default:
                return McaUi.ACCENT_GREEN;
        }
    }

    private void drawTraitsTab(int mouseX, int mouseY, long now) {
        drawSectionTitle("gui.editor.tab.traits");
        List<Traits.Trait> traits = Traits.all();
        int perPage = traitColumns * traitRows;
        int start = traitPage * perPage;
        int colW = (detailRight - detailLeft - 16) / traitColumns;
        hoveredTrait = -1;
        hoveredTraitName = null;
        for (int local = 0; local < perPage; local++) {
            int index = start + local;
            if (index >= traits.size()) {
                break;
            }
            Traits.Trait trait = traits.get(index);
            int col = local % traitColumns;
            int row = local / traitColumns;
            int x = detailLeft + 8 + col * colW;
            int y = detailTop + 14 + row * 15;
            boolean enabled = traitEnabled(trait) && trait.isEnabled();
            boolean hovered = mouseX >= x && mouseX < x + colW - 4 && mouseY >= y && mouseY <= y + 14;
            if (hovered) {
                hoveredTrait = index;
                hoveredTraitName = trait.getName();
                McaUi.roundedRect(x - 1, y - 1, x + colW - 4, y + 15, 3, 0x33F0C462);
            }
            McaUi.roundedRect(x, y + 2, x + 9, y + 11, 2, enabled ? McaUi.ACCENT_GREEN : McaUi.PANEL_BORDER);
            McaUi.roundedRect(x + 1, y + 3, x + 8, y + 10, 1, enabled ? 0xFF2A4A38 : 0xFF151B21);
            if (enabled) {
                McaUi.roundedRect(x + 3, y + 5, x + 6, y + 8, 1, 0xFFD8F5E2);
            }
            String label = fontRenderer.trimStringToWidth(trait.getName(), colW - 18);
            fontRenderer.drawString(label, x + 12, y + 2, enabled ? 0xFFE8F6EE : trait.isEnabled() ? 0xFFB9C8D6 : 0xFF5F7082);
        }
        int pages = Math.max(1, (traits.size() + perPage - 1) / perPage);
        if (pages > 1) {
            fontRenderer.drawString((traitPage + 1) + "/" + pages, detailLeft + 48, detailBottom - 10, 0xFF7C8A99);
        }
    }

    private void drawPersonalityTab(int mouseX, int mouseY) {
        drawSectionTitle("gui.editor.tab.personality");
        List<Personality> list = Personality.all();
        int gridTop = detailTop + 14;
        int cellW = (detailRight - detailLeft - 16) / personalityColumns;
        hoveredPersonality = -1;
        for (int i = 0; i < list.size(); i++) {
            Personality personality = list.get(i);
            int col = i % personalityColumns;
            int row = i / personalityColumns;
            if (row >= personalityRows) {
                break;
            }
            int x = detailLeft + 8 + col * cellW;
            int y = gridTop + row * 24;
            boolean selected = personality.getId().equals(workingPersonality);
            boolean hovered = mouseX >= x && mouseX < x + cellW - 4 && mouseY >= y && mouseY <= y + 20;
            if (hovered) {
                hoveredPersonality = i;
            }
            McaUi.card(x, y, x + cellW - 4, y + 20, hovered, selected, McaUi.ACCENT);
            String label = fontRenderer.trimStringToWidth(personality.getLocalizedName(), cellW - 10);
            fontRenderer.drawString(label, x + (cellW - 4 - fontRenderer.getStringWidth(label)) / 2, y + 6,
                    selected ? 0xFFFFF4D6 : 0xFFB9C8D6);
        }
        // 心情滑条
        int barX = detailLeft + 8;
        int barY = detailBottom - 24;
        int barW = detailRight - detailLeft - 16;
        String moodText = I18n.format("gui.editor.mood") + ": " + (workingMood >= 0 ? "+" : "") + workingMood
                + " (" + MoodGroup.INSTANCE.getMood(workingMood).getFormattedText() + ")";
        fontRenderer.drawString(fontRenderer.trimStringToWidth(moodText, barW), barX, barY - 11, 0xFFAAB7C4);
        McaUi.progressBar(barX, barY, barW, 8, (workingMood - MoodGroup.NORMAL_MIN_LEVEL) / (float) Math.max(1, MoodGroup.MAX_LEVEL - MoodGroup.NORMAL_MIN_LEVEL),
                workingMood >= 0 ? McaUi.ACCENT_GREEN : McaUi.ACCENT_RED);
        if (moodBarHovered(mouseX, mouseY) || draggingMood) {
            McaUi.roundedRect(barX - 1, barY - 1, barX + barW + 1, barY + 9, 2, 0x44F0C462);
        }
    }

    private void drawAppearanceTab() {
        drawSectionTitle("gui.editor.tab.appearance");
        AppearanceStyle style = AppearanceStyle.unpack(workingStyle);
        int y = detailTop + 18;
        for (int comp = 0; comp < AppearanceStyle.COMPONENT_COUNT; comp++) {
            String title = I18n.format("gui.appearance.component." + componentKey(comp));
            String desc = AppearanceCatalog.describeComponentValue(comp, style.getComponent(comp));
            String line = title + ": #" + (style.getComponent(comp) + 1) + "  " + desc;
            fontRenderer.drawString(fontRenderer.trimStringToWidth(line, detailRight - detailLeft - 16),
                    detailLeft + 8, y, 0xFFB9C8D6);
            y += 11;
        }
        String hint = I18n.format("gui.editor.appearance.hint");
        List<String> lines = McaUi.wrap(fontRenderer, hint, detailRight - detailLeft - 16);
        int hintY = Math.min(detailBottom - 46, y + 4);
        for (int i = 0; i < Math.min(2, lines.size()); i++) {
            fontRenderer.drawString(lines.get(i), detailLeft + 8, hintY + i * 10, 0xFF7C8A99);
        }
    }

    private String componentKey(int comp) {
        switch (comp) {
            case AppearanceStyle.COMPONENT_SKIN:
                return "skin";
            case AppearanceStyle.COMPONENT_FACE:
                return "face";
            case AppearanceStyle.COMPONENT_HAIR:
                return "hair";
            case AppearanceStyle.COMPONENT_LAYERED_HAIR:
                return "layered_hair";
            case AppearanceStyle.COMPONENT_CLOTHING:
                return "clothing";
            default:
                return "unknown";
        }
    }
}
