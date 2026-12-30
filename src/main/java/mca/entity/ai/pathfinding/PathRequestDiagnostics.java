package mca.entity.ai.pathfinding;

import net.minecraft.entity.EntityLivingBase;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * 26.2 PathRequestDiagnostics 的 1.12.2 移植：开发/回归测试寻路诊断计数。
 */
public final class PathRequestDiagnostics {
    private static final boolean ENABLED = Boolean.getBoolean("mca.pathSearchBenchmark")
            || Boolean.getBoolean("mca.gametest.enabled");
    private static final ThreadLocal<Boolean> SINK_REQUEST = new ThreadLocal<>();
    private static final Map<EntityLivingBase, EntityStats> ENTITY_STATS =
            Collections.synchronizedMap(new WeakHashMap<>());

    private PathRequestDiagnostics() {
    }

    public static boolean enabled() {
        return ENABLED;
    }

    public static void beginSinkRequest(EntityLivingBase entity) {
        if (!ENABLED) return;
        synchronized (ENTITY_STATS) {
            stats(entity).sinkRequests++;
        }
        SINK_REQUEST.set(Boolean.TRUE);
    }

    public static void endSinkRequest() {
        if (!ENABLED) return;
        SINK_REQUEST.remove();
    }

    public static void recordNavigationRequest(EntityLivingBase entity) {
        if (!ENABLED || Boolean.TRUE.equals(SINK_REQUEST.get())) return;
        synchronized (ENTITY_STATS) {
            stats(entity).directRequests++;
        }
    }

    public static void recordSearch(EntityLivingBase entity, long elapsedNanos, boolean extended, int expandedNodes) {
        if (!ENABLED) return;
        synchronized (ENTITY_STATS) {
            EntityStats stats = stats(entity);
            if (extended) stats.extendedSearches++;
            else stats.ordinarySearches++;
            stats.searchNanos += elapsedNanos;
            stats.expandedNodes += expandedNodes;
            stats.maxExpandedNodes = Math.max(stats.maxExpandedNodes, expandedNodes);
        }
    }

    public static void recordSuppressedExtendedSearch(EntityLivingBase entity) {
        if (!ENABLED) return;
        synchronized (ENTITY_STATS) {
            stats(entity).suppressedExtended++;
        }
    }

    public static void recordDeferredProducerRetry(EntityLivingBase entity) {
        if (!ENABLED) return;
        synchronized (ENTITY_STATS) {
            stats(entity).deferredProducerRetries++;
        }
    }

    public static SearchSnapshot snapshot(EntityLivingBase entity) {
        synchronized (ENTITY_STATS) {
            EntityStats stats = ENTITY_STATS.get(entity);
            return stats == null ? new SearchSnapshot(0, 0, 0, 0, 0, 0L, 0, 0L, 0) : stats.snapshot();
        }
    }

    private static EntityStats stats(EntityLivingBase entity) {
        EntityStats stats = ENTITY_STATS.get(entity);
        if (stats == null) {
            stats = new EntityStats();
            ENTITY_STATS.put(entity, stats);
        }
        return stats;
    }

    public static final class SearchSnapshot {
        public final int sinkRequests;
        public final int directRequests;
        public final int ordinarySearches;
        public final int extendedSearches;
        public final int suppressedExtended;
        public final long searchNanos;
        public final int deferredProducerRetries;
        public final long expandedNodes;
        public final int maxExpandedNodes;

        SearchSnapshot(int sinkRequests, int directRequests, int ordinarySearches, int extendedSearches,
                       int suppressedExtended, long searchNanos, int deferredProducerRetries,
                       long expandedNodes, int maxExpandedNodes) {
            this.sinkRequests = sinkRequests;
            this.directRequests = directRequests;
            this.ordinarySearches = ordinarySearches;
            this.extendedSearches = extendedSearches;
            this.suppressedExtended = suppressedExtended;
            this.searchNanos = searchNanos;
            this.deferredProducerRetries = deferredProducerRetries;
            this.expandedNodes = expandedNodes;
            this.maxExpandedNodes = maxExpandedNodes;
        }
    }

    private static final class EntityStats {
        int sinkRequests;
        int directRequests;
        int ordinarySearches;
        int extendedSearches;
        int suppressedExtended;
        long searchNanos;
        int deferredProducerRetries;
        long expandedNodes;
        int maxExpandedNodes;

        SearchSnapshot snapshot() {
            return new SearchSnapshot(sinkRequests, directRequests, ordinarySearches, extendedSearches,
                    suppressedExtended, searchNanos, deferredProducerRetries, expandedNodes, maxExpandedNodes);
        }
    }
}
