package mca.adventurer;

import mca.core.minecraft.ProfessionsMCA;
import mca.entity.EntityVillagerMCA;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;

import java.util.List;
import java.util.UUID;

/**
 * 冒险者小队协同：呼叫附近冒险者/守卫支援，分配猎手/护卫/侦察分工，
 * 并按队长朝向计算编队站位。
 */
public final class AdventurerSquadManager {
    private static final String KEY_LEADER = "mca:squadLeader";
    private static final String KEY_LEADER_ID = "mca:squadLeaderId";
    private static final String KEY_ROLE = "mca:squadRole";

    private AdventurerSquadManager() {
    }

    public static void coordinate(EntityVillagerMCA leader, EntityLivingBase target) {
        if (leader == null || target == null || leader.world == null || leader.world.isRemote) {
            return;
        }
        AxisAlignedBB area = new AxisAlignedBB(leader.posX - 24.0D, leader.posY - 12.0D, leader.posZ - 24.0D,
                leader.posX + 24.0D, leader.posY + 12.0D, leader.posZ + 24.0D);
        List<EntityVillagerMCA> nearby = leader.world.getEntitiesWithinAABB(EntityVillagerMCA.class, area);
        int coordinated = 0;
        for (EntityVillagerMCA ally : nearby) {
            if (ally == leader || !ally.isEntityAlive() || ally.isChild()) {
                continue;
            }
            boolean adventurer = AdventurerQuestManager.isAdventurer(ally);
            boolean guard = ally.getProfessionForge() == ProfessionsMCA.guard;
            if (!adventurer && !guard) {
                continue;
            }
            NBTTagCompound data = ally.getEntityData();
            data.setString(KEY_LEADER, leader.getUniqueID().toString());
            data.setInteger(KEY_LEADER_ID, leader.getEntityId());
            data.setString(KEY_ROLE, roleOf(ally));
            if (adventurer || guard) {
                ally.setAttackTarget(target);
            }
            coordinated++;
        }
        if (coordinated > 0) {
            if (leader.world instanceof net.minecraft.world.WorldServer) {
                ((net.minecraft.world.WorldServer) leader.world).spawnParticle(EnumParticleTypes.CRIT_MAGIC,
                        target.posX, target.posY + 1.0D, target.posZ, 12, 0.4D, 0.4D, 0.4D, 0.02D);
            }
            if (mca.core.minecraft.SoundsMCA.adventurer_quest != null) {
                leader.world.playSound(null, leader.posX, leader.posY, leader.posZ,
                        mca.core.minecraft.SoundsMCA.adventurer_quest, leader.getSoundCategory(), 0.8F, 1.2F);
            }
        }
    }

    public static String roleOf(EntityVillagerMCA villager) {
        NBTTagCompound data = villager.getEntityData();
        if (data.hasKey(KEY_ROLE)) {
            return data.getString(KEY_ROLE);
        }
        int hash = Math.abs(villager.getUniqueID().hashCode());
        String role = hash % 3 == 0 ? "hunter" : hash % 3 == 1 ? "guardian" : "scout";
        data.setString(KEY_ROLE, role);
        return role;
    }

    public static EntityVillagerMCA getLeader(EntityVillagerMCA villager) {
        if (villager == null || villager.world == null || !villager.getEntityData().hasKey(KEY_LEADER)) {
            return null;
        }
        if (villager.getEntityData().hasKey(KEY_LEADER_ID)) {
            net.minecraft.entity.Entity entity = villager.world.getEntityByID(
                    villager.getEntityData().getInteger(KEY_LEADER_ID));
            if (entity instanceof EntityVillagerMCA && entity != villager && entity.isEntityAlive()) {
                return (EntityVillagerMCA) entity;
            }
        }
        return null;
    }

    /** 按队长朝向与分工计算编队站位：猎手在前、护卫在左、侦察在右/后方。 */
    public static BlockPos formationPosition(EntityVillagerMCA leader, EntityVillagerMCA follower) {
        String role = roleOf(follower);
        double yaw = Math.toRadians(leader.rotationYaw);
        double forwardX = -Math.sin(yaw);
        double forwardZ = Math.cos(yaw);
        double rightX = -forwardZ;
        double rightZ = forwardX;
        double front = "hunter".equals(role) ? 2.0D : 0.5D;
        double side = "guardian".equals(role) ? -2.0D : "scout".equals(role) ? 2.0D : 0.0D;
        int x = (int) Math.round(leader.posX + forwardX * front + rightX * side);
        int z = (int) Math.round(leader.posZ + forwardZ * front + rightZ * side);
        int y = Math.max(1, leader.world.getHeight(x, z));
        return new BlockPos(x, y, z);
    }
}
