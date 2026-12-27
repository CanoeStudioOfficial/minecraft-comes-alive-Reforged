package mca.village;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 完整版 RoomTypeResolver 适配：汇总各房间 POI（主房间继承功能房间 POI）
 * 后重新匹配 building_types，并结合房间组成修正建筑类型。
 */
public final class RoomTypeResolver {
    private RoomTypeResolver() {
    }

    public static String resolve(String fallback, List<Room> rooms, int beds) {
        if (rooms == null || rooms.isEmpty()) {
            return fallback == null ? "building" : fallback;
        }
        int graveyard = 0;
        int townCenter = 0;
        int library = 0;
        int bedrooms = 0;
        int kitchens = 0;
        int workshops = 0;
        int storage = 0;
        int farms = 0;
        Map<String, Integer> combinedPoi = new LinkedHashMap<>();
        for (Room room : rooms) {
            String type = room.getType();
            if ("graveyard".equals(type)) graveyard++;
            else if ("town_center".equals(type)) townCenter++;
            else if ("library".equals(type)) library++;
            else if ("bedroom".equals(type)) bedrooms++;
            else if ("kitchen".equals(type)) kitchens++;
            else if ("workshop".equals(type)) workshops++;
            else if ("storage".equals(type)) storage++;
            else if ("farm".equals(type)) farms++;
            for (Map.Entry<String, Integer> entry : room.getPoiCounts().entrySet()) {
                Integer current = combinedPoi.get(entry.getKey());
                combinedPoi.put(entry.getKey(), current == null ? entry.getValue() : current + entry.getValue());
            }
        }
        // 主房间继承所有功能房间 POI，按完整 building_types 定义重新匹配
        if (!combinedPoi.isEmpty()) {
            BuildingType matched = BuildingTypes.match(combinedPoi);
            if (matched != null) {
                String matchedName = matched.getName();
                // 墓园/城镇中心优先保持 grouped 建筑语义
                if (graveyard == 0 && townCenter == 0) {
                    return matchedName;
                }
            }
        }
        if (graveyard > 0) {
            return "graveyard";
        }
        if (townCenter > 0) {
            return "town_center";
        }
        if ("building".equals(fallback) || "blocked".equals(fallback) || fallback == null) {
            if (library > 0) return "library";
            if (bedrooms >= 2 || beds >= 3) return "big_house";
            if (bedrooms == 1 || beds >= 1) return "house";
            if (workshops > 0) return "blacksmith";
            if (storage > 0) return "storage";
            if (kitchens > 0) return "house";
            if (farms > 0) return "house";
        }
        if ("house".equals(fallback) && library > 0 && bedrooms == 0) {
            return "library";
        }
        if (("house".equals(fallback) || "big_house".equals(fallback)) && bedrooms >= 2 && beds >= 4 && rooms.size() >= 4) {
            return "inn";
        }
        if ("blacksmith".equals(fallback) && storage > 2 && bedrooms > 0) {
            return "armory";
        }
        return fallback == null ? "building" : fallback;
    }
}
