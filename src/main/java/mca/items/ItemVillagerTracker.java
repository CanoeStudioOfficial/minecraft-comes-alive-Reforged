package mca.items;

import mca.core.Constants;
import mca.core.MCA;
import mca.entity.EntityVillagerMCA;
import net.minecraft.client.Minecraft;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.IItemPropertyGetter;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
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
    public static final String TAG_ALIVE = "trackerAlive";

    public ItemVillagerTracker() {
        setMaxStackSize(1);
        // 对应高版本 compass range_dispatch 的 angle 属性，用于在 32 帧方向模型间切换。
        // 不保存任何跨物品/实体共享的平滑状态，保证多个追踪器及玩家之间互不干扰。
        addPropertyOverride(new ResourceLocation("angle"), new IItemPropertyGetter() {
            @Override
            @SideOnly(Side.CLIENT)
            public float apply(ItemStack stack, @Nullable World worldIn, @Nullable EntityLivingBase entityIn) {
                if (worldIn == null || entityIn == null) {
                    return 0.0F;
                }
                NBTTagCompound tag = stack.getTagCompound();
                if (tag == null || !tag.hasKey(TAG_X) || !tag.hasKey(TAG_Z)) {
                    return 0.0F;
                }
                if (tag.getInteger(TAG_DIM) != entityIn.world.provider.getDimension()) {
                    return 0.0F;
                }
                double yaw = entityIn.rotationYaw / 360.0D;
                yaw = yaw - Math.floor(yaw);
                double targetX = tag.getInteger(TAG_X) + 0.5D;
                double targetZ = tag.getInteger(TAG_Z) + 0.5D;
                double targetAngle = Math.atan2(targetZ - entityIn.posZ, targetX - entityIn.posX)
                        / (Math.PI * 2.0D);
                double angle = 0.5D - (yaw - 0.25D - targetAngle);
                angle = angle - Math.floor(angle);
                return (float) angle;
            }
        });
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
        mca.entity.data.VillagerTrackerManager.Entry tracked = mca.entity.data.VillagerTrackerManager.get(world).get(uuid);
        if (tracked != null) {
            tag.setString(TAG_NAME, tracked.name == null ? "" : tracked.name);
            tag.setInteger(TAG_X, tracked.x);
            tag.setInteger(TAG_Y, tracked.y);
            tag.setInteger(TAG_Z, tracked.z);
            tag.setInteger(TAG_DIM, tracked.dim);
            tag.setBoolean(TAG_ALIVE, tracked.alive);
            return;
        }
        Entity target = findEntity(world, uuid);
        if (target != null) {
            tag.setInteger(TAG_X, MathHelper.floor(target.posX));
            tag.setInteger(TAG_Y, MathHelper.floor(target.posY));
            tag.setInteger(TAG_Z, MathHelper.floor(target.posZ));
            tag.setInteger(TAG_DIM, world.provider.getDimension());
            tag.setBoolean(TAG_ALIVE, true);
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
        tag.setBoolean(TAG_ALIVE, true);
    }

    public static void setTarget(ItemStack stack, UUID uuid, String name, int x, int y, int z, int dim, boolean alive) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) {
            tag = new NBTTagCompound();
            stack.setTagCompound(tag);
        }
        tag.setString(TAG_UUID, uuid.toString());
        tag.setString(TAG_NAME, name == null ? "" : name);
        tag.setInteger(TAG_X, x);
        tag.setInteger(TAG_Y, y);
        tag.setInteger(TAG_Z, z);
        tag.setInteger(TAG_DIM, dim);
        tag.setBoolean(TAG_ALIVE, alive);
    }

    @SideOnly(Side.CLIENT)
    @Override
    public void addInformation(ItemStack stack, @Nullable World worldIn, List<String> tooltip, ITooltipFlag flagIn) {
        super.addInformation(stack, worldIn, tooltip, flagIn);
        NBTTagCompound tag = stack.getTagCompound();
        if (tag != null && tag.hasKey(TAG_NAME)) {
            tooltip.add(TextFormatting.GREEN + MCA.getLocalizer().localize("item.villager_tracker.active", tag.getString(TAG_NAME)));
            if (tag.hasKey(TAG_ALIVE) && !tag.getBoolean(TAG_ALIVE)) {
                tooltip.add(TextFormatting.DARK_GRAY + MCA.getLocalizer().localize("item.villager_tracker.deceased"));
            }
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
