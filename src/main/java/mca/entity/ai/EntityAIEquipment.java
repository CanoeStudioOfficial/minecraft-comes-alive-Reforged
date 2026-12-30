package mca.entity.ai;

import mca.core.minecraft.ProfessionsMCA;
import mca.entity.EntityVillagerMCA;
import mca.entity.EquipmentSet;
import mca.entity.inventory.InventoryMCA;
import mca.util.RangedWeaponUtil;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraftforge.fml.common.registry.VillagerRegistry;

import javax.annotation.Nullable;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * 26.2 EquipmentTask 的 1.12.2 移植：守卫/弓箭手/佣兵/强盗按值班状态自动配装，
 * 优先使用背包中更好的护甲与武器，否则回退到对应职业等级的 EquipmentSet。
 */
public class EntityAIEquipment extends EntityAIBase {
    private static final int COOLDOWN = 100;
    private static final int EQUIPMENT_REFRESH_INTERVAL = 20;

    private final EntityVillagerMCA villager;
    private final Predicate<EntityVillagerMCA> condition;
    private final Function<EntityVillagerMCA, EquipmentSet> equipmentSet;
    private int lastEquipTime;
    private boolean lastArmorWearState;
    private int lastEquipmentRefreshTick = -EQUIPMENT_REFRESH_INTERVAL;
    private EquipmentSet cachedSet;

    public EntityAIEquipment(EntityVillagerMCA villager,
                             Predicate<EntityVillagerMCA> condition,
                             Function<EntityVillagerMCA, EquipmentSet> equipmentSet) {
        this.villager = villager;
        this.condition = condition;
        this.equipmentSet = equipmentSet;
        this.setMutexBits(0);
    }

    @Override
    public boolean shouldExecute() {
        if (villager.isUsingRecoveryFood()) {
            return false;
        }
        boolean armorWear = villager.isArmorWearEnabled();
        if (lastArmorWearState != armorWear) {
            return true;
        }
        boolean wear = condition != null && condition.test(villager);
        if (wear && (cachedSet == null
                || villager.ticksExisted - lastEquipmentRefreshTick >= EQUIPMENT_REFRESH_INTERVAL)) {
            lastEquipmentRefreshTick = villager.ticksExisted;
            cachedSet = equipmentSet == null ? EquipmentSet.NAKED : equipmentSet.apply(villager);
        }
        if (wear) {
            lastEquipTime = villager.ticksExisted;
            return !villager.isWearingArmor() || cachedSet == null
                    || isMissingRequestedHandItem(villager, cachedSet)
                    || isMissingRequestedArmor(villager, cachedSet);
        }
        return villager.ticksExisted - lastEquipTime > COOLDOWN && villager.isWearingArmor();
    }

    @Override
    public void startExecuting() {
        boolean wear = condition != null && condition.test(villager);
        if (!wear && villager.ticksExisted - lastEquipTime > COOLDOWN) {
            villager.setWearsArmor(false);
            villager.setHideDefaultEquipment(villager.getProfessionForge() != null
                    && (ProfessionsMCA.isMilitaryProfession(villager.getProfessionForge())
                    || villager.getProfessionForge() == ProfessionsMCA.bandit));
        }
        lastArmorWearState = villager.isArmorWearEnabled();

        boolean armorWear = villager.isArmorWearEnabled();
        if (wear || armorWear) {
            if (cachedSet == null || !wear) {
                cachedSet = equipmentSet == null ? EquipmentSet.NAKED : equipmentSet.apply(villager);
                lastEquipmentRefreshTick = villager.ticksExisted;
            }
        }
        EquipmentSet set = cachedSet == null ? EquipmentSet.NAKED : cachedSet;

        if (wear) {
            villager.setWearsArmor(true);
            villager.setHideDefaultEquipment(false);
            equipHands(villager, set);
        } else {
            villager.setWearsArmor(false);
            if (!isPeacefullyGrieving(villager)) {
                villager.setItemStackToSlot(villager.getDominantSlot(), ItemStack.EMPTY);
                villager.setItemStackToSlot(villager.getOpposingSlot(), ItemStack.EMPTY);
            }
        }

        if (wear || armorWear) {
            equipBestArmor(villager, EntityEquipmentSlot.HEAD, set.getHead());
            equipBestArmor(villager, EntityEquipmentSlot.CHEST, set.getChest());
            equipBestArmor(villager, EntityEquipmentSlot.LEGS, set.getLegs());
            equipBestArmor(villager, EntityEquipmentSlot.FEET, set.getFeet());
        }
    }

    private void equipHands(EntityVillagerMCA villager, EquipmentSet set) {
        Item mainHand = set.getMainHand();
        if (mainHand instanceof ItemBow) {
            equipBestRanged(villager, mainHand);
        } else if (isRequestedItem(mainHand) && (mainHand instanceof ItemSword || mainHand == net.minecraft.init.Items.DIAMOND_AXE)) {
            equipBestWeapon(villager, mainHand);
        } else if (isRequestedItem(mainHand)) {
            villager.setItemStackToSlot(villager.getDominantSlot(), new ItemStack(mainHand));
        } else {
            villager.setItemStackToSlot(villager.getDominantSlot(), ItemStack.EMPTY);
        }

        Item offHand = set.getOffHand();
        villager.setItemStackToSlot(villager.getOpposingSlot(),
                isRequestedItem(offHand) ? new ItemStack(offHand) : ItemStack.EMPTY);
    }

    private void equipBestArmor(EntityVillagerMCA villager, EntityEquipmentSlot slot, Item fallback) {
        InventoryMCA inventory = villager.getInventory();
        ItemStack stack = inventory.getBestArmorOfType(slot);
        if (stack.isEmpty() && isRequestedItem(fallback)) {
            stack = new ItemStack(fallback);
        }
        villager.setItemStackToSlot(slot, stack.isEmpty() ? ItemStack.EMPTY : stack.copy());
    }

    private void equipBestWeapon(EntityVillagerMCA villager, Item fallback) {
        ItemStack stack = villager.getInventory().getBestItemOfType(ItemSword.class);
        if (stack.isEmpty() && isRequestedItem(fallback)) {
            stack = new ItemStack(fallback);
        }
        villager.setItemStackToSlot(villager.getDominantSlot(), stack.isEmpty() ? ItemStack.EMPTY : stack.copy());
    }

    private void equipBestRanged(EntityVillagerMCA villager, Item fallback) {
        ItemStack best = ItemStack.EMPTY;
        for (int i = 0; i < villager.getInventory().getSizeInventory(); i++) {
            ItemStack stack = villager.getInventory().getStackInSlot(i);
            if (RangedWeaponUtil.isMcaRangedWeapon(stack)
                    && (best.isEmpty() || stack.getMaxDamage() > best.getMaxDamage())) {
                best = stack;
            }
        }
        if (best.isEmpty() && isRequestedItem(fallback)) {
            best = new ItemStack(fallback);
        }
        villager.setItemStackToSlot(villager.getDominantSlot(), best.isEmpty() ? ItemStack.EMPTY : best.copy());
    }

    private static boolean isPeacefullyGrieving(EntityVillagerMCA villager) {
        return villager.getMourningSite() != null
                && villager.getAttackTarget() == null
                && villager.get(EntityVillagerMCA.PANIC_TIMER) <= 0;
    }

    private static boolean isMissingRequestedHandItem(EntityVillagerMCA villager, EquipmentSet set) {
        return isMissingRequestedItem(villager.getItemStackFromSlot(villager.getDominantSlot()), set.getMainHand())
                || (isRequestedItem(set.getOffHand())
                && villager.getItemStackFromSlot(villager.getOpposingSlot()).isEmpty());
    }

    private static boolean isMissingRequestedArmor(EntityVillagerMCA villager, EquipmentSet set) {
        return isMissingRequestedItem(villager.getItemStackFromSlot(EntityEquipmentSlot.HEAD), set.getHead())
                || isMissingRequestedItem(villager.getItemStackFromSlot(EntityEquipmentSlot.CHEST), set.getChest())
                || isMissingRequestedItem(villager.getItemStackFromSlot(EntityEquipmentSlot.LEGS), set.getLegs())
                || isMissingRequestedItem(villager.getItemStackFromSlot(EntityEquipmentSlot.FEET), set.getFeet());
    }

    private static boolean isMissingRequestedItem(ItemStack equipped, Item requested) {
        if (!isRequestedItem(requested)) {
            return false;
        }
        if (requested instanceof ItemBow) {
            return !RangedWeaponUtil.isMcaRangedWeapon(equipped);
        }
        if (requested instanceof ItemSword || requested == net.minecraft.init.Items.DIAMOND_AXE) {
            return !(equipped.getItem() instanceof ItemSword)
                    && equipped.getItem() != net.minecraft.init.Items.DIAMOND_AXE;
        }
        if (requested instanceof ItemArmor) {
            return !(equipped.getItem() instanceof ItemArmor);
        }
        if (requested instanceof net.minecraft.item.ItemShield) {
            return !(equipped.getItem() instanceof net.minecraft.item.ItemShield);
        }
        return equipped.isEmpty();
    }

    private static boolean isRequestedItem(Item item) {
        return item != null && item != net.minecraft.init.Items.AIR;
    }

    public static EquipmentSet getEquipmentForHand(boolean leftHanded, EquipmentSet right, EquipmentSet left) {
        return leftHanded && left != null ? left : right;
    }

    public static EquipmentSet getGuardEquipmentForLevel(int level, boolean leftHanded) {
        if (level >= 3) {
            return getEquipmentForHand(leftHanded, EquipmentSet.GUARD_2, EquipmentSet.GUARD_2);
        }
        if (level == 2) {
            return getEquipmentForHand(leftHanded, EquipmentSet.GUARD_1, EquipmentSet.GUARD_1);
        }
        return getEquipmentForHand(leftHanded, EquipmentSet.GUARD_0, EquipmentSet.GUARD_0_LEFT);
    }

    public static EquipmentSet getArcherEquipmentForLevel(int level, boolean leftHanded) {
        if (level >= 3) {
            return getEquipmentForHand(leftHanded, EquipmentSet.ARCHER_2, EquipmentSet.ARCHER_2_LEFT);
        }
        if (level == 2) {
            return getEquipmentForHand(leftHanded, EquipmentSet.ARCHER_1, EquipmentSet.ARCHER_1_LEFT);
        }
        return getEquipmentForHand(leftHanded, EquipmentSet.ARCHER_0, EquipmentSet.ARCHER_0_LEFT);
    }

    public static EquipmentSet resolveGuardSet(EntityVillagerMCA villager) {
        boolean archer = villager.getProfessionForge() == ProfessionsMCA.archer
                || (villager.getProfessionForge() == ProfessionsMCA.guard && ProfessionsMCA.isGuardArcherCareer(villager.getVanillaCareer()))
                || (villager.getProfessionForge() == ProfessionsMCA.bandit && ProfessionsMCA.isBanditPillagerCareer(villager.getVanillaCareer()));
        int level = villager.getVillagerCareerLevel();
        boolean leftHanded = villager.isLeftHanded();
        if (archer) {
            return getArcherEquipmentForLevel(level, leftHanded);
        }
        return getGuardEquipmentForLevel(level, leftHanded);
    }

    public static boolean isOnDuty(EntityVillagerMCA villager) {
        VillagerRegistry.VillagerProfession profession = villager.getProfessionForge();
        if (!ProfessionsMCA.isMilitaryProfession(profession) && profession != ProfessionsMCA.bandit) {
            return false;
        }
        return VillagerSchedule.isWorkTime(villager)
                || villager.getAttackTarget() != null
                || villager.get(EntityVillagerMCA.MOVE_STATE) == mca.enums.EnumMoveState.FOLLOW.getId()
                || villager.get(EntityVillagerMCA.PANIC_TIMER) > 0;
    }

    @Nullable
    public static EquipmentSet resolveGuardSetOrNull(EntityVillagerMCA villager) {
        VillagerRegistry.VillagerProfession profession = villager.getProfessionForge();
        if (!ProfessionsMCA.isMilitaryProfession(profession) && profession != ProfessionsMCA.bandit
                && profession != ProfessionsMCA.adventurer) {
            return null;
        }
        if (profession == ProfessionsMCA.adventurer) {
            return EquipmentSet.GUARD_0;
        }
        return resolveGuardSet(villager);
    }
}
