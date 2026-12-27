package mca.dialogue;

import mca.core.Constants;
import mca.core.MCA;
import mca.core.minecraft.ItemsMCA;
import mca.core.minecraft.ProfessionsMCA;
import mca.entity.EntityBanditMCA;
import mca.entity.EntityVillagerMCA;
import mca.entity.data.ParentData;
import mca.entity.data.PlayerSaveData;
import mca.enums.EnumAgeState;
import mca.enums.EnumChore;
import mca.enums.EnumMoveState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import java.util.List;
import java.util.UUID;

/**
 * 高版本风格村民指令处理器，移植自高版本 VillagerCommandHandler。
 * 负责执行对话动作中的 command 字段。
 */
public class VillagerCommandHandler {
    public static boolean handle(EntityVillagerMCA villager, EntityPlayerMP player, String command) {
        if (villager == null || player == null || command == null || command.isEmpty()) {
            return false;
        }

        String arg = "";
        String[] split = splitCommand(command);
        if (split.length > 1) {
            command = split[0];
            arg = split[1];
        }

        // 移动状态
        if ("move".equals(command) || "stay".equals(command) || "follow".equals(command)) {
            applyMoveState(villager, player, command);
            return true;
        }

        // 工作
        EnumChore chore = choreByCommand(command);
        if (chore != null) {
            villager.startChore(chore, player);
            speak(villager, player, "chore.success");
            return true;
        }

        if ("adventurer_quest".equals(command)) {
            return mca.adventurer.AdventurerQuestManager.assignQuest(villager, player, arg);
        }
        if ("adventurer_status".equals(command)) {
            return mca.adventurer.AdventurerQuestManager.reportStatus(villager, player);
        }

        switch (command) {
            case "pick_up":
                return handlePickUp(villager, player);
            case "ridehorse":
                villager.handleButtonClick(player, "main", "gui.button.ridehorse");
                return true;
            case "sethome":
                villager.handleButtonClick(player, "work", "gui.button.sethome");
                return true;
            case "gohome":
                villager.handleButtonClick(player, "work", "gui.button.gohome");
                Dialogues.getInstance().stop(player);
                return false;
            case "setworkplace":
                villager.handleButtonClick(player, "work", "gui.button.setworkplace");
                return true;
            case "sethangout":
                villager.handleButtonClick(player, "work", "gui.button.sethangout");
                return true;
            case "trade":
                Dialogues.getInstance().stop(player);
                villager.handleButtonClick(player, "main", "gui.button.trade");
                return false;
            case "inventory":
                villager.handleButtonClick(player, "main", "gui.button.inventory");
                return false;
            case "gift":
                villager.handleButtonClick(player, "interact", "gui.button.gift");
                return true;
            case "adopt":
                adopt(villager, player);
                return true;
            case "procreate":
                villager.handleButtonClick(player, "main", "gui.button.procreate");
                return true;
            case "divorcePapers":
                player.inventory.addItemStackToInventory(new ItemStack(ItemsMCA.DIVORCE_PAPERS));
                return true;
            case "divorceConfirm":
                return divorceConfirm(villager, player);
            case "execute":
                villager.setProfession(ProfessionsMCA.bandit);
                villager.setBanditMeleeCareer();
                villager.refreshSpecialAI();
                return true;
            case "pardon":
                villager.setProfession(ProfessionsMCA.baker);
                villager.setVanillaCareer(villager.getProfessionForge().getRandomCareer(villager.world.rand));
                villager.refreshSpecialAI();
                return true;
            case "stay_in_village":
                villager.setProfession(ProfessionsMCA.baker);
                villager.setVanillaCareer(villager.getProfessionForge().getRandomCareer(villager.world.rand));
                villager.refreshSpecialAI();
                return true;
            case "hire_short":
                payEmeralds(player, 5);
                makeMercenary(villager, player);
                return true;
            case "hire_long":
                payEmeralds(player, 10);
                makeMercenary(villager, player);
                return true;
            case "infected":
                villager.set(EntityVillagerMCA.IS_INFECTED, !villager.get(EntityVillagerMCA.IS_INFECTED));
                return true;
            case "stopworking":
                villager.stopChore();
                return true;
            case "armor":
                return true;
            case "profession":
                setProfession(villager, player, arg);
                return true;
            case "apologize":
                apologize(villager, player);
                return true;
            case "location":
                speak(villager, player, "dialogue.location.forgot");
                return true;
            case "slap":
                player.attackEntityFrom(net.minecraft.util.DamageSource.causeMobDamage(villager), 1.0F);
                return true;
            default:
                return false;
        }
    }

    private static String[] splitCommand(String command) {
        int index = command.indexOf('.');
        if (index < 0) {
            return new String[]{command};
        }
        return new String[]{command.substring(0, index), command.substring(index + 1)};
    }

    private static void applyMoveState(EntityVillagerMCA villager, EntityPlayerMP player, String command) {
        if ("follow".equals(command)) {
            villager.set(EntityVillagerMCA.MOVE_STATE, EnumMoveState.FOLLOW.getId());
            villager.playerToFollowUUID = player.getUniqueID();
            villager.stopChore();
        } else if ("stay".equals(command)) {
            villager.set(EntityVillagerMCA.MOVE_STATE, EnumMoveState.STAY.getId());
            villager.playerToFollowUUID = Constants.ZERO_UUID;
            villager.stopChore();
        } else {
            villager.set(EntityVillagerMCA.MOVE_STATE, EnumMoveState.MOVE.getId());
            villager.playerToFollowUUID = Constants.ZERO_UUID;
        }
    }

    private static EnumChore choreByCommand(String command) {
        switch (command) {
            case "prospect":
            case "prospecting":
                return EnumChore.PROSPECT;
            case "harvest":
            case "harvesting":
                return EnumChore.HARVEST;
            case "chop":
            case "chopping":
                return EnumChore.CHOP;
            case "hunt":
            case "hunting":
                return EnumChore.HUNT;
            case "fish":
            case "fishing":
                return EnumChore.FISH;
            default:
                return null;
        }
    }

    private static boolean handlePickUp(EntityVillagerMCA villager, EntityPlayerMP player) {
        EnumAgeState age = villager.getCurrentAgeStateForMCA();
        if (age != EnumAgeState.BABY && age != EnumAgeState.TODDLER && age != EnumAgeState.CHILD) {
            return false;
        }
        if (villager.getRidingEntity() != null) {
            villager.dismountRidingEntity();
            return false;
        }
        List<Entity> passengers = player.getPassengers();
        if (passengers.size() >= 3) {
            passengers.get(0).dismountRidingEntity();
        }
        villager.startRiding(player, true);
        return false;
    }

    private static void adopt(EntityVillagerMCA villager, EntityPlayerMP player) {
        PlayerSaveData playerData = PlayerSaveData.get(player);
        UUID parent2 = playerData.getSpouseUUID();
        String parent2Name = playerData.getSpouseName();
        villager.set(EntityVillagerMCA.PARENTS, ParentData.create(
                player.getUniqueID(), parent2 == null ? Constants.ZERO_UUID : parent2,
                player.getName(), parent2Name == null ? "" : parent2Name).toNBT());
        speak(villager, player, "interaction.adopt.success");
    }

    private static boolean divorceConfirm(EntityVillagerMCA villager, EntityPlayerMP player) {
        PlayerSaveData playerData = PlayerSaveData.get(player);
        if (!villager.isMarriedTo(player.getUniqueID()) || !playerData.isMarriedTo(villager.getUniqueID())) {
            return false;
        }
        boolean usedPapers = consumeItem(player, ItemsMCA.DIVORCE_PAPERS, 1);
        if (usedPapers) {
            speak(villager, player, "divorcePaper");
            villager.getPlayerHistoryFor(player.getUniqueID()).changeHearts(-20, "interaction");
        } else {
            speak(villager, player, "divorce");
            villager.getPlayerHistoryFor(player.getUniqueID()).changeHearts(-200, "interaction");
        }
        villager.modifyMoodValue(-5);
        playerData.endMarriage();
        villager.endMarriage();
        return true;
    }

    private static void setProfession(EntityVillagerMCA villager, EntityPlayerMP player, String arg) {
        switch (arg) {
            case "none":
                villager.setProfession(ProfessionsMCA.baker);
                villager.setVanillaCareer(villager.getProfessionForge().getRandomCareer(villager.world.rand));
                villager.refreshSpecialAI();
                speak(villager, player, "profession.set.none");
                break;
            case "guard":
                villager.setProfession(ProfessionsMCA.guard);
                villager.setVanillaCareer(0);
                villager.refreshSpecialAI();
                speak(villager, player, "profession.set.guard");
                break;
            case "archer":
                villager.setProfession(ProfessionsMCA.archer);
                villager.setVanillaCareer(0);
                villager.refreshSpecialAI();
                speak(villager, player, "profession.set.archer");
                break;
            case "mercenary":
                setProfessionAndCareer(villager, ProfessionsMCA.mercenary, 0);
                speak(villager, player, "profession.set.mercenary");
                break;
            case "outlaw":
                setProfessionAndCareer(villager, ProfessionsMCA.outlaw, 0);
                speak(villager, player, "profession.set.outlaw");
                break;
            case "baker":
                setProfessionAndCareer(villager, ProfessionsMCA.baker, 0);
                break;
            case "miner":
                setProfessionAndCareer(villager, ProfessionsMCA.miner, 0);
                break;
            case "alchemist":
                setProfessionAndCareer(villager, ProfessionsMCA.alchemist, 0);
                break;
            case "sinister_merchant":
                setProfessionAndCareer(villager, ProfessionsMCA.sinister_merchant, 0);
                break;
            case "red_engineer":
                setProfessionAndCareer(villager, ProfessionsMCA.red_engineer, 0);
                break;
            default:
                break;
        }
    }

    private static void setProfessionAndCareer(EntityVillagerMCA villager, net.minecraftforge.fml.common.registry.VillagerRegistry.VillagerProfession profession, int career) {
        villager.setProfession(profession);
        villager.setVanillaCareer(career);
        villager.refreshSpecialAI();
    }

    private static void apologize(EntityVillagerMCA villager, EntityPlayerMP player) {
        if (villager.world == null) {
            return;
        }
        for (EntityVillagerMCA nearby : villager.world.getEntitiesWithinAABB(EntityVillagerMCA.class,
                villager.getEntityBoundingBox().grow(32.0D))) {
            double distance = villager.getDistanceSq(nearby);
            if (distance <= 1024.0D) {
                nearby.clearHitBy();
            }
        }
    }

    private static void makeMercenary(EntityVillagerMCA villager, EntityPlayerMP player) {
        villager.setProfession(ProfessionsMCA.mercenary);
        villager.setVanillaCareer(0);
        villager.refreshSpecialAI();
        villager.set(EntityVillagerMCA.MOVE_STATE, EnumMoveState.FOLLOW.getId());
        villager.playerToFollowUUID = player.getUniqueID();
    }

    private static void payEmeralds(EntityPlayerMP player, int amount) {
        int remaining = amount;
        for (ItemStack stack : player.inventory.mainInventory) {
            if (remaining <= 0) {
                break;
            }
            if (!stack.isEmpty() && stack.getItem() == net.minecraft.init.Items.EMERALD) {
                int take = Math.min(stack.getCount(), remaining);
                stack.shrink(take);
                remaining -= take;
            }
        }
    }

    private static boolean consumeItem(EntityPlayer player, Item item, int amount) {
        int remaining = amount;
        for (ItemStack stack : player.inventory.mainInventory) {
            if (remaining <= 0) {
                break;
            }
            if (!stack.isEmpty() && stack.getItem() == item) {
                int take = Math.min(stack.getCount(), remaining);
                stack.shrink(take);
                remaining -= take;
            }
        }
        return remaining <= 0;
    }

    private static void speak(EntityVillagerMCA villager, EntityPlayerMP player, String key) {
        String text = Dialogues.getInstance().resolveText(villager, player, key);
        Dialogues.getInstance().sendQuestionResponse(villager, player, text, false);
    }
}
