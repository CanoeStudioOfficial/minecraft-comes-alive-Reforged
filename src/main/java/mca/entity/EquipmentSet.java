package mca.entity;

import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

/**
 * 26.2 EquipmentSet 的 1.12.2 移植。
 * 26.2 中的 netherite/trident 在 1.12.2 不存在，使用对应等级的下界替代品。
 */
public final class EquipmentSet {
    public static final EquipmentSet NAKED = new EquipmentSet("air", "air", "air", "air", "air", "air");

    public static final EquipmentSet GUARD_0 = new EquipmentSet("iron_sword", "air", "air", "iron_chestplate", "leather_leggings", "leather_boots");
    public static final EquipmentSet GUARD_0_LEFT = new EquipmentSet("air", "iron_sword", "air", "iron_chestplate", "leather_leggings", "leather_boots");
    public static final EquipmentSet GUARD_1 = new EquipmentSet("iron_sword", "shield", "iron_helmet", "iron_chestplate", "leather_leggings", "iron_boots");
    public static final EquipmentSet GUARD_2 = new EquipmentSet("diamond_sword", "shield", "iron_helmet", "iron_chestplate", "iron_leggings", "iron_boots");

    public static final EquipmentSet ARCHER_0 = new EquipmentSet("bow", "air", "air", "leather_chestplate", "air", "air");
    public static final EquipmentSet ARCHER_0_LEFT = new EquipmentSet("air", "bow", "air", "leather_chestplate", "air", "air");
    public static final EquipmentSet ARCHER_1 = new EquipmentSet("bow", "air", "air", "iron_chestplate", "leather_leggings", "leather_boots");
    public static final EquipmentSet ARCHER_1_LEFT = new EquipmentSet("air", "bow", "air", "iron_chestplate", "leather_leggings", "leather_boots");
    public static final EquipmentSet ARCHER_2 = new EquipmentSet("bow", "air", "air", "diamond_chestplate", "leather_leggings", "iron_boots");
    public static final EquipmentSet ARCHER_2_LEFT = new EquipmentSet("air", "bow", "air", "diamond_chestplate", "leather_leggings", "iron_boots");

    // 1.12.2 无 netherite/trident：使用钻石/铁制等价物以保留精英与皇家配装定位。
    public static final EquipmentSet ELITE = new EquipmentSet("diamond_sword", "diamond_sword", "diamond_helmet", "diamond_chestplate", "golden_leggings", "diamond_boots");
    public static final EquipmentSet ROYAL = new EquipmentSet("diamond_sword", "diamond_axe", "golden_helmet", "golden_chestplate", "golden_leggings", "golden_boots");

    public final String mainHand;
    public final String offHand;
    public final String head;
    public final String chest;
    public final String legs;
    public final String feet;

    public EquipmentSet(String mainHand, String offHand, String head, String chest, String legs, String feet) {
        this.mainHand = mainHand;
        this.offHand = offHand;
        this.head = head;
        this.chest = chest;
        this.legs = legs;
        this.feet = feet;
    }

    public Item getMainHand() {
        return getItem(mainHand);
    }

    public Item getOffHand() {
        return getItem(offHand);
    }

    public Item getHead() {
        return getItem(head);
    }

    public Item getChest() {
        return getItem(chest);
    }

    public Item getLegs() {
        return getItem(legs);
    }

    public Item getFeet() {
        return getItem(feet);
    }

    public static Item getItem(String itemName) {
        if (itemName == null || itemName.trim().isEmpty()) {
            return Items.AIR;
        }
        String normalized = itemName.trim().toLowerCase(java.util.Locale.ENGLISH);
        if ("netherite_sword".equals(normalized)) {
            return Items.DIAMOND_SWORD;
        }
        if ("netherite_helmet".equals(normalized)) {
            return Items.DIAMOND_HELMET;
        }
        if ("netherite_chestplate".equals(normalized)) {
            return Items.DIAMOND_CHESTPLATE;
        }
        if ("netherite_leggings".equals(normalized)) {
            return Items.DIAMOND_LEGGINGS;
        }
        if ("netherite_boots".equals(normalized)) {
            return Items.DIAMOND_BOOTS;
        }
        if ("trident".equals(normalized)) {
            return Items.DIAMOND_SWORD;
        }
        String id = normalized.indexOf(':') >= 0 ? normalized : "minecraft:" + normalized;
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
        return item == null ? Items.AIR : item;
    }
}
