package mca.entity;

import mca.advancement.MCACriterionTriggers;
import mca.core.MCA;
import mca.core.minecraft.ItemsMCA;
import mca.core.minecraft.ProfessionsMCA;
import mca.enums.EnumGender;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;

/**
 * 远古邪教徒：由午夜降雪时给 RetroFuture 山羊挤奶的仪式唤醒。
 * 行为沿用僵尸村民（会主动攻击玩家和村民），被击败后掉落《远古瑟本人》。
 */
public class EntityAncientCultist extends EntityZombieVillagerMCA {
    public EntityAncientCultist(World worldIn) {
        super(worldIn, EnumGender.getRandom());
        setForgeProfession(ProfessionsMCA.cultist);
        setCustomNameTag("Ancient Cultist");
        this.experienceValue = 25;
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(30.0D);
        this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(4.0D);
        this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.25D);
        this.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(32.0D);
    }

    @Override
    public ITextComponent getDisplayName() {
        TextComponentString text = new TextComponentString(MCA.getConfig().villagerChatPrefix
                + MCA.getLocalizer().localize("entity.mca.ancient_cultist"));
        text.setStyle(new Style().setColor(TextFormatting.DARK_RED));
        return text;
    }

    @Override
    protected void dropFewItems(boolean hitByPlayer, int lootingLvl) {
        super.dropFewItems(hitByPlayer, lootingLvl);
        int emeralds = 1 + this.rand.nextInt(2 + Math.max(0, lootingLvl));
        entityDropItem(new ItemStack(net.minecraft.init.Items.EMERALD, emeralds), 0.0F);

        float secretChance = 0.35F + Math.max(0, lootingLvl) * 0.1F;
        if (this.rand.nextFloat() < secretChance) {
            entityDropItem(new ItemStack(ItemsMCA.BOOK_CULT_ANCIENT), 0.0F);
        } else {
            entityDropItem(new ItemStack(net.minecraft.init.Items.ROTTEN_FLESH, 1 + this.rand.nextInt(3)), 0.0F);
        }
    }

    @Override
    public void onDeath(DamageSource cause) {
        super.onDeath(cause);
        if (!world.isRemote && cause != null && cause.getTrueSource() instanceof EntityPlayer) {
            MCACriterionTriggers.triggerGenericEvent((EntityPlayer) cause.getTrueSource(), "ancient_cultists");
        }
    }

    @Override
    public ResourceLocation getTextureResourceLocation() {
        return super.getTextureResourceLocation();
    }
}
