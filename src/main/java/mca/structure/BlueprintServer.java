package mca.structure;

import mca.core.MCA;
import mca.core.forge.NetMCA;
import mca.core.minecraft.ItemsMCA;
import mca.items.ItemBlueprint;
import mca.village.Building;
import mca.village.Rank;
import mca.village.Village;
import mca.village.VillageManager;
import mca.village.VillageTasks;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

/**
 * 蓝图地图与 BuildingPolymorph 的服务端逻辑。
 */
public final class BlueprintServer {
    private BlueprintServer() {
    }

    public static boolean isHoldingBlueprint(EntityPlayer player) {
        if (player == null) {
            return false;
        }
        for (ItemStack stack : player.inventory.mainInventory) {
            if (!stack.isEmpty() && stack.getItem() instanceof ItemBlueprint) {
                return true;
            }
        }
        return player.getHeldItemOffhand().getItem() instanceof ItemBlueprint;
    }

    public static void handleRequest(EntityPlayerMP player) {
        if (!isHoldingBlueprint(player)) {
            return;
        }
        World world = player.world;
        Village village = VillageManager.get(world).findNearestVillage(player.getPosition(), 128);
        sendSnapshot(player, village);
    }

    public static void sendSnapshot(EntityPlayerMP player, Village village) {
        if (village == null) {
            NetMCA.INSTANCE.sendTo(new NetMCA.BlueprintVillageResponse(false, null, "PEASANT", 0), player);
            return;
        }
        Rank rank = VillageTasks.getRank(village, player);
        int reputation = village.getReputation(player);
        NetMCA.INSTANCE.sendTo(new NetMCA.BlueprintVillageResponse(true, village.writeToNbt(),
                rank.name(), reputation), player);
    }

    public static void handleAction(EntityPlayerMP player, String action, int expectedId, String data, BlockPos pos) {
        if (!isHoldingBlueprint(player) || action == null) {
            return;
        }
        World world = player.world;
        VillageManager manager = VillageManager.get(world);
        BlockPos reference = pos == null ? player.getPosition() : pos;
        Village village = manager.findNearestVillage(reference, 128);
        if (village == null) {
            player.sendStatusMessage(new TextComponentTranslation("blueprint.scan.not_in_building"), true);
            sendSnapshot(player, null);
            return;
        }
        if ("FULL_SCAN".equals(action)) {
            manager.fullRescan(world, village);
            feedback(player, "blueprint.refreshed");
        } else if ("AUTO_SCAN".equals(action)) {
            village.setAutoScan(!village.isAutoScan());
            manager.markDirty();
        } else if ("REMOVE".equals(action)) {
            feedback(player, manager.removeBuilding(village, expectedId) ? "blueprint.buildingRemoved" : "blueprint.editFailed");
        } else if ("REMOVE_ROOM".equals(action)) {
            int index;
            try {
                index = Integer.parseInt(data == null ? "-1" : data);
            } catch (NumberFormatException e) {
                index = -1;
            }
            feedback(player, manager.removeRoom(village, expectedId, index) ? "blueprint.roomRemoved" : "blueprint.editFailed");
        } else if ("SET_TYPE".equals(action)) {
            feedback(player, manager.setBuildingType(village, expectedId, data) ? "blueprint.typeChanged" : "blueprint.editFailed");
        } else if ("TAXES".equals(action)) {
            try {
                float taxes = Float.parseFloat(data);
                village.setTaxes(Math.max(0.0F, Math.min(1.0F, taxes)));
                manager.markDirty();
            } catch (Exception ignored) {
            }
        } else if ("RENAME".equals(action)) {
            if (data != null && !data.trim().isEmpty()) {
                String name = data.trim();
                if (name.length() > 32) {
                    name = name.substring(0, 32);
                }
                village.setName(name);
                manager.markDirty();
            }
        } else if ("SCAN_ROOM".equals(action)) {
            VillageManager.RoomScanOutcome outcome = manager.scanRoomAt(world, village, reference, expectedId, true, null);
            if (outcome.getStatus() == VillageManager.RoomScanOutcome.Status.REQUIRES_TYPE) {
                NetMCA.INSTANCE.sendTo(new NetMCA.BuildingPolymorph(outcome.getMatchingTypes(),
                        reference, "SCAN_ROOM", outcome.getBuildingId()), player);
            } else {
                feedback(player, outcome.getMessageKey());
            }
        } else if ("POLYMORPH_QUERY".equals(action)) {
            Building building = village.getBuilding(expectedId);
            if (building != null) {
                java.util.List<String> choices = manager.getPolymorphChoices(village, expectedId);
                if (!choices.isEmpty()) {
                    NetMCA.INSTANCE.sendTo(new NetMCA.BuildingPolymorph(choices,
                            reference, "SET_TYPE", expectedId), player);
                }
            }
        } else if ("BLOCK".equals(action)) {
            feedback(player, manager.setBuildingType(village, expectedId, "blocked") ? "blueprint.typeChanged" : "blueprint.editFailed");
        }
        sendSnapshot(player, village);
    }

    public static void handlePolymorphConfirm(EntityPlayerMP player, BlockPos scanPos, String action,
                                              int expectedId, String chosenType) {
        if (!isHoldingBlueprint(player) || chosenType == null || action == null) {
            return;
        }
        World world = player.world;
        VillageManager manager = VillageManager.get(world);
        BlockPos reference = scanPos == null ? player.getPosition() : scanPos;
        Village village = manager.findNearestVillage(reference, 128);
        if (village == null) {
            return;
        }
        if ("SCAN_ROOM".equals(action)) {
            VillageManager.RoomScanOutcome outcome = manager.scanRoomAt(world, village, reference,
                    expectedId, true, chosenType);
            feedback(player, outcome.getMessageKey());
        } else {
            boolean changed = manager.setBuildingType(village, expectedId, chosenType);
            feedback(player, changed ? "blueprint.typeChanged" : "blueprint.editFailed");
        }
        sendSnapshot(player, village);
    }

    private static void feedback(EntityPlayerMP player, String key) {
        if (key != null && !key.isEmpty()) {
            player.sendStatusMessage(new TextComponentTranslation(key), true);
        }
    }
}
