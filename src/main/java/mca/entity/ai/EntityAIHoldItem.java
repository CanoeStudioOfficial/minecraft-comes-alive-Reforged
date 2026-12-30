package mca.entity.ai;

import mca.entity.EntityVillagerMCA;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;

/**
 * 26.2 HoldItemTask 的 1.12.2 移植：临时把物品拿在手上，结束时恢复原物品。
 */
public class EntityAIHoldItem extends EntityAIBase {
    private final EntityVillagerMCA villager;
    private final EnumHand hand;
    private final ItemStack item;
    private ItemStack previous = ItemStack.EMPTY;
    private final int duration;
    private int remaining;
    private boolean used;

    public EntityAIHoldItem(EntityVillagerMCA villager, EnumHand hand, Item item) {
        this(villager, hand, new ItemStack(item), 40);
    }

    public EntityAIHoldItem(EntityVillagerMCA villager, EnumHand hand, ItemStack item, int duration) {
        this.villager = villager;
        this.hand = hand;
        this.item = item == null ? ItemStack.EMPTY : item;
        this.duration = Math.max(1, duration);
        this.setMutexBits(0);
    }

    @Override
    public boolean shouldExecute() {
        return !used && !item.isEmpty() && duration > 0;
    }

    @Override
    public void startExecuting() {
        previous = villager.getHeldItem(hand).copy();
        villager.setHeldItem(hand, item.copy());
        remaining = duration;
    }

    @Override
    public boolean shouldContinueExecuting() {
        return remaining > 0 && villager.isEntityAlive();
    }

    @Override
    public void updateTask() {
        remaining--;
    }

    @Override
    public void resetTask() {
        if (used) {
            return;
        }
        used = true;
        villager.setHeldItem(hand, previous == null ? ItemStack.EMPTY : previous.copy());
        previous = ItemStack.EMPTY;
    }
}
