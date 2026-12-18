package mca.village;

import mca.core.MCA;
import mca.entity.EntityVillagerMCA;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 高版本 VillageTaxesManager 的 1.12 移植。
 * 每个税季按村庄人口与税率收取物品税，暂存到村庄仓库并在有 storage 建筑时送入箱子。
 */
public final class VillageTaxesManager {
    private static final int MAX_STORAGE_SIZE = 1024;
    private static final int MAX_DAILY_DRAWS = 4096;

    private static class TaxItem {
        final Item item;
        final float price;

        TaxItem(Item item, float price) {
            this.item = item;
            this.price = price;
        }
    }

    private VillageTaxesManager() {
    }

    public static void collectTaxes(World world, Village village) {
        if (world == null || world.isRemote || village == null) {
            return;
        }
        double taxes = MCA.getConfig().taxesFactor * village.getPopulation() * village.getTaxes()
                + world.rand.nextDouble();
        int moodImpact = 0;
        float r = village.getTaxes() + (world.rand.nextFloat() - 0.5F) * world.rand.nextFloat();

        String messageKey;
        TextFormatting color = null;
        if (village.getTaxes() == 0.0F) {
            messageKey = "gui.village.taxes.no";
            color = TextFormatting.GREEN;
            moodImpact = 5;
            taxes = 0.0D;
        } else if (r < 0.1F) {
            messageKey = "gui.village.taxes.more";
            color = TextFormatting.GREEN;
            taxes += village.getPopulation() * 0.25D;
        } else if (r < 0.3F) {
            messageKey = "gui.village.taxes.happy";
            color = TextFormatting.DARK_GREEN;
            moodImpact = 5;
        } else if (r < 0.7F) {
            messageKey = "gui.village.taxes";
        } else if (r < 0.8F) {
            messageKey = "gui.village.taxes.sad";
            color = TextFormatting.GOLD;
            moodImpact = -5;
        } else if (r < 0.9F) {
            messageKey = "gui.village.taxes.angry";
            color = TextFormatting.RED;
            moodImpact = -10;
        } else {
            messageKey = "gui.village.taxes.riot";
            color = TextFormatting.DARK_RED;
            taxes = 0.0D;
        }

        for (EntityPlayer player : world.playerEntities) {
            if (VillageTasks.getRank(village, player).isAtLeast(Rank.MERCHANT)) {
                TextComponentTranslation message = new TextComponentTranslation(messageKey, village.getName());
                if (color != null) {
                    message.getStyle().setColor(color);
                }
                player.sendMessage(message);
            }
        }

        if (village.hasBuilding("library")) {
            taxes *= 1.5D;
        }

        List<TaxItem> items = validTaxItems();
        if (Double.isFinite(taxes) && taxes > 0.0D && !items.isEmpty()) {
            List<ItemStack> buffer = village.getStorageBuffer();
            for (int draws = 0; draws < MAX_DAILY_DRAWS && taxes > 0.0D; draws++) {
                List<TaxItem> candidates = new ArrayList<>();
                for (TaxItem entry : items) {
                    if (entry.price < taxes && entry.price * world.rand.nextFloat() < taxes) {
                        candidates.add(entry);
                    }
                }
                if (candidates.isEmpty()) {
                    break;
                }
                TaxItem choice = candidates.get(world.rand.nextInt(candidates.size()));
                taxes -= choice.price;
                boolean accrued = false;
                for (ItemStack stack : buffer) {
                    if (stack.getItem() == choice.item && stack.getCount() < stack.getMaxStackSize()) {
                        stack.grow(1);
                        accrued = true;
                        break;
                    }
                }
                if (!accrued && buffer.size() < MAX_STORAGE_SIZE) {
                    buffer.add(new ItemStack(choice.item, 1));
                    accrued = true;
                }
                if (!accrued) {
                    items.remove(choice);
                }
            }
        }

        if (moodImpact != 0) {
            pushMood(world, village, moodImpact);
        }
        deliverTaxes(world, village);
    }

    private static List<TaxItem> validTaxItems() {
        List<TaxItem> items = new ArrayList<>();
        Map<String, Float> prices = MCA.getConfig().taxesMap;
        if (prices == null) {
            return items;
        }
        for (Map.Entry<String, Float> entry : prices.entrySet()) {
            String id = entry.getKey();
            Float price = entry.getValue();
            Item item = id == null ? null : Item.getByNameOrId(id);
            if (item != null && item != Items.AIR && price != null && Float.isFinite(price) && price > 0.0F) {
                items.add(new TaxItem(item, price));
            } else {
                MCA.getLog().warn("Ignoring invalid village tax entry '" + id + "'.");
            }
        }
        return items;
    }

    private static void pushMood(World world, Village village, int moodImpact) {
        for (Entity entity : world.loadedEntityList) {
            if (entity instanceof EntityVillagerMCA) {
                EntityVillagerMCA villager = (EntityVillagerMCA) entity;
                if (villager.getVillageId() == village.getId()) {
                    villager.modifyMoodValue(moodImpact);
                }
            }
        }
    }

    public static void deliverTaxes(World world, Village village) {
        if (world == null || world.isRemote || village == null || village.getStorageBuffer().isEmpty()) {
            return;
        }
        List<Building> storageBuildings = village.getBuildingsOfType("storage");
        if (storageBuildings.isEmpty()) {
            return;
        }
        for (TileEntity tile : new ArrayList<>(world.loadedTileEntityList)) {
            if (!(tile instanceof TileEntityChest)) {
                continue;
            }
            boolean inside = false;
            for (Building building : storageBuildings) {
                if (building.contains(tile.getPos())) {
                    inside = true;
                    break;
                }
            }
            if (inside) {
                insertIntoInventory((TileEntityChest) tile, village.getStorageBuffer());
                if (village.getStorageBuffer().isEmpty()) {
                    return;
                }
            }
        }
    }

    private static boolean insertIntoInventory(IInventory inventory, List<ItemStack> buffer) {
        boolean changed = false;
        for (int slot = 0; slot < inventory.getSizeInventory() && !buffer.isEmpty(); slot++) {
            ItemStack existing = inventory.getStackInSlot(slot);
            for (int i = 0; i < buffer.size() && !buffer.isEmpty(); ) {
                ItemStack tax = buffer.get(i);
                if (tax.isEmpty()) {
                    buffer.remove(i);
                    continue;
                }
                int max = Math.min(inventory.getInventoryStackLimit(), tax.getMaxStackSize());
                if (existing.isEmpty()) {
                    int moved = Math.min(max, tax.getCount());
                    ItemStack placed = tax.copy();
                    placed.setCount(moved);
                    inventory.setInventorySlotContents(slot, placed);
                    tax.shrink(moved);
                    if (tax.isEmpty()) {
                        buffer.remove(i);
                    } else {
                        i++;
                    }
                    changed = true;
                    existing = placed;
                    if (existing.getCount() >= max) {
                        break;
                    }
                } else if (existing.getItem() == tax.getItem() && existing.getMetadata() == tax.getMetadata()
                        && ItemStack.areItemStackTagsEqual(existing, tax)) {
                    int space = max - existing.getCount();
                    if (space <= 0) {
                        break;
                    }
                    int moved = Math.min(space, tax.getCount());
                    existing.grow(moved);
                    tax.shrink(moved);
                    inventory.setInventorySlotContents(slot, existing);
                    changed = true;
                    if (tax.isEmpty()) {
                        buffer.remove(i);
                    } else {
                        i++;
                    }
                    if (existing.getCount() >= max) {
                        break;
                    }
                } else {
                    i++;
                }
            }
        }
        if (changed) {
            inventory.markDirty();
        }
        return changed;
    }
}
