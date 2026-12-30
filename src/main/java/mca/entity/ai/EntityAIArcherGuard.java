package mca.entity.ai;

import mca.compat.RetroFutureCompat;
import mca.compat.TConstructCompat;
import mca.entity.EntityVillagerMCA;
import mca.util.RangedWeaponUtil;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.RandomPositionGenerator;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.Optional;

/**
 * 26.2 ArcherMovementTask / BowTask / ExtendedCrossbowAttackTask / RangedCombatPositioning 的 1.12.2 整合移植。
 * 包含 RangedCombatState 状态机、地形感知横移、抛物线/阻挡重定位、移动射击对齐和弩蓄力攻击。
 */
public class EntityAIArcherGuard extends EntityAIBase {
    private static final double KITE_SPEED = 0.85D;
    private static final double EMERGENCY_SPEED = 0.9D;
    private static final double APPROACH_SPEED = 0.75D;
    private static final double EMERGENCY_DISTANCE_SQUARED = 12.25D;
    private static final double KITE_ENTER_DISTANCE_SQUARED = 36.0D;
    private static final double KITE_EXIT_DISTANCE_SQUARED = 81.0D;
    private static final double KITE_SPEED_MODIFIER = 1.1D;
    private static final double STRAFE_SPEED_MODIFIER = 1.0D;
    private static final int LOST_SIGHT_CANCEL_TICKS = 60;
    private static final int VISIBLE_TICKS_BEFORE_STRAFE = 20;
    private static final int REPOSITION_INTERVAL_TICKS = 10;
    private static final int REPOSITION_COOLDOWN_TICKS = 12;
    private static final int RECOVER_TICKS = 8;
    private static final int DANGER_DISTANCE_SQUARED = 225;
    private static final float SHOT_YAW_TOLERANCE = 15.0F;
    private static final float MAX_HEAD_YAW_OFFSET = 75.0F;
    private static final int AIM_TIMEOUT_TICKS = 60;

    private final EntityVillagerMCA archer;
    private final double moveSpeed;
    private final int attackCooldown;
    private final float maxAttackDistance;
    private final float maxAttackDistanceSquared;

    private EntityLivingBase attackTarget;
    private RangedCombatState state = RangedCombatState.HOLD;
    private int attackTime = -1;
    private int seeTime;
    private int repathCooldown;
    private int repositionCooldown;
    private int strafingTime = -1;
    private int crossbowChargeTicks;
    private int recoverTicks;
    private int aimTicks;
    private boolean strafingClockwise;
    private boolean kiting;
    private boolean shotBlocked;

    public EntityAIArcherGuard(EntityVillagerMCA archer, double moveSpeed, int attackCooldown, float maxAttackDistance) {
        this.archer = archer;
        this.moveSpeed = moveSpeed;
        this.attackCooldown = Math.max(1, attackCooldown);
        this.maxAttackDistance = maxAttackDistance;
        this.maxAttackDistanceSquared = maxAttackDistance * maxAttackDistance;
        this.setMutexBits(3);
    }

    @Override
    public boolean shouldExecute() {
        EntityLivingBase target = this.archer.getAttackTarget();
        if (!isValidTarget(target)) {
            return false;
        }
        this.attackTarget = target;
        return isRangedWeaponInMainhand();
    }

    @Override
    public boolean shouldContinueExecuting() {
        return isValidTarget(this.archer.getAttackTarget()) && isRangedWeaponInMainhand();
    }

    @Override
    public void startExecuting() {
        super.startExecuting();
        clearRangedState(false);
        setState(RangedCombatState.HOLD);
    }

    @Override
    public void resetTask() {
        super.resetTask();
        this.attackTarget = null;
        this.attackTime = -1;
        this.seeTime = 0;
        this.repathCooldown = 0;
        this.repositionCooldown = 0;
        this.strafingTime = -1;
        this.crossbowChargeTicks = 0;
        this.recoverTicks = 0;
        this.aimTicks = 0;
        this.kiting = false;
        this.shotBlocked = false;
        setState(RangedCombatState.HOLD);
        clearRangedState(true);
        this.archer.getNavigator().clearPath();
    }

    @Override
    public void updateTask() {
        EntityLivingBase target = this.archer.getAttackTarget();
        if (!isValidTarget(target)) {
            this.archer.setAttackTarget(null);
            clearRangedState(true);
            setState(RangedCombatState.HOLD);
            return;
        }

        this.attackTarget = target;
        double distanceSquared = this.archer.getDistanceSq(target.posX, target.getEntityBoundingBox().minY, target.posZ);
        boolean canSee = this.archer.getEntitySenses().canSee(target);
        updateSeeTime(canSee);
        tickCooldowns();
        updateAimTime(canSee, distanceSquared);
        updateMovement(target, distanceSquared, canSee);

        ItemStack weapon = this.archer.getHeldItemMainhand();
        if (TConstructCompat.isCrossbow(weapon) || RetroFutureCompat.isCrossbow(weapon)) {
            updateCrossbowAttack(target, weapon, distanceSquared, canSee);
        } else {
            updateBowAttack(target, distanceSquared, canSee);
        }
    }

    private void tickCooldowns() {
        if (this.repathCooldown > 0) {
            this.repathCooldown--;
        }
        if (this.repositionCooldown > 0) {
            this.repositionCooldown--;
        }
        if (this.attackTime > 0) {
            this.attackTime--;
        }
        if (this.recoverTicks > 0) {
            this.recoverTicks--;
        }
    }

    private void updateAimTime(boolean canSee, double distanceSquared) {
        if (canSee && distanceSquared <= this.maxAttackDistanceSquared) {
            this.aimTicks++;
        } else {
            this.aimTicks = 0;
        }
    }

    private void setState(RangedCombatState state) {
        this.state = state == null ? RangedCombatState.HOLD : state;
        this.archer.setRangedCombatState(this.state);
    }

    private void updateMovement(EntityLivingBase target, double distanceSquared, boolean canSee) {
        if (this.recoverTicks > 0) {
            setState(RangedCombatState.RECOVER);
            this.archer.getLookHelper().setLookPositionWithEntity(target, 30.0F, 30.0F);
            return;
        }

        if (distanceSquared < EMERGENCY_DISTANCE_SQUARED) {
            setState(RangedCombatState.EMERGENCY_FLEE);
            this.kiting = true;
            this.strafingTime = -1;
            this.archer.resetActiveHand();
            moveAwayFrom(target, EMERGENCY_SPEED);
            return;
        }

        boolean shootable = distanceSquared <= this.maxAttackDistanceSquared
                && canSee && RangedWeaponHelper.canShootFrom(this.archer,
                new Vec3d(this.archer.posX, this.archer.posY, this.archer.posZ), target);
        if (canSee && !shootable && this.repositionCooldown <= 0 && !RangedWeaponHelper.isFlyingTargetAboveRange(
                this.archer, target, this.maxAttackDistanceSquared)) {
            setState(RangedCombatState.REPOSITION);
            this.shotBlocked = true;
            this.strafingTime = -1;
            repositionForShot(target);
            return;
        }
        this.shotBlocked = false;

        boolean shouldKite = distanceSquared < (this.kiting ? KITE_EXIT_DISTANCE_SQUARED : KITE_ENTER_DISTANCE_SQUARED);
        if (shouldKite) {
            setState(RangedCombatState.KITE);
            this.kiting = true;
            this.strafingTime = -1;
            moveAwayFrom(target, KITE_SPEED);
            return;
        }

        this.kiting = false;

        if (distanceSquared > this.maxAttackDistanceSquared || this.seeTime < -10) {
            setState(RangedCombatState.APPROACH);
            this.strafingTime = -1;
            if (this.repathCooldown <= 0 || this.archer.getNavigator().noPath()) {
                this.archer.getNavigator().tryMoveToEntityLiving(target, APPROACH_SPEED);
                this.repathCooldown = REPOSITION_INTERVAL_TICKS;
            }
            this.archer.getLookHelper().setLookPositionWithEntity(target, 30.0F, 30.0F);
            return;
        }

        if (canSee && this.seeTime >= VISIBLE_TICKS_BEFORE_STRAFE) {
            setState(RangedCombatState.STRAFE);
            this.archer.getNavigator().clearPath();
            strafeAround(target, distanceSquared);
        } else {
            setState(RangedCombatState.HOLD);
            this.archer.getNavigator().clearPath();
            this.archer.getLookHelper().setLookPositionWithEntity(target, 30.0F, 30.0F);
        }
    }

    private void updateBowAttack(EntityLivingBase target, double distanceSquared, boolean canSee) {
        this.crossbowChargeTicks = 0;
        EnumHand hand = RangedWeaponHelper.getBowHoldingHand(this.archer);
        if (hand == null) {
            hand = EnumHand.MAIN_HAND;
        }

        if (this.attackTime > 0) {
            this.archer.resetActiveHand();
            this.archer.setChargingRangedWeapon(false);
            return;
        }

        if (this.archer.isHandActive()) {
            if (this.state == RangedCombatState.EMERGENCY_FLEE || this.state == RangedCombatState.RECOVER) {
                this.archer.resetActiveHand();
                this.archer.setChargingRangedWeapon(false);
                this.aimTicks = 0;
                return;
            }
            this.archer.setChargingRangedWeapon(true);
            if (!canSee && this.seeTime < -LOST_SIGHT_CANCEL_TICKS) {
                this.archer.resetActiveHand();
                this.archer.setChargingRangedWeapon(false);
                this.aimTicks = 0;
            } else if (canSee && this.archer.getItemInUseMaxCount() >= 20
                    && isAlignedForMovingShot(target)
                    && (this.state != RangedCombatState.EMERGENCY_FLEE
                    && (this.state != RangedCombatState.REPOSITION || this.aimTicks > 10))
                    && RangedWeaponHelper.canShootFrom(this.archer,
                    new Vec3d(this.archer.posX, this.archer.posY, this.archer.posZ), target)) {
                int useTicks = this.archer.getItemInUseMaxCount();
                this.archer.resetActiveHand();
                this.archer.setChargingRangedWeapon(false);
                this.archer.attackEntityWithRangedAttack(target, ItemBow.getArrowVelocity(useTicks));
                this.attackTime = this.attackCooldown;
                this.recoverTicks = RECOVER_TICKS;
                this.repositionCooldown = REPOSITION_COOLDOWN_TICKS;
                this.aimTicks = 0;
                setState(RangedCombatState.RECOVER);
            } else if (this.aimTicks > AIM_TIMEOUT_TICKS && this.state == RangedCombatState.STRAFE) {
                this.archer.resetActiveHand();
                this.archer.setChargingRangedWeapon(false);
                this.aimTicks = 0;
            }

            return;
        }

        this.archer.setChargingRangedWeapon(false);
        if (this.state.permitsDrawing() && canSee && distanceSquared <= this.maxAttackDistanceSquared
                && this.attackTime <= 0 && this.recoverTicks <= 0
                && RangedWeaponHelper.canShootFrom(this.archer,
                new Vec3d(this.archer.posX, this.archer.posY, this.archer.posZ), target)) {
            this.archer.setActiveHand(hand);
        }
    }

    private void updateCrossbowAttack(EntityLivingBase target, ItemStack weapon, double distanceSquared, boolean canSee) {
        this.archer.resetActiveHand();

        if (this.attackTime > 0) {
            clearRangedState(false);
            return;
        }

        if (this.kiting || this.recoverTicks > 0 || !canSee || distanceSquared > this.maxAttackDistanceSquared
                || !this.state.permitsDrawing()
                || !RangedWeaponHelper.canShootFrom(this.archer,
                new Vec3d(this.archer.posX, this.archer.posY, this.archer.posZ), target)) {
            clearRangedState(false);
            return;
        }

        this.archer.setChargingRangedWeapon(true);
        this.crossbowChargeTicks++;
        if (this.crossbowChargeTicks >= 20) {
            TConstructCompat.setCrossbowLoaded(weapon, false);
            RetroFutureCompat.setCrossbowLoaded(weapon, false);
            this.archer.attackEntityWithRangedAttack(target, 1.0F);
            this.archer.resetActiveHand();
            this.archer.setSwingingArms(false);
            this.archer.setChargingRangedWeapon(false);
            this.crossbowChargeTicks = 0;
            this.attackTime = this.attackCooldown + 10;
            this.recoverTicks = RECOVER_TICKS;
            this.repositionCooldown = REPOSITION_COOLDOWN_TICKS;
            setState(RangedCombatState.RECOVER);
        }
    }

    private void clearRangedState(boolean clearTarget) {
        this.crossbowChargeTicks = 0;
        this.archer.setSwingingArms(false);
        this.archer.setChargingRangedWeapon(false);
        this.archer.resetActiveHand();

        ItemStack weapon = this.archer.getHeldItemMainhand();
        if (TConstructCompat.isCrossbow(weapon)) {
            TConstructCompat.setCrossbowLoaded(weapon, false);
        }
        if (RetroFutureCompat.isCrossbow(weapon)) {
            RetroFutureCompat.setCrossbowLoaded(weapon, false);
        }

        if (clearTarget) {
            this.attackTarget = null;
        }
    }

    private void repositionForShot(EntityLivingBase target) {
        this.archer.getLookHelper().setLookPositionWithEntity(target, 30.0F, 30.0F);
        if (this.repathCooldown > 0 && !this.archer.getNavigator().noPath()) {
            return;
        }
        for (int attempt = 0; attempt < 6; attempt++) {
            Vec3d candidate = RandomPositionGenerator.findRandomTarget(this.archer, 8, 4);
            if (candidate == null) {
                continue;
            }
            if (RangedWeaponHelper.canShootFrom(this.archer,
                    new Vec3d(candidate.x, candidate.y, candidate.z), target)
                    && this.archer.getNavigator().tryMoveToXYZ(candidate.x, candidate.y, candidate.z, APPROACH_SPEED)) {
                this.repathCooldown = REPOSITION_INTERVAL_TICKS;
                this.repositionCooldown = REPOSITION_COOLDOWN_TICKS;
                return;
            }
        }
        this.repositionCooldown = 5;
    }

    private void moveAwayFrom(EntityLivingBase target, double speed) {
        this.archer.faceEntity(target, 30.0F, 30.0F);

        if (this.repathCooldown <= 0 || this.archer.getNavigator().noPath()) {
            Vec3d targetPos = new Vec3d(target.posX, target.posY, target.posZ);
            Vec3d away = findUsefulAwayPosition(target, targetPos);

            if (away != null && this.archer.getNavigator().tryMoveToXYZ(away.x, away.y, away.z, speed)) {
                this.repathCooldown = REPOSITION_INTERVAL_TICKS;
                return;
            }

            this.repathCooldown = 4;
        }

        float right = this.strafingClockwise ? 0.45F : -0.45F;
        if (this.archer.getMoveHelper() instanceof MCAMoveHelper) {
            ((MCAMoveHelper) this.archer.getMoveHelper()).strafe(-0.5F, right, KITE_SPEED_MODIFIER);
        } else {
            this.archer.getMoveHelper().strafe(-0.5F, right);
        }
        if (this.archer.getRNG().nextInt(20) == 0) {
            this.strafingClockwise = !this.strafingClockwise;
        }
    }

    private Vec3d findUsefulAwayPosition(EntityLivingBase target, Vec3d targetPos) {
        double currentDistance = this.archer.getDistanceSq(target.posX, target.getEntityBoundingBox().minY, target.posZ);

        for (int i = 0; i < 4; i++) {
            Vec3d away = RandomPositionGenerator.findRandomTargetBlockAwayFrom(this.archer, 12, 5, targetPos);
            if (away != null && away.squareDistanceTo(target.posX, target.posY, target.posZ) > currentDistance + 1.0D) {
                return away;
            }
        }

        return null;
    }

    private void strafeAround(EntityLivingBase target, double distanceSquared) {
        this.strafingTime++;

        if (this.strafingTime >= 20) {
            if (this.archer.getRNG().nextFloat() < 0.3F) {
                this.strafingClockwise = !this.strafingClockwise;
            }

            this.strafingTime = 0;
        }

        float forward = distanceSquared > this.maxAttackDistanceSquared * 0.75F ? 0.4F : 0.0F;
        float right = this.strafingClockwise ? 0.45F : -0.45F;
        if (this.archer.getMoveHelper() instanceof MCAMoveHelper) {
            ((MCAMoveHelper) this.archer.getMoveHelper()).strafe(forward, right, STRAFE_SPEED_MODIFIER);
        } else {
            this.archer.getMoveHelper().strafe(forward, right);
        }
        this.archer.faceEntity(target, 30.0F, 30.0F);
    }

    private void updateSeeTime(boolean canSee) {
        boolean hadLineOfSight = this.seeTime > 0;
        if (canSee != hadLineOfSight) {
            this.seeTime = 0;
        }

        if (canSee) {
            this.seeTime++;
        } else {
            this.seeTime--;
        }
    }

    /** 26.2 BowTask.isAlignedForMovingShot：移动中只允许在朝向对准目标时放箭。 */
    private boolean isAlignedForMovingShot(EntityLivingBase target) {
        if (this.archer.getNavigator().noPath()) {
            return true;
        }
        double deltaX = target.posX - this.archer.posX;
        double deltaZ = target.posZ - this.archer.posZ;
        if (Math.abs(deltaX) <= 1.0E-5D && Math.abs(deltaZ) <= 1.0E-5D) {
            return true;
        }
        float targetYaw = (float) Math.toDegrees(Math.atan2(deltaZ, deltaX)) - 90.0F;
        float headDiff = MathHelper.wrapDegrees(targetYaw - this.archer.rotationYawHead);
        float bodyDiff = MathHelper.wrapDegrees(targetYaw - this.archer.renderYawOffset);
        return Math.abs(headDiff) <= SHOT_YAW_TOLERANCE && Math.abs(bodyDiff) <= MAX_HEAD_YAW_OFFSET;
    }

    private boolean isRangedWeaponInMainhand() {
        return RangedWeaponUtil.isMcaRangedWeapon(this.archer.getHeldItemMainhand());
    }

    private static boolean isValidTarget(EntityLivingBase target) {
        return target != null && target.isEntityAlive();
    }
}
