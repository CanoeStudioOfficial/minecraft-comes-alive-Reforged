package mca.entity.ai;

import mca.compat.RaidsBackportCompat;
import mca.core.minecraft.ProfessionsMCA;
import mca.entity.EntityVillagerMCA;
import mca.entity.EntityZombieVillagerMCA;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.IMob;

public final class GuardTargeting {
    private GuardTargeting() {
    }

    /**
     * 26.2 GuardEnemiesSensor：远程守卫优先选择可射击目标，飞行目标超出射程时暂缓锁定。
     */
    public static boolean isPreferredRangedTarget(EntityVillagerMCA guard, EntityLivingBase target) {
        if (!isGuardEnemy(guard, target) || !RangedWeaponHelper.isValidAttackTarget(guard, target)) {
            return false;
        }
        if (!RangedWeaponHelper.isHoldingSupportedWeapon(guard)) {
            return true;
        }
        double rangeSquared = RangedWeaponHelper.getAttackRangeSquared(guard,
                RangedWeaponHelper.GUARD_ATTACK_RANGE * RangedWeaponHelper.GUARD_ATTACK_RANGE);
        // 26.2 GuardEnemiesSensor：飞行目标高于射程时暂缓，被地形阻挡的目标仍保留并由走位任务重新找角度。
        return !RangedWeaponHelper.isFlyingTargetAboveRange(guard, target, rangeSquared);
    }

    public static boolean isGuardEnemy(EntityVillagerMCA guard, EntityLivingBase target) {
        if (target == null || target == guard || !target.isEntityAlive()) {
            return false;
        }

        if (target instanceof EntityVillagerMCA) {
            return ((EntityVillagerMCA) target).getProfessionForge() == ProfessionsMCA.bandit;
        }

        if (RaidsBackportCompat.isRaidEnemy(target) || mca.compat.RetroFutureCompat.isRaidEnemy(target)) {
            return true;
        }

        if (target instanceof EntityZombieVillagerMCA) {
            return true;
        }

        if (guard != null && target instanceof EntityLiving && ((EntityLiving) target).getAttackTarget() == guard) {
            return true;
        }

        return target instanceof IMob;
    }
}
