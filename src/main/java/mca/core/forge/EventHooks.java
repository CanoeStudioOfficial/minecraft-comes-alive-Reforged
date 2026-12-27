package mca.core.forge;

import mca.client.network.ClientMessageQueue;
import mca.core.Constants;
import mca.core.MCA;
import mca.core.MCAServer;
import mca.core.minecraft.BlocksMCA;
import mca.core.minecraft.ItemsMCA;
import mca.core.minecraft.ProfessionsMCA;
import mca.core.minecraft.WorldEventListenerMCA;
import mca.core.minecraft.SoundsMCA;
import mca.cult.CultRitual;
import mca.entity.ai.GuardTargeting;
import mca.entity.EntityGrimReaper;
import mca.entity.EntityVillagerMCA;
import mca.entity.EntityZombieVillagerMCA;
import mca.entity.data.PlayerSaveData;
import mca.items.ItemBaby;
import mca.structure.McaStructurePlacer;
import mca.util.MCACollisionUtil;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.ContainerFurnace;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.stats.StatList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.PlaySoundAtEntityEvent;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingSetAttackTargetEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.world.GetCollisionBoxesEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.PlaySoundAtEntityEvent;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingSetAttackTargetEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.world.GetCollisionBoxesEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class EventHooks {
    // Maps a player UUID to the itemstack of their held ItemBaby. Filled when a player dies so the baby is never lost.
    public Map<UUID, ItemStack> limbo = new HashMap<>();

    private int reaperSummonTicks = 0;
    private BlockPos reaperSpawnPos = BlockPos.ORIGIN;
    private World reaperSpawnWorld = null;

    // 熔炉婴儿熔炼进度追踪：每个熔炉记录上次输入来源和输出数量，以及尚未领取的熔炼次数。
    private final Map<TileEntityFurnace, int[]> smeltLast = new HashMap<>();
    private final Map<TileEntityFurnace, int[]> smeltPending = new HashMap<>();

    @SubscribeEvent
    public void onRegisterItems(RegistryEvent.Register<Item> event) {
        ItemsMCA.register(event);
        BlocksMCA.registerItemBlocks(event);

    }

    @SubscribeEvent
    public void onRegisterBlocks(RegistryEvent.Register<Block> event) {
        BlocksMCA.register(event);
    }

    @SubscribeEvent
    public void onWorldLoad(WorldEvent.Load event) {
        if (event.getWorld().isRemote) event.getWorld().addEventListener(new WorldEventListenerMCA());
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        PlayerSaveData loginData = PlayerSaveData.get(event.player);
        if (!event.player.world.isRemote && !loginData.isHasChosenDestiny()
                && MCA.getConfig().giveCrystalBall
                && !event.player.inventory.hasItemStack(new ItemStack(ItemsMCA.CRYSTAL_BALL))) {
            event.player.inventory.addItemStackToInventory(new ItemStack(ItemsMCA.CRYSTAL_BALL));
        }
        if (!event.player.world.isRemote && loginData.hasMail()) {
            PlayerSaveData.showMailNotification(event.player);
        }
        // 同步所有在线玩家的现代外观到客户端（登录时互相同步）
        if (!event.player.world.isRemote
                && event.player instanceof net.minecraft.entity.player.EntityPlayerMP) {
            net.minecraft.entity.player.EntityPlayerMP loggedIn =
                    (net.minecraft.entity.player.EntityPlayerMP) event.player;
            net.minecraft.server.MinecraftServer server =
                    ((net.minecraft.world.WorldServer) loggedIn.world).getMinecraftServer();
            for (net.minecraft.entity.player.EntityPlayerMP online : server.getPlayerList().getPlayers()) {
                // 默认保留正版/原版皮肤：只同步主动设置过现代外观的玩家
                if (mca.appearance.PlayerAppearanceData.hasCustomStyle(online)) {
                    NetMCA.INSTANCE.sendTo(new NetMCA.SyncPlayerAppearance(online.getUniqueID(),
                            mca.appearance.PlayerAppearanceData.getPacked(online),
                            mca.entity.data.PlayerSaveData.get(online).getGender().getId()), loggedIn);
                }
                if (online != loggedIn && mca.appearance.PlayerAppearanceData.hasCustomStyle(loggedIn)) {
                    NetMCA.INSTANCE.sendTo(new NetMCA.SyncPlayerAppearance(loggedIn.getUniqueID(),
                            mca.appearance.PlayerAppearanceData.getPacked(loggedIn),
                            mca.entity.data.PlayerSaveData.get(loggedIn).getGender().getId()), online);
                }
            }
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        ClientMessageQueue.processScheduledMessages();
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        MCAServer.get().tick();
        McaStructurePlacer.tick();

        if (reaperSummonTicks > 0) {
            reaperSummonTicks--;

            // Spawn particles around the summon point.
            if (reaperSpawnWorld instanceof WorldServer) {
                WorldServer worldServer = (WorldServer) reaperSpawnWorld;
                worldServer.spawnParticle(EnumParticleTypes.PORTAL, reaperSpawnPos.getX() + 0.5D, reaperSpawnPos.getY(), reaperSpawnPos.getZ() + 0.5D, 20, 0.5D, 0.5D, 0.5D, 0.1D);
            }

            // Lightning will strike periodically.
            if (reaperSummonTicks % 40 == 0) { // Every 2 seconds
                double dX = reaperSpawnPos.getX() + (reaperSpawnWorld.rand.nextInt(6) * (reaperSpawnWorld.rand.nextBoolean() ? 1 : -1));
                double dZ = reaperSpawnPos.getZ() + (reaperSpawnWorld.rand.nextInt(6) * (reaperSpawnWorld.rand.nextBoolean() ? 1 : -1));
                double y = reaperSpawnWorld.getHeight(new BlockPos(dX, 0, dZ)).getY();

                EntityLightningBolt lightning = new EntityLightningBolt(reaperSpawnWorld, dX, y, dZ, false);
                reaperSpawnWorld.spawnEntity(lightning);

                // On the first lightning bolt (or at 80 ticks), send the summon sound.
                if (reaperSummonTicks == 80) {
                    reaperSpawnWorld.playSound(null, reaperSpawnPos, SoundsMCA.reaper_summon, SoundCategory.HOSTILE, 1.0F, 1.0F);
                }
            }

            if (reaperSummonTicks == 0) {
                EntityGrimReaper reaper = new EntityGrimReaper(reaperSpawnWorld);
                reaper.setPosition(reaperSpawnPos.getX() + 0.5D, reaperSpawnPos.getY(), reaperSpawnPos.getZ() + 0.5D);
                reaperSpawnWorld.spawnEntity(reaper);

                reaperSpawnWorld = null;
                reaperSpawnPos = BlockPos.ORIGIN;
            }
        }
    }

    @SubscribeEvent
    public void onEntityJoinWorld(EntityJoinWorldEvent event) {
        World world = event.getWorld();
        Entity entity = event.getEntity();

        if (world.isRemote) return;
        if (!MCA.getConfig().overwriteOriginalVillagers) return;

        if (entity.getClass().equals(EntityVillager.class)) {
            EntityVillager originalVillager = (EntityVillager) entity;
            event.setCanceled(true);
            EntityVillagerMCA newVillager = new EntityVillagerMCA(world,
                    com.google.common.base.Optional.of(originalVillager.getProfessionForge()),
                    com.google.common.base.Optional.absent());
            newVillager.setPosition(originalVillager.posX, originalVillager.posY, originalVillager.posZ);
            newVillager.finalizeMobSpawn(world.getDifficultyForLocation(newVillager.getPos()), null, false);
            newVillager.forcePositionAsHome();
            world.spawnEntity(newVillager);
        }
        // 用户已明确确认：将原版僵尸村民替换为 MCA 僵尸村民。
        if (entity.getClass().equals(net.minecraft.entity.monster.EntityZombieVillager.class)) {
            net.minecraft.entity.monster.EntityZombieVillager originalZombie =
                    (net.minecraft.entity.monster.EntityZombieVillager) entity;
            event.setCanceled(true);
            EntityZombieVillagerMCA newZombie = new EntityZombieVillagerMCA(world, mca.enums.EnumGender.getRandom());
            newZombie.copyLocationAndAnglesFrom(originalZombie);
            newZombie.motionX = originalZombie.motionX;
            newZombie.motionY = originalZombie.motionY;
            newZombie.motionZ = originalZombie.motionZ;
            newZombie.onInitialSpawn(world.getDifficultyForLocation(newZombie.getPosition()), null);
            newZombie.setForgeProfession(originalZombie.getForgeProfession());
            if (originalZombie.isChild()) {
                newZombie.setChild(true);
            }
            if (originalZombie.hasCustomName()) {
                newZombie.set(EntityZombieVillagerMCA.VILLAGER_NAME, originalZombie.getCustomNameTag());
                newZombie.setCustomNameTag(originalZombie.getCustomNameTag());
                newZombie.setAlwaysRenderNameTag(originalZombie.getAlwaysRenderNameTag());
            }
            newZombie.setNoAI(originalZombie.isAIDisabled());
            newZombie.setHealth(originalZombie.getHealth());
            world.spawnEntity(newZombie);
        }
    }

    @SubscribeEvent
    public void onGetCollisionBoxes(GetCollisionBoxesEvent event) {
        if (event.getEntity() instanceof EntityVillagerMCA) {
            // Let MCA villagers pass carpeted two-block doorways without changing carpet behavior for anything else.
            removeCarpetCollisions(event);
        }
    }

    @SubscribeEvent
    public void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        if (event.getTarget() instanceof EntityVillagerMCA && event.getEntityPlayer() != null) {
            EntityPlayer player = event.getEntityPlayer();
            EntityVillagerMCA villager = (EntityVillagerMCA)event.getTarget();

            ItemStack held = player.getHeldItemMainhand();
            if (held.getItem() instanceof mca.items.ItemPotionOfMetamorphosis) {
                ((mca.items.ItemPotionOfMetamorphosis) held.getItem()).applyToVillager(player, villager, net.minecraft.util.EnumHand.MAIN_HAND);
                event.setResult(Event.Result.ALLOW);
            } else if (held.getItem() instanceof mca.items.ItemNeedleAndThread) {
                player.openGui(MCA.getInstance(), Constants.GUI_ID_NEEDLE_AND_THREAD, player.world, villager.getEntityId(), 0, 0);
                event.setResult(Event.Result.ALLOW);
            } else if (held.getItem() instanceof mca.items.ItemComb) {
                player.openGui(MCA.getInstance(), Constants.GUI_ID_COMB, player.world, villager.getEntityId(), 0, 0);
                event.setResult(Event.Result.ALLOW);
            } else if (villager.getProfessionForge() == ProfessionsMCA.bandit) {
                event.setResult(Event.Result.DENY);
            } else if (held.getItem() == ItemsMCA.VILLAGER_EDITOR) {
                player.openGui(MCA.getInstance(), Constants.GUI_ID_VILLAGEREDITOR, player.world, villager.getEntityId(), 0, 0);
                event.setResult(Event.Result.ALLOW);
            } else {
                player.addStat(StatList.TALKED_TO_VILLAGER);
                player.openGui(MCA.getInstance(), Constants.GUI_ID_INTERACT, player.world, villager.getEntityId(), 0, 0);
                event.setResult(Event.Result.ALLOW);
            }
        }
    }

    @SubscribeEvent
    public void onLivingAttack(LivingAttackEvent event) {
        Entity source = event.getSource() != null ? event.getSource().getTrueSource() : null;
        Entity target = event.getEntityLiving();
        if (target instanceof EntityPlayer && source instanceof mca.entity.EntityBanditMCA) {
            mca.advancement.MCACriterionTriggers.triggerGenericEvent((EntityPlayer) target, "bounty_hunter");
        }
        if (isGuardFriendlyFire(source, target)) {
            event.setCanceled(true);
            EntityVillagerMCA villager = (EntityVillagerMCA) target;
            if (villager.getAttackTarget() == source) {
                villager.setAttackTarget(null);
            }
        }
    }

    @SubscribeEvent
    public void onEntityDamaged(LivingDamageEvent event) {
        if (event.getEntity() instanceof EntityVillagerMCA) {
            EntityVillagerMCA villager = (EntityVillagerMCA)event.getEntity();
            Entity source = event.getSource() != null ? event.getSource().getTrueSource() : null;
            
            if (source instanceof EntityLivingBase && villager.getProfessionForge() != ProfessionsMCA.bandit) {
                villager.world.loadedEntityList.stream().filter(e ->
                        e instanceof EntityVillagerMCA &&
                        e.getDistance(villager) <= 10.0D &&
                        ((EntityVillagerMCA)e).getProfessionForge() == ProfessionsMCA.guard)
                .forEach(e -> {
                    EntityVillagerMCA guard = (EntityVillagerMCA) e;
                    if (GuardTargeting.isGuardEnemy(guard, (EntityLivingBase) source)) {
                        guard.setAttackTarget((EntityLivingBase) source);
                    }
                });
            }
        }
    }

    private boolean isGuardFriendlyFire(Entity source, Entity target) {
        return source instanceof EntityVillagerMCA
                && target instanceof EntityVillagerMCA
                && source != target
                && ((EntityVillagerMCA) source).getProfessionForge() == ProfessionsMCA.guard
                && ((EntityVillagerMCA) target).getProfessionForge() != ProfessionsMCA.bandit;
    }

    @SubscribeEvent
    public void onItemToss(ItemTossEvent event) {
        ItemStack stack = event.getEntityItem().getItem();
        if (stack.getItem() instanceof ItemBaby) {
            NBTTagCompound tag = stack.getTagCompound();
            if (tag == null) {
                tag = new NBTTagCompound();
                stack.setTagCompound(tag);
            }
            int attempts = tag.getInteger("babyDropAttempts") + 1;
            tag.setInteger("babyDropAttempts", attempts);
            if (event.getPlayer() != null) {
                mca.advancement.MCACriterionTriggers.triggerBabyDropped(event.getPlayer(), attempts);
                int messageIndex = ((attempts - 1) % 3) + 1;
                event.getPlayer().sendMessage(new TextComponentTranslation("item.mca.baby.no_drop/" + messageIndex));
            }
            event.getPlayer().addItemStackToInventory(stack);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onPlaceEvent(BlockEvent.PlaceEvent event) {
        int x = event.getPos().getX();
        int y = event.getPos().getY();
        int z = event.getPos().getZ();
        Block placedBlock = event.getPlacedBlock().getBlock();

        if (placedBlock == Blocks.FIRE && event.getWorld().getBlockState(new BlockPos(x, y - 1, z)).getBlock() == Blocks.EMERALD_BLOCK) {
            int totemsFound = 0;

            // Check on +/- X and Z for at least 3 totems on fire.
            for (int i = 0; i < 4; i++) {
                int dX = 0;
                int dZ = 0;

                if (i == 0 || i == 2) dX = -3;
                else dZ = 3;

                // Scan upwards to ensure it's obsidian, and on fire.
                for (int j = -1; j < 2; j++) {
                    Block block = event.getWorld().getBlockState(new BlockPos(x + dX, y + j, z + dZ)).getBlock();
                    if (block != Blocks.OBSIDIAN && block != Blocks.FIRE) break;

                    // If we made it up to 1 without breaking, make sure the block is fire so that it's a lit totem.
                    if (j == 1 && block == Blocks.FIRE) totemsFound++;
                }
            }

            if (totemsFound >= 3 && !event.getWorld().isDaytime()) {
                reaperSpawnWorld = event.getWorld();
                reaperSpawnPos = new BlockPos(x + 1, y + 10, z + 1);
                reaperSummonTicks = 120; // 6 seconds

                for (int i = 0; i < 2; i++) event.getWorld().setBlockToAir(new BlockPos(x, y - i, z));
            }
        }
    }

    @SubscribeEvent
    public void onPlayerInteractEntity(PlayerInteractEvent.EntityInteract event) {
        if (event.getEntityPlayer() == null || event.getWorld().isRemote) {
            return;
        }
        CultRitual.trySummon(event.getEntityPlayer(), event.getTarget(), event.getHand());
    }

    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        // When players respawn check to see if their baby was saved in limbo. Add it back to their inventory.
        if (limbo.containsKey(event.player.getUniqueID())) {
            event.player.inventory.addItemStackToInventory(limbo.get(event.player.getUniqueID()));
            limbo.remove(event.player.getUniqueID());
        }
    }

    @SubscribeEvent
    public void onLivingDeath(LivingDeathEvent event) {
        if (!event.getEntityLiving().world.isRemote && event.getEntityLiving() instanceof EntityVillagerMCA) {
            EntityVillagerMCA villager = (EntityVillagerMCA)event.getEntityLiving();
            if (villager.get(EntityVillagerMCA.IS_INFECTED) && event.getSource().getImmediateSource() instanceof EntityZombie) {
                event.setCanceled(true);
                convertToZombieVillager(villager);
                return;
            }
        }

        if (!event.getEntityLiving().world.isRemote
                && event.getEntityLiving() instanceof mca.entity.EntityBanditMCA) {
            if (event.getSource().getTrueSource() instanceof EntityPlayer) {
                mca.adventurer.AdventurerQuestManager.onPlayerKill(
                        (EntityPlayer) event.getSource().getTrueSource(),
                        (mca.entity.EntityBanditMCA) event.getEntityLiving());
            } else if (event.getSource().getTrueSource() instanceof EntityVillagerMCA) {
                // 冒险者自身击杀强盗时也能推进追捕/剧情任务
                mca.adventurer.AdventurerQuestManager.onAdventurerKill(
                        (EntityVillagerMCA) event.getSource().getTrueSource(),
                        (mca.entity.EntityBanditMCA) event.getEntityLiving());
            }
        }

        if (!event.getEntityLiving().world.isRemote
                && event.getEntityLiving() instanceof mca.entity.EntityAncientCultist) {
            if (event.getSource().getTrueSource() instanceof EntityPlayer) {
                mca.adventurer.AdventurerQuestManager.onPlayerKillCultist(
                        (EntityPlayer) event.getSource().getTrueSource());
            } else if (event.getSource().getTrueSource() instanceof EntityVillagerMCA) {
                mca.adventurer.AdventurerQuestManager.onAdventurerKillCultist(
                        (EntityVillagerMCA) event.getSource().getTrueSource());
            }
        }

        // If a player dies while holding a baby, remember it until they respawn.
        if (event.getEntityLiving() instanceof EntityPlayer) {
            EntityPlayer player = (EntityPlayer)event.getEntityLiving();
            Optional<ItemStack> babyStack = player.inventory.mainInventory.stream().filter(s -> s.getItem() instanceof ItemBaby).findFirst();
            babyStack.ifPresent(s -> limbo.put(player.getUniqueID(), babyStack.get()));
        }
    }

    @SubscribeEvent
    public void onLivingSetTarget(LivingSetAttackTargetEvent event) {
        // Mobs shouldn't attack infected villagers. Account for this when they attempt to set their target.
        if (event.getEntityLiving() instanceof EntityMob && event.getTarget() instanceof EntityVillagerMCA) {
            EntityMob mob = (EntityMob) event.getEntityLiving();
            EntityVillagerMCA target = (EntityVillagerMCA) event.getTarget();

            if (target.get(EntityVillagerMCA.IS_INFECTED)) {
                mob.setAttackTarget(null);
            }
        }
    }

    @SubscribeEvent
    public void onPlaySoundAtEntityEvent(PlaySoundAtEntityEvent event) {
        // Cancel all villager sounds. We unfortunately cannot control on a per entity basis as getEntity() always returns null.
        if (FMLCommonHandler.instance().getEffectiveSide() != Side.CLIENT) return;
        try {
            event.setCanceled("minecraft".equals(event.getSound().getSoundName().getNamespace())
                    && event.getSound().getSoundName().getPath().contains("villager"));
        } catch (NullPointerException e) {
            // throw out potential NPEs due to bad event data. some of these have been reported
        }
    }

    private void removeCarpetCollisions(GetCollisionBoxesEvent event) {
        AxisAlignedBB query = event.getAabb();
        World world = event.getWorld();
        int minX = MathHelper.floor(query.minX) - 1;
        int maxX = MathHelper.ceil(query.maxX) + 1;
        int minY = MathHelper.floor(query.minY) - 1;
        int maxY = MathHelper.ceil(query.maxY) + 1;
        int minZ = MathHelper.floor(query.minZ) - 1;
        int maxZ = MathHelper.ceil(query.maxZ) + 1;

        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (world.isBlockLoaded(pos)) {
                        AxisAlignedBB carpetBox = MCACollisionUtil.getPassableCarpetCollisionBox(world, pos);
                        if (carpetBox == null) {
                            continue;
                        }

                        event.getCollisionBoxesList().removeIf(box -> MCACollisionUtil.isSameBox(box, carpetBox));
                    }
                }
            }
        }
    }

    private void convertToZombieVillager(EntityVillagerMCA villager) {
        World world = villager.world;
        EntityZombieVillagerMCA zombie = new EntityZombieVillagerMCA(world);
        zombie.copyLocationAndAnglesFrom(villager);
        zombie.onInitialSpawn(world.getDifficultyForLocation(new BlockPos(zombie)), null);
        zombie.copyMCADataFrom(villager);
        zombie.setNoAI(villager.isAIDisabled());

        world.removeEntity(villager);
        world.spawnEntity(zombie);
        world.playEvent(null, 1026, zombie.getPosition(), 0);
    }
}
