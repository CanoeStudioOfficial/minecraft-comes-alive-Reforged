package mca.cult;

import mca.advancement.MCACriterionTriggers;
import mca.compat.RetroFutureCompat;
import mca.core.MCA;
import mca.core.minecraft.SoundsMCA;
import mca.entity.EntityAncientCultist;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

/**
 * 邪教徒仪式：在午夜（18000-22000）且正在降雪的露天环境中，
 * 用空桶给 RetroFuture 的山羊挤奶即可唤醒远古邪教徒。
 */
public final class CultRitual {
    private static final long COOLDOWN_TICKS = 24000L;
    private static final String COOLDOWN_KEY = "mca:cultRitualTime";

    private CultRitual() {
    }

    public static boolean trySummon(EntityPlayer player, Entity target, EnumHand hand) {
        if (player == null || target == null || !RetroFutureCompat.isGoat(target)) {
            return false;
        }

        World world = player.world;
        if (world.isRemote) {
            return false;
        }

        ItemStack held = player.getHeldItem(hand);
        if (held.isEmpty() || held.getItem() != Items.BUCKET) {
            return false;
        }

        BlockPos pos = new BlockPos(target.posX, target.posY + 0.5D, target.posZ);
        if (!isMidnight(world) || !isSnowfall(world, pos)) {
            player.sendMessage(new TextComponentTranslation("cult.ritual.conditions"));
            return false;
        }

        NBTTagCompound persisted = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        long now = world.getTotalWorldTime();
        if (persisted.hasKey(COOLDOWN_KEY) && now - persisted.getLong(COOLDOWN_KEY) < COOLDOWN_TICKS) {
            player.sendMessage(new TextComponentTranslation("cult.ritual.cooldown"));
            return false;
        }
        persisted.setLong(COOLDOWN_KEY, now);
        player.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);

        int count = 2 + world.rand.nextInt(3);
        for (int i = 0; i < count; i++) {
            double angle = world.rand.nextDouble() * Math.PI * 2.0D;
            double distance = 4.0D + world.rand.nextDouble() * 4.0D;
            int x = (int) (player.posX + Math.cos(angle) * distance);
            int z = (int) (player.posZ + Math.sin(angle) * distance);
            int y = world.getHeight(new BlockPos(x, 0, z)).getY();
            if (y <= 0 || !world.isBlockLoaded(new BlockPos(x, y, z))) {
                continue;
            }

            EntityAncientCultist cultist = new EntityAncientCultist(world);
            cultist.setLocationAndAngles(x + 0.5D, y, z + 0.5D, world.rand.nextFloat() * 360.0F, 0.0F);
            cultist.setAttackTarget(player);
            world.spawnEntity(cultist);

            if (world instanceof net.minecraft.world.WorldServer) {
                ((net.minecraft.world.WorldServer) world).spawnParticle(EnumParticleTypes.PORTAL,
                        x + 0.5D, y + 1.0D, z + 0.5D, 20, 0.4D, 0.8D, 0.4D, 0.1D);
                ((net.minecraft.world.WorldServer) world).spawnParticle(EnumParticleTypes.SMOKE_LARGE,
                        x + 0.5D, y + 0.5D, z + 0.5D, 12, 0.3D, 0.4D, 0.3D, 0.02D);
            }
        }

        world.playSound(null, pos, SoundsMCA.reaper_summon, SoundCategory.HOSTILE, 1.0F, 0.8F);
        world.playSound(null, pos, SoundsMCA.ambient_cult_whisper, SoundCategory.HOSTILE, 0.9F, 0.7F);
        world.playSound(null, pos, SoundEvents.BLOCK_END_PORTAL_SPAWN, SoundCategory.HOSTILE, 1.0F, 0.9F);
        player.sendMessage(new TextComponentTranslation("cult.ritual.summoned"));
        MCACriterionTriggers.triggerGenericEvent(player, "ancient_cultists");
        MCA.getLog().info("Summoned ancient cultists for " + player.getName());
        return true;
    }

    private static boolean isMidnight(World world) {
        long timeOfDay = world.getWorldTime() % 24000L;
        return timeOfDay >= 18000L && timeOfDay < 22000L;
    }

    private static boolean isSnowfall(World world, BlockPos pos) {
        if (!world.isRaining() || !world.canSeeSky(pos)) {
            return false;
        }
        return world.getBiome(pos).getDefaultTemperature() < 0.15F;
    }
}
