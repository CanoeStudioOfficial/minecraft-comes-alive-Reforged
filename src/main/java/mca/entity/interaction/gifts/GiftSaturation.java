package mca.entity.interaction.gifts;

import mca.core.MCA;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.util.ResourceLocation;

import java.util.LinkedList;
import java.util.List;

/**
 * Port of the high-version gift desaturation queue: repeated gifts lose effectiveness.
 */
public class GiftSaturation {
    private final List<String> values = new LinkedList<>();

    public void add(ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        String id = getId(stack);
        if (id == null) {
            return;
        }
        values.add(id);
        while (values.size() > Math.max(0, MCA.getConfig().giftDesaturationQueueLength)) {
            pop();
        }
    }

    public int get(ItemStack stack) {
        String id = getId(stack);
        if (id == null) {
            return 0;
        }
        int occurrences = 0;
        for (String value : values) {
            if (value.equals(id)) {
                occurrences++;
            }
        }
        return occurrences;
    }

    public void readFromNbt(NBTTagList nbt) {
        values.clear();
        if (nbt == null) {
            return;
        }
        for (int i = 0; i < nbt.tagCount(); i++) {
            String value = nbt.getStringTagAt(i);
            if (value != null && !value.isEmpty()) {
                values.add(value);
            }
        }
    }

    public NBTTagList toNbt() {
        NBTTagList list = new NBTTagList();
        for (String value : values) {
            list.appendTag(new NBTTagString(value));
        }
        return list;
    }

    public void pop() {
        if (!values.isEmpty()) {
            values.remove(0);
        }
    }

    public void clear() {
        values.clear();
    }

    private static String getId(ItemStack stack) {
        ResourceLocation name = stack.getItem().getRegistryName();
        return name == null ? null : name.toString();
    }
}
