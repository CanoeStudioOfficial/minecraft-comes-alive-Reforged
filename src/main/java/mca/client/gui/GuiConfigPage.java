package mca.client.gui;

import mca.client.gui.component.McaModernButton;
import mca.core.MCA;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * 26.2 风格自定义配置界面：分类标签、搜索、滚动列表、开关/滑条/文本编辑、悬停说明与动画。
 */
@SideOnly(Side.CLIENT)
public class GuiConfigPage extends GuiScreen {
    private final GuiScreen parent;
    private final Configuration configuration;
    private final String[] categories;
    private final Map<Property, Object> originalValues = new IdentityHashMap<>();
    private String activeCategory;
    private final List<Property> visibleProperties = new ArrayList<>();

    private final StringBuilder searchQuery = new StringBuilder();
    private boolean searchFocused;
    private int searchCaretBlink;
    private int scrollOffset;
    private long openedAt;
    private long tabChangedAt;
    private int panelLeft;
    private int panelRight;
    private int panelTop;
    private int panelBottom;
    private int listTop;
    private int listBottom;
    private int rowHeight = 34;
    private int rowsVisible;
    private int hoveredRow = -1;
    private int draggingSliderRow = -1;
    private int editingRow = -1;
    private Property editingProperty;
    private GuiTextField editField;
    private McaModernButton saveButton;
    private McaModernButton cancelButton;
    private McaModernButton resetButton;
    private McaModernButton searchButton;

    public GuiConfigPage(GuiScreen parent) {
        this.parent = parent;
        this.configuration = MCA.getConfig().getInstance();
        List<String> names = new ArrayList<>(configuration.getCategoryNames());
        names.remove("server");
        this.categories = names.toArray(new String[0]);
        this.activeCategory = categories.length == 0 ? Configuration.CATEGORY_GENERAL : categories[0];
        this.openedAt = System.currentTimeMillis();
        snapshotAll();
        refreshProperties();
    }

    private void snapshotAll() {
        originalValues.clear();
        for (String category : categories) {
            for (Property property : propertiesIn(category)) {
                originalValues.put(property, readValue(property));
            }
        }
    }

    private List<Property> propertiesIn(String category) {
        List<Property> list = new ArrayList<>();
        net.minecraftforge.common.config.ConfigCategory cat = configuration.getCategory(category);
        if (cat != null) {
            for (Property property : cat.getValues().values()) {
                list.add(property);
            }
        }
        return list;
    }

    private Object readValue(Property property) {
        if (property.isList()) {
            return property.getStringList().clone();
        }
        if (property.isBooleanValue()) {
            return property.getBoolean();
        }
        if (property.isIntValue()) {
            return property.getInt();
        }
        if (property.isDoubleValue()) {
            return property.getDouble();
        }
        return property.getString();
    }

    private void restoreAll() {
        for (Map.Entry<Property, Object> entry : originalValues.entrySet()) {
            Property property = entry.getKey();
            Object value = entry.getValue();
            if (value instanceof String[]) {
                property.set((String[]) value);
            } else if (value instanceof Boolean) {
                property.set((Boolean) value);
            } else if (value instanceof Integer) {
                property.set((Integer) value);
            } else if (value instanceof Double) {
                property.set((Double) value);
            } else {
                property.set(String.valueOf(value));
            }
        }
    }

    private void refreshProperties() {
        visibleProperties.clear();
        String query = searchQuery.toString().trim().toLowerCase();
        for (Property property : propertiesIn(activeCategory)) {
            if (query.isEmpty() || labelFor(property).toLowerCase().contains(query)
                    || property.getName().toLowerCase().contains(query)
                    || commentFor(property).toLowerCase().contains(query)) {
                visibleProperties.add(property);
            }
        }
        scrollOffset = Math.max(0, Math.min(scrollOffset, Math.max(0, visibleProperties.size() - rowsVisible)));
    }

    private String labelFor(Property property) {
        String key = property.getLanguageKey();
        String localized = I18n.format(key);
        if (!localized.equals(key)) {
            return localized;
        }
        String name = property.getName();
        if (name.endsWith("?")) {
            name = name.substring(0, name.length() - 1);
        }
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (i > 0 && Character.isUpperCase(c) && !Character.isUpperCase(name.charAt(i - 1)) && name.charAt(i - 1) != ' ') {
                builder.append(' ');
            }
            builder.append(c);
        }
        return builder.toString().trim();
    }

    private String commentFor(Property property) {
        String key = property.getLanguageKey() + ".tooltip";
        String localized = I18n.format(key);
        if (!localized.equals(key)) {
            return localized;
        }
        return property.getComment() == null ? "" : property.getComment();
    }

    private void computeLayout() {
        panelLeft = 8;
        panelRight = width - 8;
        panelTop = 8;
        panelBottom = height - 8;
        listTop = panelTop + 51;
        listBottom = panelBottom - 28;
        rowsVisible = Math.max(1, (listBottom - listTop) / rowHeight);
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        computeLayout();
        buttonList.clear();
        int tabGap = 4;
        int tabsWidth = panelRight - panelLeft - 14;
        int tabW = Math.min(92, (tabsWidth - tabGap * (categories.length - 1)) / Math.max(1, categories.length));
        int total = tabW * categories.length + tabGap * Math.max(0, categories.length - 1);
        int tabX = width / 2 - total / 2;
        int tabY = panelTop + 26;
        int id = 100;
        for (String category : categories) {
            McaModernButton tab = new McaModernButton(id++, tabX, tabY, tabW, 18, categoryLabel(category));
            tab.accent("Village".equalsIgnoreCase(category) ? McaUi.ACCENT_GREEN : McaUi.ACCENT);
            tab.selected(category.equals(activeCategory));
            tab.compact(true);
            buttonList.add(tab);
            tabX += tabW + tabGap;
        }
        searchButton = new McaModernButton(200, panelRight - 8 - 32, panelTop + 4, 28, 16, "\u2713").accent(McaUi.ACCENT_BLUE).compact(true);
        buttonList.add(searchButton);

        int footerY = panelBottom - 24;
        saveButton = new McaModernButton(0, panelRight - 12 - 58, footerY, 58, 18, I18n.format("gui.done")).accent(McaUi.ACCENT_GREEN).compact(true);
        cancelButton = new McaModernButton(1, saveButton.x - 4 - 48, footerY, 48, 18, I18n.format("gui.cancel")).accent(McaUi.ACCENT_RED).compact(true);
        resetButton = new McaModernButton(2, cancelButton.x - 4 - 58, footerY, 58, 18, I18n.format("gui.config.reset")).accent(McaUi.ACCENT).compact(true);
        buttonList.add(saveButton);
        buttonList.add(cancelButton);
        buttonList.add(resetButton);

        editField = new GuiTextField(300, fontRenderer, 0, 0, 130, 16);
        editField.setMaxStringLength(512);
        editField.setFocused(true);
        refreshProperties();
    }

    private String categoryLabel(String category) {
        String key = "gui.config.category." + category.toLowerCase();
        String localized = I18n.format(key);
        return localized.equals(key) ? category : localized;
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
        super.updateScreen();
        searchCaretBlink++;
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id == 0) {
            commitEdit();
            configuration.save();
            MCA.getConfig().reload();
            mc.displayGuiScreen(parent);
            return;
        }
        if (button.id == 1) {
            commitEdit();
            restoreAll();
            mc.displayGuiScreen(parent);
            return;
        }
        if (button.id == 2) {
            commitEdit();
            for (Property property : propertiesIn(activeCategory)) {
                property.setToDefault();
            }
            refreshProperties();
            return;
        }
        if (button.id == 200) {
            searchFocused = true;
            refreshProperties();
            return;
        }
        if (button.id >= 100 && button.id < 100 + categories.length) {
            commitEdit();
            activeCategory = categories[button.id - 100];
            scrollOffset = 0;
            tabChangedAt = System.currentTimeMillis();
            refreshProperties();
            initGui();
        }
    }

    private double minFor(Property property) {
        String name = property.getName().toLowerCase();
        if (name.contains("chance") || name.contains("factor") || name.contains("threshold")
                || name.contains("effect") || name.contains("immigrant") || name.contains("inherit")) {
            return 0.0D;
        }
        if (property.isIntValue()) {
            return 0.0D;
        }
        return 0.0D;
    }

    private double maxFor(Property property) {
        String name = property.getName().toLowerCase();
        if (name.contains("exponent")) {
            return 2.0D;
        }
        if (name.contains("chance") || name.contains("factor") || name.contains("threshold")
                || name.contains("effect") || name.contains("immigrant") || name.contains("inherit")) {
            return name.contains("mood") ? 4.0D : 1.0D;
        }
        if (property.isIntValue()) {
            int current = Math.max(1, property.getInt());
            if (name.contains("tick") || name.contains("time") || name.contains("season") || name.contains("cooldown")
                    || name.contains("stay")) {
                return Math.max(24000.0D, current * 2.0D);
            }
            return Math.max(100.0D, current * 2.0D);
        }
        double current = property.getDouble();
        return Math.max(10.0D, current * 2.0D);
    }

    private void setNumeric(Property property, double value) {
        double clamped = Math.max(minFor(property), Math.min(maxFor(property), value));
        if (property.isIntValue()) {
            property.set((int) Math.round(clamped));
        } else {
            property.set(Math.round(clamped * 10000.0D) / 10000.0D);
        }
    }

    private String displayValue(Property property) {
        if (property.isBooleanValue()) {
            return property.getBoolean() ? I18n.format("gui.config.on") : I18n.format("gui.config.off");
        }
        if (property.isIntValue()) {
            return String.valueOf(property.getInt());
        }
        if (property.isDoubleValue()) {
            double value = property.getDouble();
            if (Math.abs(value - Math.rint(value)) < 0.000001D) {
                return String.valueOf((long) Math.rint(value));
            }
            return String.format("%.3f", value).replaceAll("0+$", "").replaceAll("\\.$", "");
        }
        if (property.isList()) {
            String[] values = property.getStringList();
            StringBuilder builder = new StringBuilder();
            for (int i = 0; i < values.length; i++) {
                if (i > 0) {
                    builder.append(", ");
                }
                builder.append(values[i]);
            }
            return builder.toString();
        }
        return property.getString();
    }

    private void beginEdit(int row, Property property) {
        commitEdit();
        editingRow = row;
        editingProperty = property;
        if (property.isList()) {
            String[] values = property.getStringList();
            StringBuilder builder = new StringBuilder();
            for (int i = 0; i < values.length; i++) {
                if (i > 0) {
                    builder.append(',');
                }
                builder.append(values[i]);
            }
            editField.setText(builder.toString());
        } else {
            editField.setText(property.getString());
        }
        editField.setFocused(true);
    }

    private void commitEdit() {
        if (editingProperty != null) {
            String text = editField.getText();
            if (editingProperty.isList()) {
                List<String> values = new ArrayList<>();
                for (String part : text.split(",")) {
                    String trimmed = part.trim();
                    if (!trimmed.isEmpty()) {
                        values.add(trimmed);
                    }
                }
                editingProperty.set(values.toArray(new String[0]));
            } else {
                editingProperty.set(text);
            }
        }
        editingProperty = null;
        editingRow = -1;
    }

    private int rowAt(int mouseX, int mouseY) {
        if (mouseX < panelLeft + 6 || mouseX > panelRight - 12 || mouseY < listTop || mouseY >= listBottom) {
            return -1;
        }
        int row = (mouseY - listTop) / rowHeight + scrollOffset;
        return row >= 0 && row < visibleProperties.size() ? row : -1;
    }

    private int controlLeft() {
        return panelRight - 12 - 132;
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        if (mouseButton != 0) {
            return;
        }
        int fieldLeft = Math.max(panelLeft + 110, panelRight - 172);
        if (mouseX >= fieldLeft && mouseX <= panelRight - 44 && mouseY >= panelTop + 4 && mouseY <= panelTop + 22) {
            searchFocused = true;
            return;
        }
        searchFocused = false;
        int row = rowAt(mouseX, mouseY);
        if (editingRow >= 0) {
            if (row == editingRow) {
                editField.mouseClicked(mouseX, mouseY, mouseButton);
                return;
            }
            commitEdit();
        }
        if (row < 0 || row >= visibleProperties.size()) {
            return;
        }
        Property property = visibleProperties.get(row);
        int rowY = listTop + (row - scrollOffset) * rowHeight;
        int controlX = controlLeft();
        if (property.isBooleanValue()) {
            if (mouseX >= controlX && mouseX <= panelRight - 14) {
                property.set(!property.getBoolean());
            }
            return;
        }
        if (property.isIntValue() || property.isDoubleValue()) {
            int controlRight = panelRight - 16;
            int minusX = controlX;
            int plusX = controlRight - 12;
            int sliderLeft = minusX + 14;
            int sliderRight = plusX - 4;
            int sliderY = rowY + 16;
            if (mouseY >= rowY + 12 && mouseY <= rowY + 24) {
                if (mouseX >= minusX && mouseX < minusX + 12) {
                    double step = stepFor(property);
                    setNumeric(property, numericValue(property) - step);
                    return;
                }
                if (mouseX >= plusX && mouseX <= plusX + 12) {
                    double step = stepFor(property);
                    setNumeric(property, numericValue(property) + step);
                    return;
                }
                if (mouseX >= sliderLeft && mouseX <= sliderRight) {
                    draggingSliderRow = row;
                    applySlider(property, mouseX, sliderLeft, sliderRight);
                    return;
                }
            }
            return;
        }
        // 字符串与列表：点击右侧值区域进入行内编辑
        if (mouseX >= controlX && mouseX <= panelRight - 14) {
            beginEdit(row, property);
        }
    }

    private double numericValue(Property property) {
        return property.isIntValue() ? property.getInt() : property.getDouble();
    }

    private double stepFor(Property property) {
        double range = Math.max(0.0001D, maxFor(property) - minFor(property));
        if (property.isIntValue()) {
            if (range <= 200.0D) {
                return 1.0D;
            }
            if (range <= 20000.0D) {
                return 10.0D;
            }
            return Math.max(100.0D, Math.round(range / 200.0D));
        }
        if (range <= 2.0D) {
            return 0.05D;
        }
        return Math.max(0.01D, range / 100.0D);
    }

    private void applySlider(Property property, int mouseX, int left, int right) {
        double ratio = (mouseX - left) / (double) Math.max(1, right - left);
        double value = minFor(property) + ratio * (maxFor(property) - minFor(property));
        setNumeric(property, value);
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        if (clickedMouseButton == 0 && draggingSliderRow >= 0 && draggingSliderRow < visibleProperties.size()) {
            Property property = visibleProperties.get(draggingSliderRow);
            int rowY = listTop + (draggingSliderRow - scrollOffset) * rowHeight;
            int controlX = controlLeft();
            int sliderLeft = controlX + 14;
            int sliderRight = panelRight - 16 - 12 - 4;
            if (mouseY >= rowY && mouseY <= rowY + rowHeight) {
                applySlider(property, Math.max(sliderLeft, Math.min(sliderRight, mouseX)), sliderLeft, sliderRight);
            }
        }
        super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        draggingSliderRow = -1;
        super.mouseReleased(mouseX, mouseY, state);
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            int mouseX = Mouse.getEventX() * width / mc.displayWidth;
            int mouseY = height - Mouse.getEventY() * height / mc.displayHeight - 1;
            if (mouseY >= listTop && mouseY <= listBottom) {
                scrollOffset = Math.max(0, Math.min(Math.max(0, visibleProperties.size() - rowsVisible),
                        scrollOffset + (wheel > 0 ? -1 : 1)));
            }
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (editingProperty != null) {
            if (keyCode == Keyboard.KEY_ESCAPE) {
                editingProperty = null;
                editingRow = -1;
                return;
            }
            if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_TAB) {
                commitEdit();
                return;
            }
            editField.textboxKeyTyped(typedChar, keyCode);
            return;
        }
        if (searchFocused) {
            if (keyCode == Keyboard.KEY_ESCAPE) {
                searchFocused = false;
                return;
            }
            if (keyCode == Keyboard.KEY_RETURN) {
                searchFocused = false;
                return;
            }
            if (keyCode == Keyboard.KEY_BACK) {
                if (searchQuery.length() > 0) {
                    searchQuery.setLength(searchQuery.length() - 1);
                    scrollOffset = 0;
                    refreshProperties();
                }
                return;
            }
            if (typedChar >= 32 && typedChar != 127 && searchQuery.length() < 40) {
                searchQuery.append(typedChar);
                scrollOffset = 0;
                refreshProperties();
                return;
            }
        }
        if (keyCode == Keyboard.KEY_ESCAPE) {
            restoreAll();
            mc.displayGuiScreen(parent);
            return;
        }
        if (keyCode == Keyboard.KEY_DOWN) {
            scrollOffset = Math.min(Math.max(0, visibleProperties.size() - rowsVisible), scrollOffset + 1);
            return;
        }
        if (keyCode == Keyboard.KEY_UP) {
            scrollOffset = Math.max(0, scrollOffset - 1);
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        long now = System.currentTimeMillis();
        float appear = McaUi.easeOutCubic(Math.min(1.0F, (now - openedAt) / 260.0F));
        computeLayout();
        McaUi.gradientRect(0, 0, width, height, 0xEE141C25, 0xEE070B11);
        McaUi.drawVignette(this, 0x88101820);
        McaUi.panel(panelLeft, panelTop, panelRight, panelBottom, McaUi.ACCENT);
        McaUi.header(panelLeft, panelTop, panelRight, 22, McaUi.ACCENT);
        fontRenderer.drawStringWithShadow(I18n.format("gui.config.title"), panelLeft + 8, panelTop + 7, 0xFFFFF4D6);

        // 搜索框
        int fieldLeft = Math.max(panelLeft + 110, panelRight - 172);
        int fieldRight = panelRight - 44;
        McaUi.roundedRect(fieldLeft, panelTop + 4, fieldRight, panelTop + 22, 4, searchFocused ? McaUi.ACCENT_BLUE : McaUi.PANEL_BORDER);
        McaUi.roundedRect(fieldLeft + 1, panelTop + 5, fieldRight - 1, panelTop + 21, 3, 0xFF161C23);
        String searchText = searchQuery.length() == 0 ? I18n.format("gui.config.search") : searchQuery.toString();
        String trimmedSearch = fontRenderer.trimStringToWidth(searchText, fieldRight - fieldLeft - 8);
        fontRenderer.drawString(trimmedSearch, fieldLeft + 5, panelTop + 10,
                searchQuery.length() == 0 ? 0xFF6F7F8F : 0xFFF2F6FA);
        if (searchFocused && (searchCaretBlink / 10) % 2 == 0) {
            int cx = fieldLeft + 5 + fontRenderer.getStringWidth(trimmedSearch);
            McaUi.roundedRect(cx, panelTop + 8, cx + 1, panelTop + 18, 0, 0xFFF2F6FA);
        }

        // 列表裁剪
        McaUi.enableScissor(panelLeft + 2, listTop, panelRight - panelLeft - 4, listBottom - listTop);
        hoveredRow = rowAt(mouseX, mouseY);
        if (visibleProperties.isEmpty()) {
            drawCenteredString(fontRenderer, I18n.format("gui.config.no_results"), width / 2,
                    (listTop + listBottom) / 2, 0xFF8FA8BD);
        } else {
            for (int local = 0; local < rowsVisible; local++) {
                int index = scrollOffset + local;
                if (index >= visibleProperties.size()) {
                    break;
                }
                Property property = visibleProperties.get(index);
                int y = listTop + local * rowHeight;
                float stagger = McaUi.easeOutCubic(Math.min(1.0F, Math.max(0.0F, appear * 1.5F - local * 0.04F)));
                drawRow(property, index, y, mouseX, mouseY, staggeredOffset(stagger));
            }
        }
        McaUi.disableScissor();
        McaUi.scrollbar(panelRight - 6, listTop, listBottom, scrollOffset, rowsVisible, visibleProperties.size());

        // 底部计数与工具提示
        String count = (visibleProperties.size()) + " / " + propertiesIn(activeCategory).size();
        fontRenderer.drawString(count, panelLeft + 10, panelBottom - 19, 0xFF7C8A99);
        if (hoveredRow >= 0 && hoveredRow < visibleProperties.size() && editingProperty == null) {
            Property property = visibleProperties.get(hoveredRow);
            List<String> tip = new ArrayList<>();
            tip.add(labelFor(property));
            String comment = commentFor(property);
            if (!comment.isEmpty()) {
                tip.addAll(McaUi.wrap(fontRenderer, comment, 220));
            }
            tip.add(I18n.format("gui.config.current") + ": " + displayValue(property));
            McaUi.tooltip(this, fontRenderer, tip, mouseX, mouseY);
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private int staggeredOffset(float stagger) {
        return (int) ((1.0F - stagger) * 8.0F);
    }

    private void drawRow(Property property, int index, int y, int mouseX, int mouseY, int slide) {
        int left = panelLeft + 8;
        int right = panelRight - 12;
        boolean hovered = index == hoveredRow;
        boolean editing = index == editingRow;
        McaUi.roundedRect(left, y + 2 + slide, right, y + rowHeight - 3 + slide, 4,
                editing ? McaUi.ACCENT : hovered ? McaUi.PANEL_BORDER_LIGHT : 0x664A5A68);
        McaUi.roundedRect(left + 1, y + 3 + slide, right - 1, y + rowHeight - 4 + slide, 3,
                hovered || editing ? 0xFF242F3A : 0xFF1D252E);
        String label = labelFor(property);
        String comment = commentFor(property);
        int textRight = controlLeft() - 6;
        fontRenderer.drawStringWithShadow(fontRenderer.trimStringToWidth(label, Math.max(30, textRight - left - 8)),
                left + 7, y + 6 + slide, property.getBoolean() && property.isBooleanValue() ? 0xFFFFE9A8 : 0xFFF2F6FA);
        if (!comment.isEmpty()) {
            String hint = fontRenderer.trimStringToWidth(comment, Math.max(20, textRight - left - 8));
            fontRenderer.drawString(hint, left + 7, y + 19 + slide, 0xFF7C8A99);
        }

        if (editing) {
            editField.x = controlLeft();
            editField.y = y + 9 + slide;
            editField.width = right - controlLeft() - 4;
            editField.height = 16;
            editField.drawTextBox();
            return;
        }
        if (property.isBooleanValue()) {
            boolean on = property.getBoolean();
            int toggleW = 30;
            int toggleH = 14;
            int tx = right - toggleW - 6;
            int ty = y + (rowHeight - toggleH) / 2 + slide;
            boolean hoveredToggle = mouseX >= controlLeft() && mouseX <= right - 4 && mouseY >= y && mouseY <= y + rowHeight;
            McaUi.roundedRect(tx, ty, tx + toggleW, ty + toggleH, 7, on ? McaUi.ACCENT_GREEN : hoveredToggle ? McaUi.PANEL_BORDER_LIGHT : McaUi.PANEL_BORDER);
            int knobX = on ? tx + toggleW - toggleH + 1 : tx + 1;
            McaUi.roundedRect(knobX, ty + 1, knobX + toggleH - 2, ty + toggleH - 1, 6, on ? 0xFFF0FFF2 : 0xFFC4D0DA);
            String state = on ? I18n.format("gui.config.on") : I18n.format("gui.config.off");
            fontRenderer.drawString(state, tx - 6 - fontRenderer.getStringWidth(state), ty + 4, on ? 0xFF9EE0AC : 0xFF7C8A99);
            return;
        }
        if (property.isIntValue() || property.isDoubleValue()) {
            int controlX = controlLeft();
            int controlRight = right - 4;
            int minusX = controlX;
            int plusX = controlRight - 12;
            int sliderLeft = minusX + 14;
            int sliderRight = plusX - 4;
            int sliderY = y + 17 + slide;
            drawMiniButton(minusX, sliderY - 5, "-", mouseX, mouseY);
            drawMiniButton(plusX, sliderY - 5, "+", mouseX, mouseY);
            double min = minFor(property);
            double max = maxFor(property);
            float progress = (float) ((numericValue(property) - min) / Math.max(0.00001D, max - min));
            McaUi.progressBar(sliderLeft, sliderY, sliderRight - sliderLeft, 6, progress,
                    property.isIntValue() ? McaUi.ACCENT_BLUE : McaUi.ACCENT);
            String value = displayValue(property);
            fontRenderer.drawStringWithShadow(value, sliderLeft, y + 5 + slide, 0xFFFFE9A8);
            return;
        }
        // 字符串与列表
        int valueLeft = controlLeft();
        int valueRight = right - 4;
        McaUi.roundedRect(valueLeft, y + 8 + slide, valueRight, y + 24 + slide, 3, hovered ? McaUi.PANEL_BORDER_LIGHT : McaUi.PANEL_BORDER);
        McaUi.roundedRect(valueLeft + 1, y + 9 + slide, valueRight - 1, y + 23 + slide, 2, 0xFF151C23);
        String value = displayValue(property);
        if (value.isEmpty()) {
            value = I18n.format("gui.config.empty");
        }
        fontRenderer.drawString(fontRenderer.trimStringToWidth(value, valueRight - valueLeft - 8),
                valueLeft + 4, y + 13 + slide, value.isEmpty() ? 0xFF6F7F8F : 0xFFF2F6FA);
    }

    private void drawMiniButton(int x, int y, String label, int mouseX, int mouseY) {
        boolean hovered = mouseX >= x && mouseX <= x + 12 && mouseY >= y && mouseY <= y + 10;
        McaUi.roundedRect(x, y, x + 12, y + 10, 2, hovered ? McaUi.PANEL_BORDER_LIGHT : McaUi.PANEL_BORDER);
        McaUi.roundedRect(x + 1, y + 1, x + 11, y + 9, 1, hovered ? McaUi.PANEL_BG_LIGHT : McaUi.PANEL_BG);
        fontRenderer.drawString(label, x + 4, y + 2, 0xFFE2EAF2);
    }
}
