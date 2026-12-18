package mca.items;

import com.google.common.base.Optional;
import mca.core.MCA;
import mca.entity.EntityVillagerMCA;
import mca.entity.data.PlayerHistory;
import mca.entity.data.PlayerSaveData;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import javax.annotation.Nullable;
import java.util.List;

public class ItemBouquet extends ItemSpecialCaseGift {
    @Override
    public boolean handle(EntityPlayer player, EntityVillagerMCA villager) {
        if (villager.isRomanticPartner(player)) {
            return false;
        }

        PlayerSaveData playerData = PlayerSaveData.get(player);
        PlayerHistory history = villager.getPlayerHistoryFor(player.getUniqueID());
        String response;

        if (villager.isChild()) {
            response = "interaction.relationship.fail.isbaby";
        } else if (villager.isRelativeOf(player)) {
            response = "interaction.relationship.fail.isparent";
        } else if (villager.isMarriedTo(player.getUniqueID())) {
            response = "interaction.relationship.fail.marriedtogiver";
        } else if (villager.isMarried()) {
            response = "interaction.relationship.fail.married";
        } else if ((villager.isEngaged() || villager.isPromised())
                && !villager.isEngagedTo(player.getUniqueID()) && !villager.isPromisedTo(player.getUniqueID())) {
            response = "interaction.relationship.fail.engaged";
        } else if (playerData.isMarriedOrEngaged() && !playerData.isPromisedTo(villager.getUniqueID())) {
            response = "interaction.relationship.fail.playermarried";
        } else if (history.getHearts() < MCA.getConfig().bouquetHeartsRequirement) {
            response = "interaction.relationship.fail.lowhearts";
        } else {
            response = "interaction.promise.success";
            playerData.promise(villager.getUniqueID(), villager.get(EntityVillagerMCA.VILLAGER_NAME));
            villager.promise(player);
            villager.modifyMoodValue(5);
            villager.spawnParticles(EnumParticleTypes.HEART);
        }

        villager.say(Optional.of(player), response);
        return response.equals("interaction.promise.success");
    }

    @SideOnly(Side.CLIENT)
    @Override
    public void addInformation(ItemStack stack, @Nullable World worldIn, List<String> tooltip, ITooltipFlag flagIn) {
        super.addInformation(stack, worldIn, tooltip, flagIn);
        String text = MCA.getLocalizer().localize("item.bouquet.tooltip");
        if (!text.equals("item.bouquet.tooltip")) {
            tooltip.add(TextFormatting.GRAY + text);
        }
    }
}
