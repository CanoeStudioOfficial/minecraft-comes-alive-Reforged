package mca.client.gui;

import mca.client.gui.component.McaModernButton;
import mca.core.MCA;
import mca.core.forge.NetMCA;
import mca.entity.EntityVillagerMCA;
import mca.entity.data.VillagerTrackerManager;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 26.2 风格村民追踪器：从服务端全局 VillagerTrackerManager 获取所有已记录村民
 * （包含未加载区块与已死亡村民），支持搜索、滚动列表、距离/方向卡片与动画。
 */
@SideOnly(Side.CLIENT)
public class GuiVillagerTracker extends GuiScreen {
    private final EntityPlayer player;
    private final List<VillagerTrackerManager.Entry> allEntries = new ArrayList<>();
    private final List<VillagerTrackerManager.Entry> entries = new ArrayList<>();
    private int selected = -1;
    private int scrollOffset;
    private GuiTextField searchField;
    private McaModernButton exitButton;
    private long openedAt;
    private int panelLeft;
    private int panelRight;
    private int panelTop;
    private int panelBottom;
    private int listTop;
    private int listBottom;
    private int rowHeight = 24;
    private int rowsVisible;

    public GuiVillagerTracker(EntityPlayer player) {
        this.player = player;
    }

    private void computeLayout() {
        panelLeft = Math.max(8, width / 2 - Math.min(210, width / 2 - 8));
        panelRight = width - panelLeft;
        panelTop = 8;
        panelBottom = height - 8;
        listTop = panelTop + 54;
        listBottom = panelBottom - 30;
        rowsVisible = Math.max(1, (listBottom - listTop) / rowHeight);
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        computeLayout();
        allEntries.clear();
        // 先用当前已加载村民提供即时列表，随后由服务端返回全局存档数据覆盖。
        for (Entity entity : mc.world.loadedEntityList) {
            if (entity instanceof EntityVillagerMCA) {
                allEntries.add(snapshot((EntityVillagerMCA) entity));
            }
        }
        sortEntries();
        if (searchField == null) {
            searchField = new GuiTextField(1, fontRenderer, panelLeft + 10, panelTop + 38, panelRight - panelLeft - 20, 14);
            searchField.setMaxStringLength(32);
            searchField.setFocused(true);
        } else {
            searchField.x = panelLeft + 10;
            searchField.y = panelTop + 38;
            searchField.width = panelRight - panelLeft - 20;
        }
        buttonList.clear();
        exitButton = new McaModernButton(0, width / 2 - 45, panelBottom - 24, 90, 18, MCA.getLocalizer().localize("gui.button.exit")).accent(McaUi.ACCENT_RED);
        buttonList.add(exitButton);
        applyFilter();
        openedAt = System.currentTimeMillis();
        NetMCA.INSTANCE.sendToServer(new NetMCA.TrackerListRequest());
    }

    private VillagerTrackerManager.Entry snapshot(EntityVillagerMCA villager) {
        VillagerTrackerManager.Entry entry = new VillagerTrackerManager.Entry();
        entry.uuid = villager.getUniqueID();
        entry.name = villager.get(EntityVillagerMCA.VILLAGER_NAME);
        entry.profession = VillagerTrackerManager.resolveProfession(villager);
        entry.x = MathHelper.floor(villager.posX);
        entry.y = MathHelper.floor(villager.posY);
        entry.z = MathHelper.floor(villager.posZ);
        entry.dim = villager.world.provider.getDimension();
        entry.alive = villager.isEntityAlive();
        entry.child = villager.isChild();
        entry.lastSeen = villager.world.getTotalWorldTime();
        return entry;
    }

    public void onTrackerEntries(List<VillagerTrackerManager.Entry> serverEntries) {
        allEntries.clear();
        if (serverEntries != null) {
            for (VillagerTrackerManager.Entry entry : serverEntries) {
                if (entry != null) {
                    allEntries.add(entry);
                }
            }
        }
        sortEntries();
        applyFilter();
    }

    private void sortEntries() {
        int dimension = player.world.provider.getDimension();
        allEntries.sort(Comparator
                .comparing((VillagerTrackerManager.Entry e) -> !e.alive)
                .thenComparing(e -> e.dim != dimension)
                .thenComparingDouble(e -> e.dim == dimension ? distanceSq(e) : Double.MAX_VALUE)
                .thenComparing(e -> e.name == null ? "" : e.name, String.CASE_INSENSITIVE_ORDER));
    }

    private double distanceSq(VillagerTrackerManager.Entry entry) {
        double dx = entry.x + 0.5D - player.posX;
        double dy = entry.y + 0.5D - player.posY;
        double dz = entry.z + 0.5D - player.posZ;
        return dx * dx + dy * dy + dz * dz;
    }

    private void applyFilter() {
        entries.clear();
        String query = searchField == null ? "" : searchField.getText().trim().toLowerCase();
        for (VillagerTrackerManager.Entry entry : allEntries) {
            String name = entry.name == null ? "" : entry.name;
            String profession = entry.profession == null ? "" : entry.profession;
            if (query.isEmpty() || name.toLowerCase().contains(query) || profession.toLowerCase().contains(query)) {
                entries.add(entry);
            }
        }
        scrollOffset = Math.max(0, Math.min(scrollOffset, Math.max(0, entries.size() - rowsVisible)));
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        if (searchField != null) {
            searchField.updateCursorCounter();
        }
        sortEntries();
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id == 0) {
            mc.displayGuiScreen(null);
        }
    }

    private int rowAt(int mouseX, int mouseY) {
        if (mouseX < panelLeft + 8 || mouseX > panelRight - 8 || mouseY < listTop || mouseY >= listBottom) {
            return -1;
        }
        int index = (mouseY - listTop) / rowHeight + scrollOffset;
        return index >= 0 && index < entries.size() ? index : -1;
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        super.mouseClicked(mouseX, mouseY, mouseButton);
        if (mouseButton == 0) {
            if (searchField != null && searchField.mouseClicked(mouseX, mouseY, mouseButton)) {
                return;
            }
            int index = rowAt(mouseX, mouseY);
            if (index >= 0) {
                selected = index;
                VillagerTrackerManager.Entry entry = entries.get(index);
                NetMCA.INSTANCE.sendToServer(new NetMCA.SetTrackerTarget(entry.uuid, entry.name));
                mc.displayGuiScreen(null);
            }
        }
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            scrollOffset = Math.max(0, Math.min(Math.max(0, entries.size() - rowsVisible),
                    scrollOffset + (wheel > 0 ? -1 : 1)));
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(null);
            return;
        }
        if (keyCode == Keyboard.KEY_DOWN) {
            scrollOffset = Math.min(Math.max(0, entries.size() - rowsVisible), scrollOffset + 1);
            return;
        }
        if (keyCode == Keyboard.KEY_UP) {
            scrollOffset = Math.max(0, scrollOffset - 1);
            return;
        }
        if (searchField != null && searchField.textboxKeyTyped(typedChar, keyCode)) {
            scrollOffset = 0;
            applyFilter();
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        long now = System.currentTimeMillis();
        float appear = McaUi.easeOutCubic(Math.min(1.0F, (now - openedAt) / 250.0F));
        computeLayout();
        McaUi.gradientRect(0, 0, width, height, 0xEE141C25, 0xEE070B11);
        McaUi.drawVignette(this, 0x99101820);
        McaUi.panel(panelLeft, panelTop, panelRight, panelBottom, McaUi.ACCENT_BLUE);
        McaUi.header(panelLeft, panelTop, panelRight, 24, McaUi.ACCENT_BLUE);
        drawCenteredString(fontRenderer, MCA.getLocalizer().localize("item.villager_tracker.name"), width / 2, panelTop + 5, 0xFFFFF4D6);
        fontRenderer.drawString(MCA.getLocalizer().localize("item.villager_tracker.tooltip"),
                panelLeft + 8, panelTop + 26, 0xFF8FA8BD);

        if (searchField != null) {
            searchField.y = panelTop + 38;
            searchField.x = panelLeft + 8;
            searchField.width = panelRight - panelLeft - 16;
            searchField.drawTextBox();
            if (searchField.getText().isEmpty() && !searchField.isFocused()) {
                fontRenderer.drawString(MCA.getLocalizer().localize("gui.tracker.search"), searchField.x + 3, searchField.y + 3, 0xFF6F7F8F);
            }
        }
        listTop = panelTop + 54;
        listBottom = panelBottom - 30;
        rowsVisible = Math.max(1, (listBottom - listTop) / rowHeight);

        if (entries.isEmpty()) {
            drawCenteredString(fontRenderer, allEntries.isEmpty()
                            ? MCA.getLocalizer().localize("item.villager_tracker.no_villagers")
                            : MCA.getLocalizer().localize("gui.tracker.no_results"),
                    width / 2, (listTop + listBottom) / 2, 0xFF8FA8BD);
        } else {
            int hoveredRow = rowAt(mouseX, mouseY);
            McaUi.enableScissor(panelLeft + 4, listTop, panelRight - panelLeft - 8, listBottom - listTop);
            for (int local = 0; local < rowsVisible; local++) {
                int index = scrollOffset + local;
                if (index >= entries.size()) {
                    break;
                }
                VillagerTrackerManager.Entry entry = entries.get(index);
                int y = listTop + local * rowHeight;
                boolean hovered = index == hoveredRow;
                int cardLeft = panelLeft + 8;
                int cardRight = panelRight - 10;
                McaUi.card(cardLeft, y + 1 + (int) ((1.0F - appear) * 6), cardRight, y + rowHeight - 3 + (int) ((1.0F - appear) * 6),
                        hovered, index == selected, McaUi.ACCENT_BLUE);
                int textY = y + 5;
                String name = entry.name == null ? "" : entry.name;
                if (name.isEmpty()) {
                    name = MCA.getLocalizer().localize("gui.whistle.unknown");
                }
                int nameColor = !entry.alive ? 0xFF8C98A4 : hovered ? 0xFFFFE9A8 : 0xFFE6EEF4;
                fontRenderer.drawStringWithShadow(fontRenderer.trimStringToWidth(name, cardRight - cardLeft - 120),
                        cardLeft + 8, textY, nameColor);
                boolean sameDimension = entry.dim == player.world.provider.getDimension();
                double dist = sameDimension ? Math.sqrt(distanceSq(entry)) : -1.0D;
                String distance = sameDimension ? String.format("%.0fm", dist)
                        : dimensionName(entry.dim);
                int distanceColor = !entry.alive ? 0xFF7C8A99 : sameDimension ? distanceColor(dist) : 0xFFB58FE6;
                fontRenderer.drawString(distance, cardRight - 10 - fontRenderer.getStringWidth(distance), textY, distanceColor);
                if (sameDimension) {
                    double dx = entry.x + 0.5D - player.posX;
                    double dz = entry.z + 0.5D - player.posZ;
                    double angle = Math.atan2(dx, -dz);
                    drawDirectionArrow(cardRight - 68, y + rowHeight / 2 - 1, angle, entry.alive ? 0xFFAAB7C4 : 0xFF5D6874);
                }
                String status;
                if (!entry.alive) {
                    status = MCA.getLocalizer().localize("item.villager_tracker.deceased");
                } else if (entry.child) {
                    status = MCA.getLocalizer().localize("gui.editor.child");
                } else {
                    status = entry.profession == null ? "" : entry.profession;
                }
                if (!status.isEmpty()) {
                    fontRenderer.drawString(fontRenderer.trimStringToWidth(status, 70), cardLeft + 8, textY + 10,
                            entry.alive ? 0xFF7C8A99 : 0xFFB06C6C);
                }
            }
            McaUi.disableScissor();
            McaUi.scrollbar(panelRight - 7, listTop, listBottom, scrollOffset, rowsVisible, entries.size());
        }
        drawCenteredString(fontRenderer, entries.size() + " / " + allEntries.size(), width / 2, panelBottom - 20, 0xFF6F7F8F);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private String dimensionName(int dimension) {
        if (dimension == -1) {
            return "Nether";
        }
        if (dimension == 1) {
            return "The End";
        }
        if (dimension == 0) {
            return "Overworld";
        }
        return "DIM " + dimension;
    }

    private int distanceColor(double dist) {
        if (dist < 24) {
            return 0xFF8EE0A6;
        }
        if (dist < 64) {
            return 0xFFF0C462;
        }
        return 0xFFE06C6C;
    }

    private void drawDirectionArrow(int x, int y, double angle, int color) {
        // 用方块像素近似箭头，避免依赖字体符号
        int px = (int) Math.round(Math.cos(angle - Math.PI / 2.0) * 4);
        int py = (int) Math.round(Math.sin(angle - Math.PI / 2.0) * 4);
        McaUi.roundedRect(x + px - 1, y + py - 1, x + px + 2, y + py + 2, 1, color);
        int qx = (int) Math.round(Math.cos(angle - Math.PI / 2.0 + 2.4) * 4);
        int qy = (int) Math.round(Math.sin(angle - Math.PI / 2.0 + 2.4) * 4);
        int rx = (int) Math.round(Math.cos(angle - Math.PI / 2.0 - 2.4) * 4);
        int ry = (int) Math.round(Math.sin(angle - Math.PI / 2.0 - 2.4) * 4);
        McaUi.roundedRect(x + qx, y + qy, x + qx + 1, y + qy + 1, 0, color);
        McaUi.roundedRect(x + rx, y + ry, x + rx + 1, y + ry + 1, 0, color);
    }
}
