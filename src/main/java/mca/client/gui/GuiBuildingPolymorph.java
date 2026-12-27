package mca.client.gui;

import mca.core.forge.NetMCA;
import mca.village.BuildingType;
import mca.village.BuildingTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.math.BlockPos;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * BuildingPolymorphScreen 的 1.12 适配界面：当房间匹配多个建筑类型或手动修改类型时，
 * 让玩家选择最终建筑类型并确认回传服务端。
 */
public class GuiBuildingPolymorph extends GuiScreen {
    private static final int COLUMNS = 4;
    private static final int ROWS = 3;
    private static final int PAGE_SIZE = COLUMNS * ROWS;

    private final List<String> matchingTypes;
    private final BlockPos scanPos;
    private final String action;
    private final int expectedId;
    private final GuiScreen parent;
    private int page;
    private String hoveredType;

    public GuiBuildingPolymorph(List<String> matchingTypes, BlockPos scanPos, String action,
                                int expectedId, GuiScreen parent) {
        this.matchingTypes = matchingTypes == null
                ? new ArrayList<String>() : new ArrayList<>(matchingTypes);
        this.scanPos = scanPos;
        this.action = action;
        this.expectedId = expectedId;
        this.parent = parent;
    }

    @Override
    public void initGui() {
        buttonList.clear();
        int totalPages = getTotalPages();
        page = Math.max(0, Math.min(page, totalPages - 1));
        int start = page * PAGE_SIZE;
        int end = Math.min(matchingTypes.size(), start + PAGE_SIZE);
        int gridWidth = COLUMNS * 22 + (COLUMNS - 1) * 6;
        int gridX = width / 2 - gridWidth / 2;
        int gridY = Math.max(44, height / 2 - 68);
        for (int i = start; i < end; i++) {
            int local = i - start;
            int col = local % COLUMNS;
            int row = local / COLUMNS;
            String typeName = matchingTypes.get(i);
            buttonList.add(new TypeButton(1000 + i, gridX + col * 28, gridY + row * 30, typeName));
        }
        int navY = gridY + ROWS * 30 + 6;
        if (totalPages > 1) {
            buttonList.add(new GuiButton(1, width / 2 - 72, navY, 20, 20, "<"));
            buttonList.add(new GuiButton(2, width / 2 + 52, navY, 20, 20, ">"));
        }
        int cancelY = height - 26;
        buttonList.add(new GuiButton(0, width / 2 - 50, cancelY, 100, 20, I18n.format("gui.blueprint.cancel")));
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
            initGui();
            return;
        }
        if (button.id == 2) {
            page = Math.min(getTotalPages() - 1, page + 1);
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
        drawDefaultBackground();
        drawCenteredString(fontRenderer, I18n.format("gui.building_polymorph.title"), width / 2, 16, 0xFFFFFF);
        drawCenteredString(fontRenderer, I18n.format("gui.building_polymorph.desc"), width / 2, 30, 0xA0A0A0);
        hoveredType = null;
        int gridWidth = COLUMNS * 22 + (COLUMNS - 1) * 6;
        int gridX = width / 2 - gridWidth / 2;
        int gridY = Math.max(44, height / 2 - 68);
        int start = page * PAGE_SIZE;
        for (int i = 0; i < buttonList.size(); i++) {
            GuiButton button = buttonList.get(i);
            if (button instanceof TypeButton) {
                button.drawButton(mc, mouseX, mouseY, partialTicks);
                if (button.isMouseOver()) {
                    hoveredType = ((TypeButton) button).typeName;
                }
            }
        }
        for (int i = 0; i < buttonList.size(); i++) {
            GuiButton button = buttonList.get(i);
            if (!(button instanceof TypeButton)) {
                button.drawButton(mc, mouseX, mouseY, partialTicks);
            }
        }
        // 取消按钮等普通按钮需要正常处理点击；super.drawScreen 会重复绘制图标按钮，这里只调用 super 给普通按钮
        // 简化处理：由 mouseClicked 的 super 调用来分发所有按钮点击，图标按钮保持自绘视觉。
        if (getTotalPages() > 1) {
            drawCenteredString(fontRenderer, (page + 1) + " / " + getTotalPages(), width / 2,
                    gridY + ROWS * 30, 0xCCCCCC);
        }
        if (hoveredType != null) {
            BuildingType type = BuildingTypes.getByName(hoveredType);
            String name = I18n.format("buildingType." + hoveredType);
            String descKey = "buildingType." + hoveredType + ".description";
            String desc = I18n.format(descKey);
            if (desc.equals(descKey)) {
                desc = "";
            }
            int infoY = Math.min(height - 52, gridY + ROWS * 30 + 34);
            drawCenteredString(fontRenderer, name, width / 2, infoY, type == null ? 0xFFFFFF : (type.getColorInt() | 0xFF000000));
            if (!desc.isEmpty()) {
                drawCenteredString(fontRenderer, desc, width / 2, infoY + 12, 0xCCCCCC);
            }
        } else {
            // 悬停时在按钮附近显示类型名称
            for (GuiButton button : buttonList) {
                if (button instanceof TypeButton && button.isMouseOver()) {
                    List<String> lines = new ArrayList<>();
                    lines.add(I18n.format("buildingType." + ((TypeButton) button).typeName));
                    drawHoveringText(lines, mouseX, mouseY);
                    break;
                }
            }
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    private final class TypeButton extends GuiButton {
        final String typeName;

        TypeButton(int id, int x, int y, String typeName) {
            super(id, x, y, 22, 22, "");
            this.typeName = typeName;
        }

        @Override
        public void drawButton(Minecraft mc, int mouseX, int mouseY, float partialTicks) {
            if (!visible) {
                return;
            }
            this.hovered = mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
            Gui.drawRect(x, y, x + width, y + height, hovered ? 0xFF5E83A6 : 0xFF232A30);
            Gui.drawRect(x, y, x + width, y + 1, 0xFF8FA5B5);
            Gui.drawRect(x, y + height - 1, x + width, y + height, 0xFF8FA5B5);
            Gui.drawRect(x, y, x + 1, y + height, 0xFF8FA5B5);
            Gui.drawRect(x + width - 1, y, x + width, y + height, 0xFF8FA5B5);
            BuildingType type = BuildingTypes.getByName(typeName);
            if (type != null && type.isIcon()) {
                BlueprintIcons.drawBuildingIcon(mc, x + 4.7D, y + 4.7D, type, 13.2D);
            } else {
                String label = typeName.substring(0, 1).toUpperCase();
                drawCenteredString(mc.fontRenderer, label, x + width / 2, y + 7, 0xFFFFFF);
            }
        }
    }
}
