package mca.entity.ai.pathfinding;

import net.minecraft.util.math.MathHelper;

import javax.annotation.Nullable;

/**
 * 26.2 StairSpinDiagnostics 的 1.12.2 移植：检测楼梯上原地打转并在导航层重置路径。
 */
final class StairSpinDiagnostics {
    private static final double MAX_LOCAL_TRAVEL_SQR = 0.49D;
    private static final long WINDOW_TICKS = 60L;
    private static final long MIN_SPIN_TICKS = 8L;
    private static final double SPIN_DEGREES = 270.0D;
    private static final long REPORT_COOLDOWN_TICKS = 100L;
    private static final long STAIR_CONTACT_GRACE_TICKS = 10L;

    private boolean observing;
    private double anchorX;
    private double anchorZ;
    private float previousYaw;
    private float previousBodyYaw;
    private double rotationDegrees;
    private double bodyRotationDegrees;
    private long windowStart;
    private long lastReportedAt = -REPORT_COOLDOWN_TICKS;
    private long lastStairContact = -STAIR_CONTACT_GRACE_TICKS - 1L;

    static final class SpinEvent {
        final String source;
        final double rotationDegrees;
        final long ticks;
        final double anchorX;
        final double anchorZ;

        SpinEvent(String source, double rotationDegrees, long ticks, double anchorX, double anchorZ) {
            this.source = source;
            this.rotationDegrees = rotationDegrees;
            this.ticks = ticks;
            this.anchorX = anchorX;
            this.anchorZ = anchorZ;
        }
    }

    @Nullable
    SpinEvent sample(long tick, boolean inObservedTerrain, double x, double z, float yaw, float bodyYaw) {
        if (inObservedTerrain) {
            lastStairContact = tick;
        } else if (tick < lastStairContact || tick - lastStairContact > STAIR_CONTACT_GRACE_TICKS) {
            observing = false;
            return null;
        }

        double dx = x - anchorX;
        double dz = z - anchorZ;
        if (!observing || tick < windowStart || tick - windowStart > WINDOW_TICKS
                || dx * dx + dz * dz > MAX_LOCAL_TRAVEL_SQR) {
            restart(tick, x, z, yaw, bodyYaw);
            return null;
        }

        rotationDegrees += Math.abs(MathHelper.wrapDegrees(yaw - previousYaw));
        bodyRotationDegrees += Math.abs(MathHelper.wrapDegrees(bodyYaw - previousBodyYaw));
        previousYaw = yaw;
        previousBodyYaw = bodyYaw;
        long elapsedTicks = tick - windowStart;
        if (elapsedTicks >= MIN_SPIN_TICKS
                && (rotationDegrees >= SPIN_DEGREES || bodyRotationDegrees >= SPIN_DEGREES)
                && tick - lastReportedAt >= REPORT_COOLDOWN_TICKS) {
            boolean movementSpin = rotationDegrees >= SPIN_DEGREES;
            SpinEvent spin = new SpinEvent(movementSpin ? "movement" : "body",
                    movementSpin ? rotationDegrees : bodyRotationDegrees, elapsedTicks, anchorX, anchorZ);
            lastReportedAt = tick;
            restart(tick, x, z, yaw, bodyYaw);
            return spin;
        }
        return null;
    }

    private void restart(long tick, double x, double z, float yaw, float bodyYaw) {
        observing = true;
        anchorX = x;
        anchorZ = z;
        previousYaw = yaw;
        previousBodyYaw = bodyYaw;
        rotationDegrees = 0.0D;
        bodyRotationDegrees = 0.0D;
        windowStart = tick;
    }
}
