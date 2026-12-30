package mca.entity.ai;

import mca.core.MCA;
import mca.entity.EntityVillagerMCA;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import javax.annotation.Nullable;

/**
 * Walks a grieving villager to a spot next to an occupied grave and holds a flower while mourning.
 */
public class EntityAIMournAtGrave extends EntityAIBase {
    private static final double WALK_SPEED = 0.6D;
    private static final int PATH_RETRY_INTERVAL = 40;
    private static final int MAX_PATH_FAILURES = 3;
    private static final int PATH_LOST_TIMEOUT = 100;

    private final EntityVillagerMCA villager;

    @Nullable
    private BlockPos assignedSite;
    @Nullable
    private BlockPos standingPosition;
    private boolean arrived;
    private int remainingDialogues;
    private long nextDialogueTime;
    private long nextSafetyCheckTime;
    private long nextPathAttempt;
    private int pathFailures;
    private int ticksWithoutPath;

    public EntityAIMournAtGrave(EntityVillagerMCA villagerIn) {
        this.villager = villagerIn;
        this.setMutexBits(1);
    }

    @Override
    public boolean shouldExecute() {
        if (villager.world == null || villager.world.isRemote || !MCA.getConfig().enableMourning) {
            return false;
        }
        BlockPos site = villager.getMourningSite();
        if (site == null) {
            return false;
        }
        if (Mourning.isTemporarilyBlocked(villager)) {
            return false;
        }
        long now = villager.world.getTotalWorldTime();
        if (villager.getMourningRetryAt() > now) {
            return false;
        }
        if (!villager.world.isBlockLoaded(site)) {
            return false;
        }
        if (!Mourning.isMournableTombstone(villager.world, site)) {
            Mourning.finish(villager);
            return false;
        }
        if (Mourning.isAssignedGraveUnsafe(villager)) {
            Mourning.deferUnsafe(villager);
            return false;
        }
        return true;
    }

    @Override
    public void startExecuting() {
        World world = villager.world;
        long now = world == null ? 0L : world.getTotalWorldTime();
        assignedSite = villager.getMourningSite();
        standingPosition = null;
        villager.setMourningPosition(null);
        arrived = false;
        remainingDialogues = 0;
        pathFailures = 0;
        ticksWithoutPath = 0;
        nextPathAttempt = now;
        nextSafetyCheckTime = now + 20L;
    }

    @Override
    public boolean shouldContinueExecuting() {
        if (villager.world == null || villager.world.isRemote) {
            return false;
        }
        if (!MCA.getConfig().enableMourning) {
            Mourning.finish(villager);
            return false;
        }
        BlockPos site = villager.getMourningSite();
        if (site == null || assignedSite == null || !assignedSite.equals(site)) {
            return false;
        }
        if (!villager.isEntityAlive()) {
            return false;
        }
        if (Mourning.isTemporarilyBlocked(villager)) {
            Mourning.pause(villager);
            return false;
        }
        long now = villager.world.getTotalWorldTime();
        if (villager.getMourningRetryAt() > now) {
            return false;
        }
        if (now >= nextSafetyCheckTime) {
            nextSafetyCheckTime = now + 20L;
            if (Mourning.isAssignedGraveUnsafe(villager)) {
                Mourning.deferUnsafe(villager);
                return false;
            }
        }
        if (!villager.world.isBlockLoaded(site)) {
            Mourning.retry(villager);
            return false;
        }
        if (!Mourning.isMournableTombstone(villager.world, site)) {
            Mourning.finish(villager);
            return false;
        }
        if (arrived && !EnterGraveyardTask.isWithinMourningArea(villager)) {
            Mourning.retry(villager);
            return false;
        }
        return true;
    }

    @Override
    public void updateTask() {
        World world = villager.world;
        BlockPos site = villager.getMourningSite();
        if (world == null || site == null) {
            return;
        }
        long now = world.getTotalWorldTime();

        if (!arrived) {
            Mourning.lookAtGrave(villager);
            if (EnterGraveyardTask.isWithinMourningArea(villager)) {
                arrived = true;
                standingPosition = null;
                villager.getNavigator().clearPath();
                Mourning.equipFlower(villager);
                remainingDialogues = Mourning.DIALOGUE_COUNT;
                Mourning.sendGriefChat(villager);
                nextDialogueTime = now + dialogueDelay(world);
                ticksWithoutPath = 0;
                return;
            }

            if (standingPosition == null || now >= nextPathAttempt || villager.getNavigator().noPath()) {
                if (standingPosition == null) {
                    standingPosition = EnterGraveyardTask.findStandingPosition(world, villager, site);
                    villager.setMourningPosition(standingPosition);
                }
                if (standingPosition == null) {
                    Mourning.noStandingPosition(villager);
                    return;
                }
                nextPathAttempt = now + PATH_RETRY_INTERVAL;
                boolean moving = villager.moveTowardsBlock(standingPosition, WALK_SPEED);
                if (moving) {
                    pathFailures = 0;
                } else {
                    pathFailures++;
                    if (pathFailures >= MAX_PATH_FAILURES) {
                        Mourning.unreachable(villager);
                        return;
                    }
                }
            }

            if (villager.getNavigator().noPath()) {
                ticksWithoutPath++;
                if (ticksWithoutPath >= PATH_LOST_TIMEOUT) {
                    Mourning.unreachable(villager);
                }
            } else {
                ticksWithoutPath = 0;
            }
            return;
        }

        Mourning.lookAtGrave(villager);
        if (now >= nextDialogueTime) {
            Mourning.sendGriefChat(villager);
            remainingDialogues--;
            nextDialogueTime = now + dialogueDelay(world);
            if (remainingDialogues <= 0) {
                Mourning.finish(villager);
            }
        }
    }

    @Override
    public void resetTask() {
        if (villager.world != null && !villager.world.isRemote) {
            villager.getNavigator().clearPath();
            Mourning.restorePreviousHand(villager);
        }
        assignedSite = null;
        standingPosition = null;
        villager.setMourningPosition(null);
        arrived = false;
        remainingDialogues = 0;
        pathFailures = 0;
        ticksWithoutPath = 0;
    }

    private long dialogueDelay(World world) {
        int range = Mourning.MAX_DIALOGUE_DELAY - Mourning.MIN_DIALOGUE_DELAY + 1;
        return Mourning.MIN_DIALOGUE_DELAY + world.rand.nextInt(range);
    }
}
