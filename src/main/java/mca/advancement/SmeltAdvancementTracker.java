package mca.advancement;

import mca.core.minecraft.ItemsMCA;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ContainerFurnace;
import net.minecraft.inventory.IContainerListener;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.HashMap;
import java.util.Map;

/**
 * 监听玩家打开的熔炉容器，在玩家取出输出时补发高版本的婴儿熔炼进度。
 * 仅通过容器槽位更新事件工作，不扫描世界中的方块实体。
 */
public final class SmeltAdvancementTracker {
    private final Map<Container, FurnaceSmeltListener> listeners = new HashMap<>();

    @SubscribeEvent
    public void onContainerOpen(PlayerContainerEvent.Open event) {
        if (event.getEntityPlayer() == null || event.getEntityPlayer().world == null
                || event.getEntityPlayer().world.isRemote) {
            return;
        }
        Container container = event.getContainer();
        if (!(container instanceof ContainerFurnace) || listeners.containsKey(container)) {
            return;
        }
        FurnaceSmeltListener listener = new FurnaceSmeltListener(event.getEntityPlayer(), container);
        listeners.put(container, listener);
        container.addListener(listener);
    }

    @SubscribeEvent
    public void onContainerClose(PlayerContainerEvent.Close event) {
        listeners.remove(event.getContainer());
    }

    private static int babySource(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        if (stack.getItem() == ItemsMCA.BABY_BOY || stack.getItem() == ItemsMCA.BABY_GIRL) {
            return 1;
        }
        if (stack.getItem() == ItemsMCA.SIRBEN_BABY_BOY || stack.getItem() == ItemsMCA.SIRBEN_BABY_GIRL) {
            return 2;
        }
        return 0;
    }

    public static final class FurnaceSmeltListener implements IContainerListener {
        private final EntityPlayer player;
        private final Container container;
        private int lastInputSource;
        private int lastOutputCount;
        private int pendingNormal;
        private int pendingSirben;

        public FurnaceSmeltListener(EntityPlayer player, Container container) {
            this.player = player;
            this.container = container;
        }

        @Override
        public void sendAllContents(Container containerToSend, NonNullList<ItemStack> itemsList) {
            if (containerToSend != container || itemsList.size() <= 2) {
                return;
            }
            lastInputSource = babySource(itemsList.get(0));
            lastOutputCount = itemsList.get(2).getCount();
        }

        @Override
        public void sendSlotContents(Container containerToSend, int slotId, ItemStack stack) {
            if (containerToSend != container) {
                return;
            }
            if (slotId == 0) {
                int source = babySource(stack);
                if (source != 0) {
                    lastInputSource = source;
                } else if (!stack.isEmpty()) {
                    lastInputSource = 0;
                }
                return;
            }
            if (slotId != 2) {
                return;
            }
            int count = stack.isEmpty() ? 0 : stack.getCount();
            if (count > lastOutputCount) {
                int delta = count - lastOutputCount;
                if (lastInputSource == 1) {
                    pendingNormal += delta;
                } else if (lastInputSource == 2) {
                    pendingSirben += delta;
                }
            } else if (count < lastOutputCount) {
                if (pendingNormal > 0) {
                    MCACriterionTriggers.triggerBabySmelted(player, pendingNormal, false);
                }
                if (pendingSirben > 0) {
                    MCACriterionTriggers.triggerBabySmelted(player, pendingSirben, true);
                }
                pendingNormal = 0;
                pendingSirben = 0;
                if (count == 0) {
                    lastInputSource = 0;
                }
            }
            lastOutputCount = count;
        }

        @Override
        public void sendWindowProperty(Container containerIn, int varToUpdate, int newValue) {
            // 容器进度条变化与熔炼来源无关。
        }

        @Override
        public void sendAllWindowProperties(Container containerIn, IInventory inventory) {
            if (containerIn == container && inventory.getSizeInventory() > 2) {
                lastInputSource = babySource(inventory.getStackInSlot(0));
                lastOutputCount = inventory.getStackInSlot(2).getCount();
            }
        }
    }
}
