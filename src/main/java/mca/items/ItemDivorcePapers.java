package mca.items;

import mca.core.MCA;
import mca.entity.EntityVillagerMCA;
import mca.entity.data.PlayerSaveData;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import javax.annotation.Nullable;
import java.util.List;

public class ItemDivorcePapers extends ItemSpecialCaseGift {
    @Override
    public boolean handle(EntityPlayer player, EntityVillagerMCA villager) {
        PlayerSaveData playerData = PlayerSaveData.get(player);
        if (!villager.isMarriedTo(player.getUniqueID()) || !playerData.isMarriedTo(villager.getUniqueID())) {
            player.sendMessage(new TextComponentTranslation("gui.marriage.failed"));
            return false;
        }

        playerData.endMarriage();
        villager.endMarriage();
        player.sendMessage(new TextComponentTranslation("marriage.divorced"));
        return true;
    }

    @SideOnly(Side.CLIENT)
    @Override
    public void addInformation(ItemStack stack, @Nullable World worldIn, List<String> tooltip, ITooltipFlag flagIn) {
        super.addInformation(stack, worldIn, tooltip, flagIn);
        String text = MCA.getLocalizer().localize("item.divorce_papers.tooltip");
        if (!text.equals("item.divorce_papers.tooltip")) {
            tooltip.add(TextFormatting.GRAY + text);
        }
    }
}
