package mca.entity.data;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Java 8 port of the high-version FamilyTreeViewBuilder.
 * Builds bounded ancestor/descendant views with continuations, unavailable records and grave links.
 */
public final class FamilyTreeViewBuilder {
    public static final int MAX_DEPTH = 8;
    private static final int GENERATION_PAGE_SIZE = FamilyTreeView.MAX_NODES / 2 - 1;

    public static class GenerationPage {
        public final FamilyTreeView view;
        @Nullable
        public final UUID nextCursor;

        public GenerationPage(FamilyTreeView view, @Nullable UUID nextCursor) {
            this.view = view;
            this.nextCursor = nextCursor;
        }
    }

    private FamilyTreeViewBuilder() {
    }

    public static FamilyTreeView build(FamilyTree tree, UUID root, int ancestorDepth, int descendantDepth,
                                       @Nullable Map<UUID, BlockPos> graves) {
        if (tree == null || root == null) {
            return FamilyTreeView.empty();
        }
        FamilyTreeNode rootNode = tree.get(root);
        if (rootNode == null) {
            return FamilyTreeView.empty();
        }
        int ad = clampDepth(ancestorDepth);
        int dd = clampDepth(descendantDepth);

        LinkedHashMap<UUID, FamilyTreeNode> nodes = new LinkedHashMap<>();
        Map<UUID, Integer> ancRemain = new HashMap<>();
        Map<UUID, Integer> descRemain = new HashMap<>();
        Set<FamilyTreeView.Continuation> continuations = new LinkedHashSet<>();
        Set<UUID> unavailable = new LinkedHashSet<>();

        nodes.put(rootNode.id(), rootNode);
        ancRemain.put(rootNode.id(), ad);
        descRemain.put(rootNode.id(), dd);

        walkAncestors(tree, rootNode, ad, nodes, ancRemain, continuations, unavailable);
        walkDescendants(tree, rootNode, dd, nodes, descRemain, continuations, unavailable);
        includeRootSiblings(tree, rootNode, nodes, continuations, unavailable);
        includePartnersAndLineage(tree, nodes, ancRemain, descRemain, continuations, unavailable);
        return snapshot(tree, nodes, continuations, unavailable, graves);
    }

    public static GenerationPage buildGenerationPage(FamilyTree tree, UUID anchor, FamilyTreeView.Direction direction,
                                                      @Nullable UUID after, @Nullable Map<UUID, BlockPos> graves) {
        if (tree == null || anchor == null) {
            return null;
        }
        FamilyTreeNode root = tree.get(anchor);
        if (root == null) {
            return null;
        }
        List<UUID> relativeIds = direction == FamilyTreeView.Direction.ANCESTORS
                ? collectParents(root) : new ArrayList<>(root.getChildren());
        Collections.sort(relativeIds, new Comparator<UUID>() {
            @Override
            public int compare(UUID one, UUID two) {
                return one.compareTo(two);
            }
        });

        LinkedHashMap<UUID, FamilyTreeNode> nodes = new LinkedHashMap<>();
        Set<FamilyTreeView.Continuation> continuations = new LinkedHashSet<>();
        Set<UUID> unavailable = new LinkedHashSet<>();
        nodes.put(root.id(), root);
        UUID lastRelative = null;
        UUID nextCursor = null;
        int count = 0;
        for (UUID relativeId : relativeIds) {
            if (after != null && relativeId.compareTo(after) <= 0) {
                continue;
            }
            if (count == GENERATION_PAGE_SIZE) {
                addContinuation(continuations, root.id(), direction);
                nextCursor = lastRelative;
                break;
            }
            FamilyTreeNode relative = tree.get(relativeId);
            if (relative == null) {
                addUnavailable(unavailable, relativeId);
            } else if (!nodes.containsKey(relativeId) && nodes.size() < FamilyTreeView.MAX_NODES) {
                nodes.put(relativeId, relative);
            }
            lastRelative = relativeId;
            count++;
        }
        // Partners are display context at the same generation.
        for (FamilyTreeNode node : new ArrayList<>(nodes.values())) {
            UUID partnerId = node.getPartner();
            if (!FamilyTreeNode.isValid(partnerId)) {
                continue;
            }
            FamilyTreeNode partner = tree.get(partnerId);
            if (partner == null) {
                addUnavailable(unavailable, partnerId);
            } else if (!nodes.containsKey(partnerId) && nodes.size() < FamilyTreeView.MAX_NODES) {
                nodes.put(partnerId, partner);
            }
        }
        FamilyTreeView view = snapshot(tree, nodes, continuations, unavailable, graves);
        view = new FamilyTreeView(view.nodes, view.continuations, view.unavailable, view.orphans);
        view.nextCursor = nextCursor;
        return new GenerationPage(view, nextCursor);
    }

    private static int clampDepth(int depth) {
        return Math.max(0, Math.min(MAX_DEPTH, depth));
    }

    private static List<UUID> collectParents(FamilyTreeNode node) {
        List<UUID> parents = new ArrayList<>(2);
        if (FamilyTreeNode.isValid(node.getFather())) {
            parents.add(node.getFather());
        }
        if (FamilyTreeNode.isValid(node.getMother()) && !node.getMother().equals(node.getFather())) {
            parents.add(node.getMother());
        }
        return parents;
    }

    private static void walkAncestors(FamilyTree tree, FamilyTreeNode node, int remaining,
                                      Map<UUID, FamilyTreeNode> nodes, Map<UUID, Integer> ancRemain,
                                      Set<FamilyTreeView.Continuation> continuations, Set<UUID> unavailable) {
        for (UUID parentId : collectParents(node)) {
            FamilyTreeNode parent = tree.get(parentId);
            if (parent == null) {
                addUnavailable(unavailable, parentId);
                continue;
            }
            if (remaining <= 0) {
                addContinuation(continuations, node.id(), FamilyTreeView.Direction.ANCESTORS);
                continue;
            }
            int next = remaining - 1;
            Integer existing = ancRemain.get(parentId);
            if (!nodes.containsKey(parentId)) {
                if (nodes.size() >= FamilyTreeView.MAX_NODES) {
                    addContinuation(continuations, node.id(), FamilyTreeView.Direction.ANCESTORS);
                    continue;
                }
                nodes.put(parentId, parent);
                ancRemain.put(parentId, next);
                walkAncestors(tree, parent, next, nodes, ancRemain, continuations, unavailable);
            } else if (existing == null || next > existing) {
                ancRemain.put(parentId, next);
                walkAncestors(tree, parent, next, nodes, ancRemain, continuations, unavailable);
            }
        }
    }

    private static void walkDescendants(FamilyTree tree, FamilyTreeNode node, int remaining,
                                        Map<UUID, FamilyTreeNode> nodes, Map<UUID, Integer> descRemain,
                                        Set<FamilyTreeView.Continuation> continuations, Set<UUID> unavailable) {
        for (UUID childId : node.getChildren()) {
            FamilyTreeNode child = tree.get(childId);
            if (child == null) {
                addUnavailable(unavailable, childId);
                continue;
            }
            if (remaining <= 0) {
                addContinuation(continuations, node.id(), FamilyTreeView.Direction.DESCENDANTS);
                continue;
            }
            int next = remaining - 1;
            Integer existing = descRemain.get(childId);
            if (!nodes.containsKey(childId)) {
                if (nodes.size() >= FamilyTreeView.MAX_NODES) {
                    addContinuation(continuations, node.id(), FamilyTreeView.Direction.DESCENDANTS);
                    continue;
                }
                nodes.put(childId, child);
                descRemain.put(childId, next);
                walkDescendants(tree, child, next, nodes, descRemain, continuations, unavailable);
            } else if (existing == null || next > existing) {
                descRemain.put(childId, next);
                walkDescendants(tree, child, next, nodes, descRemain, continuations, unavailable);
            }
        }
    }

    private static void includeRootSiblings(FamilyTree tree, FamilyTreeNode root, Map<UUID, FamilyTreeNode> nodes,
                                            Set<FamilyTreeView.Continuation> continuations, Set<UUID> unavailable) {
        for (UUID parentId : collectParents(root)) {
            FamilyTreeNode parent = tree.get(parentId);
            if (parent == null) {
                addUnavailable(unavailable, parentId);
                continue;
            }
            for (UUID childId : parent.getChildren()) {
                if (root.id().equals(childId)) {
                    continue;
                }
                FamilyTreeNode sibling = tree.get(childId);
                if (sibling == null) {
                    addUnavailable(unavailable, childId);
                    continue;
                }
                if (!nodes.containsKey(childId)) {
                    if (nodes.size() >= FamilyTreeView.MAX_NODES) {
                        addContinuation(continuations, parentId, FamilyTreeView.Direction.DESCENDANTS);
                        continue;
                    }
                    nodes.put(childId, sibling);
                }
                for (UUID grandChildId : sibling.getChildren()) {
                    if (nodes.containsKey(grandChildId)) {
                        continue;
                    }
                    if (tree.get(grandChildId) != null) {
                        addContinuation(continuations, childId, FamilyTreeView.Direction.DESCENDANTS);
                    } else {
                        addUnavailable(unavailable, grandChildId);
                    }
                }
            }
        }
    }

    private static void includePartnersAndLineage(FamilyTree tree, Map<UUID, FamilyTreeNode> nodes,
                                                   Map<UUID, Integer> ancRemain, Map<UUID, Integer> descRemain,
                                                   Set<FamilyTreeView.Continuation> continuations,
                                                   Set<UUID> unavailable) {
        for (int pass = 0; pass < 4; pass++) {
            boolean changed = false;
            List<FamilyTreeNode> snapshot = new ArrayList<>(nodes.values());
            for (FamilyTreeNode node : snapshot) {
                UUID partnerId = node.getPartner();
                if (!FamilyTreeNode.isValid(partnerId)) {
                    continue;
                }
                FamilyTreeNode partner = tree.get(partnerId);
                if (partner == null) {
                    addUnavailable(unavailable, partnerId);
                    continue;
                }
                if (!nodes.containsKey(partnerId)) {
                    if (nodes.size() >= FamilyTreeView.MAX_NODES) {
                        continue;
                    }
                    nodes.put(partnerId, partner);
                    changed = true;
                }
                Integer partnerAnc = ancRemain.get(partnerId);
                Integer nodeAnc = ancRemain.get(node.id());
                int ancDepth = nodeAnc == null ? 0 : nodeAnc;
                if (partnerAnc == null || ancDepth > partnerAnc) {
                    ancRemain.put(partnerId, ancDepth);
                    walkAncestors(tree, partner, ancDepth, nodes, ancRemain, continuations, unavailable);
                    changed = true;
                }
                Integer partnerDesc = descRemain.get(partnerId);
                Integer nodeDesc = descRemain.get(node.id());
                int descDepth = nodeDesc == null ? 0 : nodeDesc;
                if (partnerDesc == null || descDepth > partnerDesc) {
                    descRemain.put(partnerId, descDepth);
                    walkDescendants(tree, partner, descDepth, nodes, descRemain, continuations, unavailable);
                    changed = true;
                }
            }
            if (!changed) {
                break;
            }
        }
    }

    private static FamilyTreeView snapshot(FamilyTree tree, Map<UUID, FamilyTreeNode> nodes,
                                           Set<FamilyTreeView.Continuation> continuations,
                                           Set<UUID> unavailable, @Nullable Map<UUID, BlockPos> graves) {
        Set<UUID> orphans = new LinkedHashSet<>();
        for (FamilyTreeNode node : nodes.values()) {
            if (tree.isOrphan(node)) {
                orphans.add(node.id());
            }
        }
        Map<UUID, NBTTagCompound> tags = new LinkedHashMap<>();
        for (FamilyTreeNode node : nodes.values()) {
            for (UUID parentId : collectParents(node)) {
                if (!nodes.containsKey(parentId)) {
                    if (tree.get(parentId) != null) {
                        addContinuation(continuations, node.id(), FamilyTreeView.Direction.ANCESTORS);
                    } else {
                        addUnavailable(unavailable, parentId);
                    }
                }
            }
            NBTTagList childList = new NBTTagList();
            for (UUID childId : node.getChildren()) {
                if (nodes.containsKey(childId)) {
                    NBTTagCompound childTag = new NBTTagCompound();
                    childTag.setUniqueId("uuid", childId);
                    childList.appendTag(childTag);
                } else if (tree.get(childId) != null) {
                    addContinuation(continuations, node.id(), FamilyTreeView.Direction.DESCENDANTS);
                } else {
                    addUnavailable(unavailable, childId);
                }
            }
            NBTTagCompound tag = node.writeToNbt();
            tag.setTag("children", childList);
            tag.setBoolean("orphan", orphans.contains(node.id()));
            if (graves != null) {
                BlockPos grave = graves.get(node.id());
                if (grave != null) {
                    tag.setLong("gravePos", grave.toLong());
                }
            }
            tags.put(node.id(), tag);
        }
        return new FamilyTreeView(tags, continuations, unavailable, orphans);
    }

    private static void addContinuation(Set<FamilyTreeView.Continuation> continuations, UUID anchor,
                                        FamilyTreeView.Direction direction) {
        if (continuations.size() < FamilyTreeView.MAX_CONTINUATIONS) {
            continuations.add(new FamilyTreeView.Continuation(anchor, direction));
        }
    }

    private static void addUnavailable(Set<UUID> unavailable, UUID id) {
        if (unavailable.size() < FamilyTreeView.MAX_UNAVAILABLE) {
            unavailable.add(id);
        }
    }
}
