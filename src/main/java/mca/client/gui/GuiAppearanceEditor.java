package mca.client.gui;

import mca.appearance.AppearanceStyle;
import mca.client.gui.component.McaModernButton;
import mca.client.render.AppearanceCatalog;
import mca.client.render.PlayerAppearanceClient;
import mca.core.MCA;
import mca.core.forge.NetMCA;
import mca.entity.EntityVillagerMCA;
import mca.enums.EnumGender;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 26.2 VillagerEditorScreen 风格的完整外观编辑器：
 * 3D 实时预览、分类标签、分页部件画廊、悬停预览、随机/重置与保存。
 */
@SideOnly(Side.CLIENT)
public class GuiAppearanceEditor extends GuiScreen {
    private final EntityVillagerMCA villager;
    private final EntityPlayer player;
    private final boolean comb;
    private final boolean playerMode;
    private final boolean needleMode;
    private final boolean adminMode;
    private final GuiScreen parent;
    private AppearanceStyle style;
    private AppearanceStyle originalStyle;
    private int component = AppearanceStyle.COMPONENT_SKIN;
    private int pageIndex;
    private long openedAt;
    private int hoverValue = -1;
    private int hoveredTab = -1;
    private int previewYawOffset;
    private int previewPitchOffset;
    private float previewZoom = 1.0F;
    private boolean draggingPreview;
    private int dragLastX;
    private int dragLastY;
    private EntityVillagerMCA dummy;
    private final Random random = new Random();
    private final List<Integer> availableComponents = new ArrayList<>();

    // 当前帧画廊几何信息
    private int galleryLeft;
    private int galleryTop;
    private int galleryRight;
    private int galleryBottom;
    private int tileW;
    private int tileH;
    private int tileGap = 5;
    private int columns;
    private int rows;
    private int pageSize;
    private int previewLeft;
    private int previewRight;
    private int previewTop;
    private int previewBottom;
    private int contentTop;
    private int contentBottom;
    private int panelLeft;
    private int panelRight;
    private int panelTop;
    private int panelBottom;

    public GuiAppearanceEditor(EntityVillagerMCA villager, EntityPlayer player, boolean comb) {
        this.villager = villager;
        this.player = player;
        this.comb = comb;
        this.playerMode = false;
        this.needleMode = !comb;
        this.adminMode = false;
        this.parent = null;
    }

    public GuiAppearanceEditor(EntityVillagerMCA villager, GuiScreen parent) {
        this.villager = villager;
        this.player = null;
        this.comb = false;
        this.playerMode = false;
        this.needleMode = false;
        this.adminMode = true;
        this.parent = parent;
    }

    public GuiAppearanceEditor(EntityPlayer player) {
        this.villager = null;
        this.player = player;
        this.comb = false;
        this.playerMode = true;
        this.needleMode = false;
        this.adminMode = false;
        this.parent = null;
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        buttonList.clear();
        if (style == null) {
            if (villager != null) {
                style = AppearanceStyle.resolve(villager);
            } else if (player != null) {
                style = PlayerAppearanceClient.getStyle(player);
            } else {
                style = new AppearanceStyle(0, 0, 0, 0, 0);
            }
            originalStyle = style;
        }
        availableComponents.clear();
        if (comb) {
            availableComponents.add(AppearanceStyle.COMPONENT_HAIR);
            availableComponents.add(AppearanceStyle.COMPONENT_LAYERED_HAIR);
            component = AppearanceStyle.COMPONENT_HAIR;
        } else if (needleMode) {
            availableComponents.add(AppearanceStyle.COMPONENT_CLOTHING);
            component = AppearanceStyle.COMPONENT_CLOTHING;
        } else {
            for (int i = 0; i < AppearanceStyle.COMPONENT_COUNT; i++) {
                availableComponents.add(i);
            }
            if (component < 0 || component >= AppearanceStyle.COMPONENT_COUNT) {
                component = AppearanceStyle.COMPONENT_SKIN;
            }
        }
        if (villager != null) {
            prepareDummy();
        }
        openedAt = System.currentTimeMillis();
        rebuildButtons();
    }

    private void prepareDummy() {
        if (mc.world == null || dummy != null) {
            return;
        }
        try {
            dummy = new EntityVillagerMCA(mc.world);
            dummy.set(EntityVillagerMCA.VILLAGER_NAME, villager.get(EntityVillagerMCA.VILLAGER_NAME));
            dummy.set(EntityVillagerMCA.GENDER, villager.get(EntityVillagerMCA.GENDER));
            dummy.set(EntityVillagerMCA.TEXTURE, villager.get(EntityVillagerMCA.TEXTURE));
            dummy.set(EntityVillagerMCA.AGE_STATE, villager.get(EntityVillagerMCA.AGE_STATE));
            dummy.set(EntityVillagerMCA.IS_INFECTED, villager.get(EntityVillagerMCA.IS_INFECTED));
            dummy.set(EntityVillagerMCA.TRAITS, villager.get(EntityVillagerMCA.TRAITS).copy());
            dummy.set(EntityVillagerMCA.GENETICS, villager.get(EntityVillagerMCA.GENETICS).copy());
            dummy.setGrowingAge(villager.getGrowingAge());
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
        int headerBottom = panelTop + 22;
        int tabsBottom = headerBottom + 20;
        contentTop = tabsBottom + 4;
        int footerTop = panelBottom - 26;
        contentBottom = footerTop - 4;
        int innerWidth = panelRight - panelLeft - 8;
        int previewWidth = Math.max(96, Math.min(156, innerWidth * 42 / 100));
        previewLeft = panelLeft + 4;
        previewRight = previewLeft + previewWidth;
        previewTop = contentTop;
        previewBottom = contentBottom;
        galleryLeft = previewRight + 5;
        galleryRight = panelRight - 4;
        galleryTop = contentTop;
        galleryBottom = contentBottom;
        int galleryWidth = Math.max(60, galleryRight - galleryLeft - 8);
        int galleryHeight = Math.max(36, galleryBottom - galleryTop - 16);
        columns = Math.max(3, Math.min(6, (galleryWidth + tileGap) / (34 + tileGap)));
        rows = Math.max(2, Math.min(4, (galleryHeight + tileGap) / (32 + tileGap)));
        tileW = (galleryWidth - tileGap * (columns - 1)) / columns;
        tileH = (galleryHeight - tileGap * (rows - 1)) / rows;
        pageSize = columns * rows;
    }

    private void rebuildButtons() {
        computeLayout();
        buttonList.clear();
        // 分类标签
        int tabCount = availableComponents.size();
        int tabGap = 4;
        int tabsWidth = panelRight - panelLeft - 12;
        int tabW = Math.min(86, (tabsWidth - tabGap * (tabCount - 1)) / tabCount);
        int tabsTotal = tabW * tabCount + tabGap * (tabCount - 1);
        int tabX = width / 2 - tabsTotal / 2;
        int tabY = panelTop + 24;
        for (int i = 0; i < tabCount; i++) {
            int comp = availableComponents.get(i);
            McaModernButton tab = new McaModernButton(100 + comp, tabX + i * (tabW + tabGap), tabY, tabW, 18,
                    componentTitle(comp));
            tab.accent(componentAccent(comp));
            tab.selected(comp == component);
            tab.compact(true);
            buttonList.add(tab);
        }

        // 预览面板旋转控制
        int rotY = previewBottom - 20;
        int rotSize = 16;
        McaModernButton rotL = new McaModernButton(206, previewLeft + 4, rotY, rotSize, 16, "<").accent(McaUi.ACCENT_BLUE);
        McaModernButton rotR = new McaModernButton(207, previewLeft + 4 + rotSize + 2, rotY, rotSize, 16, ">").accent(McaUi.ACCENT_BLUE);
        rotL.compact(true);
        rotR.compact(true);
        buttonList.add(rotL);
        buttonList.add(rotR);

        // 底部操作按钮
        int footerY = panelBottom - 22;
        int btnGap = 4;
        int saveW = 58;
        int cancelW = 44;
        int resetW = 44;
        int randomW = 48;
        McaModernButton save = new McaModernButton(205, panelRight - 4 - saveW, footerY, saveW, 18,
                I18n.format("gui.appearance.save")).accent(McaUi.ACCENT_GREEN);
        McaModernButton cancel = new McaModernButton(0, save.x - btnGap - cancelW, footerY, cancelW, 18,
                I18n.format("gui.appearance.cancel")).accent(McaUi.ACCENT_RED);
        McaModernButton reset = new McaModernButton(204, cancel.x - btnGap - resetW, footerY, resetW, 18,
                I18n.format("gui.appearance.reset")).accent(McaUi.ACCENT_BLUE);
        McaModernButton randomBtn = new McaModernButton(203, reset.x - btnGap - randomW, footerY, randomW, 18,
                I18n.format("gui.appearance.random")).accent(McaUi.ACCENT);
        save.compact(true);
        cancel.compact(true);
        reset.compact(true);
        randomBtn.compact(true);
        buttonList.add(save);
        buttonList.add(cancel);
        buttonList.add(reset);
        buttonList.add(randomBtn);

        // 画廊翻页
        int pages = Math.max(1, (getOptionCount() + pageSize - 1) / pageSize);
        pageIndex = Math.max(0, Math.min(pageIndex, pages - 1));
        McaModernButton prevPage = new McaModernButton(201, galleryLeft + 2, galleryBottom - 12, 16, 12, "<")
                .accent(McaUi.ACCENT_BLUE).compact(true);
        McaModernButton nextPage = new McaModernButton(202, galleryRight - 18, galleryBottom - 12, 16, 12, ">")
                .accent(McaUi.ACCENT_BLUE).compact(true);
        prevPage.enabled = pageIndex > 0;
        nextPage.enabled = pageIndex < pages - 1;
        buttonList.add(prevPage);
        buttonList.add(nextPage);

        // 选项前后切换
        McaModernButton optionPrev = new McaModernButton(208, galleryLeft + 22, galleryBottom - 12, 18, 12, "<")
                .accent(McaUi.ACCENT).compact(true);
        McaModernButton optionNext = new McaModernButton(209, galleryLeft + 42, galleryBottom - 12, 18, 12, ">")
                .accent(McaUi.ACCENT).compact(true);
        buttonList.add(optionPrev);
        buttonList.add(optionNext);
    }

    private String componentTitle(int comp) {
        String key = "gui.appearance.component." + componentKey(comp);
        String localized = I18n.format(key);
        if (!localized.equals(key)) {
            return localized;
        }
        return AppearanceCatalog.getComponentTitle(comp);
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

    private int componentAccent(int comp) {
        switch (comp) {
            case AppearanceStyle.COMPONENT_SKIN:
                return 0xFFE4B07A;
            case AppearanceStyle.COMPONENT_FACE:
                return McaUi.ACCENT_BLUE;
            case AppearanceStyle.COMPONENT_HAIR:
                return 0xFFC98AFF;
            case AppearanceStyle.COMPONENT_LAYERED_HAIR:
                return 0xFFFF9BCB;
            case AppearanceStyle.COMPONENT_CLOTHING:
                return McaUi.ACCENT_GREEN;
            default:
                return McaUi.ACCENT;
        }
    }

    private int getOptionCount() {
        if (villager == null) {
            switch (component) {
                case AppearanceStyle.COMPONENT_SKIN:
                    return AppearanceStyle.SKIN_OPTION_COUNT;
                case AppearanceStyle.COMPONENT_FACE:
                    return Math.max(1, AppearanceCatalog.getFaceCount());
                case AppearanceStyle.COMPONENT_HAIR:
                    return AppearanceStyle.HAIR_COUNT;
                case AppearanceStyle.COMPONENT_LAYERED_HAIR:
                    return AppearanceStyle.LAYERED_HAIR_COUNT;
                case AppearanceStyle.COMPONENT_CLOTHING:
                    return AppearanceStyle.CLOTHING_VARIANT_COUNT;
                default:
                    return 1;
            }
        }
        switch (component) {
            case AppearanceStyle.COMPONENT_SKIN:
                return AppearanceStyle.SKIN_OPTION_COUNT;
            case AppearanceStyle.COMPONENT_FACE:
                return Math.max(1, AppearanceCatalog.getFaceCount());
            case AppearanceStyle.COMPONENT_HAIR:
                return Math.max(1, AppearanceCatalog.getHairCount(
                        EnumGender.byId(villager.get(EntityVillagerMCA.GENDER))));
            case AppearanceStyle.COMPONENT_LAYERED_HAIR:
                return AppearanceStyle.LAYERED_HAIR_COUNT;
            case AppearanceStyle.COMPONENT_CLOTHING:
                return AppearanceCatalog.getClothingCountForVillager(villager);
            default:
                return 1;
        }
    }

    private int currentValue() {
        int count = getOptionCount();
        return Math.floorMod(style.getComponent(component), Math.max(1, count));
    }

    private void selectValue(int value) {
        if (style == null) {
            return;
        }
        int count = Math.max(1, getOptionCount());
        int normalized = Math.floorMod(value, count);
        style = style.withComponent(component, normalized);
        applyPreview(style);
        pageIndex = Math.max(0, Math.min(pageIndex, Math.max(0, (count - 1) / pageSize)));
        rebuildButtons();
    }

    private void applyPreview(AppearanceStyle previewStyle) {
        if (previewStyle == null) {
            return;
        }
        if (playerMode && player != null) {
            PlayerAppearanceClient.setStyle(player.getUniqueID(), previewStyle.pack());
        } else if (dummy != null) {
            dummy.set(EntityVillagerMCA.APPEARANCE_STYLE, previewStyle.pack());
        }
    }

    private void restorePreviewStyle() {
        if (playerMode && player != null) {
            if (originalStyle != null) {
                PlayerAppearanceClient.setStyle(player.getUniqueID(), originalStyle.pack());
            }
        } else if (dummy != null && originalStyle != null) {
            dummy.set(EntityVillagerMCA.APPEARANCE_STYLE, originalStyle.pack());
        }
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id == 0) {
            restorePreviewStyle();
            mc.displayGuiScreen(parent);
            return;
        }
        if (button.id >= 100 && button.id < 100 + AppearanceStyle.COMPONENT_COUNT) {
            int next = button.id - 100;
            if (availableComponents.contains(next) && next != component) {
                component = next;
                pageIndex = 0;
                hoverValue = -1;
                rebuildButtons();
            }
            return;
        }
        if (button.id == 201) {
            pageIndex = Math.max(0, pageIndex - 1);
            rebuildButtons();
            return;
        }
        if (button.id == 202) {
            pageIndex++;
            rebuildButtons();
            return;
        }
        if (button.id == 208) {
            selectValue(currentValue() - 1);
            return;
        }
        if (button.id == 209) {
            selectValue(currentValue() + 1);
            return;
        }
        if (button.id == 203) {
            int count = Math.max(1, getOptionCount());
            int value = count <= 1 ? 0 : random.nextInt(count);
            if (component == AppearanceStyle.COMPONENT_SKIN) {
                value = random.nextInt(count);
            }
            selectValue(value);
            return;
        }
        if (button.id == 204) {
            if (playerMode && player != null) {
                style = mca.appearance.PlayerAppearanceData.defaultsFor(player.getUniqueID());
            } else if (villager != null) {
                style = AppearanceStyle.defaultsFor(villager);
            } else {
                style = new AppearanceStyle(0, 0, 0, 0, 0);
            }
            applyPreview(style);
            pageIndex = 0;
            rebuildButtons();
            return;
        }
        if (button.id == 205) {
            save();
            return;
        }
        if (button.id == 206) {
            previewYawOffset += 22;
            return;
        }
        if (button.id == 207) {
            previewYawOffset -= 22;
        }
    }

    private void save() {
        if (style != null) {
            if (playerMode && player != null) {
                PlayerAppearanceClient.setStyle(player.getUniqueID(), style.pack());
                NetMCA.INSTANCE.sendToServer(new NetMCA.SetPlayerAppearance(style.pack()));
            } else if (villager != null) {
                NetMCA.INSTANCE.sendToServer(new NetMCA.SetAppearance(villager.getUniqueID(), style.pack()));
                if (adminMode && parent instanceof GuiVillagerEditor) {
                    ((GuiVillagerEditor) parent).onAppearanceSaved(style.pack());
                }
                if (!adminMode && (comb || needleMode)) {
                    NetMCA.INSTANCE.sendToServer(new NetMCA.DamageHeldItem());
                }
            }
        }
        mc.displayGuiScreen(parent);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (mouseButton == 0) {
            int clickedValue = tileValueAt(mouseX, mouseY);
            if (clickedValue >= 0) {
                selectValue(clickedValue);
                return;
            }
            if (mouseX >= previewLeft && mouseX <= previewRight && mouseY >= previewTop && mouseY < previewBottom - 20) {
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
        if (draggingPreview && clickedMouseButton == 0) {
            previewYawOffset += (mouseX - dragLastX) * 4;
            previewPitchOffset = Math.max(-40, Math.min(40, previewPitchOffset - (mouseY - dragLastY) * 2));
            dragLastX = mouseX;
            dragLastY = mouseY;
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
        if (wheel == 0) {
            return;
        }
        int mouseX = Mouse.getEventX() * this.width / this.mc.displayWidth;
        int mouseY = this.height - Mouse.getEventY() * this.height / this.mc.displayHeight - 1;
        if (mouseX >= previewLeft && mouseX <= previewRight && mouseY >= previewTop && mouseY <= previewBottom) {
            previewZoom = Math.max(0.65F, Math.min(1.5F, previewZoom + (wheel > 0 ? 0.08F : -0.08F)));
            return;
        }
        if (mouseX >= galleryLeft && mouseX <= galleryRight && mouseY >= galleryTop && mouseY <= galleryBottom) {
            if (wheel > 0) {
                selectValue(currentValue() + 1);
            } else if (wheel < 0) {
                selectValue(currentValue() - 1);
            }
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            restorePreviewStyle();
            mc.displayGuiScreen(parent);
            return;
        }
        if (keyCode == Keyboard.KEY_LEFT) {
            selectValue(currentValue() - 1);
            return;
        }
        if (keyCode == Keyboard.KEY_RIGHT) {
            selectValue(currentValue() + 1);
            return;
        }
        if (keyCode == Keyboard.KEY_UP || keyCode == Keyboard.KEY_DOWN) {
            int idx = availableComponents.indexOf(component);
            if (!availableComponents.isEmpty()) {
                idx = Math.floorMod(idx + (keyCode == Keyboard.KEY_UP ? -1 : 1), availableComponents.size());
                component = availableComponents.get(idx);
                pageIndex = 0;
                rebuildButtons();
            }
            return;
        }
        if (keyCode == Keyboard.KEY_R) {
            actionPerformed(new McaModernButton(203, 0, 0, 0, 0, ""));
            return;
        }
        if (keyCode == Keyboard.KEY_S || keyCode == Keyboard.KEY_RETURN) {
            save();
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    private int tileValueAt(int mouseX, int mouseY) {
        if (mouseX < galleryLeft || mouseX >= galleryRight || mouseY < galleryTop || mouseY >= galleryBottom - 14) {
            return -1;
        }
        int count = getOptionCount();
        int start = pageIndex * pageSize;
        int localX = mouseX - galleryLeft - 4;
        int localY = mouseY - galleryTop - 16;
        if (localX < 0 || localY < 0) {
            return -1;
        }
        int col = localX / (tileW + tileGap);
        int row = localY / (tileH + tileGap);
        if (col < 0 || col >= columns || row < 0 || row >= rows) {
            return -1;
        }
        int index = row * columns + col;
        int value = start + index;
        if (index >= pageSize || value >= count) {
            return -1;
        }
        return value;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        long now = System.currentTimeMillis();
        float appear = McaUi.easeOutCubic(Math.min(1.0F, (now - openedAt) / 260.0F));
        computeLayout();

        McaUi.gradientRect(0, 0, width, height, 0xEE111922, 0xEE070B11);
        McaUi.drawVignette(this, 0x88101820);
        McaUi.panel(panelLeft, panelTop, panelRight, panelBottom, componentAccent(component));
        McaUi.header(panelLeft, panelTop, panelRight, 20, componentAccent(component));

        String titleKey = adminMode ? "gui.appearance.admin.title"
                : playerMode ? "gui.appearance.player.title"
                : comb ? "item.comb.name" : "item.needle_and_thread.name";
        String title = I18n.format(titleKey);
        if (title.equals(titleKey)) {
            title = I18n.format("gui.appearance.title");
        }
        fontRenderer.drawStringWithShadow(title, panelLeft + 8, panelTop + 6, 0xFFFFF4D6);
        String modeHint = adminMode ? I18n.format("gui.appearance.admin.hint")
                : comb ? I18n.format("gui.appearance.comb.hint")
                : needleMode ? I18n.format("gui.appearance.needle.hint")
                : playerMode ? I18n.format("gui.appearance.player.hint") : I18n.format("gui.appearance.hint");
        String rightText = fontRenderer.trimStringToWidth(modeHint, Math.max(40, panelRight - panelLeft - 140));
        fontRenderer.drawString(rightText, panelRight - 8 - fontRenderer.getStringWidth(rightText), panelTop + 6, 0xFF8FA8BD);

        // 预览面板内容
        drawPreviewPanel(mouseX, mouseY, partialTicks, appear);

        // 画廊
        drawGallery(mouseX, mouseY, appear);

        // 底部状态
        int footerY = panelBottom - 22;
        String valueText = AppearanceCatalog.describeComponentValue(component, currentValue())
                + "  " + (currentValue() + 1) + "/" + getOptionCount();
        int stateMax = Math.max(60, (panelLeft + 400 < panelRight ? 190 : panelRight - panelLeft - 260));
        fontRenderer.drawString(fontRenderer.trimStringToWidth(componentTitle(component) + ": " + valueText, stateMax),
                panelLeft + 8, footerY + 5, 0xFFAAB7C4);
        int pages = Math.max(1, (getOptionCount() + pageSize - 1) / pageSize);
        if (pages > 1) {
            String pageText = (pageIndex + 1) + "/" + pages;
            fontRenderer.drawString(pageText, galleryRight - 40, galleryBottom - 10, 0xFF7C8A99);
        }

        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void drawPreviewPanel(int mouseX, int mouseY, float partialTicks, float appear) {
        McaUi.card(previewLeft, previewTop, previewRight, previewBottom, false, true, componentAccent(component));
        String name = villager != null ? villager.get(EntityVillagerMCA.VILLAGER_NAME) : player == null ? "" : player.getName();
        String nameTrimmed = fontRenderer.trimStringToWidth(name, Math.max(20, previewRight - previewLeft - 10));
        fontRenderer.drawStringWithShadow(nameTrimmed, previewLeft + (previewRight - previewLeft - fontRenderer.getStringWidth(nameTrimmed)) / 2,
                previewTop + 7, 0xFFFFE9A8);

        // 悬停预览：临时应用悬停选项
        hoverValue = tileValueAt(mouseX, mouseY);
        AppearanceStyle shown = style;
        if (hoverValue >= 0 && style != null) {
            shown = style.withComponent(component, hoverValue);
        }
        applyPreview(shown);

        // 悬停分类提示
        hoveredTab = -1;
        int tabY = panelTop + 24;
        for (int comp : availableComponents) {
            if (mouseY >= tabY && mouseY < tabY + 18) {
                // 标签区域由按钮绘制，仅用于提示
                hoveredTab = comp;
                break;
            }
        }

        EntityLivingBase previewEntity = playerMode ? player : dummy;
        int centerX = (previewLeft + previewRight) / 2;
        int pedestalY = previewBottom - 28;
        McaUi.roundedRect(centerX - (previewRight - previewLeft) / 2 + 10, pedestalY - 2,
                centerX + (previewRight - previewLeft) / 2 - 10, pedestalY + 2, 2, 0x552B3B4A);
        McaUi.roundedRect(centerX - (previewRight - previewLeft) / 3, pedestalY - 4,
                centerX + (previewRight - previewLeft) / 3, pedestalY + 4, 4, 0x77354B5E);
        if (previewEntity != null) {
            int boxHeight = previewBottom - previewTop - 44;
            float baseScale = Math.max(28.0F, Math.min(74.0F, boxHeight * 0.70F));
            int scale = Math.max(14, Math.round(baseScale * previewZoom));
            int entityX = centerX + previewYawOffset * 3;
            int entityY = previewBottom - 28;
            GlStateManager.color(1.0F, 1.0F, 1.0F, Math.max(0.0F, appear));
            try {
                GuiInventory.drawEntityOnScreen(entityX, entityY, scale,
                        mouseX + previewYawOffset * 2, mouseY + previewPitchOffset * 2, previewEntity);
            } catch (RuntimeException ignored) {
            }
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        } else {
            drawCenteredString(fontRenderer, "?", centerX, previewTop + 54, 0xFF5F7082);
        }

        // 预览底部提示
        fontRenderer.drawStringWithShadow(I18n.format("gui.appearance.preview.drag"), previewLeft + 4, previewBottom - 31, 0xFF7C8A99);
        if (hoverValue >= 0) {
            fontRenderer.drawStringWithShadow("→ " + AppearanceCatalog.describeComponentValue(component, hoverValue),
                    previewLeft + 4, previewBottom - 42, 0xFFFFE9A8);
        }
    }

    private void drawGallery(int mouseX, int mouseY, float appear) {
        McaUi.card(galleryLeft, galleryTop, galleryRight, galleryBottom, false, false, componentAccent(component));
        String compTitle = componentTitle(component);
        fontRenderer.drawStringWithShadow(compTitle, galleryLeft + 4, galleryTop + 4, 0xFFE6EEF4);
        // 已选值说明
        String valueDesc = AppearanceCatalog.describeComponentValue(component, currentValue());
        int count = getOptionCount();
        String meta = (currentValue() + 1) + "/" + count;
        fontRenderer.drawString(meta, galleryRight - 6 - fontRenderer.getStringWidth(meta), galleryTop + 4, 0xFF8FA8BD);
        McaUi.divider(galleryLeft + 4, galleryRight - 4, galleryTop + 13, componentAccent(component));

        int start = pageIndex * pageSize;
        int selected = currentValue();
        for (int local = 0; local < pageSize; local++) {
            int value = start + local;
            if (value >= count) {
                break;
            }
            int col = local % columns;
            int row = local / columns;
            float stagger = McaUi.easeOutCubic(Math.min(1.0F, Math.max(0.0F, appear * 1.8F - local * 0.03F)));
            int x = galleryLeft + 4 + col * (tileW + tileGap);
            int y = galleryTop + 16 + row * (tileH + tileGap) + (int) ((1.0F - stagger) * 8);
            boolean isSelected = value == selected;
            boolean isHovered = value == hoverValue;
            drawOptionTile(x, y, tileW, tileH, value, isSelected, isHovered);
        }

        if (hoverValue >= 0) {
            List<String> tip = new ArrayList<>();
            tip.add(componentTitle(component) + " #" + (hoverValue + 1));
            tip.add(AppearanceCatalog.describeComponentValue(component, hoverValue));
            tip.add(I18n.format("gui.appearance.tile.tooltip"));
            McaUi.tooltip(this, fontRenderer, tip, mouseX, mouseY);
        }
    }

    private void drawOptionTile(int x, int y, int w, int h, int value, boolean selected, boolean hovered) {
        int accent = componentAccent(component);
        McaUi.roundedRect(x, y, x + w, y + h, 4, selected ? accent : hovered ? McaUi.mix(McaUi.PANEL_BORDER, accent, 0.6F) : McaUi.PANEL_BORDER);
        McaUi.roundedRect(x + 1, y + 1, x + w - 1, y + h - 1, 3,
                selected ? McaUi.mix(McaUi.PANEL_BG_LIGHT, accent, 0.22F)
                        : hovered ? McaUi.mix(McaUi.PANEL_BG_LIGHT, accent, 0.12F) : 0xFF1B232B);
        if (selected) {
            McaUi.roundedRect(x + 4, y + h - 3, x + w - 4, y + h - 1, 1, accent);
        }
        int chipSize = Math.min(w - 8, h - 14);
        int chipX = x + (w - chipSize) / 2;
        int chipY = y + 4;
        if (component == AppearanceStyle.COMPONENT_SKIN) {
            int skinColor = skinSwatchColor(value);
            McaUi.roundedRect(chipX, chipY, chipX + chipSize, chipY + chipSize, 3, 0xFF0E141A);
            McaUi.roundedRect(chipX + 1, chipY + 1, chipX + chipSize - 1, chipY + chipSize - 1, 2, skinColor);
            if (value == 0) {
                McaUi.roundedRect(chipX + 2, chipY + 2, chipX + chipSize / 2, chipY + chipSize - 2, 1, McaUi.alpha(0xFFFFFFFF, 0.35F));
            }
        } else {
            int chipColor = optionColor(component, value);
            McaUi.roundedRect(chipX, chipY, chipX + chipSize, chipY + chipSize, 3, 0xFF0E141A);
            McaUi.gradientRounded(chipX + 1, chipY + 1, chipX + chipSize - 1, chipY + chipSize - 1, 2,
                    McaUi.mix(chipColor, 0xFFFFFFFF, 0.22F), McaUi.mix(chipColor, 0xFF000000, 0.35F));
            String glyph = optionGlyph(component);
            fontRenderer.drawString(glyph, chipX + (chipSize - fontRenderer.getStringWidth(glyph)) / 2,
                    chipY + (chipSize - 7) / 2, 0xFFF7FAFC);
        }
        String label = String.valueOf(value + 1);
        int color = selected ? 0xFFFFF4D6 : hovered ? 0xFFE6EEF4 : 0xFFAAB7C4;
        fontRenderer.drawString(label, x + (w - fontRenderer.getStringWidth(label)) / 2, y + h - 11, color);
    }

    private int skinSwatchColor(int value) {
        switch (value) {
            case 0:
                return 0xFF9AAFC0;
            case 1:
                return 0xFFF3D2B3;
            case 2:
                return 0xFFE1B083;
            case 3:
                return 0xFFBE8354;
            case 4:
                return 0xFF905C37;
            case 5:
                return 0xFF5F3A22;
            default:
                return 0xFFB8B8B8;
        }
    }

    private int optionColor(int comp, int value) {
        int[] palette;
        switch (comp) {
            case AppearanceStyle.COMPONENT_HAIR:
                palette = new int[]{0xFF3B2A20, 0xFF6B4423, 0xFFB07B3D, 0xFFE4C77B, 0xFFB04A3B, 0xFF7B4FA3, 0xFF4F8FC0, 0xFFE79BC0};
                break;
            case AppearanceStyle.COMPONENT_LAYERED_HAIR:
                palette = new int[]{0xFF59453B, 0xFF8A5A3A, 0xFFC69A57, 0xFF8B6BB5, 0xFF5A8CB8, 0xFFC96D7D};
                break;
            case AppearanceStyle.COMPONENT_CLOTHING:
                palette = new int[]{0xFF4F8F6A, 0xFF6E7FB8, 0xFFB07A4A, 0xFF9A5E7C, 0xFF5D8F9A, 0xFFB8A45C, 0xFFA35A4B};
                break;
            case AppearanceStyle.COMPONENT_FACE:
                palette = new int[]{0xFF7FA8C9, 0xFF89B8A2, 0xFFC9A77F, 0xFFB08FC9, 0xFFC98F8F};
                break;
            default:
                palette = new int[]{0xFF8899AA};
        }
        return palette[Math.floorMod(value, palette.length)];
    }

    private String optionGlyph(int comp) {
        switch (comp) {
            case AppearanceStyle.COMPONENT_FACE:
                return "F";
            case AppearanceStyle.COMPONENT_HAIR:
                return "H";
            case AppearanceStyle.COMPONENT_LAYERED_HAIR:
                return "L";
            case AppearanceStyle.COMPONENT_CLOTHING:
                return "C";
            default:
                return "?";
        }
    }
}
