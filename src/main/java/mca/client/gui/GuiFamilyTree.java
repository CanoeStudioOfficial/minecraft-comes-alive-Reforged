package mca.client.gui;

import mca.client.gui.component.McaModernButton;
import mca.core.Constants;
import mca.core.forge.NetMCA;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 26.2 风格家族树：可缩放平移的卡片布局、配偶并排与父子连线、平滑镜头、搜索浮层、
 * 小地图、悬停高亮与卡片交互。
 */
@SideOnly(Side.CLIENT)
public class GuiFamilyTree extends GuiScreen {
    private static final int CARD_WIDTH = 112;
    private static final int CARD_HEIGHT = 34;
    private static final int ROW_SPACING = 52;
    private static final long[] REQUEST_COUNTER = {0};

    private final EntityPlayer player;
    private final Deque<UUID> backStack = new ArrayDeque<>();
    private final Map<UUID, NBTTagCompound> nodes = new LinkedHashMap<>();
    private final Set<UUID> unavailable = new LinkedHashSet<>();
    private final Set<UUID> orphans = new LinkedHashSet<>();
    private final Map<UUID, CardPos> layout = new HashMap<>();
    private final List<CardBox> cards = new ArrayList<>();
    private final List<ResultBox> resultBoxes = new ArrayList<>();

    private UUID anchor;
    private int ancestorDepth = 2;
    private int descendantDepth = 2;
    private long currentRequestId;
    private boolean loading;
    private boolean found = true;
    private long openedAt;
    private long loadingAt;

    private boolean moreAncestors;
    private boolean moreDescendants;
    private UUID ancestorCursor;
    private UUID descendantCursor;
    private FamilyTreeViewDirection pendingGenerationDirection;

    private final List<NBTTagCompound> searchResults = new ArrayList<>();
    private final StringBuilder searchQuery = new StringBuilder();
    private boolean searchFocused;
    private int searchCaretBlink;
    private McaModernButton backButton;
    private McaModernButton centerButton;
    private McaModernButton searchButton;
    private McaModernButton moreAncestorsButton;
    private McaModernButton moreDescendantsButton;
    private McaModernButton exitButton;
    private McaModernButton zoomInButton;
    private McaModernButton zoomOutButton;
    private McaModernButton fitButton;

    // 相机
    private float camX;
    private float camY;
    private float targetCamX;
    private float targetCamY;
    private float zoom = 1.0F;
    private float targetZoom = 1.0F;
    private boolean cameraInitialized;
    private int viewTop;
    private int viewBottom;
    private int hoveredResult = -1;
    private UUID hoveredCard;
    private boolean dragging;
    private boolean dragMoved;
    private int dragStartX;
    private int dragStartY;
    private int dragLastX;
    private int dragLastY;
    private UUID pressedCard;
    private boolean pressedResult;
    private int pressedResultIndex = -1;

    private enum FamilyTreeViewDirection {
        ANCESTORS,
        DESCENDANTS
    }

    private static class CardPos {
        float x;
        float y;
    }

    private static class CardBox {
        UUID uuid;
        int x;
        int y;
        int width;
        int height;
    }

    private static class ResultBox {
        UUID uuid;
        int x;
        int y;
        int width;
    }

    public GuiFamilyTree(EntityPlayer player) {
        this.player = player;
        this.anchor = player.getUniqueID();
        this.openedAt = System.currentTimeMillis();
    }

    @Override
    public void initGui() {
        buttonList.clear();
        int topY = 6;
        searchButton = new McaModernButton(2, width - 40, topY, 34, 20, I18n.format("gui.family_tree.search")).accent(McaUi.ACCENT_BLUE).compact(true);
        backButton = new McaModernButton(0, 8, height - 26, 42, 18, I18n.format("gui.family_tree.back")).accent(McaUi.ACCENT_BLUE).compact(true);
        centerButton = new McaModernButton(1, 54, height - 26, 42, 18, I18n.format("gui.family_tree.center")).accent(McaUi.ACCENT).compact(true);
        zoomOutButton = new McaModernButton(6, 100, height - 26, 18, 18, "-").accent(McaUi.ACCENT_BLUE).compact(true);
        zoomInButton = new McaModernButton(7, 120, height - 26, 18, 18, "+").accent(McaUi.ACCENT_BLUE).compact(true);
        fitButton = new McaModernButton(8, 142, height - 26, 34, 18, I18n.format("gui.family_tree.fit")).accent(McaUi.ACCENT_GREEN).compact(true);
        exitButton = new McaModernButton(5, width - 50, height - 26, 42, 18, I18n.format("gui.button.exit")).accent(McaUi.ACCENT_RED).compact(true);

        int moreWidth = Math.min(140, width / 2 - 12);
        moreAncestorsButton = new McaModernButton(3, width / 2 - moreWidth - 4, 30, moreWidth, 18, "").accent(McaUi.ACCENT).compact(true);
        moreDescendantsButton = new McaModernButton(4, width / 2 + 4, 30, moreWidth, 18, "").accent(McaUi.ACCENT).compact(true);

        buttonList.add(backButton);
        buttonList.add(centerButton);
        buttonList.add(zoomOutButton);
        buttonList.add(zoomInButton);
        buttonList.add(fitButton);
        buttonList.add(exitButton);
        buttonList.add(searchButton);
        buttonList.add(moreAncestorsButton);
        buttonList.add(moreDescendantsButton);

        backButton.enabled = !backStack.isEmpty();
        requestView(anchor);
    }

    private void requestView(UUID target) {
        currentRequestId = ++REQUEST_COUNTER[0];
        loading = true;
        loadingAt = System.currentTimeMillis();
        pendingGenerationDirection = null;
        NetMCA.INSTANCE.sendToServer(new NetMCA.GetFamilyTree(target, ancestorDepth, descendantDepth, currentRequestId));
    }

    private void requestGeneration(FamilyTreeViewDirection direction) {
        currentRequestId = ++REQUEST_COUNTER[0];
        loading = true;
        loadingAt = System.currentTimeMillis();
        pendingGenerationDirection = direction;
        UUID after = direction == FamilyTreeViewDirection.ANCESTORS ? ancestorCursor : descendantCursor;
        int anc = direction == FamilyTreeViewDirection.ANCESTORS ? 1 : 0;
        int desc = direction == FamilyTreeViewDirection.DESCENDANTS ? 1 : 0;
        NetMCA.INSTANCE.sendToServer(new NetMCA.GetFamilyTree(anchor, anc, desc, currentRequestId, true, after));
    }

    public void setFamilyTreeResponse(long requestId, UUID target, boolean found, NBTTagCompound viewTag, UUID nextCursor) {
        if (requestId != currentRequestId) {
            return;
        }
        loading = false;
        this.found = found;
        if (!found || viewTag == null) {
            if (pendingGenerationDirection == null) {
                nodes.clear();
                unavailable.clear();
                orphans.clear();
                moreAncestors = false;
                moreDescendants = false;
                layout.clear();
            }
            pendingGenerationDirection = null;
            return;
        }
        mca.entity.data.FamilyTreeView view = mca.entity.data.FamilyTreeView.fromNbt(viewTag);
        if (pendingGenerationDirection != null) {
            for (Map.Entry<UUID, NBTTagCompound> entry : view.nodes.entrySet()) {
                if (!nodes.containsKey(entry.getKey())) {
                    nodes.put(entry.getKey(), entry.getValue());
                }
            }
            unavailable.addAll(view.unavailable);
            orphans.addAll(view.orphans);
            if (pendingGenerationDirection == FamilyTreeViewDirection.ANCESTORS) {
                ancestorCursor = nextCursor;
                moreAncestors = nextCursor != null;
            } else {
                descendantCursor = nextCursor;
                moreDescendants = nextCursor != null;
            }
            pendingGenerationDirection = null;
            rebuildLayout(false);
            return;
        }
        if (target != null) {
            anchor = target;
        }
        nodes.clear();
        nodes.putAll(view.nodes);
        unavailable.clear();
        unavailable.addAll(view.unavailable);
        orphans.clear();
        orphans.addAll(view.orphans);
        moreAncestors = view.hasContinuation(anchor, mca.entity.data.FamilyTreeView.Direction.ANCESTORS);
        moreDescendants = view.hasContinuation(anchor, mca.entity.data.FamilyTreeView.Direction.DESCENDANTS);
        ancestorCursor = null;
        descendantCursor = null;
        if (backButton != null) {
            backButton.enabled = !backStack.isEmpty();
        }
        rebuildLayout(true);
    }

    public void setSearchResults(List<NBTTagCompound> results) {
        searchResults.clear();
        if (results != null) {
            searchResults.addAll(results);
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        switch (button.id) {
            case 0:
                if (!backStack.isEmpty()) {
                    anchor = backStack.pop();
                    requestView(anchor);
                }
                break;
            case 1:
                if (!player.getUniqueID().equals(anchor)) {
                    backStack.push(anchor);
                }
                anchor = player.getUniqueID();
                requestView(anchor);
                break;
            case 2:
                sendSearch();
                break;
            case 3:
                requestGeneration(FamilyTreeViewDirection.ANCESTORS);
                break;
            case 4:
                requestGeneration(FamilyTreeViewDirection.DESCENDANTS);
                break;
            case 5:
                mc.displayGuiScreen(null);
                break;
            case 6:
                zoomBy(0.8F);
                break;
            case 7:
                zoomBy(1.25F);
                break;
            case 8:
                fitToView();
                break;
            default:
                break;
        }
    }

    private void zoomBy(float factor) {
        targetZoom = Math.max(0.55F, Math.min(1.9F, targetZoom * factor));
        if (targetZoom <= 0.56F || targetZoom >= 1.89F) {
            clampCameraTargets();
        }
    }

    private void sendSearch() {
        String query = searchQuery.toString().trim();
        if (!query.isEmpty()) {
            NetMCA.INSTANCE.sendToServer(new NetMCA.FamilyTreeSearch(query));
        }
    }

    private void focus(UUID target) {
        if (target == null || target.equals(anchor)) {
            searchResults.clear();
            return;
        }
        backStack.push(anchor);
        anchor = target;
        searchResults.clear();
        requestView(anchor);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (searchFocused) {
            if (keyCode == Keyboard.KEY_RETURN) {
                sendSearch();
                return;
            }
            if (keyCode == Keyboard.KEY_ESCAPE) {
                searchFocused = false;
                searchResults.clear();
                return;
            }
            if (keyCode == Keyboard.KEY_BACK) {
                if (searchQuery.length() > 0) {
                    searchQuery.setLength(searchQuery.length() - 1);
                }
                return;
            }
            if (typedChar >= 32 && typedChar != 127 && searchQuery.length() < 40) {
                searchQuery.append(typedChar);
                return;
            }
        }
        if (keyCode == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(null);
            return;
        }
        if (keyCode == Keyboard.KEY_F) {
            fitToView();
            return;
        }
        if (keyCode == Keyboard.KEY_C) {
            actionPerformed(centerButton);
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    private CardBox cardAt(int mouseX, int mouseY) {
        for (CardBox box : cards) {
            if (mouseX >= box.x && mouseX <= box.x + box.width && mouseY >= box.y && mouseY <= box.y + box.height) {
                return box;
            }
        }
        return null;
    }

    private int resultAt(int mouseX, int mouseY) {
        for (int i = 0; i < resultBoxes.size(); i++) {
            ResultBox box = resultBoxes.get(i);
            if (mouseX >= box.x && mouseX <= box.x + box.width && mouseY >= box.y && mouseY < box.y + 16) {
                return i;
            }
        }
        return -1;
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (mouseButton == 0) {
            if (searchFieldContains(mouseX, mouseY)) {
                searchFocused = true;
                super.mouseClicked(mouseX, mouseY, mouseButton);
                return;
            }
            searchFocused = false;
            pressedResult = false;
            pressedCard = null;
            dragMoved = false;
            dragStartX = dragLastX = mouseX;
            dragStartY = dragLastY = mouseY;
            int resultIndex = resultAt(mouseX, mouseY);
            if (resultIndex >= 0) {
                pressedResult = true;
                pressedResultIndex = resultIndex;
                super.mouseClicked(mouseX, mouseY, mouseButton);
                return;
            }
            CardBox card = cardAt(mouseX, mouseY);
            if (card != null) {
                pressedCard = card.uuid;
            } else if (mouseY > viewTop && mouseY < viewBottom && mouseButton == 0) {
                dragging = true;
            }
        } else if (mouseButton == 1) {
            dragging = true;
            dragMoved = false;
            dragStartX = dragLastX = mouseX;
            dragStartY = dragLastY = mouseY;
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        if (clickedMouseButton == 0 || clickedMouseButton == 1) {
            int totalDx = mouseX - dragStartX;
            int totalDy = mouseY - dragStartY;
            if (!dragMoved && (Math.abs(totalDx) > 4 || Math.abs(totalDy) > 4)) {
                dragMoved = true;
                dragging = true;
            }
            if (dragging) {
                int dx = mouseX - dragLastX;
                int dy = mouseY - dragLastY;
                targetCamX -= dx / Math.max(0.25F, targetZoom);
                targetCamY -= dy / Math.max(0.25F, targetZoom);
                camX -= dx / Math.max(0.25F, zoom);
                camY -= dy / Math.max(0.25F, zoom);
                dragLastX = mouseX;
                dragLastY = mouseY;
            }
        }
        super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        if (state == 0 && (pressedResult || pressedCard != null) && !dragMoved) {
            if (pressedResult && pressedResultIndex >= 0 && pressedResultIndex < searchResults.size()) {
                NBTTagCompound tag = searchResults.get(pressedResultIndex);
                if (tag.hasUniqueId("uuid")) {
                    focus(tag.getUniqueId("uuid"));
                }
            } else if (pressedCard != null) {
                if (Keyboard.isKeyDown(Keyboard.KEY_LSHIFT)) {
                    Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(pressedCard.toString()), null);
                } else if (!pressedCard.equals(anchor)) {
                    focus(pressedCard);
                }
            }
        }
        dragging = false;
        dragMoved = false;
        pressedResult = false;
        pressedResultIndex = -1;
        pressedCard = null;
        super.mouseReleased(mouseX, mouseY, state);
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            int mouseX = Mouse.getEventX() * width / mc.displayWidth;
            int mouseY = height - Mouse.getEventY() * height / mc.displayHeight - 1;
            if (mouseY > viewTop && mouseY < viewBottom) {
                float oldZoom = targetZoom;
                float newZoom = Math.max(0.55F, Math.min(1.9F, targetZoom * (wheel > 0 ? 1.12F : 0.89F)));
                if (Math.abs(newZoom - oldZoom) > 0.001F) {
                    float centerY = (viewTop + viewBottom) / 2.0F;
                    float worldX = (mouseX - width / 2.0F) / oldZoom + targetCamX;
                    float worldY = (mouseY - centerY) / oldZoom + targetCamY;
                    targetCamX = worldX - (mouseX - width / 2.0F) / newZoom;
                    targetCamY = worldY - (mouseY - centerY) / newZoom;
                    targetZoom = newZoom;
                    clampCameraTargets();
                }
            }
        }
    }

    private boolean searchFieldContains(int mouseX, int mouseY) {
        int fieldLeft = Math.max(8, width - 200);
        int fieldRight = width - 44;
        return mouseX >= fieldLeft && mouseX <= fieldRight && mouseY >= 6 && mouseY <= 26;
    }

    private void clampCameraTargets() {
        targetCamX = Math.max(-3000.0F, Math.min(3000.0F, targetCamX));
        targetCamY = Math.max(-3000.0F, Math.min(3000.0F, targetCamY));
    }

    private void computeLayout() {
        layout.clear();
        if (nodes.isEmpty()) {
            return;
        }
        Map<Integer, List<UUID>> rows = buildGenerations();
        List<Integer> keys = new ArrayList<>(rows.keySet());
        Collections.sort(keys, Collections.reverseOrder());
        CardPos anchorPos = null;
        float[] bounds = new float[]{Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        for (int rowIndex = 0; rowIndex < keys.size(); rowIndex++) {
            List<UUID> row = new ArrayList<>(rows.get(keys.get(rowIndex)));
            List<UUID> ordered = orderWithSpouses(row);
            float totalWidth = ordered.size() * CARD_WIDTH + Math.max(0, ordered.size() - 1) * 14;
            float startX = -totalWidth / 2.0F;
            float y = rowIndex * ROW_SPACING;
            for (int i = 0; i < ordered.size(); i++) {
                UUID uuid = ordered.get(i);
                CardPos pos = new CardPos();
                pos.x = startX + i * (CARD_WIDTH + 14);
                pos.y = y;
                layout.put(uuid, pos);
                bounds[0] = Math.min(bounds[0], pos.x);
                bounds[1] = Math.min(bounds[1], pos.y);
                bounds[2] = Math.max(bounds[2], pos.x + CARD_WIDTH);
                bounds[3] = Math.max(bounds[3], pos.y + CARD_HEIGHT);
            }
        }
        // 将焦点祖先放在世界原点附近，便于居中与缩放计算
        CardPos anchorLayout = layout.get(anchor);
        if (anchorLayout != null) {
            float offsetX = anchorLayout.x + CARD_WIDTH / 2.0F;
            float offsetY = anchorLayout.y + CARD_HEIGHT / 2.0F;
            for (CardPos pos : layout.values()) {
                pos.x -= offsetX;
                pos.y -= offsetY;
            }
            bounds[0] -= offsetX;
            bounds[1] -= offsetY;
            bounds[2] -= offsetX;
            bounds[3] -= offsetY;
        }
        this.layoutBounds = bounds;
        anchorPos = layout.get(anchor);
        if (anchorPos != null) {
            worldAnchorX = anchorPos.x + CARD_WIDTH / 2.0F;
            worldAnchorY = anchorPos.y + CARD_HEIGHT / 2.0F;
        }
    }

    private float[] layoutBounds = new float[]{-CARD_WIDTH, -CARD_HEIGHT, CARD_WIDTH, CARD_HEIGHT};
    private float worldAnchorX;
    private float worldAnchorY;

    private List<UUID> orderWithSpouses(List<UUID> row) {
        List<UUID> result = new ArrayList<>();
        Set<UUID> used = new LinkedHashSet<>();
        for (UUID uuid : row) {
            if (used.contains(uuid)) {
                continue;
            }
            NBTTagCompound tag = nodes.get(uuid);
            UUID spouse = tag == null ? null : getUuid(tag, "spouse");
            if (spouse != null && !spouse.equals(uuid) && row.contains(spouse) && !used.contains(spouse)) {
                // 保持配偶紧邻并排，并在两者之间留出关系连线空间
                result.add(uuid);
                result.add(spouse);
                used.add(uuid);
                used.add(spouse);
            } else {
                result.add(uuid);
                used.add(uuid);
            }
        }
        return result;
    }

    private void rebuildLayout(boolean recenter) {
        computeLayout();
        if (nodes.isEmpty()) {
            return;
        }
        if (recenter || !cameraInitialized) {
            viewTop = moreAncestors || moreDescendants ? 68 : 54;
            viewBottom = height - 30;
            float viewW = Math.max(80, width - 48);
            float viewH = Math.max(60, viewBottom - viewTop - 24);
            float boundsW = Math.max(1.0F, layoutBounds[2] - layoutBounds[0] + 48.0F);
            float boundsH = Math.max(1.0F, layoutBounds[3] - layoutBounds[1] + 48.0F);
            float fit = Math.min(viewW / boundsW, viewH / boundsH);
            targetZoom = Math.max(0.55F, Math.min(1.25F, fit));
            targetCamX = (layoutBounds[0] + layoutBounds[2]) / 2.0F;
            targetCamY = (layoutBounds[1] + layoutBounds[3]) / 2.0F;
            if (!cameraInitialized) {
                zoom = targetZoom;
                camX = targetCamX;
                camY = targetCamY;
            }
            cameraInitialized = true;
        }
    }

    private void fitToView() {
        if (layout.isEmpty()) {
            return;
        }
        viewTop = moreAncestors || moreDescendants ? 68 : 54;
        viewBottom = height - 30;
        float viewW = Math.max(80, width - 48);
        float viewH = Math.max(60, viewBottom - viewTop - 24);
        float boundsW = Math.max(1.0F, layoutBounds[2] - layoutBounds[0] + 48.0F);
        float boundsH = Math.max(1.0F, layoutBounds[3] - layoutBounds[1] + 48.0F);
        targetZoom = Math.max(0.55F, Math.min(1.35F, Math.min(viewW / boundsW, viewH / boundsH)));
        targetCamX = (layoutBounds[0] + layoutBounds[2]) / 2.0F;
        targetCamY = (layoutBounds[1] + layoutBounds[3]) / 2.0F;
    }

    private float toScreenX(float worldX) {
        return width / 2.0F + (worldX - camX) * zoom;
    }

    private float toScreenY(float worldY) {
        float centerY = (viewTop + viewBottom) / 2.0F;
        return centerY + (worldY - camY) * zoom;
    }

    private String localize(String key) {
        return I18n.format(key);
    }

    private String relationKey(UUID target) {
        if (anchor.equals(target)) {
            return "gui.family_tree.relation.self";
        }
        NBTTagCompound focus = nodes.get(anchor);
        NBTTagCompound node = nodes.get(target);
        if (focus == null || node == null) {
            return "gui.family_tree.relation.relative";
        }
        UUID father = getUuid(focus, "father");
        UUID mother = getUuid(focus, "mother");
        if (target.equals(father)) {
            return "gui.family_tree.relation.father";
        }
        if (target.equals(mother)) {
            return "gui.family_tree.relation.mother";
        }
        if (getChildren(focus).contains(target)) {
            return "gui.family_tree.relation.child";
        }
        if (target.equals(getUuid(focus, "spouse"))) {
            return "gui.family_tree.relation.partner";
        }
        if (sharesParent(focus, node)) {
            return "gui.family_tree.relation.sibling";
        }
        if (isGrandparent(target)) {
            return "gui.family_tree.relation.grandparent";
        }
        if (isGrandchild(target)) {
            return "gui.family_tree.relation.grandchild";
        }
        return "gui.family_tree.relation.relative";
    }

    private boolean sharesParent(NBTTagCompound one, NBTTagCompound two) {
        UUID oneFather = getUuid(one, "father");
        UUID oneMother = getUuid(one, "mother");
        UUID twoFather = getUuid(two, "father");
        UUID twoMother = getUuid(two, "mother");
        return sameValid(oneFather, twoFather) || sameValid(oneFather, twoMother)
                || sameValid(oneMother, twoFather) || sameValid(oneMother, twoMother);
    }

    private boolean sameValid(UUID one, UUID two) {
        return isValid(one) && one.equals(two);
    }

    private boolean isGrandparent(UUID target) {
        NBTTagCompound focus = nodes.get(anchor);
        if (focus == null) {
            return false;
        }
        for (UUID parentId : new UUID[]{getUuid(focus, "father"), getUuid(focus, "mother")}) {
            NBTTagCompound parent = nodes.get(parentId);
            if (parent != null && (target.equals(getUuid(parent, "father")) || target.equals(getUuid(parent, "mother")))) {
                return true;
            }
        }
        return false;
    }

    private boolean isGrandchild(UUID target) {
        NBTTagCompound focus = nodes.get(anchor);
        if (focus == null) {
            return false;
        }
        for (UUID childId : getChildren(focus)) {
            NBTTagCompound child = nodes.get(childId);
            if (child != null && getChildren(child).contains(target)) {
                return true;
            }
        }
        return false;
    }

    private static UUID getUuid(NBTTagCompound tag, String key) {
        return tag != null && tag.hasUniqueId(key) ? tag.getUniqueId(key) : null;
    }

    private static boolean isValid(UUID uuid) {
        return uuid != null && !Constants.ZERO_UUID.equals(uuid);
    }

    private static List<UUID> getChildren(NBTTagCompound tag) {
        List<UUID> children = new ArrayList<>();
        if (tag != null && tag.hasKey("children", 9)) {
            NBTTagList list = tag.getTagList("children", 10);
            for (int i = 0; i < list.tagCount(); i++) {
                NBTTagCompound child = list.getCompoundTagAt(i);
                if (child.hasUniqueId("uuid")) {
                    children.add(child.getUniqueId("uuid"));
                }
            }
        }
        return children;
    }

    private String nodeName(NBTTagCompound tag) {
        String name = tag.getString("name");
        if (name == null || name.isEmpty()) {
            return I18n.format(tag.getBoolean("isPlayer") ? "gui.family_tree.unnamed_player" : "gui.family_tree.unnamed_villager");
        }
        return name;
    }

    private Map<Integer, List<UUID>> buildGenerations() {
        Map<UUID, Integer> generations = new HashMap<>();
        ArrayDeque<UUID> queue = new ArrayDeque<>();
        generations.put(anchor, 0);
        queue.add(anchor);
        while (!queue.isEmpty()) {
            UUID current = queue.poll();
            NBTTagCompound tag = nodes.get(current);
            if (tag == null) {
                continue;
            }
            int generation = generations.get(current);
            for (UUID parent : new UUID[]{getUuid(tag, "father"), getUuid(tag, "mother")}) {
                if (nodes.containsKey(parent) && !generations.containsKey(parent)) {
                    generations.put(parent, generation + 1);
                    queue.add(parent);
                }
            }
            for (UUID child : getChildren(tag)) {
                if (nodes.containsKey(child) && !generations.containsKey(child)) {
                    generations.put(child, generation - 1);
                    queue.add(child);
                }
            }
            UUID partner = getUuid(tag, "spouse");
            if (nodes.containsKey(partner) && !generations.containsKey(partner)) {
                generations.put(partner, generation);
                queue.add(partner);
            }
        }
        Map<Integer, List<UUID>> rows = new LinkedHashMap<>();
        for (Map.Entry<UUID, NBTTagCompound> entry : nodes.entrySet()) {
            Integer generation = generations.get(entry.getKey());
            if (generation == null) {
                generation = 0;
                NBTTagCompound tag = entry.getValue();
                for (UUID parent : new UUID[]{getUuid(tag, "father"), getUuid(tag, "mother")}) {
                    Integer parentGeneration = generations.get(parent);
                    if (parentGeneration != null) {
                        generation = parentGeneration - 1;
                        break;
                    }
                }
            }
            List<UUID> row = rows.get(generation);
            if (row == null) {
                row = new ArrayList<>();
                rows.put(generation, row);
            }
            row.add(entry.getKey());
        }
        for (List<UUID> row : rows.values()) {
            Collections.sort(row, new Comparator<UUID>() {
                @Override
                public int compare(UUID one, UUID two) {
                    boolean oneAnchor = one.equals(anchor);
                    boolean twoAnchor = two.equals(anchor);
                    if (oneAnchor != twoAnchor) {
                        return oneAnchor ? -1 : 1;
                    }
                    NBTTagCompound a = nodes.get(one);
                    NBTTagCompound b = nodes.get(two);
                    String nameA = a == null ? "" : a.getString("name");
                    String nameB = b == null ? "" : b.getString("name");
                    return nameA.compareToIgnoreCase(nameB);
                }
            });
        }
        return rows;
    }

    private String generationLabel(int generation) {
        if (generation > 1) {
            return "grandparent";
        }
        if (generation == 1) {
            return "parent";
        }
        if (generation == 0) {
            return "self";
        }
        if (generation == -1) {
            return "child";
        }
        if (generation < -1) {
            return "grandchild";
        }
        return "relative";
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        long now = System.currentTimeMillis();
        float appear = McaUi.easeOutCubic(Math.min(1.0F, (now - openedAt) / 300.0F));
        // 平滑镜头
        float lerp = 0.24F;
        zoom += (targetZoom - zoom) * lerp;
        camX += (targetCamX - camX) * lerp;
        camY += (targetCamY - camY) * lerp;
        searchCaretBlink++;

        cards.clear();
        resultBoxes.clear();
        hoveredResult = -1;
        hoveredCard = null;

        McaUi.gradientRect(0, 0, width, height, 0xF0121A23, 0xF0060A10);
        drawBackgroundGrid(now);

        viewTop = moreAncestors || moreDescendants ? 68 : 54;
        viewBottom = height - 30;

        // 树区域裁剪
        McaUi.enableScissor(0, viewTop, width, Math.max(1, viewBottom - viewTop));
        if (!loading && found && !nodes.isEmpty()) {
            hoveredCard = findHoveredCard(mouseX, mouseY);
            drawConnections(now);
            drawCards(mouseX, mouseY, now, appear);
        }
        McaUi.disableScissor();

        // 顶部栏
        drawTopBar(now, appear);
        drawBottomBar(now, appear);
        drawMinimap(now);

        if (loading) {
            drawLoading(now);
        } else if (!found || nodes.isEmpty()) {
            McaUi.roundedRect(width / 2 - 100, (viewTop + viewBottom) / 2 - 16, width / 2 + 100, (viewTop + viewBottom) / 2 + 16, 6, 0xCC1B222A);
            drawCenteredString(fontRenderer, I18n.format("gui.family_tree.no_records"), width / 2, (viewTop + viewBottom) / 2 - 4, 0xFFAAB7C4);
        }
        if (!unavailable.isEmpty() && !loading) {
            String incomplete = I18n.format("gui.family_tree.expansion_incomplete");
            McaUi.tooltip(this, fontRenderer, java.util.Arrays.asList(incomplete), Math.max(6, width - 160), 34);
        }

        drawSearchDropdown(mouseX, mouseY);

        // more buttons 更新文字与可见性
        moreAncestorsButton.visible = moreAncestors;
        moreDescendantsButton.visible = moreDescendants;
        if (moreAncestors) {
            String anchorName = nodes.containsKey(anchor) ? nodeName(nodes.get(anchor)) : player.getName();
            moreAncestorsButton.displayString = I18n.format("gui.family_tree.more_ancestors", anchorName);
        }
        if (moreDescendants) {
            String anchorName = nodes.containsKey(anchor) ? nodeName(nodes.get(anchor)) : player.getName();
            moreDescendantsButton.displayString = I18n.format("gui.family_tree.more_descendants", anchorName);
        }
        if (backButton != null) {
            backButton.enabled = !backStack.isEmpty();
        }

        super.drawScreen(mouseX, mouseY, partialTicks);
        if (hoveredResult < 0) {
            drawTooltip(mouseX, mouseY);
        }
    }

    private void drawBackgroundGrid(long now) {
        int spacing = Math.max(24, Math.round(42 * zoom));
        int offsetX = (int) (-camX * zoom + width / 2.0F) % spacing;
        int offsetY = (int) (-camY * zoom + (viewTop + viewBottom) / 2.0F) % spacing;
        if (offsetX < 0) {
            offsetX += spacing;
        }
        if (offsetY < 0) {
            offsetY += spacing;
        }
        for (int x = offsetX; x < width; x += spacing) {
            McaUi.roundedRect(x, viewTop, x + 1, viewBottom, 0, 0x16FFFFFF);
        }
        for (int y = viewTop + offsetY; y < viewBottom; y += spacing) {
            McaUi.roundedRect(0, y, width, y + 1, 0, 0x16FFFFFF);
        }
        McaUi.drawVignette(this, 0x88101820);
    }

    private void drawConnections(long now) {
        UUID hovered = hoveredCard;
        NBTTagCompound hoveredTag = hovered == null ? null : nodes.get(hovered);
        Set<UUID> focusRelated = new LinkedHashSet<>();
        if (hovered != null) {
            focusRelated.add(hovered);
            if (hoveredTag != null) {
                addIfPresent(focusRelated, getUuid(hoveredTag, "father"));
                addIfPresent(focusRelated, getUuid(hoveredTag, "mother"));
                addIfPresent(focusRelated, getUuid(hoveredTag, "spouse"));
                focusRelated.addAll(getChildren(hoveredTag));
            }
        }
        // 配偶水平连线
        for (Map.Entry<UUID, NBTTagCompound> entry : nodes.entrySet()) {
            UUID uuid = entry.getKey();
            NBTTagCompound tag = entry.getValue();
            UUID spouse = getUuid(tag, "spouse");
            if (spouse == null || !nodes.containsKey(spouse) || uuid.compareTo(spouse) > 0) {
                continue;
            }
            CardPos a = layout.get(uuid);
            CardPos b = layout.get(spouse);
            if (a == null || b == null) {
                continue;
            }
            float ax = toScreenX(a.x + CARD_WIDTH);
            float bx = toScreenX(b.x);
            float y = toScreenY(a.y + CARD_HEIGHT / 2.0F);
            boolean highlight = hovered != null && (focusRelated.contains(uuid) && focusRelated.contains(spouse));
            int color = highlight ? 0xFFF0C462 : 0x88E08A9A;
            if (ax > bx) {
                float t = ax;
                ax = bx;
                bx = t;
            }
            McaUi.roundedRect(Math.round(ax), Math.round(y) - 1, Math.round(bx), Math.round(y) + 1, 1, color);
            int heartX = Math.round((ax + bx) / 2.0F);
            McaUi.roundedRect(heartX - 3, Math.round(y) - 3, heartX + 3, Math.round(y) + 3, 3, highlight ? 0xFFF0C462 : 0xFFB06A7A);
        }
        // 父子连接线
        for (Map.Entry<UUID, NBTTagCompound> entry : nodes.entrySet()) {
            UUID uuid = entry.getKey();
            NBTTagCompound childTag = entry.getValue();
            CardPos childPos = layout.get(uuid);
            if (childPos == null) {
                continue;
            }
            UUID father = getUuid(childTag, "father");
            UUID mother = getUuid(childTag, "mother");
            CardPos fatherPos = father == null ? null : layout.get(father);
            CardPos motherPos = mother == null ? null : layout.get(mother);
            if (fatherPos == null && motherPos == null) {
                continue;
            }
            float parentX;
            float parentBottomY;
            if (fatherPos != null && motherPos != null) {
                parentX = (toScreenX(fatherPos.x + CARD_WIDTH / 2.0F) + toScreenX(motherPos.x + CARD_WIDTH / 2.0F)) / 2.0F;
                parentBottomY = Math.max(toScreenY(fatherPos.y + CARD_HEIGHT), toScreenY(motherPos.y + CARD_HEIGHT));
            } else {
                CardPos parentPos = fatherPos == null ? motherPos : fatherPos;
                parentX = toScreenX(parentPos.x + CARD_WIDTH / 2.0F);
                parentBottomY = toScreenY(parentPos.y + CARD_HEIGHT);
            }
            float childX = toScreenX(childPos.x + CARD_WIDTH / 2.0F);
            float childTopY = toScreenY(childPos.y);
            boolean highlight = hovered != null && focusRelated.contains(uuid)
                    && ((father != null && focusRelated.contains(father)) || (mother != null && focusRelated.contains(mother)));
            int color = highlight ? 0xFFF0C462 : 0x6678A0C0;
            float midY = (parentBottomY + childTopY) / 2.0F;
            drawElbow(parentX, parentBottomY, childX, childTopY, midY, color);
        }
    }

    private void addIfPresent(Set<UUID> set, UUID uuid) {
        if (uuid != null) {
            set.add(uuid);
        }
    }

    private void drawElbow(float parentX, float parentBottomY, float childX, float childTopY, float midY, int color) {
        McaUi.roundedRect(Math.round(parentX) - 1, Math.round(parentBottomY), Math.round(parentX) + 1,
                Math.round(midY) + 1, 1, color);
        float left = Math.min(parentX, childX);
        float right = Math.max(parentX, childX);
        McaUi.roundedRect(Math.round(left), Math.round(midY), Math.round(right) + 1, Math.round(midY) + 2, 1, color);
        McaUi.roundedRect(Math.round(childX) - 1, Math.round(midY), Math.round(childX) + 1,
                Math.round(childTopY) + 1, 1, color);
        McaUi.roundedRect(Math.round(childX) - 2, Math.round(childTopY), Math.round(childX) + 2,
                Math.round(childTopY) + 2, 1, color);
    }

    private UUID findHoveredCard(int mouseX, int mouseY) {
        for (Map.Entry<UUID, CardPos> entry : layout.entrySet()) {
            CardPos pos = entry.getValue();
            int sx = Math.round(toScreenX(pos.x));
            int sy = Math.round(toScreenY(pos.y));
            int sw = Math.round(CARD_WIDTH * zoom);
            int sh = Math.round(CARD_HEIGHT * zoom);
            if (mouseX >= sx && mouseX <= sx + sw && mouseY >= sy && mouseY <= sy + sh) {
                return entry.getKey();
            }
        }
        return null;
    }

    private void drawCards(int mouseX, int mouseY, long now, float appear) {
        UUID hovered = hoveredCard;
        for (Map.Entry<UUID, CardPos> entry : layout.entrySet()) {
            UUID uuid = entry.getKey();
            NBTTagCompound tag = nodes.get(uuid);
            CardPos pos = entry.getValue();
            if (tag == null) {
                continue;
            }
            int sx = Math.round(toScreenX(pos.x));
            int sy = Math.round(toScreenY(pos.y));
            int sw = Math.round(CARD_WIDTH * zoom);
            int sh = Math.round(CARD_HEIGHT * zoom);
            if (sx + sw < -20 || sx > width + 20 || sy + sh < viewTop - 20 || sy > viewBottom + 20) {
                continue;
            }
            boolean hoveredNow = hoveredCard != null && hoveredCard.equals(uuid);
            if (hoveredNow) {
                sy -= 2;
            }
            drawCard(uuid, tag, sx, sy, sw, sh, hoveredNow, now);
            CardBox box = new CardBox();
            box.uuid = uuid;
            box.x = sx;
            box.y = hoveredNow ? sy + 2 : sy;
            box.width = sw;
            box.height = sh;
            cards.add(box);
        }
    }

    private void drawCard(UUID uuid, NBTTagCompound tag, int x, int y, int w, int h, boolean hovered, long now) {
        boolean isAnchor = uuid.equals(anchor);
        boolean isPlayer = tag.getBoolean("isPlayer");
        boolean deceased = tag.getBoolean("isDeceased");
        boolean orphan = tag.getBoolean("orphan");
        int accent = isAnchor ? McaUi.ACCENT : isPlayer ? McaUi.ACCENT_BLUE : 0xFF8FA8BD;
        int shadowColor = hovered ? 0x88000000 : 0x55000000;
        McaUi.roundedRect(x + 1, y + 3, x + w + 1, y + h + 3, 5, shadowColor);
        if (isAnchor) {
            float pulse = 0.55F + 0.25F * (float) Math.sin(now / 420.0);
            McaUi.roundedRect(x - 3, y - 3, x + w + 3, y + h + 3, 8, McaUi.alpha(McaUi.ACCENT, pulse));
        }
        McaUi.roundedRect(x, y, x + w, y + h, 5, hovered ? accent : McaUi.PANEL_BORDER);
        McaUi.roundedRect(x + 1, y + 1, x + w - 1, y + h - 1, 4,
                isAnchor ? 0xFF2A2618 : hovered ? McaUi.PANEL_BG_LIGHT : 0xFF1D252E);
        McaUi.roundedRect(x + 2, y + 3, x + 5, y + h - 3, 1, accent);

        // 圆形头像/首字母徽章
        int badge = Math.round(20 * zoom);
        int badgeX = x + Math.round(9 * zoom);
        int badgeY = y + (h - badge) / 2;
        int badgeColor = avatarColor(nodeName(tag), isPlayer, deceased);
        McaUi.roundedRect(badgeX, badgeY, badgeX + badge, badgeY + badge, badge / 2, 0xFF11171D);
        McaUi.roundedRect(badgeX + 1, badgeY + 1, badgeX + badge - 1, badgeY + badge - 1, Math.max(1, badge / 2 - 1), badgeColor);
        String initial = nodeName(tag).isEmpty() ? "?" : nodeName(tag).substring(0, 1).toUpperCase();
        float textScale = Math.max(0.55F, Math.min(1.0F, zoom));
        McaUi.drawScaledCentered(fontRenderer, initial, badgeX + badge / 2, badgeY + badge / 2 - Math.round(4 * textScale), textScale, 0xFFFFFFFF);

        int textLeft = badgeX + badge + Math.round(5 * zoom);
        int maxTextWidth = Math.max(20, x + w - textLeft - Math.round(16 * zoom));
        String name = nodeName(tag);
        if (deceased) {
            name = "\u2020 " + name;
        }
        String relation = localize(relationKey(uuid));
        if (orphan) {
            relation = relation + " \u2022 " + I18n.format("gui.family_tree.label.orphan");
        }
        if (zoom >= 0.62F) {
            int nameColor = deceased ? 0xFF9FAAB4 : isPlayer ? 0xFFE6F3FF : 0xFFF2F6FA;
            fontRenderer.drawStringWithShadow(fontRenderer.trimStringToWidth(name, maxTextWidth),
                    textLeft, y + Math.round(5 * zoom), nameColor);
            fontRenderer.drawString(fontRenderer.trimStringToWidth(relation, maxTextWidth),
                    textLeft, y + Math.round(16 * zoom), isAnchor ? 0xFFF0C462 : 0xFF8FA8BD);
        } else {
            fontRenderer.drawString(fontRenderer.trimStringToWidth(name, maxTextWidth), textLeft, y + h / 2 - 4,
                    deceased ? 0xFF9FAAB4 : 0xFFF2F6FA);
        }
        // 状态小标记
        int markX = x + w - 10;
        if (tag.hasKey("gravePos")) {
            McaUi.roundedRect(markX, y + 4, markX + 6, y + 10, 1, 0xFF8FA8BD);
        }
        if (isPlayer) {
            McaUi.roundedRect(markX - 1, y + h - 11, markX + 6, y + h - 4, 2, 0xFF62C6FF);
        } else if (tag.getBoolean("orphan")) {
            McaUi.roundedRect(markX, y + h - 10, markX + 5, y + h - 5, 2, 0xFFE07A6C);
        }
    }

    private int avatarColor(String name, boolean isPlayer, boolean deceased) {
        if (deceased) {
            return 0xFF56626E;
        }
        if (isPlayer) {
            return 0xFF3C7EA8;
        }
        int hash = name == null ? 0 : name.hashCode();
        int hue = Math.floorMod(hash, 360);
        return 0xFF000000 | hsvToRgb(hue, 0.42F, 0.68F);
    }

    private static int hsvToRgb(int hue, float saturation, float value) {
        float h = (hue % 360) / 60.0F;
        int i = (int) Math.floor(h);
        float f = h - i;
        float p = value * (1.0F - saturation);
        float q = value * (1.0F - saturation * f);
        float t = value * (1.0F - saturation * (1.0F - f));
        float r;
        float g;
        float b;
        switch (i) {
            case 0:
                r = value;
                g = t;
                b = p;
                break;
            case 1:
                r = q;
                g = value;
                b = p;
                break;
            case 2:
                r = p;
                g = value;
                b = t;
                break;
            case 3:
                r = p;
                g = q;
                b = value;
                break;
            case 4:
                r = t;
                g = p;
                b = value;
                break;
            default:
                r = value;
                g = p;
                b = q;
                break;
        }
        return (Math.round(r * 255) << 16) | (Math.round(g * 255) << 8) | Math.round(b * 255);
    }

    private void drawTopBar(long now, float appear) {
        McaUi.gradientRect(0, 0, width, viewTop - 2, 0xF2141C25, 0x00141C25);
        McaUi.roundedRect(0, 0, width, 30 + (moreAncestors || moreDescendants ? 18 : 0), 0, 0xCC101820);
        NBTTagCompound anchorTag = nodes.get(anchor);
        String anchorName = anchorTag != null ? nodeName(anchorTag) : player.getName();
        String title = I18n.format("gui.family_tree.formatted_title", anchorName);
        fontRenderer.drawStringWithShadow(title, 10, 10, 0xFFFFE9A8);
        String overrideHint = I18n.format("gui.family_tree.title");
        fontRenderer.drawString(overrideHint, 10 + fontRenderer.getStringWidth(title) + 8, 11, 0x667C8A99);

        // 搜索框
        int fieldLeft = Math.max(8, width - 200);
        int fieldRight = width - 44;
        boolean hoveredSearch = mouseXInSearch();
        McaUi.roundedRect(fieldLeft, 6, fieldRight, 26, 4, searchFocused ? McaUi.ACCENT_BLUE : McaUi.PANEL_BORDER);
        McaUi.roundedRect(fieldLeft + 1, 7, fieldRight - 1, 25, 3, 0xFF161C23);
        String display = searchQuery.length() == 0
                ? I18n.format("gui.family_tree.search_placeholder")
                : searchQuery.toString();
        int textColor = searchQuery.length() == 0 ? 0xFF6F7F8F : 0xFFF2F6FA;
        String visibleText = fontRenderer.trimStringToWidth(display, fieldRight - fieldLeft - 12);
        fontRenderer.drawString(visibleText, fieldLeft + 6, 12, textColor);
        if (searchFocused && (searchCaretBlink / 10) % 2 == 0) {
            int cx = fieldLeft + 6 + fontRenderer.getStringWidth(visibleText);
            McaUi.roundedRect(cx, 10, cx + 1, 22, 0, 0xFFF2F6FA);
        }
        if (searchFocused) {
            McaUi.roundedRect(fieldLeft, 26, fieldRight, 27, 0, McaUi.alpha(McaUi.ACCENT_BLUE, 0.7F));
        }
    }

    private boolean mouseXInSearch() {
        return false;
    }

    private void drawBottomBar(long now, float appear) {
        McaUi.gradientRect(0, height - 34, width, height, 0x00141C25, 0xF2141C25);
        McaUi.roundedRect(0, height - 30, width, height, 0, 0xCC101820);
        String zoomText = Math.round(zoom * 100.0F) + "%";
        fontRenderer.drawString(zoomText, (width - fontRenderer.getStringWidth(zoomText)) / 2 + 50, height - 21, 0xFF8FA8BD);
        String legend = I18n.format("gui.family_tree.legend");
        if (width > 340) {
            fontRenderer.drawString(fontRenderer.trimStringToWidth(legend, Math.max(30, width - fontRenderer.getStringWidth(zoomText) - 180)),
                    Math.max(8, (width - fontRenderer.getStringWidth(zoomText)) / 2 - 90), height - 21, 0xFF5F7082);
        }
    }

    private void drawLoading(long now) {
        int cx = width / 2;
        int cy = (viewTop + viewBottom) / 2;
        McaUi.roundedRect(cx - 110, cy - 26, cx + 110, cy + 26, 6, 0xCC1B222A);
        String text = I18n.format("gui.family_tree.loading_family");
        drawCenteredString(fontRenderer, text, cx, cy - 14, 0xFFB9C8D6);
        int dots = (int) ((now - loadingAt) / 220L) % 4;
        StringBuilder spinner = new StringBuilder();
        for (int i = 0; i < 4; i++) {
            spinner.append(i < dots ? '\u25CF' : '\u25CB');
        }
        drawCenteredString(fontRenderer, spinner.toString(), cx, cy + 2, McaUi.ACCENT);
    }

    private void drawMinimap(long now) {
        if (nodes.isEmpty() || layout.isEmpty()) {
            return;
        }
        int mapW = 74;
        int mapH = 44;
        int left = width - mapW - 8;
        int top = height - 30 - mapH - 4;
        McaUi.roundedRect(left, top, left + mapW, top + mapH, 4, 0xCC4A5A68);
        McaUi.roundedRect(left + 1, top + 1, left + mapW - 1, top + mapH - 1, 3, 0xDD10171E);
        float boundsW = Math.max(1.0F, layoutBounds[2] - layoutBounds[0]);
        float boundsH = Math.max(1.0F, layoutBounds[3] - layoutBounds[1]);
        float scale = Math.min((mapW - 8) / boundsW, (mapH - 8) / boundsH);
        float anchorMiniX = left + mapW / 2.0F;
        float anchorMiniY = top + mapH / 2.0F;
        for (Map.Entry<UUID, CardPos> entry : layout.entrySet()) {
            CardPos pos = entry.getValue();
            float wx = pos.x + CARD_WIDTH / 2.0F - (layoutBounds[0] + layoutBounds[2]) / 2.0F;
            float wy = pos.y + CARD_HEIGHT / 2.0F - (layoutBounds[1] + layoutBounds[3]) / 2.0F;
            int mx = Math.round(anchorMiniX + wx * scale);
            int my = Math.round(anchorMiniY + wy * scale);
            int color = entry.getKey().equals(anchor) ? McaUi.ACCENT : nodes.get(entry.getKey()).getBoolean("isPlayer")
                    ? McaUi.ACCENT_BLUE : 0xFF8FA8BD;
            McaUi.roundedRect(mx - 2, my - 1, mx + 2, my + 1, 0, color);
        }
        // 视口矩形
        float viewWWorld = width / Math.max(0.1F, zoom);
        float viewHWorld = (viewBottom - viewTop) / Math.max(0.1F, zoom);
        int vx1 = Math.round(anchorMiniX + (camX - viewWWorld / 2.0F - (layoutBounds[0] + layoutBounds[2]) / 2.0F) * scale);
        int vy1 = Math.round(anchorMiniY + (camY - viewHWorld / 2.0F - (layoutBounds[1] + layoutBounds[3]) / 2.0F) * scale);
        int vx2 = Math.round(vx1 + viewWWorld * scale);
        int vy2 = Math.round(vy1 + viewHWorld * scale);
        McaUi.roundedRect(qClamp(vx1, left + 1, left + mapW - 2), qClamp(vy1, top + 1, top + mapH - 2),
                qClamp(vx2, left + 2, left + mapW - 1), qClamp(vy2, top + 2, top + mapH - 1), 0, 0x22F0C462);
        McaUi.roundedRect(qClamp(vx1, left + 1, left + mapW - 2), qClamp(vy1, top + 1, top + mapH - 2),
                qClamp(vx2, left + 2, left + mapW - 1), qClamp(vy1, top + 2, top + mapH - 1), 0, 0x88F0C462);
        McaUi.roundedRect(qClamp(vx1, left + 1, left + mapW - 2), qClamp(vy2 - 1, top + 1, top + mapH - 2),
                qClamp(vx2, left + 2, left + mapW - 1), qClamp(vy2, top + 2, top + mapH - 1), 0, 0x88F0C462);
    }

    private static int qClamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private void drawSearchDropdown(int mouseX, int mouseY) {
        if (searchResults.isEmpty()) {
            return;
        }
        int fieldLeft = Math.max(8, width - 200);
        int itemWidth = Math.min(220, width - 16);
        int x = Math.min(fieldLeft, width - itemWidth - 8);
        if (x < 8) {
            x = 8;
        }
        int top = 30;
        int maxShown = Math.min(searchResults.size(), 6);
        McaUi.roundedRect(x + 1, top + 2, x + itemWidth + 1, top + maxShown * 16 + 8, 4, 0x55000000);
        McaUi.roundedRect(x, top, x + itemWidth, top + maxShown * 16 + 6, 4, McaUi.PANEL_BORDER_LIGHT);
        McaUi.roundedRect(x + 1, top + 1, x + itemWidth - 1, top + maxShown * 16 + 5, 3, 0xF4161E26);
        hoveredResult = -1;
        for (int i = 0; i < maxShown; i++) {
            NBTTagCompound tag = searchResults.get(i);
            if (!tag.hasUniqueId("uuid")) {
                continue;
            }
            UUID uuid = tag.getUniqueId("uuid");
            int y = top + 4 + i * 16;
            boolean hovered = mouseX >= x && mouseX <= x + itemWidth && mouseY >= y && mouseY < y + 16;
            if (hovered) {
                hoveredResult = i;
                McaUi.roundedRect(x + 3, y, x + itemWidth - 3, y + 15, 2, 0x33F0C462);
            }
            String name = nodeName(tag);
            if (tag.getBoolean("isDeceased")) {
                name = "\u2020 " + name;
            }
            String type = I18n.format(tag.getBoolean("isPlayer") ? "gui.family_tree.player" : "gui.family_tree.villager");
            int color = tag.getBoolean("isPlayer") ? 0xFFE6F3FF : 0xFFF2F6FA;
            fontRenderer.drawStringWithShadow(name, x + 7, y + 4, color);
            String typeLabel = "[" + type + "]";
            fontRenderer.drawString(typeLabel, x + itemWidth - 7 - fontRenderer.getStringWidth(typeLabel), y + 4, 0xFF8FA8BD);

            ResultBox box = new ResultBox();
            box.uuid = uuid;
            box.x = x;
            box.y = y;
            box.width = itemWidth;
            resultBoxes.add(box);
        }
        if (searchResults.size() > maxShown) {
            String more = "+" + (searchResults.size() - maxShown);
            fontRenderer.drawString(more, x + itemWidth - 8 - fontRenderer.getStringWidth(more), top + maxShown * 16 + 2, 0xFF8FA8BD);
        }
    }

    private void drawTooltip(int mouseX, int mouseY) {
        CardBox hovered = cardAt(mouseX, mouseY);
        if (hovered == null) {
            return;
        }
        NBTTagCompound tag = nodes.get(hovered.uuid);
        if (tag == null) {
            return;
        }
        List<String> lines = new ArrayList<>();
        String name = nodeName(tag);
        if (tag.getBoolean("isDeceased")) {
            name = "\u2020 " + name;
        }
        lines.add(name);
        lines.add(localize(relationKey(hovered.uuid)));
        lines.add(I18n.format(tag.getBoolean("isPlayer") ? "gui.family_tree.player" : "gui.family_tree.villager"));
        String profession = tag.getString("profession");
        if (profession != null && !profession.isEmpty()) {
            lines.add(profession);
        }
        if (tag.getBoolean("orphan")) {
            lines.add(I18n.format("gui.family_tree.label.orphan"));
        }
        UUID father = getUuid(tag, "father");
        UUID mother = getUuid(tag, "mother");
        String fatherName = father != null && nodes.containsKey(father) ? nodeName(nodes.get(father)) : null;
        String motherName = mother != null && nodes.containsKey(mother) ? nodeName(nodes.get(mother)) : null;
        if (fatherName != null && motherName != null) {
            lines.add(I18n.format("gui.family_tree.child_of_2", fatherName, motherName));
        } else if (fatherName != null) {
            lines.add(I18n.format("gui.family_tree.child_of_1", fatherName));
        } else if (motherName != null) {
            lines.add(I18n.format("gui.family_tree.child_of_1", motherName));
        }
        if (tag.hasUniqueId("spouse")) {
            UUID spouse = tag.getUniqueId("spouse");
            if (nodes.containsKey(spouse)) {
                lines.add(I18n.format("gui.family_tree.relation.partner") + ": " + nodeName(nodes.get(spouse)));
            }
        }
        if (tag.hasKey("gravePos")) {
            BlockPos grave = BlockPos.fromLong(tag.getLong("gravePos"));
            try {
                lines.add(String.format(I18n.format("gui.family_tree.grave.tooltip"), "Grave", grave.getX(), grave.getY(), grave.getZ()));
            } catch (RuntimeException e) {
                lines.add("Grave: " + grave.getX() + " " + grave.getY() + " " + grave.getZ());
            }
        }
        lines.add(I18n.format("gui.family_tree.tooltip.hint"));
        McaUi.tooltip(this, fontRenderer, lines, mouseX, mouseY);
    }
}
