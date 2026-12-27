package mca.client.gui;

import mca.client.gui.component.McaModernButton;
import mca.core.forge.NetMCA;
import mca.village.BuildingType;
import mca.village.BuildingTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * BuildingPolymorphScreen 的现代 1.12.2 版本：卡片网格、悬停放大、类型详情面板、
 * 分页与打开/切换动画。
 */
@SideOnly(Side.CLIENT)
public class GuiBuildingPolymorph extends GuiScreen {
    private static final int COLUMNS = 4;
    private static final int ROWS = 3;
    private static final int PAGE_SIZE = COLUMNS * ROWS;
    private static final int CELL = 30;
    private static final int CELL_GAP = 7;

    private final List<String> matchingTypes;
    private final BlockPos scanPos;
    private final String action;
    private final int expectedId;
    private final GuiScreen parent;
    private int page;
    private String hoveredType;
    private long openedAt;
    private long pageChangedAt;
    private int panelLeft;
    private int panelRight;
    private int panelTop;
    private int panelBottom;
    private int gridX;
    private int gridY;

    public GuiBuildingPolymorph(List<String> matchingTypes, BlockPos scanPos, String action,
                                int expectedId, GuiScreen parent) {
        this.matchingTypes = matchingTypes == null
                ? new ArrayList<String>() : new ArrayList<>(matchingTypes);
        this.scanPos = scanPos;
        this.action = action;
        this.expectedId = expectedId;
        this.parent = parent;
        this.openedAt = System.currentTimeMillis();
        this.pageChangedAt = this.openedAt;
    }

    private void computeLayout() {
        panelLeft = Math.max(10, width / 2 - Math.min(190, width / 2 - 10));
        panelRight = width - panelLeft;
        panelTop = 8;
        panelBottom = height - 8;
        int gridWidth = COLUMNS * CELL + (COLUMNS - 1) * CELL_GAP;
        gridX = width / 2 - gridWidth / 2;
        gridY = panelTop + 44;
    }

    @Override
    public void initGui() {
        computeLayout();
        buttonList.clear();
        int totalPages = getTotalPages();
        page = Math.max(0, Math.min(page, totalPages - 1));
        int start = page * PAGE_SIZE;
        int end = Math.min(matchingTypes.size(), start + PAGE_SIZE);
        for (int i = start; i < end; i++) {
            int local = i - start;
            int col = local % COLUMNS;
            int row = local / COLUMNS;
            String typeName = matchingTypes.get(i);
            buttonList.add(new TypeButton(1000 + i, gridX + col * (CELL + CELL_GAP), gridY + row * (CELL + CELL_GAP), typeName));
        }
        int navY = gridY + ROWS * (CELL + CELL_GAP) + 2;
        if (totalPages > 1) {
            buttonList.add(new McaModernButton(1, width / 2 - 44, navY, 20, 16, "<").accent(McaUi.ACCENT_BLUE).compact(true));
            buttonList.add(new McaModernButton(2, width / 2 + 24, navY, 20, 16, ">").accent(McaUi.ACCENT_BLUE).compact(true));
        }
        int cancelY = panelBottom - 24;
        buttonList.add(new McaModernButton(0, width / 2 - 42, cancelY, 84, 18,
                I18n.format("gui.blueprint.cancel")).accent(McaUi.ACCENT_RED));
    }

    private int getTotalPages() {
        return Math.max(1, (matchingTypes.size() + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id == 0) {
            mc.displayGuiScreen(parent);
            return;
        }
        if (button.id == 1) {
            page = Math.max(0, page - 1);
            pageChangedAt = System.currentTimeMillis();
            initGui();
            return;
        }
        if (button.id == 2) {
            page = Math.min(getTotalPages() - 1, page + 1);
            pageChangedAt = System.currentTimeMillis();
            initGui();
            return;
        }
        if (button instanceof TypeButton) {
            String typeName = ((TypeButton) button).typeName;
            NetMCA.INSTANCE.sendToServer(new NetMCA.BuildingPolymorphConfirm(scanPos, action, expectedId, typeName));
            mc.displayGuiScreen(parent);
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        long now = System.currentTimeMillis();
        float appear = McaUi.easeOutCubic(Math.min(1.0F, (now - openedAt) / 260.0F));
        float pageAppear = McaUi.easeOutCubic(Math.min(1.0F, (now - pageChangedAt) / 220.0F));
        computeLayout();

        McaUi.gradientRect(0, 0, width, height, 0xEE141C25, 0xEE070B11);
        drawAmbient(now);
        McaUi.drawVignette(this, 0x99101820);
        McaUi.panel(panelLeft, panelTop, panelRight, panelBottom, McaUi.ACCENT);
        McaUi.header(panelLeft, panelTop, panelRight, 28, McaUi.ACCENT);
        McaUi.drawScaledCentered(fontRenderer, I18n.format("gui.building_polymorph.title"), width / 2,
                panelTop + 9, 1.1F, 0xFFFFF4D6);
        drawCenteredString(fontRenderer, I18n.format("gui.building_polymorph.desc"), width / 2, panelTop + 32, 0xFF8FA8BD);

        hoveredType = null;
        int slide = (int) ((1.0F - pageAppear) * 10);
        // 类型图标卡片
        for (GuiButton button : buttonList) {
            if (button instanceof TypeButton) {
                TypeButton typeButton = (TypeButton) button;
                int oldY = typeButton.y;
                typeButton.y = oldY + slide;
                typeButton.drawButton(mc, mouseX, mouseY, partialTicks);
                typeButton.y = oldY;
                if (typeButton.isMouseOver()) {
                    hoveredType = typeButton.typeName;
                }
            }
        }
        // 普通按钮
        for (GuiButton button : buttonList) {
            if (!(button instanceof TypeButton)) {
                button.drawButton(mc, mouseX, mouseY, partialTicks);
            }
        }
        int infoTop = gridY + ROWS * (CELL + CELL_GAP) + 22;
        if (getTotalPages() > 1) {
            drawCenteredString(fontRenderer, (page + 1) + " / " + getTotalPages(), width / 2,
                    gridY + ROWS * (CELL + CELL_GAP) + 6, 0xFF8FA8BD);
        }
        // 详情面板
        int infoLeft = panelLeft + 12;
        int infoRight = panelRight - 12;
        int infoBottom = panelBottom - 32;
        McaUi.roundedRect(infoLeft, infoTop, infoRight, infoBottom, 4, McaUi.PANEL_BORDER);
        McaUi.roundedRect(infoLeft + 1, infoTop + 1, infoRight - 1, infoBottom - 1, 3, 0xFF1B232B);
        if (hoveredType != null) {
            BuildingType type = BuildingTypes.getByName(hoveredType);
            String name = I18n.format("buildingType." + hoveredType);
            int accent = type == null ? McaUi.ACCENT : (type.getColorInt() | 0xFF000000);
            McaUi.roundedRect(infoLeft + 4, infoTop + 4, infoLeft + 8, infoBottom - 4, 2, accent);
            fontRenderer.drawStringWithShadow(fontRenderer.trimStringToWidth(name, infoRight - infoLeft - 22),
                    infoLeft + 13, infoTop + 5, accent);
            String descKey = "buildingType." + hoveredType + ".description";
            String desc = I18n.format(descKey);
            if (desc.equals(descKey)) {
                desc = I18n.format("gui.building_polymorph.selectHint");
            }
            List<String> wrapped = McaUi.wrap(fontRenderer, desc, infoRight - infoLeft - 22);
            int y = infoTop + 17;
            for (int i = 0; i < Math.min(3, wrapped.size()); i++) {
                if (y > infoBottom - 10) {
                    break;
                }
                fontRenderer.drawString(wrapped.get(i), infoLeft + 13, y, 0xFFB9C8D6);
                y += 10;
            }
        } else {
            String hint = I18n.format("gui.building_polymorph.selectHint");
            drawCenteredString(fontRenderer, hint, width / 2, (infoTop + infoBottom) / 2 - 4, 0xFF7C8A99);
        }
        if (hoveredType != null) {
            BuildingType type = BuildingTypes.getByName(hoveredType);
            List<String> tip = new ArrayList<>();
            tip.add(I18n.format("buildingType." + hoveredType));
            String descKey = "buildingType." + hoveredType + ".description";
            String desc = I18n.format(descKey);
            if (!desc.equals(descKey)) {
                tip.addAll(McaUi.wrap(fontRenderer, desc, 200));
            }
            McaUi.tooltip(this, fontRenderer, tip, mouseX, mouseY);
        }
    }

    private void drawAmbient(long now) {
        for (int i = 0; i < 26; i++) {
            float seed = i * 27.3F;
            int x = (int) ((Math.sin(seed) * 0.5F + 0.5F) * width);
            int base = (int) ((Math.cos(seed * 1.4F) * 0.5F + 0.5F) * height);
            int y = (base + (int) ((now / 80L + i * 13L) % (height + 12))) % Math.max(1, height);
            McaUi.roundedRect(x, y, x + 1, y + 1, 0,
                    McaUi.alpha(0xFFF0C462, 0.15F + 0.22F * (float) Math.sin(now / 520.0F + i)));
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    private final class TypeButton extends GuiButton {
        final String typeName;

        TypeButton(int id, int x, int y, String typeName) {
            super(id, x, y, CELL, CELL, "");
            this.typeName = typeName;
        }

        @Override
        public void drawButton(Minecraft mc, int mouseX, int mouseY, float partialTicks) {
            if (!visible) {
                return;
            }
            this.hovered = mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
            BuildingType type = BuildingTypes.getByName(typeName);
            int accent = type == null ? McaUi.ACCENT_BLUE : (type.getColorInt() | 0xFF000000);
            int drawX = x;
            int drawY = y - (hovered ? 1 : 0);
            McaUi.roundedRect(drawX + 1, drawY + 3, drawX + width + 1, drawY + height + 3, 5, hovered ? 0x77000000 : 0x55000000);
            McaUi.roundedRect(drawX, drawY, drawX + width, drawY + height, 5, hovered ? accent : McaUi.PANEL_BORDER);
            McaUi.roundedRect(drawX + 1, drawY + 1, drawX + width - 1, drawY + height - 1, 4,
                    hovered ? McaUi.mix(McaUi.PANEL_BG_LIGHT, accent, 0.25F) : McaUi.PANEL_BG_LIGHT);
            if (hovered) {
                McaUi.roundedRect(drawX + 6, drawY + 1, drawX + width - 6, drawY + 2, 0, accent);
            }
            if (type != null && type.isIcon()) {
                BlueprintIcons.drawBuildingIcon(mc, drawX + 5.0D, drawY + 5.0D, type, 20.0D);
            } else {
                String label = typeName.substring(0, 1).toUpperCase();
                McaUi.drawScaledCentered(mc.fontRenderer, label, drawX + width / 2, drawY + 10, 1.2F, 0xFFFFFFFF);
            }
        }
    }
}
