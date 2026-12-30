package mca.entity.ai;

import mca.entity.ai.pathfinding.PathNavigateGroundMCA;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityMoveHelper;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * 26.2 MCAMoveControl 的 1.12.2 移植：横移时检查地形，避免走进悬空或未计算的台阶。
 */
public class MCAMoveHelper extends EntityMoveHelper {
    private static final double MOVEMENT_EPSILON = 1.0E-6D;

    private float strafeForward;
    private float strafeRight;
    private boolean customStrafe;

    public MCAMoveHelper(EntityLiving entitylivingIn) {
        super(entitylivingIn);
    }

    public void strafe(float forwards, float right, double speedModifier) {
        if (speedModifier > 0.0D) {
            this.speed = speedModifier;
        }
        this.strafeForward = forwards;
        this.strafeRight = right;
        this.customStrafe = true;
        super.strafe(forwards, right);
    }

    public void stopStrafing() {
        if (this.action == EntityMoveHelper.Action.STRAFE) {
            this.action = EntityMoveHelper.Action.WAIT;
        }
        this.entity.setMoveForward(0.0F);
        this.entity.setMoveStrafing(0.0F);
    }

    private boolean isClimbNavigationActive() {
        return this.entity.getNavigator() instanceof PathNavigateGroundMCA
                && ((PathNavigateGroundMCA) this.entity.getNavigator()).isControllingClimbableMovement();
    }

    @Override
    public void onUpdateMoveHelper() {
        if (isClimbNavigationActive()) {
            this.action = EntityMoveHelper.Action.WAIT;
            this.entity.setAIMoveSpeed(0.0F);
            this.entity.setMoveForward(0.0F);
            this.entity.setMoveStrafing(0.0F);
            return;
        }
        if (this.action == EntityMoveHelper.Action.STRAFE && this.customStrafe) {
            tickTerrainStrafe();
            return;
        }
        super.onUpdateMoveHelper();
    }

    private void tickTerrainStrafe() {
        float baseSpeed = (float) this.entity.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getAttributeValue();
        float speed = (float) this.speed * baseSpeed;
        float forward = this.strafeForward;
        float right = this.strafeRight;
        double inputLength = Math.sqrt(forward * forward + right * right);
        double stepDistance = speed * Math.min(1.0D, inputLength);
        boolean walkable = stepDistance <= MOVEMENT_EPSILON;
        if (this.entity.onGround || !walkable) {
            double floor = StrafeTerrain.findCurrentSupport(this.entity);
            if (this.entity.onGround) {
                Vec3d landing = StrafeTerrain.findLanding(this.entity, probe(0.5D), floor);
                if (landing != null && landing.y - this.entity.posY > this.entity.stepHeight + MOVEMENT_EPSILON) {
                    this.entity.getJumpHelper().setJumping();
                }
            }
            if (!walkable) {
                walkable = StrafeTerrain.findLanding(this.entity,
                        probe(Math.max(0.0D, stepDistance)), floor) != null;
            }
        }
        this.entity.setAIMoveSpeed(speed);
        this.entity.setMoveForward(walkable ? forward : 0.0F);
        this.entity.setMoveStrafing(walkable ? right : 0.0F);
        this.action = EntityMoveHelper.Action.WAIT;
        this.customStrafe = false;
    }

    private Vec3d probe(double distance) {
        float yaw = this.entity.rotationYaw * 0.017453292F;
        double sin = MathHelper.sin(yaw);
        double cos = MathHelper.cos(yaw);
        double x = this.strafeRight * cos - this.strafeForward * sin;
        double z = this.strafeForward * cos + this.strafeRight * sin;
        double length = Math.sqrt(x * x + z * z);
        if (length <= 1.0E-6D) {
            return Vec3d.ZERO;
        }
        return new Vec3d(x / length * distance, 0.0D, z / length * distance);
    }
}
