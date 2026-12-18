package mca.village;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Port of the high-version building type definition, simplified for 1.12 block matching.
 */
public class BuildingType {
    private final String name;
    private final int margin;
    private final String color;
    private final int priority;
    private final boolean visible;
    private final boolean noBeds;
    private final boolean icon;
    private final int iconU;
    private final int iconV;
    private final boolean grouped;
    private final int mergeRange;
    private final Map<String, Integer> blocks;

    public BuildingType(String name, int margin, String color, int priority, boolean visible, boolean noBeds,
                        boolean icon, int iconU, int iconV, boolean grouped, int mergeRange,
                        Map<String, Integer> blocks) {
        this.name = name;
        this.margin = margin;
        this.color = color;
        this.priority = priority;
        this.visible = visible;
        this.noBeds = noBeds;
        this.icon = icon;
        this.iconU = iconU;
        this.iconV = iconV;
        this.grouped = grouped;
        this.mergeRange = mergeRange;
        this.blocks = Collections.unmodifiableMap(new LinkedHashMap<>(blocks));
    }

    public String getName() {
        return name;
    }

    public int getMargin() {
        return margin;
    }

    public String getColor() {
        return color;
    }

    public int getColorInt() {
        try {
            return (int) Long.parseLong(color, 16);
        } catch (NumberFormatException e) {
            return 0xFFFFFFFF;
        }
    }

    public int getPriority() {
        return priority;
    }

    public boolean isVisible() {
        return visible;
    }

    public boolean isNoBeds() {
        return noBeds;
    }

    public boolean isIcon() {
        return icon;
    }

    public int getIconU() {
        return iconU;
    }

    public int getIconV() {
        return iconV;
    }

    public boolean isGrouped() {
        return grouped;
    }

    public int getMergeRange() {
        return mergeRange;
    }

    public Map<String, Integer> getBlocks() {
        return blocks;
    }

    public int getMinBlocks() {
        int sum = 0;
        for (int value : blocks.values()) {
            sum += value;
        }
        return sum;
    }

    public boolean matches(Map<String, Integer> counts) {
        if (blocks.isEmpty()) {
            return false;
        }
        for (Map.Entry<String, Integer> requirement : blocks.entrySet()) {
            int available = counts.containsKey(requirement.getKey()) ? counts.get(requirement.getKey()) : 0;
            if (available < requirement.getValue()) {
                return false;
            }
        }
        return true;
    }
}
