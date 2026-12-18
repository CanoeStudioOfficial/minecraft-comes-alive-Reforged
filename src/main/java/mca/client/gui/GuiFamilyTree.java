package mca.client.gui;

import mca.core.Constants;
import mca.core.forge.NetMCA;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;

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
 * Full family tree screen: bounded ancestor/descendant view, click-to-explore,
 * relationship labels, orphan markers, grave tooltips and server-side search.
 */
@SideOnly(Side.CLIENT)
public class GuiFamilyTree extends GuiScreen {
    private static final int CARD_WIDTH = 104;
    private static final int CARD_HEIGHT = 24;
    private static final int CARD_GAP = 6;
    private static final int ROW_GAP = 8;
    private static final long[] REQUEST_COUNTER = {0};

    private final EntityPlayer player;
    private final Deque<UUID> backStack = new ArrayDeque<>();
    private final Map<UUID, NBTTagCompound> nodes = new LinkedHashMap<>();
    private final Set<UUID> unavailable = new LinkedHashSet<>();
    private final Set<UUID> orphans = new LinkedHashSet<>();
    private final List<CardBox> cards = new ArrayList<>();
    private final List<ResultBox> resultBoxes = new ArrayList<>();

    private UUID anchor;
    private int ancestorDepth = 2;
    private int descendantDepth = 2;
    private long currentRequestId;
    private boolean loading;
    private boolean found = true;

    private boolean moreAncestors;
    private boolean moreDescendants;
    private UUID ancestorCursor;
    private UUID descendantCursor;
    private FamilyTreeViewDirection pendingGenerationDirection;

    private final List<NBTTagCompound> searchResults = new ArrayList<>();
    private GuiTextField searchField;
    private GuiButton backButton;
    private GuiButton centerButton;
    private GuiButton searchButton;
    private GuiButton moreAncestorsButton;
    private GuiButton moreDescendantsButton;
    private GuiButton exitButton;

    private enum FamilyTreeViewDirection {
        ANCESTORS,
        DESCENDANTS
    }

    private static class CardBox {
        UUID uuid;
        int x;
        int y;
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
    }

    @Override
    public void initGui() {
        buttonList.clear();
        searchField = new GuiTextField(0, fontRenderer, width / 2 - 100, 40, 150, 18);
        searchField.setMaxStringLength(48);

        backButton = new GuiButton(0, width / 2 - 154, height - 28, 58, 20, I18n.format("gui.family_tree.back"));
        centerButton = new GuiButton(1, width / 2 - 92, height - 28, 58, 20, I18n.format("gui.family_tree.center"));
        searchButton = new GuiButton(2, width / 2 + 54, 39, 50, 20, I18n.format("gui.family_tree.search"));
        moreAncestorsButton = new GuiButton(3, width / 2 - 154, 62, 150, 20, "");
        moreDescendantsButton = new GuiButton(4, width / 2 + 4, 62, 150, 20, "");
        exitButton = new GuiButton(5, width / 2 + 36, height - 28, 58, 20, I18n.format("gui.button.exit"));

        buttonList.add(backButton);
        buttonList.add(centerButton);
        buttonList.add(searchButton);
        buttonList.add(moreAncestorsButton);
        buttonList.add(moreDescendantsButton);
        buttonList.add(exitButton);

        backButton.enabled = !backStack.isEmpty();
        requestView(anchor);
    }

    private void requestView(UUID target) {
        currentRequestId = ++REQUEST_COUNTER[0];
        loading = true;
        pendingGenerationDirection = null;
        NetMCA.INSTANCE.sendToServer(new NetMCA.GetFamilyTree(target, ancestorDepth, descendantDepth, currentRequestId));
    }

    private void requestGeneration(FamilyTreeViewDirection direction) {
        currentRequestId = ++REQUEST_COUNTER[0];
        loading = true;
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
        backButton.enabled = !backStack.isEmpty();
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
            default:
                break;
        }
    }

    private void sendSearch() {
        if (searchField == null) {
            return;
        }
        String query = searchField.getText() == null ? "" : searchField.getText().trim();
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
        if (searchField != null && searchField.isFocused()) {
            if (keyCode == Keyboard.KEY_RETURN) {
                sendSearch();
                return;
            }
            if (keyCode == Keyboard.KEY_ESCAPE) {
                searchField.setFocused(false);
                return;
            }
            if (searchField.textboxKeyTyped(typedChar, keyCode)) {
                return;
            }
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (mouseButton == 0) {
            for (ResultBox box : resultBoxes) {
                if (mouseX >= box.x && mouseX <= box.x + box.width && mouseY >= box.y && mouseY < box.y + 12) {
                    focus(box.uuid);
                    return;
                }
            }
            for (CardBox box : cards) {
                if (mouseX >= box.x && mouseX <= box.x + CARD_WIDTH && mouseY >= box.y && mouseY < box.y + CARD_HEIGHT) {
                    if (!box.uuid.equals(anchor)) {
                        focus(box.uuid);
                    }
                    return;
                }
            }
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
        if (searchField != null) {
            searchField.mouseClicked(mouseX, mouseY, mouseButton);
        }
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
                // Connect through a recorded parent that is part of the view.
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

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        cards.clear();
        resultBoxes.clear();

        drawCenteredString(fontRenderer, I18n.format("gui.family_tree.title"), width / 2, 12, 0xFFFFFF);
        NBTTagCompound anchorTag = nodes.get(anchor);
        String anchorName = anchorTag != null ? nodeName(anchorTag) : player.getName();
        String title = I18n.format("gui.family_tree.formatted_title", anchorName);
        drawCenteredString(fontRenderer, title, width / 2, 25, 0xAAAAAA);

        if (searchField != null) {
            searchField.drawTextBox();
        }

        int treeTop = 62;
        if (moreAncestors || moreDescendants) {
            treeTop = 86;
        }
        if (moreAncestorsButton != null) {
            moreAncestorsButton.visible = moreAncestors;
            if (moreAncestors) {
                moreAncestorsButton.displayString = I18n.format("gui.family_tree.more_ancestors", anchorName);
            }
        }
        if (moreDescendantsButton != null) {
            moreDescendantsButton.visible = moreDescendants;
            if (moreDescendants) {
                moreDescendantsButton.displayString = I18n.format("gui.family_tree.more_descendants", anchorName);
            }
        }
        if (backButton != null) {
            backButton.enabled = !backStack.isEmpty();
        }

        if (loading) {
            drawCenteredString(fontRenderer, I18n.format("gui.family_tree.loading_family"), width / 2, height / 2, 0xAAAAAA);
        } else if (!found || nodes.isEmpty()) {
            drawCenteredString(fontRenderer, I18n.format("gui.family_tree.no_records"), width / 2, height / 2, 0xAAAAAA);
        } else {
            drawTree(treeTop, mouseX, mouseY);
            if (!unavailable.isEmpty()) {
                drawCenteredString(fontRenderer, I18n.format("gui.family_tree.expansion_incomplete"), width / 2, height - 40, 0xAA5555);
            }
        }

        drawSearchResults();

        super.drawScreen(mouseX, mouseY, partialTicks);
        drawTooltip(mouseX, mouseY);
    }

    private void drawTree(int treeTop, int mouseX, int mouseY) {
        Map<Integer, List<UUID>> rows = buildGenerations();
        List<Integer> keys = new ArrayList<>(rows.keySet());
        Collections.sort(keys, Collections.<Integer>reverseOrder());

        int availableWidth = Math.max(CARD_WIDTH, width - 20);
        int columns = Math.max(1, (availableWidth + CARD_GAP) / (CARD_WIDTH + CARD_GAP));
        int y = treeTop;
        int rowHeight = CARD_HEIGHT + ROW_GAP;
        for (Integer key : keys) {
            List<UUID> row = rows.get(key);
            if (row == null || row.isEmpty()) {
                continue;
            }
            // Draw generation label in the left margin when there is room.
            String generationLabel = generationLabel(key);
            if (y + rowHeight > height - 34) {
                break;
            }
            for (int start = 0; start < row.size(); start += columns) {
                if (y + rowHeight > height - 34) {
                    break;
                }
                List<UUID> page = row.subList(start, Math.min(row.size(), start + columns));
                int totalWidth = page.size() * CARD_WIDTH + (page.size() - 1) * CARD_GAP;
                int x = (width - totalWidth) / 2;
                for (UUID uuid : page) {
                    drawCard(uuid, x, y);
                    x += CARD_WIDTH + CARD_GAP;
                }
                y += rowHeight;
            }
            if (key == 0 && generationLabel != null) {
                // keep generation 0 emphasized through card styling
            }
        }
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

    private void drawCard(UUID uuid, int x, int y) {
        NBTTagCompound tag = nodes.get(uuid);
        if (tag == null) {
            return;
        }
        boolean isAnchor = uuid.equals(anchor);
        boolean isPlayer = tag.getBoolean("isPlayer");
        boolean deceased = tag.getBoolean("isDeceased");
        int border = isAnchor ? 0xFFFFAA00 : (isPlayer ? 0xFF55AAFF : 0xFF777777);
        int background = isAnchor ? 0xE0302810 : 0xD0181818;
        drawRect(x - 1, y - 1, x + CARD_WIDTH + 1, y + CARD_HEIGHT + 1, border);
        drawRect(x, y, x + CARD_WIDTH, y + CARD_HEIGHT, background);

        String name = nodeName(tag);
        if (deceased) {
            name = "\u2020 " + name;
        }
        int nameColor = deceased ? 0xAAAAAA : (isPlayer ? 0xFFFF55 : 0xFFFFFF);
        fontRenderer.drawString(fontRenderer.trimStringToWidth(name, CARD_WIDTH - 6), x + 4, y + 4, nameColor);

        String relation = localize(relationKey(uuid));
        if (tag.getBoolean("orphan")) {
            relation = relation + " \u2022 " + I18n.format("gui.family_tree.label.orphan");
        }
        fontRenderer.drawString(fontRenderer.trimStringToWidth(relation, CARD_WIDTH - 6), x + 4, y + 13, 0xAAAAAA);

        CardBox box = new CardBox();
        box.uuid = uuid;
        box.x = x;
        box.y = y;
        cards.add(box);
    }

    private void drawSearchResults() {
        if (searchResults.isEmpty() || searchField == null) {
            return;
        }
        int resultsTop = searchField.y + 20;
        int widthPerResult = Math.max(120, Math.min(220, width - 20));
        int x = (this.width - widthPerResult) / 2;
        drawRect(x - 2, resultsTop - 2, x + widthPerResult + 2, resultsTop + searchResults.size() * 12 + 2, 0xE0101010);
        for (int i = 0; i < searchResults.size(); i++) {
            NBTTagCompound tag = searchResults.get(i);
            if (!tag.hasUniqueId("uuid")) {
                continue;
            }
            UUID uuid = tag.getUniqueId("uuid");
            String name = nodeName(tag);
            if (tag.getBoolean("isDeceased")) {
                name = "\u2020 " + name;
            }
            String type = I18n.format(tag.getBoolean("isPlayer") ? "gui.family_tree.player" : "gui.family_tree.villager");
            int y = resultsTop + i * 12;
            int color = tag.getBoolean("isPlayer") ? 0xFFFF55 : 0xFFFFFF;
            fontRenderer.drawString(name + " - " + type, x + 2, y, color);

            ResultBox box = new ResultBox();
            box.uuid = uuid;
            box.x = x;
            box.y = y;
            box.width = widthPerResult;
            resultBoxes.add(box);
        }
    }

    private void drawTooltip(int mouseX, int mouseY) {
        for (CardBox box : cards) {
            if (mouseX >= box.x && mouseX <= box.x + CARD_WIDTH && mouseY >= box.y && mouseY < box.y + CARD_HEIGHT) {
                NBTTagCompound tag = nodes.get(box.uuid);
                if (tag == null) {
                    return;
                }
                List<String> lines = new ArrayList<>();
                String name = nodeName(tag);
                if (tag.getBoolean("isDeceased")) {
                    name = "\u2020 " + name;
                }
                lines.add(name);
                lines.add(I18n.format(relationKey(box.uuid)));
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
                if (tag.hasKey("gravePos")) {
                    BlockPos grave = BlockPos.fromLong(tag.getLong("gravePos"));
                    try {
                        lines.add(String.format(I18n.format("gui.family_tree.grave.tooltip"), "Grave", grave.getX(), grave.getY(), grave.getZ()));
                    } catch (RuntimeException e) {
                        lines.add("Grave: " + grave.getX() + " " + grave.getY() + " " + grave.getZ());
                    }
                }
                drawHoveringText(lines, mouseX, mouseY);
                return;
            }
        }
    }
}
