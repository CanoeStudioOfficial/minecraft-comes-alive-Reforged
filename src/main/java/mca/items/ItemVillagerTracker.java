package mca.items;

import mca.core.Constants;
import mca.core.MCA;
import mca.entity.EntityVillagerMCA;
import net.minecraft.client.Minecraft;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

public class ItemVillagerTracker extends Item {
    public static final String TAG_UUID = "trackerUUID";
    public static final String TAG_NAME = "trackerName";
    public static final String TAG_X = "trackerX";
    public static final String TAG_Y = "trackerY";
    public static final String TAG_Z = "trackerZ";
    public static final String TAG_DIM = "trackerDim";

    public ItemVillagerTracker() {
        setMaxStackSize(1);
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        player.openGui(MCA.getInstance(), Constants.GUI_ID_VILLAGER_TRACKER, world, player.getEntityId(), 0, 0);
        return new ActionResult<>(EnumActionResult.SUCCESS, player.getHeldItem(hand));
    }

    @Override
    public void onUpdate(ItemStack stack, World world, Entity entity, int itemSlot, boolean isSelected) {
        super.onUpdate(stack, world, entity, itemSlot, isSelected);
        if (world.isRemote || world.getTotalWorldTime() % Math.max(1, MCA.getConfig().trackVillagerPositionEveryNTicks) != 0) {
            return;
        }
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null || !tag.hasKey(TAG_UUID)) {
            return;
        }
        UUID uuid;
        try {
            uuid = UUID.fromString(tag.getString(TAG_UUID));
        } catch (IllegalArgumentException e) {
            return;
        }
        Entity target = findEntity(world, uuid);
        if (target != null) {
            tag.setInteger(TAG_X, MathHelper.floor(target.posX));
            tag.setInteger(TAG_Y, MathHelper.floor(target.posY));
            tag.setInteger(TAG_Z, MathHelper.floor(target.posZ));
            tag.setInteger(TAG_DIM, world.provider.getDimension());
        }
    }

    private static Entity findEntity(World world, UUID uuid) {
        if (world instanceof WorldServer) {
            Entity entity = ((WorldServer) world).getEntityFromUuid(uuid);
            if (entity != null) {
                return entity;
            }
        }
        for (Entity entity : world.loadedEntityList) {
            if (uuid.equals(entity.getUniqueID())) {
                return entity;
            }
        }
        return null;
    }

    public static void setTarget(ItemStack stack, EntityVillagerMCA villager) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) {
            tag = new NBTTagCompound();
            stack.setTagCompound(tag);
        }
        tag.setString(TAG_UUID, villager.getUniqueID().toString());
        tag.setString(TAG_NAME, villager.get(EntityVillagerMCA.VILLAGER_NAME));
        tag.setInteger(TAG_X, MathHelper.floor(villager.posX));
        tag.setInteger(TAG_Y, MathHelper.floor(villager.posY));
        tag.setInteger(TAG_Z, MathHelper.floor(villager.posZ));
        tag.setInteger(TAG_DIM, villager.world.provider.getDimension());
    }

    @SideOnly(Side.CLIENT)
    @Override
    public void addInformation(ItemStack stack, @Nullable World worldIn, List<String> tooltip, ITooltipFlag flagIn) {
        super.addInformation(stack, worldIn, tooltip, flagIn);
        NBTTagCompound tag = stack.getTagCompound();
        if (tag != null && tag.hasKey(TAG_NAME)) {
            tooltip.add(TextFormatting.GREEN + MCA.getLocalizer().localize("item.villager_tracker.active", tag.getString(TAG_NAME)));
            if (tag.hasKey(TAG_X)) {
                EntityPlayer player = Minecraft.getMinecraft().player;
                if (player != null) {
                    if (tag.getInteger(TAG_DIM) == player.world.provider.getDimension()) {
                        double dx = tag.getInteger(TAG_X) + 0.5D - player.posX;
                        double dy = tag.getInteger(TAG_Y) + 0.5D - player.posY;
                        double dz = tag.getInteger(TAG_Z) + 0.5D - player.posZ;
                        int distance = ((int) Math.sqrt(dx * dx + dy * dy + dz * dz)) / 5 * 5;
                        tooltip.add(TextFormatting.ITALIC + MCA.getLocalizer().localize("item.villager_tracker.distance", String.valueOf(distance)));
                    } else {
                        String dim = tag.getInteger(TAG_DIM) == 0 ? "minecraft:overworld"
                                : tag.getInteger(TAG_DIM) == -1 ? "minecraft:the_nether"
                                : tag.getInteger(TAG_DIM) == 1 ? "minecraft:the_end"
                                : "dimension " + tag.getInteger(TAG_DIM);
                        tooltip.add(TextFormatting.ITALIC + MCA.getLocalizer().localize("item.villager_tracker.other_dimension", dim));
                    }
                }
            }
        }
        String text = MCA.getLocalizer().localize("item.villager_tracker.tooltip");
        if (!text.equals("item.villager_tracker.tooltip")) {
            tooltip.add(TextFormatting.GRAY + text);
        }
    }
}
