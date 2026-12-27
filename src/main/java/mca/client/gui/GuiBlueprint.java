package mca.client.gui;

import mca.client.gui.component.McaModernButton;
import mca.core.Localizer;
import mca.core.MCA;
import mca.core.forge.NetMCA;
import mca.village.Building;
import mca.village.BuildingType;
import mca.village.BuildingTypes;
import mca.village.Rank;
import mca.village.Room;
import mca.village.Village;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * 1.12.2 版蓝图交互界面：交互式村庄地图/地形、缩放拖动、方块与建筑提示、
 * 建筑边界/足迹覆盖层、目录/村民/规则页以及 BuildingPolymorph 入口。
 */
public class GuiBlueprint extends GuiScreen {
    private static final double MIN_SCALE = 0.25D;
    private static final double MAX_SCALE = 8.0D;
    private static final String[] SCALE_LABELS = {"gui.blueprint.scale.fit", "1:1", "1:2", "1:3", "1:4"};

    private static double savedMapScale = 1.0D;
    private static boolean savedFitScale = true;
    private static boolean savedPlayerCentered = false;
    private static boolean savedPlayerHead = true;
    private static boolean savedBuildingIcons = true;
    private static boolean savedTerrain = true;

    private final BlueprintMapRenderer mapRenderer = new BlueprintMapRenderer();
    private final BlueprintTerrainRenderer terrainRenderer = new BlueprintTerrainRenderer();
    private final Map<GuiButton, String> buttonTooltips = new IdentityHashMap<>();
    private final List<BuildingType> catalogTypes = new ArrayList<>();

    private Village village;
    private BlueprintMapGeometry geometry;
    private String rankName = "PEASANT";
    private int reputation;
    private String page = "waiting";
    private boolean requested;
    private boolean noVillage;
    private boolean pendingRebuild;
    private int waitingTicks;

    private Integer selectedFloorOrdinal;
    private boolean floorInitialized;
    private boolean mapCenterInitialized;
    private double mapCenterX;
    private double mapCenterZ;
    private double mapScale = savedMapScale;
    private boolean fitMapScale = savedFitScale;
    private boolean playerCentered = savedPlayerCentered;
    private boolean showPlayerHead = savedPlayerHead;
    private boolean showBuildingIcons = savedBuildingIcons;
    private boolean showTerrain = savedTerrain;
    private double currentFitScale = 1.0D;

    private BlueprintMapViewport viewport;
    private BlueprintMapRenderer.Hover hover = new BlueprintMapRenderer.Hover();
    private int mapLeft;
    private int mapTop;
    private int mapRight;
    private int mapBottom;
    private int mapHalf;

    private boolean dragging;
    private boolean dragMoved;
    private int dragStartX;
    private int dragStartY;
    private double dragCenterX;
    private double dragCenterZ;
    private double dragScale;

    private String selectedCatalogType;
    private int catalogPage;
    private int villagerPage;
    private int structurePage;
    private final List<mca.structure.McaStructure> blueprintStructures = new ArrayList<>();
    private GuiTextField renameField;
    private int lastMouseX;
    private int lastMouseY;
    private long openedAt = System.currentTimeMillis();
    private long pageChangedAt = System.currentTimeMillis();

    public GuiBlueprint() {
    }

    public void applySnapshot(NetMCA.BlueprintVillageResponse message) {
        this.requested = true;
        this.noVillage = !message.hasVillage();
        this.rankName = message.getRankName() == null ? "PEASANT" : message.getRankName();
        this.reputation = message.getReputation();
        if (!message.hasVillage() || message.getVillageData() == null) {
            this.village = null;
            this.geometry = null;
            this.page = "map";
            this.selectedFloorOrdinal = null;
            this.floorInitialized = false;
            this.rebuildButtons();
            return;
        }
        NBTTagCompound data = message.getVillageData();
        boolean first = this.village == null || this.village.getId() != data.getInteger("id");
        this.village = Village.fromNbt(data);
        this.geometry = BlueprintMapGeometry.build(village);
        if (first) {
            this.floorInitialized = false;
            this.mapCenterInitialized = false;
            if (this.page.equals("waiting")) {
                this.page = "map";
            }
        }
        if (!this.floorInitialized) {
            Integer playerFloor = findPlayerFloorOrdinal();
            this.selectedFloorOrdinal = playerFloor == null ? Integer.valueOf(geometry.minFloorOrdinal()) : playerFloor;
            if (geometry.floorOrdinals.size() <= 1) {
                this.selectedFloorOrdinal = geometry.maxFloorOrdinal();
            }
            this.floorInitialized = true;
        }
        if (selectedFloorOrdinal != null && !geometry.floorOrdinals.contains(selectedFloorOrdinal)) {
            selectedFloorOrdinal = geometry.minFloorOrdinal();
        }
        if (!mapCenterInitialized) {
            centerMapOn(geometry.minX + geometry.width() / 2.0D, geometry.minZ + geometry.depth() / 2.0D);
            mapCenterInitialized = true;
        }
        rebuildButtons();
    }

    @Override
    public void initGui() {
        openedAt = System.currentTimeMillis();
        buttonTooltips.clear();
        renameField = new GuiTextField(900, fontRenderer, width / 2 - 70, 86, 140, 18);
        if (village != null) {
            renameField.setText(village.getName() == null ? "" : village.getName());
        }
        rebuildButtons();
        if (!requested && village == null) {
            requested = true;
            NetMCA.INSTANCE.sendToServer(new NetMCA.BlueprintRequest());
        }
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        waitingTicks++;
        if (renameField != null && page.equals("advanced")) {
            renameField.updateCursorCounter();
        }
    }

    private void rebuildButtons() {
        buttonList.clear();
        buttonTooltips.clear();
        if (page.equals("waiting")) {
            addButton(new McaModernButton(0, width / 2 - 50, height / 2 + 24, 100, 20, I18n.format("gui.blueprint.close")), "gui.blueprint.close");
            return;
        }
        int tabWidth = 44;
        int tabGap = 3;
        int tabTotal = 5 * tabWidth + 4 * tabGap;
        int tabX = width / 2 - tabTotal / 2;
        addNavTab(tabX, 2, tabWidth, "map", "gui.blueprint.map");
        addNavTab(tabX + (tabWidth + tabGap), 2, tabWidth, "catalog", "gui.blueprint.catalog");
        addNavTab(tabX + (tabWidth + tabGap) * 2, 2, tabWidth, "villagers", "gui.blueprint.villagers");
        addNavTab(tabX + (tabWidth + tabGap) * 3, 2, tabWidth, "rules", "gui.blueprint.rules");
        addNavTab(tabX + (tabWidth + tabGap) * 4, 2, tabWidth, "structures", "gui.blueprint.structures");
        if (village == null || geometry == null) {
            if (page.equals("structures")) {
                addStructurePageButtons();
            } else {
                addButton(new McaModernButton(41, width / 2 - 55, height / 2 + 8, 110, 20, I18n.format("gui.blueprint.refresh")), "gui.blueprint.refresh");
                addButton(new McaModernButton(0, width / 2 - 50, height / 2 + 32, 100, 20, I18n.format("gui.blueprint.close")), "gui.blueprint.close");
            }
            return;
        }

        if (page.equals("map") || page.equals("advanced")) {
            computeMapLayout();
            int sideX = width / 2 + mapHalf + 10;
            int sideY = mapTop;
            if (page.equals("map")) {
                ClientTarget target = findClientTarget();
                boolean inBuilding = target.building != null;
                String actionKey = inBuilding ? "gui.blueprint.updateRoom" : "gui.blueprint.addStructure";
                String actionTip = inBuilding ? "gui.blueprint.updateRoom.tooltip" : "gui.blueprint.addStructure.tooltip";
                addButton(new McaModernButton(10, sideX, sideY, 110, 20, I18n.format(actionKey)), actionTip);
                if (target.roomIndex >= 0) {
                    addButton(new McaModernButton(11, sideX, sideY + 22, 110, 20, I18n.format("gui.blueprint.removeRoom")),
                            "gui.blueprint.removeRoom.tooltip");
                }
                Building polymorphTarget = hoverBuilding() != null ? hoverBuilding() : target.building;
                if (polymorphTarget != null) {
                    addButton(new McaModernButton(13, sideX, sideY + 44, 110, 20, I18n.format("gui.blueprint.changeType")),
                            "gui.blueprint.changeType.tooltip");
                }
                if (inBuilding) {
                    addButton(new McaModernButton(12, sideX, sideY + 66, 110, 20, I18n.format("gui.blueprint.removeBuilding")),
                            "gui.blueprint.removeBuilding");
                }
                int toggleY = sideY + 92;
                addButton(new McaModernButton(14, sideX, toggleY, 110, 18, I18n.format("gui.blueprint.advanced")),
                        "gui.blueprint.advanced");
                addButton(new McaModernButton(15, sideX, toggleY + 20, 110, 18, getScaleLabel()), "gui.blueprint.mapScale.tooltip");
                int half = 53;
                addButton(new McaModernButton(16, sideX, toggleY + 40, half, 18, I18n.format("gui.blueprint.terrain.short")),
                        "gui.blueprint.terrain.tooltip");
                addButton(new McaModernButton(17, sideX + half + 4, toggleY + 40, half, 18, I18n.format("gui.blueprint.buildingIcons.short")),
                        "gui.blueprint.buildingIcons");
                addButton(new McaModernButton(18, sideX, toggleY + 60, half, 18, I18n.format("gui.blueprint.playerCentered.short")),
                        "gui.blueprint.playerCentered.tooltip");
                addButton(new McaModernButton(19, sideX + half + 4, toggleY + 60, half, 18, I18n.format("gui.blueprint.playerHead.short")),
                        "gui.blueprint.playerHead.tooltip");
            } else {
                addButton(new McaModernButton(40, sideX, sideY, 110, 20,
                        I18n.format("gui.blueprint.autoScan") + ": " + (village.isAutoScan() ? "ON" : "OFF")),
                        "gui.blueprint.autoScan.tooltip");
                addButton(new McaModernButton(41, sideX, sideY + 22, 110, 20, I18n.format("gui.blueprint.refresh")),
                        "gui.blueprint.refresh");
                addButton(new McaModernButton(42, sideX, sideY + 44, 110, 20, I18n.format("gui.blueprint.restrictAccess")),
                        "gui.blueprint.restrictAccess.tooltip");
                addButton(new McaModernButton(43, sideX, sideY + 86, 110, 20, I18n.format("gui.blueprint.rename")),
                        "gui.blueprint.renameVillage");
                addButton(new McaModernButton(44, sideX, sideY + 108, 110, 20, I18n.format("gui.blueprint.map")),
                        "gui.blueprint.map");
            }
            int floorY = mapBottom + 4;
            if (page.equals("map")) {
                addButton(new McaModernButton(30, width / 2 - 72, floorY, 20, 18, "<"), "gui.blueprint.floor.tooltip");
                addButton(new McaModernButton(31, width / 2 - 50, floorY, 100, 18, ""), "gui.blueprint.floor.tooltip");
                addButton(new McaModernButton(32, width / 2 + 52, floorY, 20, 18, ">"), "gui.blueprint.floor.tooltip");
            }
        } else if (page.equals("catalog")) {
            initCatalogTypes();
            int columns = 12;
            int size = 20;
            int gap = 2;
            int totalWidth = columns * (size + gap) - gap;
            int startX = width / 2 - totalWidth / 2;
            int startY = 38;
            int pageSize = columns * 2;
            int start = catalogPage * pageSize;
            int end = Math.min(catalogTypes.size(), start + pageSize);
            for (int i = start; i < end; i++) {
                BuildingType type = catalogTypes.get(i);
                int local = i - start;
                int col = local % columns;
                int row = local / columns;
                CatalogButton button = new CatalogButton(2000 + i, startX + col * (size + gap), startY + row * (size + gap), size, type);
                button.displayString = "";
                addButton(button, "buildingType." + type.getName());
            }
            addButton(new McaModernButton(1, width / 2 - 76, height - 30, 20, 20, "<"), "gui.blueprint.catalog");
            addButton(new McaModernButton(2, width / 2 + 56, height - 30, 20, 20, ">"), "gui.blueprint.catalog");
            addButton(new McaModernButton(0, width / 2 - 26, height - 30, 52, 20, I18n.format("gui.blueprint.close")), "gui.blueprint.close");
        } else if (page.equals("villagers")) {
            int pageSize = 10;
            int total = village.getResidents().size();
            int pages = Math.max(1, (total + pageSize - 1) / pageSize);
            villagerPage = Math.max(0, Math.min(villagerPage, pages - 1));
            addButton(new McaModernButton(1, width / 2 - 76, height - 30, 20, 20, "<"), "gui.blueprint.villagers");
            addButton(new McaModernButton(2, width / 2 + 56, height - 30, 20, 20, ">"), "gui.blueprint.villagers");
            addButton(new McaModernButton(0, width / 2 - 26, height - 30, 52, 20, I18n.format("gui.blueprint.close")), "gui.blueprint.close");
        } else if (page.equals("rules")) {
            addButton(new McaModernButton(50, width / 2 - 76, height / 2 - 10, 20, 20, "<"), "gui.blueprint.tooltip.taxes");
            addButton(new McaModernButton(52, width / 2 + 56, height / 2 - 10, 20, 20, ">"), "gui.blueprint.tooltip.taxes");
            addButton(new McaModernButton(0, width / 2 - 26, height - 30, 52, 20, I18n.format("gui.blueprint.close")), "gui.blueprint.close");
        } else if (page.equals("structures")) {
            addStructurePageButtons();
        }
    }

    private void addStructurePageButtons() {
        initBlueprintStructures();
        int pageSize = 9;
        int pages = Math.max(1, (blueprintStructures.size() + pageSize - 1) / pageSize);
        structurePage = Math.max(0, Math.min(structurePage, pages - 1));
        int start = structurePage * pageSize;
        int end = Math.min(blueprintStructures.size(), start + pageSize);
        int startY = 38;
        for (int i = start; i < end; i++) {
            mca.structure.McaStructure structure = blueprintStructures.get(i);
            String label = structure.getId() + " (" + structure.getWidth() + "x" + structure.getHeight()
                    + "x" + structure.getLength() + ")";
            addButton(new McaModernButton(3000 + i, width / 2 - 110, startY + (i - start) * 22, 220, 20, label),
                    "gui.blueprint.selectStructure");
        }
        addButton(new McaModernButton(310, width / 2 - 70, height - 30, 140, 20, I18n.format("gui.blueprint.scanStructures")),
                "gui.blueprint.scanStructures.tooltip");
        addButton(new McaModernButton(1, width / 2 - 176, height - 30, 20, 20, "<"), "gui.blueprint.structures");
        addButton(new McaModernButton(2, width / 2 + 156, height - 30, 20, 20, ">"), "gui.blueprint.structures");
    }

    private void initBlueprintStructures() {
        if (blueprintStructures.isEmpty()) {
            blueprintStructures.addAll(mca.structure.McaStructureRegistry.all());
            Collections.sort(blueprintStructures, new Comparator<mca.structure.McaStructure>() {
                @Override
                public int compare(mca.structure.McaStructure a, mca.structure.McaStructure b) {
                    return a.getId().compareTo(b.getId());
                }
            });
            if (blueprintStructures.isEmpty()) {
                mca.structure.McaStructureRegistry.load();
                blueprintStructures.addAll(mca.structure.McaStructureRegistry.all());
                Collections.sort(blueprintStructures, new Comparator<mca.structure.McaStructure>() {
                    @Override
                    public int compare(mca.structure.McaStructure a, mca.structure.McaStructure b) {
                        return a.getId().compareTo(b.getId());
                    }
                });
            }
        }
    }

    private void addNavTab(int x, int y, int w, String targetPage, String labelKey) {
        int id = targetPage.equals("map") ? 100 : targetPage.equals("catalog") ? 101
                : targetPage.equals("villagers") ? 102 : targetPage.equals("rules") ? 103 : 104;
        GuiButton button = new McaModernButton(id, x, y, w, 20, I18n.format(labelKey));
        addButton(button, labelKey);
    }

    private void addButton(GuiButton button, String tooltipKey) {
        if (button instanceof McaModernButton) {
            McaModernButton modern = (McaModernButton) button;
            modern.accent(button.id >= 100 && button.id <= 104 ? McaUi.ACCENT_BLUE : McaUi.ACCENT);
            modern.compact(button.width < 52);
            if (button.id >= 100 && button.id <= 104) {
                int activeId = page.equals("map") || page.equals("advanced") ? 100
                        : page.equals("catalog") ? 101 : page.equals("villagers") ? 102
                        : page.equals("rules") ? 103 : 104;
                modern.selected(button.id == activeId);
            } else if (button.id == 10 || button.id == 40 || button.id == 41) {
                modern.accent(McaUi.ACCENT_GREEN);
            } else if (button.id == 12 || button.id == 11 || button.id == 0 || button.id == 50) {
                modern.accent(button.id == 0 || button.id == 12 || button.id == 11 ? McaUi.ACCENT_RED : McaUi.ACCENT_BLUE);
            }
        }
        buttonList.add(button);
        if (tooltipKey != null) {
            buttonTooltips.put(button, tooltipKey);
        }
    }

    private void initCatalogTypes() {
        if (catalogTypes.isEmpty()) {
            for (BuildingType type : BuildingTypes.getTypes()) {
                if (type.isVisible() && !"blocked".equals(type.getName())) {
                    catalogTypes.add(type);
                }
            }
            Collections.sort(catalogTypes, new Comparator<BuildingType>() {
                @Override
                public int compare(BuildingType a, BuildingType b) {
                    return a.getPriority() != b.getPriority()
                            ? b.getPriority() - a.getPriority() : a.getName().compareTo(b.getName());
                }
            });
        }
    }

    private void computeMapLayout() {
        int availableWidth = Math.max(120, width - 240);
        int availableHeight = Math.max(80, height - 120);
        mapHalf = Math.max(36, Math.min(80, Math.min(availableWidth / 2, availableHeight / 2)));
        mapLeft = width / 2 - mapHalf;
        mapRight = width / 2 + mapHalf;
        mapTop = 24;
        mapBottom = mapTop + mapHalf * 2;
    }

    private double getFitScale() {
        if (geometry == null) {
            return 1.0D;
        }
        int size = mapHalf * 2;
        double span = Math.max(16.0D, geometry.span());
        return MathHelper.clamp((double) size / span, MIN_SCALE, MAX_SCALE);
    }

    private double getEffectiveScale() {
        return fitMapScale ? currentFitScale : mapScale;
    }

    private String getScaleLabel() {
        if (fitMapScale) {
            return I18n.format("gui.blueprint.scale.fit");
        }
        if (Math.abs(mapScale - 1.0D) < 0.15D) {
            return "1:1";
        }
        if (Math.abs(mapScale - 2.0D) < 0.25D) {
            return "1:2";
        }
        if (Math.abs(mapScale - 3.0D) < 0.35D) {
            return "1:3";
        }
        if (Math.abs(mapScale - 4.0D) < 0.5D) {
            return "1:4";
        }
        return String.format("%.2f", mapScale);
    }

    private void centerMapOn(double worldX, double worldZ) {
        mapCenterX = worldX;
        mapCenterZ = worldZ;
    }

    private Building hoverBuilding() {
        if (hover == null) {
            return null;
        }
        if (hover.footprint != null) {
            return hover.footprint.building;
        }
        if (hover.structure != null) {
            return hover.structure.building;
        }
        if (hover.icon != null) {
            return hover.icon.building;
        }
        return null;
    }

    private final class ClientTarget {
        Building building;
        int roomIndex = -1;
        Room room;
    }

    private ClientTarget findClientTarget() {
        ClientTarget target = new ClientTarget();
        if (village == null || mc.player == null) {
            return target;
        }
        BlockPos pos = mc.player.getPosition();
        for (Building building : village.getBuildings().values()) {
            if (!building.contains(pos)) {
                continue;
            }
            target.building = building;
            List<Room> rooms = building.getRooms();
            for (int i = 0; i < rooms.size(); i++) {
                Room room = rooms.get(i);
                if (room.contains(pos)) {
                    target.room = room;
                    target.roomIndex = i;
                    break;
                }
            }
            break;
        }
        return target;
    }

    private Integer findPlayerFloorOrdinal() {
        if (geometry == null || mc.player == null) {
            return null;
        }
        BlockPos pos = mc.player.getPosition();
        for (BlueprintMapGeometry.Structure structure : geometry.structures) {
            if (structure.building.contains(pos)) {
                for (BlueprintMapGeometry.Footprint footprint : geometry.footprints) {
                    if (footprint.building == structure.building && footprint.room != null && footprint.room.contains(pos)) {
                        return footprint.floorOrdinal;
                    }
                }
                return structure.minFloorOrdinal;
            }
        }
        return null;
    }

    @Override
    protected void actionPerformed(GuiButton button) throws IOException {
        if (button.id == 0) {
            mc.displayGuiScreen(null);
            return;
        }
        if (button.id == 1) {
            if (page.equals("catalog")) {
                catalogPage = Math.max(0, catalogPage - 1);
            } else if (page.equals("villagers")) {
                villagerPage = Math.max(0, villagerPage - 1);
            } else if (page.equals("structures")) {
                structurePage = Math.max(0, structurePage - 1);
            }
            pendingRebuild = true;
            return;
        }
        if (button.id == 2) {
            if (page.equals("catalog")) {
                catalogPage++;
                initCatalogTypes();
                int pages = Math.max(1, (catalogTypes.size() + 23) / 24);
                if (catalogPage >= pages) {
                    catalogPage = pages - 1;
                }
            } else if (page.equals("villagers")) {
                villagerPage++;
                int pages = Math.max(1, (village.getResidents().size() + 9) / 10);
                if (villagerPage >= pages) {
                    villagerPage = pages - 1;
                }
            } else if (page.equals("structures")) {
                structurePage++;
                initBlueprintStructures();
                int pages = Math.max(1, (blueprintStructures.size() + 8) / 9);
                if (structurePage >= pages) {
                    structurePage = pages - 1;
                }
            }
            pendingRebuild = true;
            return;
        }
        if (button.id == 310) {
            NetMCA.INSTANCE.sendToServer(new NetMCA.BlueprintScan());
            return;
        }
        if (button.id >= 3000) {
            int index = button.id - 3000;
            if (index >= 0 && index < blueprintStructures.size()) {
                NetMCA.INSTANCE.sendToServer(new NetMCA.BlueprintSelect(blueprintStructures.get(index).getId()));
            }
            return;
        }
        if (button.id >= 100 && button.id <= 104) {
            page = button.id == 100 ? "map" : button.id == 101 ? "catalog"
                    : button.id == 102 ? "villagers" : button.id == 103 ? "rules" : "structures";
            pendingRebuild = true;
            return;
        }
        if (button.id >= 2000) {
            int index = button.id - 2000;
            if (index >= 0 && index < catalogTypes.size()) {
                selectedCatalogType = catalogTypes.get(index).getName();
            }
            return;
        }
        if (button.id == 41) {
            if (village == null) {
                NetMCA.INSTANCE.sendToServer(new NetMCA.BlueprintRequest());
            } else {
                terrainRenderer.invalidate();
                NetMCA.INSTANCE.sendToServer(new NetMCA.BlueprintAction("FULL_SCAN", -1, "", mc.player.getPosition()));
            }
            return;
        }
        if (village == null) {
            return;
        }
        ClientTarget target = findClientTarget();
        if (button.id == 10) {
            NetMCA.INSTANCE.sendToServer(new NetMCA.BlueprintAction("SCAN_ROOM",
                    target.building == null ? -1 : target.building.getId(),
                    "", mc.player.getPosition()));
        } else if (button.id == 11) {
            if (target.building != null && target.roomIndex >= 0) {
                NetMCA.INSTANCE.sendToServer(new NetMCA.BlueprintAction("REMOVE_ROOM",
                        target.building.getId(), String.valueOf(target.roomIndex), mc.player.getPosition()));
            }
        } else if (button.id == 12) {
            if (target.building != null) {
                NetMCA.INSTANCE.sendToServer(new NetMCA.BlueprintAction("REMOVE",
                        target.building.getId(), "", mc.player.getPosition()));
            }
        } else if (button.id == 13) {
            Building polymorphTarget = hoverBuilding() != null ? hoverBuilding() : target.building;
            if (polymorphTarget != null) {
                NetMCA.INSTANCE.sendToServer(new NetMCA.BlueprintAction("POLYMORPH_QUERY",
                        polymorphTarget.getId(), "", mc.player.getPosition()));
            }
        } else if (button.id == 14) {
            page = "advanced";
            pendingRebuild = true;
        } else if (button.id == 15) {
            cycleMapScale(1);
        } else if (button.id == 16) {
            showTerrain = !showTerrain;
            savedTerrain = showTerrain;
        } else if (button.id == 17) {
            showBuildingIcons = !showBuildingIcons;
            savedBuildingIcons = showBuildingIcons;
        } else if (button.id == 18) {
            playerCentered = !playerCentered;
            savedPlayerCentered = playerCentered;
            if (playerCentered && mc.player != null) {
                centerMapOn(mc.player.posX, mc.player.posZ);
            }
        } else if (button.id == 19) {
            showPlayerHead = !showPlayerHead;
            savedPlayerHead = showPlayerHead;
        } else if (button.id == 30) {
            changeFloor(-1);
        } else if (button.id == 31) {
            if (selectedFloorOrdinal == null) {
                selectedFloorOrdinal = geometry.minFloorOrdinal();
            } else if (selectedFloorOrdinal < geometry.maxFloorOrdinal()) {
                selectedFloorOrdinal++;
            } else {
                selectedFloorOrdinal = null;
            }
        } else if (button.id == 32) {
            changeFloor(1);
        } else if (button.id == 40) {
            NetMCA.INSTANCE.sendToServer(new NetMCA.BlueprintAction("AUTO_SCAN", -1, "", mc.player.getPosition()));
        } else if (button.id == 42) {
            Building polymorphTarget = hoverBuilding() != null ? hoverBuilding() : target.building;
            if (polymorphTarget != null) {
                NetMCA.INSTANCE.sendToServer(new NetMCA.BlueprintAction("BLOCK",
                        polymorphTarget.getId(), "", mc.player.getPosition()));
            }
        } else if (button.id == 43) {
            if (renameField != null) {
                String name = renameField.getText().trim();
                if (!name.isEmpty()) {
                    NetMCA.INSTANCE.sendToServer(new NetMCA.BlueprintAction("RENAME", -1, name, mc.player.getPosition()));
                }
            }
        } else if (button.id == 44) {
            page = "map";
            pendingRebuild = true;
        } else if (button.id == 50) {
            if (Rank.fromName(rankName).isAtLeast(Rank.MERCHANT)) {
                float taxes = Math.max(0.0F, village.getTaxes() - 0.05F);
                village.setTaxes(taxes);
                NetMCA.INSTANCE.sendToServer(new NetMCA.BlueprintAction("TAXES", -1, String.valueOf(taxes), mc.player.getPosition()));
            }
        } else if (button.id == 52) {
            if (Rank.fromName(rankName).isAtLeast(Rank.MERCHANT)) {
                float taxes = Math.min(1.0F, village.getTaxes() + 0.05F);
                village.setTaxes(taxes);
                NetMCA.INSTANCE.sendToServer(new NetMCA.BlueprintAction("TAXES", -1, String.valueOf(taxes), mc.player.getPosition()));
            }
        }
    }

    private void changeFloor(int delta) {
        if (geometry == null || geometry.floorOrdinals.isEmpty()) {
            return;
        }
        if (selectedFloorOrdinal == null) {
            selectedFloorOrdinal = delta > 0 ? geometry.minFloorOrdinal() : geometry.maxFloorOrdinal();
            return;
        }
        int index = geometry.floorOrdinals.indexOf(selectedFloorOrdinal);
        if (index < 0) {
            index = 0;
        }
        index = Math.max(0, Math.min(geometry.floorOrdinals.size() - 1, index + delta));
        selectedFloorOrdinal = geometry.floorOrdinals.get(index);
    }

    private void cycleMapScale(int direction) {
        double current = getEffectiveScale();
        if (fitMapScale) {
            if (direction > 0) {
                fitMapScale = false;
                mapScale = 1.0D;
            } else {
                fitMapScale = false;
                mapScale = 4.0D;
            }
        } else if (Math.abs(mapScale - 1.0D) < 0.15D) {
            if (direction > 0) {
                mapScale = 2.0D;
            } else {
                fitMapScale = true;
            }
        } else if (Math.abs(mapScale - 2.0D) < 0.25D) {
            mapScale = direction > 0 ? 3.0D : 1.0D;
        } else if (Math.abs(mapScale - 3.0D) < 0.35D) {
            mapScale = direction > 0 ? 4.0D : 2.0D;
        } else {
            if (direction > 0) {
                fitMapScale = true;
            } else {
                mapScale = 3.0D;
            }
        }
        if (fitMapScale) {
            double fit = getFitScale();
            mapScale = fit;
        }
        savedMapScale = mapScale;
        savedFitScale = fitMapScale;
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (renameField != null && page.equals("advanced")) {
            renameField.mouseClicked(mouseX, mouseY, mouseButton);
        }
        boolean insideMap = (page.equals("map") || page.equals("advanced"))
                && mouseX >= mapLeft && mouseX <= mapRight && mouseY >= mapTop && mouseY <= mapBottom;
        if (insideMap && mouseButton == 0) {
            dragging = true;
            dragMoved = false;
            dragStartX = mouseX;
            dragStartY = mouseY;
            dragScale = getEffectiveScale();
            if (fitMapScale) {
                mapScale = currentFitScale;
                fitMapScale = false;
            }
            dragCenterX = mapCenterX;
            dragCenterZ = mapCenterZ;
            return;
        }
        if (insideMap && mouseButton == 1) {
            if (page.equals("map") && hoverBuilding() != null) {
                NetMCA.INSTANCE.sendToServer(new NetMCA.BlueprintAction("POLYMORPH_QUERY",
                        hoverBuilding().getId(), "", mc.player.getPosition()));
            }
            return;
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
        if (pendingRebuild) {
            pendingRebuild = false;
            rebuildButtons();
        }
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        if (dragging && (page.equals("map") || page.equals("advanced"))) {
            int dx = mouseX - dragStartX;
            int dy = mouseY - dragStartY;
            if (Math.abs(dx) > 2 || Math.abs(dy) > 2) {
                dragMoved = true;
            }
            if (dragMoved) {
                double scale = Math.max(MIN_SCALE, dragScale > 0 ? dragScale : getEffectiveScale());
                mapCenterX = dragCenterX - dx / scale;
                mapCenterZ = dragCenterZ - dy / scale;
                playerCentered = false;
                savedPlayerCentered = false;
            }
        }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        dragging = false;
        super.mouseReleased(mouseX, mouseY, state);
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int dwheel = Mouse.getEventDWheel();
        if (dwheel != 0 && (page.equals("map") || page.equals("advanced")) && geometry != null) {
            int mouseX = Mouse.getEventX() * width / Math.max(1, mc.displayWidth);
            int mouseY = height - Mouse.getEventY() * height / Math.max(1, mc.displayHeight) - 1;
            if (mouseX >= mapLeft && mouseX <= mapRight && mouseY >= mapTop && mouseY <= mapBottom) {
                zoomAt(mouseX, mouseY, dwheel > 0 ? 1.15D : 1.0D / 1.15D);
            }
        }
    }

    public void zoomAt(double mouseX, double mouseY, double factor) {
        double oldScale = getEffectiveScale();
        double newScale = MathHelper.clamp(oldScale * factor, MIN_SCALE, MAX_SCALE);
        if (Math.abs(newScale - oldScale) < 0.001D) {
            return;
        }
        double centerX = (mapLeft + mapRight) / 2.0D;
        double centerY = (mapTop + mapBottom) / 2.0D;
        double worldX = mapCenterX + (mouseX - centerX) / oldScale;
        double worldZ = mapCenterZ + (mouseY - centerY) / oldScale;
        fitMapScale = false;
        mapScale = newScale;
        mapCenterX = worldX - (mouseX - centerX) / newScale;
        mapCenterZ = worldZ - (mouseY - centerY) / newScale;
        savedMapScale = mapScale;
        savedFitScale = false;
        playerCentered = false;
        savedPlayerCentered = false;
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (renameField != null && page.equals("advanced") && renameField.textboxKeyTyped(typedChar, keyCode)) {
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        lastMouseX = mouseX;
        lastMouseY = mouseY;
        if (pendingRebuild) {
            pendingRebuild = false;
            rebuildButtons();
            pageChangedAt = System.currentTimeMillis();
        }
        drawBlueprintBackground();
        if (village == null || geometry == null) {
            if (page.equals("structures")) {
                drawStructuresPage(mouseX, mouseY, partialTicks);
                return;
            }
            String message = noVillage ? I18n.format("gui.blueprint.noVillage") : I18n.format("gui.blueprint.waiting");
            drawCenteredString(fontRenderer, message, width / 2, height / 2 - 20, 0xCCCCCC);
            super.drawScreen(mouseX, mouseY, partialTicks);
            drawButtonTooltips(mouseX, mouseY);
            return;
        }
        if (page.equals("map") || page.equals("advanced")) {
            drawMapPage(mouseX, mouseY, partialTicks);
        } else if (page.equals("catalog")) {
            drawCatalogPage(mouseX, mouseY, partialTicks);
        } else if (page.equals("villagers")) {
            drawVillagersPage(mouseX, mouseY, partialTicks);
        } else if (page.equals("rules")) {
            drawRulesPage(mouseX, mouseY, partialTicks);
        } else if (page.equals("structures")) {
            drawStructuresPage(mouseX, mouseY, partialTicks);
        }
    }

    private void drawBlueprintBackground() {
        long now = System.currentTimeMillis();
        float appear = McaUi.easeOutCubic(Math.min(1.0F, (now - openedAt) / 280.0F));
        McaUi.gradientRect(0, 0, width, height, McaUi.alpha(0xFF141C25, appear), McaUi.alpha(0xFF070B11, appear));
        for (int i = 0; i < 24; i++) {
            float seed = i * 26.7F;
            int x = (int) ((Math.sin(seed) * 0.5F + 0.5F) * width);
            int base = (int) ((Math.cos(seed * 1.4F) * 0.5F + 0.5F) * height);
            int y = (base + (int) ((now / 90L + i * 13L) % (height + 10))) % Math.max(1, height);
            McaUi.roundedRect(x, y, x + 1, y + 1, 0,
                    McaUi.alpha(0xFF9FD8FF, 0.15F * appear + 0.15F * (float) Math.sin(now / 600.0F + i)));
        }
        McaUi.drawVignette(this, 0x88101820);
    }

    private void drawStructuresPage(int mouseX, int mouseY, float partialTicks) {
        initBlueprintStructures();
        McaUi.header(8, 24, width - 8, 22, McaUi.ACCENT_BLUE);
        drawCenteredString(fontRenderer, I18n.format("gui.blueprint.structures"), width / 2, 31, 0xFFFFF4D6);
        if (blueprintStructures.isEmpty()) {
            drawCenteredString(fontRenderer, I18n.format("gui.blueprint.empty"), width / 2, height / 2, 0xFF8FA8BD);
        }
        int pages = Math.max(1, (blueprintStructures.size() + 8) / 9);
        structurePage = Math.max(0, Math.min(structurePage, pages - 1));
        super.drawScreen(mouseX, mouseY, partialTicks);
        if (pages > 1) {
            drawCenteredString(fontRenderer, (structurePage + 1) + " / " + pages, width / 2, height - 44, 0xCCCCCC);
        }
        drawButtonTooltips(mouseX, mouseY);
    }

    private void drawMapPage(int mouseX, int mouseY, float partialTicks) {
        computeMapLayout();
        currentFitScale = getFitScale();
        if (fitMapScale) {
            mapScale = currentFitScale;
        }
        if (playerCentered && mc.player != null) {
            centerMapOn(mc.player.posX, mc.player.posZ);
        }
        int size = mapHalf * 2;
        double centerX = mapLeft + mapHalf;
        double centerY = mapTop + mapHalf;
        double effectiveScale = getEffectiveScale();
        viewport = new BlueprintMapViewport(effectiveScale, centerX, centerY, mapCenterX, mapCenterZ, size);
        int floorOrdinal = selectedFloorOrdinal == null ? BlueprintMapGeometry.ALL_FLOORS : selectedFloorOrdinal;
        terrainRenderer.tickCache(mc.world);
        McaUi.roundedRect(mapLeft - 1, mapTop + 3, mapRight + 3, mapBottom + 5, 5, 0x66000000);
        hover = mapRenderer.render(mc, mc.world, viewport, geometry, floorOrdinal, showTerrain,
                showBuildingIcons, showPlayerHead, mc.player, terrainRenderer, mouseX, mouseY);
        // 地图现代边框
        int borderColor = McaUi.PANEL_BORDER_LIGHT;
        McaUi.roundedRect(mapLeft - 2, mapTop - 2, mapRight + 2, mapTop, 1, borderColor);
        McaUi.roundedRect(mapLeft - 2, mapBottom, mapRight + 2, mapBottom + 2, 1, borderColor);
        McaUi.roundedRect(mapLeft - 2, mapTop - 2, mapLeft, mapBottom + 2, 1, borderColor);
        McaUi.roundedRect(mapRight, mapTop - 2, mapRight + 2, mapBottom + 2, 1, borderColor);

        // 侧边操作面板底板
        int sideX = width / 2 + mapHalf + 10;
        int sideBottom = mapTop;
        for (GuiButton button : buttonList) {
            if (button.x >= sideX - 2 && button.y >= mapTop - 2) {
                sideBottom = Math.max(sideBottom, button.y + button.height);
            }
        }
        if (sideBottom > mapTop) {
            McaUi.card(sideX - 4, mapTop - 4, Math.min(width - 4, sideX + 114), Math.min(height - 4, sideBottom + 4), false, false, McaUi.ACCENT_BLUE);
        }

        // 统计信息叠加在地图左上角
        drawMapStats(mapLeft + 4, mapTop + 4);

        // 侧边按钮标签更新
        for (GuiButton button : buttonList) {
            if (button.id == 31) {
                button.displayString = getFloorLabel(geometry.floorOrdinals.size() <= 1 && selectedFloorOrdinal == null);
            } else if (button.id == 16) {
                button.displayString = I18n.format("gui.blueprint.terrain.short") + ": " + (showTerrain ? "ON" : "OFF");
            } else if (button.id == 17) {
                button.displayString = I18n.format("gui.blueprint.buildingIcons.short") + ": " + (showBuildingIcons ? "ON" : "OFF");
            } else if (button.id == 18) {
                button.displayString = I18n.format("gui.blueprint.playerCentered.short") + ": " + (playerCentered ? "ON" : "OFF");
            } else if (button.id == 19) {
                button.displayString = I18n.format("gui.blueprint.playerHead.short") + ": " + (showPlayerHead ? "ON" : "OFF");
            } else if (button.id == 15) {
                button.displayString = getScaleLabel();
            }
            if (button instanceof McaModernButton) {
                McaModernButton modern = (McaModernButton) button;
                if (button.id >= 16 && button.id <= 19) {
                    boolean on = button.id == 16 ? showTerrain : button.id == 17 ? showBuildingIcons
                            : button.id == 18 ? playerCentered : showPlayerHead;
                    modern.selected(on);
                    modern.accent(on ? McaUi.ACCENT_GREEN : McaUi.PANEL_BORDER_LIGHT);
                } else if (button.id == 40) {
                    modern.accent(village.isAutoScan() ? McaUi.ACCENT_GREEN : McaUi.PANEL_BORDER_LIGHT);
                }
            }
        }

        if (page.equals("advanced")) {
            int sideY = mapTop;
            if (renameField != null) {
                renameField.x = sideX;
                renameField.y = sideY + 66;
                renameField.width = 110;
                renameField.drawTextBox();
            }
            drawCenteredString(fontRenderer, I18n.format("gui.blueprint.autoScanDisabled"), width / 2, mapBottom + 24, 0xFF8FA8BD);
        }

        super.drawScreen(mouseX, mouseY, partialTicks);

        if (page.equals("map") && mouseX >= mapLeft && mouseX <= mapRight && mouseY >= mapTop && mouseY <= mapBottom) {
            List<String> lines = buildMapTooltip(mouseX, mouseY);
            if (!lines.isEmpty()) {
                McaUi.tooltip(this, fontRenderer, lines, mouseX, mouseY);
            }
        }
        drawButtonTooltips(mouseX, mouseY);
    }

    private String getFloorLabel(boolean singleFloor) {
        if (selectedFloorOrdinal == null) {
            return I18n.format("gui.blueprint.floor.all");
        }
        if (geometry != null && selectedFloorOrdinal == geometry.minFloorOrdinal()) {
            return I18n.format("gui.blueprint.floor.ground");
        }
        return I18n.format("gui.blueprint.floor.upper", String.valueOf(selectedFloorOrdinal));
    }

    private void drawMapStats(int x, int y) {
        List<String> lines = new ArrayList<>();
        lines.add("\u00A7l" + (village.getName() == null ? "" : village.getName()));
        lines.add(I18n.format("gui.blueprint.currentRank", I18n.format("gui.village.rank." + rankName.toLowerCase())));
        lines.add(I18n.format("gui.blueprint.reputation", String.valueOf(reputation)));
        lines.add(I18n.format("gui.blueprint.buildings", String.valueOf(village.getBuildings().size())));
        lines.add(I18n.format("gui.blueprint.population", String.valueOf(village.getPopulation()),
                String.valueOf(village.getMaxPopulation())));
        int maxWidth = 0;
        for (String line : lines) {
            maxWidth = Math.max(maxWidth, fontRenderer.getStringWidth(line));
        }
        McaUi.roundedRect(x - 4, y - 3, x + maxWidth + 5, y + lines.size() * 10 + 3, 4, 0xAA4A5A68);
        McaUi.roundedRect(x - 3, y - 2, x + maxWidth + 4, y + lines.size() * 10 + 2, 3, 0xD9141B22);
        int lineY = y;
        for (int i = 0; i < lines.size(); i++) {
            fontRenderer.drawStringWithShadow(lines.get(i), x, lineY, i == 0 ? 0xFFFFE9A8 : 0xFFD5E0EA);
            lineY += 10;
        }
    }

    private List<String> buildMapTooltip(int mouseX, int mouseY) {
        List<String> lines = new ArrayList<>();
        if (hover == null) {
            return lines;
        }
        if (hover.cell != null && mc.world != null) {
            int x = hover.cell.getX();
            int z = hover.cell.getZ();
            BlockPos probe = new BlockPos(x, 64, z);
            if (mc.world.isBlockLoaded(probe)) {
                BlockPos top = mc.world.getTopSolidOrLiquidBlock(new BlockPos(x, 0, z));
                IBlockState state = mc.world.getBlockState(top);
                String blockName = state.getBlock().getLocalizedName();
                lines.add(I18n.format("gui.blueprint.blockTooltip", x + ", " + top.getY() + ", " + z, blockName));
            }
        }
        Building building = hoverBuilding();
        if (building != null) {
            BuildingType type = building.getTypeDefinition();
            String typeKey = type == null ? "buildingType.building" : "buildingType." + type.getName();
            lines.add("\u00A7l" + I18n.format(typeKey));
            int widthX = building.getMax().getX() - building.getMin().getX() + 1;
            int heightY = building.getMax().getY() - building.getMin().getY() + 1;
            int depthZ = building.getMax().getZ() - building.getMin().getZ() + 1;
            lines.add(I18n.format("gui.blueprint.dimensions", widthX, heightY, depthZ));
            lines.add(I18n.format("gui.blueprint.roomCount", building.getRooms().size()));
            lines.add(I18n.format("gui.blueprint.beds", building.getBeds()));
            List<String> residents = new ArrayList<>();
            for (Map.Entry<java.util.UUID, String> entry : village.getResidents().entrySet()) {
                BlockPos home = village.getResidentHome(entry.getKey());
                if (home != null && building.contains(home)) {
                    residents.add(entry.getValue());
                }
            }
            if (!residents.isEmpty()) {
                lines.add(I18n.format(residents.size() > 1 ? "gui.blueprint.roomTooltip.residents"
                        : "gui.blueprint.roomTooltip.resident", join(residents, ", ")));
            }
        }
        if (hover.footprint != null) {
            Room room = hover.footprint.room;
            if (room != null) {
                lines.add("\u00A7b" + I18n.format("gui.blueprint.roomInfo",
                        getRoomTypeLabel(room.getType()), room.getCells().size(),
                        room.getConnectors().size()));
                Map<String, Integer> poi = room.getPoiCounts();
                if (!poi.isEmpty()) {
                    List<Map.Entry<String, Integer>> entries = new ArrayList<>(poi.entrySet());
                    entries.sort(new Comparator<Map.Entry<String, Integer>>() {
                        @Override
                        public int compare(Map.Entry<String, Integer> a, Map.Entry<String, Integer> b) {
                            return b.getValue() - a.getValue();
                        }
                    });
                    StringBuilder builder = new StringBuilder();
                    int shown = 0;
                    for (Map.Entry<String, Integer> entry : entries) {
                        if (shown >= 4) {
                            break;
                        }
                        if (builder.length() > 0) {
                            builder.append(", ");
                        }
                        builder.append(formatPoiKey(entry.getKey())).append(" x").append(entry.getValue());
                        shown++;
                    }
                    if (builder.length() > 0) {
                        lines.add(I18n.format("gui.blueprint.roomTooltip.roomPoi") + ": " + builder);
                    }
                }
            }
        }
        if (lines.size() > 1) {
            lines.add("\u00A77" + I18n.format("gui.blueprint.clickToChangeType"));
        }
        return lines;
    }

    private String getRoomTypeLabel(String roomType) {
        if (roomType == null) {
            return "";
        }
        String key = "room." + roomType;
        String translated = I18n.format(key);
        if (!translated.equals(key)) {
            return translated;
        }
        return roomType;
    }

    private String formatPoiKey(String key) {
        String langKey = "gui.blueprint.poi." + key.replace('#', '_').replace(':', '_').replace('/', '_');
        String translated = I18n.format(langKey);
        if (!translated.equals(langKey)) {
            return translated;
        }
        int colon = key.indexOf(':');
        return colon >= 0 ? key.substring(colon + 1) : key;
    }

    private void drawCatalogPage(int mouseX, int mouseY, float partialTicks) {
        initCatalogTypes();
        McaUi.header(8, 24, width - 8, 22, McaUi.ACCENT);
        drawCenteredString(fontRenderer, I18n.format("gui.blueprint.catalogFull"), width / 2, 31, 0xFFFFF4D6);
        McaUi.card(22, 32, width - 22, 84, false, false, McaUi.ACCENT_BLUE);
        drawCenteredString(fontRenderer, I18n.format("gui.blueprint.buildingTypes"), width / 2, 92, 0xFFAAB7C4);
        drawCenteredString(fontRenderer, I18n.format("gui.blueprint.catalogHint"), width / 2, 104, 0xFF7C8A99);
        super.drawScreen(mouseX, mouseY, partialTicks);
        BuildingType selected = selectedCatalogType == null ? null : BuildingTypes.getByName(selectedCatalogType);
        if (selected != null) {
            String name = I18n.format("buildingType." + selected.getName());
            drawCenteredString(fontRenderer, "\u00A7l" + name, width / 2, 130, selected.getColorInt() | 0xFF000000);
            String descKey = "buildingType." + selected.getName() + ".description";
            String desc = I18n.format(descKey);
            if (!desc.equals(descKey)) {
                drawCenteredString(fontRenderer, desc, width / 2, 142, 0xCCCCCC);
            }
            List<Map.Entry<String, Integer>> requirements = new ArrayList<>(selected.getBlocks().entrySet());
            int startY = 160;
            int perColumn = Math.max(1, (height - 190) / 14);
            int columns = Math.max(1, (requirements.size() + perColumn - 1) / perColumn);
            int columnWidth = Math.min(150, (width - 60) / Math.max(1, columns));
            int totalWidth = columns * columnWidth;
            int startX = width / 2 - totalWidth / 2;
            for (int i = 0; i < requirements.size(); i++) {
                Map.Entry<String, Integer> entry = requirements.get(i);
                int column = i / perColumn;
                int row = i % perColumn;
                int x = startX + column * columnWidth;
                int y = startY + row * 14;
                ItemStack icon = resolveRequirementStack(entry.getKey());
                if (icon != null && !icon.isEmpty()) {
                    mc.getRenderItem().renderItemAndEffectIntoGUI(icon, x, y - 2);
                    mc.getRenderItem().renderItemOverlayIntoGUI(fontRenderer, icon, x, y - 2, "");
                }
                drawString(fontRenderer, entry.getValue() + "x " + requirementName(entry.getKey()),
                        x + 20, y + 2, 0xFFFFFF);
            }
        }
        if ((catalogTypes.size() + 23) / 24 > 1) {
            drawCenteredString(fontRenderer, (catalogPage + 1) + " / " + ((catalogTypes.size() + 23) / 24),
                    width / 2, height - 44, 0xCCCCCC);
        }
        drawButtonTooltips(mouseX, mouseY);
    }

    private String requirementName(String key) {
        ItemStack stack = resolveRequirementStack(key);
        if (stack != null && !stack.isEmpty()) {
            return stack.getDisplayName();
        }
        int colon = key.indexOf(':');
        return colon >= 0 ? key.substring(colon + 1) : key;
    }

    private ItemStack resolveRequirementStack(String key) {
        if ("#minecraft:beds".equals(key)) {
            return new ItemStack(net.minecraft.init.Items.BED);
        }
        if ("#mca:chests".equals(key)) {
            return new ItemStack(net.minecraft.init.Blocks.CHEST);
        }
        if ("#mca:anvils".equals(key)) {
            return new ItemStack(net.minecraft.init.Blocks.ANVIL);
        }
        if ("#mca:iron_bars".equals(key)) {
            return new ItemStack(net.minecraft.init.Blocks.IRON_BARS);
        }
        if ("#mca:iron_doors".equals(key)) {
            return new ItemStack(net.minecraft.init.Items.IRON_DOOR);
        }
        if ("#minecraft:cauldrons".equals(key)) {
            return new ItemStack(net.minecraft.init.Items.CAULDRON);
        }
        if ("#minecraft:flower_pots".equals(key)) {
            return new ItemStack(net.minecraft.init.Items.FLOWER_POT);
        }
        if ("#mca:tombstones".equals(key)) {
            for (Block block : mca.core.minecraft.BlocksMCA.getHeadstones().values()) {
                return new ItemStack(block);
            }
            return new ItemStack(mca.core.minecraft.BlocksMCA.TOMBSTONE);
        }
        if ("#mca:town_center".equals(key)) {
            return new ItemStack(net.minecraft.init.Blocks.EMERALD_BLOCK);
        }
        ItemStack highVersion = mca.compat.RetroFutureCompat.resolveItemStack(key);
        if (highVersion != null && !highVersion.isEmpty()) {
            return highVersion;
        }
        Block block = Block.getBlockFromName(key);
        if (block != null && block != net.minecraft.init.Blocks.AIR) {
            return new ItemStack(block);
        }
        return null;
    }

    private void drawVillagersPage(int mouseX, int mouseY, float partialTicks) {
        McaUi.header(8, 24, width - 8, 22, McaUi.ACCENT_GREEN);
        drawCenteredString(fontRenderer, I18n.format("gui.blueprint.villagers"), width / 2, 31, 0xFFFFF4D6);
        List<Map.Entry<java.util.UUID, String>> residents = new ArrayList<>(village.getResidents().entrySet());
        int pageSize = 10;
        int pages = Math.max(1, (residents.size() + pageSize - 1) / pageSize);
        villagerPage = Math.max(0, Math.min(villagerPage, pages - 1));
        int start = villagerPage * pageSize;
        int end = Math.min(residents.size(), start + pageSize);
        int y = 36;
        int cardLeft = Math.max(16, width / 2 - 160);
        int cardRight = Math.min(width - 16, width / 2 + 160);
        for (int i = start; i < end; i++) {
            Map.Entry<java.util.UUID, String> entry = residents.get(i);
            String name = entry.getValue() == null ? entry.getKey().toString() : entry.getValue();
            BlockPos home = village.getResidentHome(entry.getKey());
            String line = name;
            if (home != null) {
                Building building = null;
                for (Building candidate : village.getBuildings().values()) {
                    if (candidate.contains(home)) {
                        building = candidate;
                        break;
                    }
                }
                if (building != null) {
                    BuildingType type = building.getTypeDefinition();
                    line += "  ·  " + I18n.format(type == null ? "buildingType.building" : "buildingType." + type.getName());
                }
            }
            boolean hovered = mouseX >= cardLeft && mouseX <= cardRight && mouseY >= y - 2 && mouseY <= y + 12;
            McaUi.roundedRect(cardLeft, y - 2, cardRight, y + 12, 3, hovered ? McaUi.PANEL_BORDER_LIGHT : 0x554A5A68);
            McaUi.roundedRect(cardLeft + 1, y - 1, cardRight - 1, y + 11, 2, hovered ? 0xFF242F3A : 0xFF1B232B);
            fontRenderer.drawString(fontRenderer.trimStringToWidth(line, cardRight - cardLeft - 12), cardLeft + 6, y + 1,
                    hovered ? 0xFFFFE9A8 : 0xFFD5E0EA);
            y += 15;
        }
        if (residents.isEmpty()) {
            drawCenteredString(fontRenderer, I18n.format("gui.blueprint.empty"), width / 2, height / 2, 0xFF8FA8BD);
        }
        if (pages > 1) {
            drawCenteredString(fontRenderer, (villagerPage + 1) + " / " + pages, width / 2, height - 44, 0xFF8FA8BD);
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
        drawButtonTooltips(mouseX, mouseY);
    }

    private void drawRulesPage(int mouseX, int mouseY, float partialTicks) {
        McaUi.header(8, 24, width - 8, 22, McaUi.ACCENT_BLUE);
        drawCenteredString(fontRenderer, I18n.format("gui.blueprint.rules"), width / 2, 31, 0xFFFFF4D6);
        Rank rank = Rank.fromName(rankName);
        int centerY = height / 2 - 10;
        int cardLeft = Math.max(24, width / 2 - 120);
        int cardRight = Math.min(width - 24, width / 2 + 120);
        McaUi.card(cardLeft, centerY - 48, cardRight, centerY + 54, false, true, McaUi.ACCENT);
        drawCenteredString(fontRenderer, I18n.format("gui.blueprint.taxes"), width / 2, centerY - 38, 0xFFAAB7C4);
        McaUi.drawScaledCentered(fontRenderer, String.format("%.0f%%", village.getTaxes() * 100.0F),
                width / 2, centerY - 24, 1.45F, 0xFFFFE08A);
        McaUi.progressBar(cardLeft + 22, centerY - 2, cardRight - cardLeft - 44, 5,
                Math.max(0.0F, Math.min(1.0F, village.getTaxes())), McaUi.ACCENT);
        drawCenteredString(fontRenderer, I18n.format("gui.blueprint.tooltip.taxes"), width / 2, centerY + 16, 0xFF8FA8BD);
        boolean canEdit = rank.isAtLeast(Rank.MERCHANT);
        if (!canEdit) {
            drawCenteredString(fontRenderer, I18n.format("gui.blueprint.rankTooLow"), width / 2, centerY + 34, 0xFFE06C6C);
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
        for (GuiButton button : buttonList) {
            if (!canEdit && (button.id == 50 || button.id == 52)) {
                McaUi.roundedRect(button.x, button.y, button.x + button.width, button.y + button.height, 4, 0xAA10161C);
            }
        }
        drawButtonTooltips(mouseX, mouseY);
    }

    private void drawButtonTooltips(int mouseX, int mouseY) {
        for (GuiButton button : buttonList) {
            if (button.isMouseOver() && buttonTooltips.containsKey(button)) {
                String key = buttonTooltips.get(button);
                String text = I18n.format(key);
                if (!text.equals(key)) {
                    List<String> tip = new ArrayList<>();
                    tip.add(text);
                    McaUi.tooltip(this, fontRenderer, tip, mouseX, mouseY);
                }
                return;
            }
        }
    }

    private static String join(List<String> values, String separator) {
        StringBuilder builder = new StringBuilder();
        for (String value : values) {
            if (builder.length() > 0) {
                builder.append(separator);
            }
            builder.append(value);
        }
        return builder.toString();
    }

    private static final class CatalogButton extends GuiButton {
        private final BuildingType type;

        CatalogButton(int id, int x, int y, int size, BuildingType type) {
            super(id, x, y, size, size, "");
            this.type = type;
        }

        @Override
        public void drawButton(Minecraft mc, int mouseX, int mouseY, float partialTicks) {
            if (!visible) {
                return;
            }
            this.hovered = mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
            McaUi.roundedRect(x - 1, y - 1, x + width + 1, y + height + 1, 3, hovered ? McaUi.ACCENT : McaUi.PANEL_BORDER);
            McaUi.roundedRect(x, y, x + width, y + height, 2, hovered ? 0xFF2B3845 : 0xFF1B232B);
            BlueprintIcons.drawBuildingIcon(mc, x + 2, y + 2, type, width - 4);
        }
    }
}
