package mca.client.gui;

import net.minecraft.util.math.BlockPos;

/**
 * 蓝图地图视口：负责世界坐标与屏幕坐标互转、缩放和范围判断。
 */
public final class BlueprintMapViewport {
    public final double scale;
    public final double screenCenterX;
    public final double screenCenterY;
    public final double worldCenterX;
    public final double worldCenterZ;
    public final int size;

    public BlueprintMapViewport(double scale, double screenCenterX, double screenCenterY,
                                double worldCenterX, double worldCenterZ, int size) {
        this.scale = scale;
        this.screenCenterX = screenCenterX;
        this.screenCenterY = screenCenterY;
        this.worldCenterX = worldCenterX;
        this.worldCenterZ = worldCenterZ;
        this.size = size;
    }

    public double screenX(double worldX) {
        return screenCenterX + (worldX - worldCenterX) * scale;
    }

    public double screenY(double worldZ) {
        return screenCenterY + (worldZ - worldCenterZ) * scale;
    }

    public double worldX(double screenX) {
        return worldCenterX + (screenX - screenCenterX) / scale;
    }

    public double worldZ(double screenY) {
        return worldCenterZ + (screenY - screenCenterY) / scale;
    }

    public BlockPos cellAt(double mouseX, double mouseY) {
        int cellX = (int) Math.floor(worldX(mouseX));
        int cellZ = (int) Math.floor(worldZ(mouseY));
        return new BlockPos(cellX, 0, cellZ);
    }

    public boolean containsInner(double mouseX, double mouseY) {
        double half = size / 2.0D;
        return mouseX >= screenCenterX - half && mouseX <= screenCenterX + half
                && mouseY >= screenCenterY - half && mouseY <= screenCenterY + half;
    }

    public double clampMarkerX(double x) {
        double half = size / 2.0D - 3.0D;
        return Math.max(screenCenterX - half, Math.min(screenCenterX + half, x));
    }

    public double clampMarkerY(double y) {
        double half = size / 2.0D - 3.0D;
        return Math.max(screenCenterY - half, Math.min(screenCenterY + half, y));
    }
}
