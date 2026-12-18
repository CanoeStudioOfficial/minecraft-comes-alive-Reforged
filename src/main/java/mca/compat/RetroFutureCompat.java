package mca.compat;

import mca.core.MCA;
import mca.entity.EntityVillagerMCA;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * RetroFuture+  villages 模块的兼容入口。
 * 直接调用 RetroFutureVillageAndPillage 的 Java API（袭击、掠夺者、弩与灾厄村民），
 * 不再只依赖第三方 Raids Backport。
 */
public final class RetroFutureCompat {
    public static final String MODID = "retrofuturevillageandpillage";

    private RetroFutureCompat() {
    }

    public static boolean isLoaded() {
        return Loader.isModLoaded(MODID);
    }

    public static void postInit() {
        if (!isLoaded()) {
            return;
        }

        try {
            RetroFutureCompatCalls.postInit();
            MinecraftForge.EVENT_BUS.register(new RetroFutureCompat());
            MCA.getLog().info("Enabled RetroFuture Village & Pillage integration.");
        } catch (Throwable t) {
            MCA.getLog().error("Failed to initialize RetroFuture Village & Pillage integration.", t);
        }
    }

    public static boolean isGoat(Entity entity) {
        if (entity == null || !isLoaded()) {
            return false;
        }

        try {
            return RetroFutureCompatCalls.isGoat(entity);
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean isRaidEnemy(EntityLivingBase entity) {
        if (entity == null || !isLoaded()) {
            return false;
        }

        try {
            return RetroFutureCompatCalls.isRaider(entity);
        } catch (Throwable t) {
            return false;
        }
    }

    public static ItemStack getPillagerCrossbow(EntityLivingBase entity) {
        if (!isLoaded()) {
            return ItemStack.EMPTY;
        }

        try {
            return RetroFutureCompatCalls.getPillagerCrossbow(entity);
        } catch (Throwable t) {
            return ItemStack.EMPTY;
        }
    }

    public static boolean isCrossbow(ItemStack stack) {
        if (stack.isEmpty() || !isLoaded()) {
            return false;
        }

        try {
            return RetroFutureCompatCalls.isCrossbow(stack);
        } catch (Throwable t) {
            return false;
        }
    }

    public static void setCrossbowLoaded(ItemStack stack, boolean loaded) {
        if (stack.isEmpty() || !isLoaded()) {
            return;
        }

        try {
            RetroFutureCompatCalls.setCrossbowLoaded(stack, loaded);
        } catch (Throwable ignored) {
        }
    }

    public static boolean shootCrossbow(EntityVillagerMCA entity, ItemStack stack, EntityLivingBase target) {
        if (!isCrossbow(stack)) {
            return false;
        }

        try {
            return RetroFutureCompatCalls.shootCrossbow(entity, stack, target);
        } catch (Throwable t) {
            return false;
        }
    }

    public static void onLivingUpdate(EntityLivingBase entity) {
        if (entity == null || entity.world == null || entity.world.isRemote || !isLoaded()) {
            return;
        }

        try {
            RetroFutureCompatCalls.onLivingUpdate(entity);
        } catch (Throwable t) {
            MCA.getLog().error("RetroFuture integration failed while updating an entity.", t);
        }
    }

    @SubscribeEvent
    public void onEntityLivingUpdate(LivingEvent.LivingUpdateEvent event) {
        onLivingUpdate(event.getEntityLiving());
    }
}
