package mca.entity.ai.pathfinding;

import net.minecraft.pathfinding.Path;
import net.minecraft.pathfinding.PathPoint;

/**
 * 26.2 ProbePath 的 1.12.2 移植：保留探测路径的到达判定与索引。
 */
public class ProbePath extends Path {
    private final int reachRange;

    public ProbePath(PathPoint[] points, int reachRange) {
        super(points);
        this.reachRange = reachRange;
    }

    public ProbePath(Path path, int reachRange) {
        this(copyPoints(path), reachRange);
        setCurrentPathIndex(path.getCurrentPathIndex());
    }

    public int reachRange() {
        return reachRange;
    }

    public boolean canReach() {
        PathPoint target = getFinalPathPoint();
        if (target == null) {
            return false;
        }
        return !isFinished();
    }

    private static PathPoint[] copyPoints(Path path) {
        int length = path.getCurrentPathLength();
        PathPoint[] points = new PathPoint[length];
        for (int i = 0; i < length; i++) {
            points[i] = path.getPathPointFromIndex(i);
        }
        return points;
    }
}
