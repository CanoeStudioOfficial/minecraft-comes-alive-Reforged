package mca.entity.ai;

import mca.compat.RetroFutureCompat;
import mca.compat.TConstructCompat;
import mca.entity.EntityVillagerMCA;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.Optional;

/**
 * 26.2 RangedWeaponHelper 的 1.12.2 移植：弓箭/弩手持检测、抛物线求解与视线轨迹检查。
 */
public final class RangedWeaponHelper {
    public static final int GUARD_ATTACK_RANGE = 15;
    private static final double BOW_TARGET_HEIGHT_FRACTION = 0.5D;
    public static final float BOW_PROJECTILE_SPEED = 1.6F;
    public static final float CROSSBOW_PROJECTILE_SPEED = 1.75F;
    public static final float BOW_INACCURACY = 3.0F;
    private static final double ARROW_AIR_DRAG = 0.99D;
    private static final double ARROW_GRAVITY = 0.05D;
    private static final int TRAJECTORY_SOLVER_ITERATIONS = 32;
    private static final int MAX_TRAJECTORY_TICKS = 80;

    private RangedWeaponHelper() {
    }

    public static float crossbowInaccuracy(EnumDifficulty difficulty) {
        return difficulty == EnumDifficulty.NORMAL ? 4.0F : 14.0F - difficulty.getId() * 4.0F;
    }

    public static final class BowShot {
        public final Vec3d direction;
        public final double flightTicks;

        public BowShot(Vec3d direction, double flightTicks) {
            this.direction = direction;
            this.flightTicks = flightTicks;
        }
    }

    public static Optional<BowShot> solveBowShot(Vec3d launchPosition, Vec3d targetBasePosition,
                                                  double targetHeight, Vec3d observedTargetVelocity) {
        return solveArrowShot(launchPosition, targetBasePosition, targetHeight,
                observedTargetVelocity, BOW_PROJECTILE_SPEED);
    }

    public static Optional<BowShot> solveArrowShot(Vec3d launchPosition, Vec3d targetBasePosition,
                                                    double targetHeight, Vec3d observedTargetVelocity,
                                                    float projectileSpeed) {
        if (!isFinite(launchPosition) || !isFinite(targetBasePosition) || !isFinite(observedTargetVelocity)
                || Double.isNaN(targetHeight) || targetHeight <= 0.0D
                || Float.isNaN(projectileSpeed) || projectileSpeed <= 0.0F) {
            return Optional.empty();
        }
        Vec3d motion = observedTargetVelocity.length() > 0.6D
                ? observedTargetVelocity.normalize().scale(0.6D) : observedTargetVelocity;
        Vec3d offset = targetBasePosition.add(0.0D, targetHeight * BOW_TARGET_HEIGHT_FRACTION, 0.0D)
                .subtract(launchPosition);
        for (int tick = 1; tick <= MAX_TRAJECTORY_TICKS; tick++) {
            if (requiredLaunchVelocity(offset, motion, tick).length()
                    > projectileSpeed) {
                continue;
            }
            double lower = tick - 1;
            double upper = tick;
            for (int iteration = 0; iteration < TRAJECTORY_SOLVER_ITERATIONS; iteration++) {
                double middle = (lower + upper) * 0.5D;
                if (requiredLaunchVelocity(offset, motion, middle).length() > projectileSpeed) {
                    lower = middle;
                } else {
                    upper = middle;
                }
            }
            return Optional.of(new BowShot(requiredLaunchVelocity(offset, motion, upper), upper));
        }
        return Optional.empty();
    }

    private static Vec3d requiredLaunchVelocity(Vec3d offset, Vec3d motion, double ticks) {
        int wholeTicks = (int) ticks;
        double fraction = ticks - wholeTicks;
        double dragSum = (1.0D - Math.pow(ARROW_AIR_DRAG, wholeTicks)) / (1.0D - ARROW_AIR_DRAG)
                + fraction * Math.pow(ARROW_AIR_DRAG, wholeTicks);
        double gravityDrop = ARROW_GRAVITY * (ticks - dragSum) / (1.0D - ARROW_AIR_DRAG);
        return offset.add(motion.scale(ticks)).add(0.0D, gravityDrop, 0.0D).scale(1.0D / dragSum);
    }

    private static boolean isFinite(Vec3d vector) {
        return vector != null && isFinite(vector.x) && isFinite(vector.y) && isFinite(vector.z);
    }

    private static boolean isFinite(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }

    public static Vec3d observedTargetVelocity(EntityLivingBase target) {
        double dy = target.onGround ? 0.0D : target.motionY;
        return new Vec3d(target.posX - target.prevPosX, dy, target.posZ - target.prevPosZ);
    }

    public static boolean hasClearBowTrajectory(EntityLivingBase shooter, Vec3d launchPosition, BowShot shot) {
        return hasClearArrowTrajectory(shooter, launchPosition, shot, BOW_PROJECTILE_SPEED);
    }

    public static boolean hasClearArrowTrajectory(EntityLivingBase shooter, Vec3d launchPosition, BowShot shot,
                                                   float projectileSpeed) {
        if (shooter == null || shooter.world == null || shot == null) {
            return false;
        }
        World world = shooter.world;
        Vec3d position = launchPosition;
        Vec3d velocity = shot.direction.normalize().scale(projectileSpeed);
        int ticks = (int) Math.ceil(shot.flightTicks);
        for (int tick = 0; tick < ticks; tick++) {
            double fraction = Math.min(1.0D, shot.flightTicks - tick);
            Vec3d next = position.add(velocity.scale(fraction));
            if (!isChunkLoaded(world, next)) {
                return false;
            }
            RayTraceResult hit = world.rayTraceBlocks(position, next, false, true, false);
            if (hit != null && hit.typeOfHit != RayTraceResult.Type.MISS) {
                return false;
            }
            position = next;
            velocity = velocity.scale(ARROW_AIR_DRAG).add(0.0D, -ARROW_GRAVITY, 0.0D);
        }
        return true;
    }

    private static boolean isChunkLoaded(World world, Vec3d position) {
        BlockPos pos = new BlockPos(position);
        return world.isBlockLoaded(pos);
    }

    public static boolean canShootBowFrom(EntityLivingBase shooter, Vec3d feetPosition, EntityLivingBase target) {
        EnumHand hand = getBowHoldingHand(shooter);
        if (hand == null) {
            return false;
        }
        if (!canPredictBowTrajectory(shooter, shooter.getHeldItem(hand))) {
            return true;
        }
        Vec3d launch = feetPosition.add(0.0D, shooter.getEyeHeight() - 0.1D, 0.0D);
        Optional<BowShot> shot = solveBowShot(launch, target.getPositionVector(), target.height,
                observedTargetVelocity(target));
        return shot.isPresent() && hasClearBowTrajectory(shooter, launch, shot.get());
    }

    public static boolean canShootCrossbowFrom(EntityLivingBase shooter, Vec3d feetPosition, EntityLivingBase target) {
        EnumHand hand = getCrossbowHoldingHand(shooter);
        if (hand == null) {
            return false;
        }
        if (!shooter.isInWater()) {
            return true;
        }
        Vec3d launch = feetPosition.add(0.0D, shooter.getEyeHeight() - 0.1D, 0.0D);
        Optional<BowShot> shot = solveArrowShot(launch,
                target.getPositionVector().add(0.0D, target.height * 0.2D, 0.0D),
                target.height, observedTargetVelocity(target), CROSSBOW_PROJECTILE_SPEED);
        return shot.isPresent() && hasClearArrowTrajectory(shooter, launch, shot.get(), CROSSBOW_PROJECTILE_SPEED);
    }

    public static boolean canShootFrom(EntityLivingBase shooter, Vec3d feetPosition, EntityLivingBase target) {
        if (getCrossbowHoldingHand(shooter) != null) {
            return canShootCrossbowFrom(shooter, feetPosition, target);
        }
        return canShootBowFrom(shooter, feetPosition, target);
    }

    public static boolean canPredictBowTrajectory(EntityLivingBase shooter, ItemStack weapon) {
        return !shooter.isInWater() && weapon != null && weapon.getItem().getClass() == ItemBow.class;
    }

    public static boolean isHoldingSupportedWeapon(EntityLivingBase entity) {
        return getWeaponHoldingHand(entity) != null;
    }

    @Nullable
    public static EnumHand getWeaponHoldingHand(EntityLivingBase entity) {
        EnumHand crossbowHand = getCrossbowHoldingHand(entity);
        return crossbowHand != null ? crossbowHand : getBowHoldingHand(entity);
    }

    @Nullable
    public static EnumHand getBowHoldingHand(EntityLivingBase entity) {
        if (entity == null) {
            return null;
        }
        if (entity.getHeldItemMainhand().getItem() instanceof ItemBow) {
            return EnumHand.MAIN_HAND;
        }
        if (entity.getHeldItemOffhand().getItem() instanceof ItemBow) {
            return EnumHand.OFF_HAND;
        }
        return null;
    }

    @Nullable
    public static EnumHand getCrossbowHoldingHand(EntityLivingBase entity) {
        if (entity == null) {
            return null;
        }
        if (isCrossbow(entity.getHeldItemMainhand())) {
            return EnumHand.MAIN_HAND;
        }
        if (isCrossbow(entity.getHeldItemOffhand())) {
            return EnumHand.OFF_HAND;
        }
        return null;
    }

    public static boolean isCrossbow(ItemStack stack) {
        return !stack.isEmpty() && (TConstructCompat.isCrossbow(stack) || RetroFutureCompat.isCrossbow(stack));
    }

    public static double getAttackRangeSquared(EntityLivingBase entity, double maximumRangeSquared) {
        EnumHand hand = getWeaponHoldingHand(entity);
        return hand == null ? 0.0D : getAttackRangeSquared(entity, hand, maximumRangeSquared);
    }

    public static double getAttackRangeSquared(EntityLivingBase entity, EnumHand hand) {
        return getAttackRangeSquared(entity, hand, GUARD_ATTACK_RANGE * GUARD_ATTACK_RANGE);
    }

    public static double getAttackRangeSquared(EntityLivingBase entity, EnumHand hand, double maximumRangeSquared) {
        return Math.min(maximumRangeSquared, 225.0D);
    }

    public static boolean isFlyingTargetAboveRange(EntityLivingBase shooter, EntityLivingBase target, double attackRangeSquared) {
        double height = target.posY - shooter.posY;
        boolean flying = target instanceof net.minecraft.entity.monster.EntityGhast
                || target instanceof net.minecraft.entity.monster.EntityBlaze
                || target instanceof net.minecraft.entity.monster.EntityVex
                || target instanceof net.minecraft.entity.boss.EntityDragon
                || target instanceof net.minecraft.entity.EntityLiving
                && ((net.minecraft.entity.EntityLiving) target).getNavigator() instanceof net.minecraft.pathfinding.PathNavigateFlying
                || target instanceof net.minecraft.entity.passive.EntityBat;
        return attackRangeSquared > 0.0D && flying && height > 0.0D && height * height > attackRangeSquared;
    }

    public static boolean isValidAttackTarget(EntityLivingBase entity, @Nullable EntityLivingBase target) {
        return target != null && target.isEntityAlive() && target.world == entity.world
                && target != entity && !(target instanceof EntityVillagerMCA
                && ((EntityVillagerMCA) target).getProfessionForge() != mca.core.minecraft.ProfessionsMCA.bandit
                && entity instanceof EntityVillagerMCA
                && ((EntityVillagerMCA) entity).getProfessionForge() == mca.core.minecraft.ProfessionsMCA.guard);
    }
}
