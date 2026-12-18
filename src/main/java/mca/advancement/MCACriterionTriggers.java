package mca.advancement;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import mca.entity.EntityVillagerMCA;
import mca.entity.data.FamilyTree;
import mca.entity.data.FamilyTreeNode;
import mca.village.Rank;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.ICriterionInstance;
import net.minecraft.advancements.ICriterionTrigger;
import net.minecraft.advancements.PlayerAdvancements;
import net.minecraft.advancements.critereon.AbstractCriterionInstance;
import net.minecraft.advancements.critereon.MinMaxBounds;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.JsonUtils;
import net.minecraft.util.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * 高版本 MCA 自定义进度触发器的 1.12.2 移植。
 * 触发器 ID 与高版本 advancements/*.json 保持一致。
 */
public final class MCACriterionTriggers {
    private static boolean registered;

    public static final CountTrigger BABY = new CountTrigger("baby");
    public static final CountTrigger BABY_DROPPED = new CountTrigger("baby_dropped");
    public static final CountTrigger BABY_SMELTED = new CountTrigger("baby_smelted");
    public static final CountTrigger BABY_SIRBEN_SMELTED = new CountTrigger("baby_sirben_smelted");
    public static final GenericEventTrigger GENERIC_EVENT = new GenericEventTrigger();
    public static final ChildAgeStateChangeTrigger CHILD_AGE_STATE_CHANGE = new ChildAgeStateChangeTrigger();
    public static final HeartsTrigger HEARTS = new HeartsTrigger();
    public static final RankTrigger RANK = new RankTrigger();
    public static final FamilyTrigger FAMILY = new FamilyTrigger();
    public static final VillagerFateTrigger VILLAGER_FATE = new VillagerFateTrigger();

    private MCACriterionTriggers() {
    }

    public static synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;
        CriteriaTriggers.register(BABY);
        CriteriaTriggers.register(BABY_DROPPED);
        CriteriaTriggers.register(BABY_SMELTED);
        CriteriaTriggers.register(BABY_SIRBEN_SMELTED);
        CriteriaTriggers.register(GENERIC_EVENT);
        CriteriaTriggers.register(CHILD_AGE_STATE_CHANGE);
        CriteriaTriggers.register(HEARTS);
        CriteriaTriggers.register(RANK);
        CriteriaTriggers.register(FAMILY);
        CriteriaTriggers.register(VILLAGER_FATE);
    }

    public static void triggerBaby(EntityPlayer player, int count) {
        if (player instanceof EntityPlayerMP) {
            BABY.trigger((EntityPlayerMP) player, count);
        }
    }

    public static void triggerBabyDropped(EntityPlayer player, int count) {
        if (player instanceof EntityPlayerMP) {
            BABY_DROPPED.trigger((EntityPlayerMP) player, count);
        }
    }

    public static void triggerBabySmelted(EntityPlayer player, int count, boolean sirben) {
        if (player instanceof EntityPlayerMP) {
            BABY_SMELTED.trigger((EntityPlayerMP) player, count);
            if (sirben) {
                BABY_SIRBEN_SMELTED.trigger((EntityPlayerMP) player, count);
            }
        }
    }

    public static void triggerGenericEvent(EntityPlayer player, String event) {
        if (player instanceof EntityPlayerMP) {
            GENERIC_EVENT.trigger((EntityPlayerMP) player, event);
        }
    }

    public static void triggerChildAgeState(EntityPlayer player, String state) {
        if (player instanceof EntityPlayerMP) {
            CHILD_AGE_STATE_CHANGE.trigger((EntityPlayerMP) player, state);
        }
    }

    public static void triggerHearts(EntityPlayer player, int hearts, int increase, String source) {
        if (player instanceof EntityPlayerMP) {
            HEARTS.trigger((EntityPlayerMP) player, hearts, increase, source == null ? "" : source);
        }
    }

    public static void triggerRank(EntityPlayer player, Rank rank) {
        if (player instanceof EntityPlayerMP && rank != null) {
            RANK.trigger((EntityPlayerMP) player, rank);
        }
    }

    public static void triggerFamily(EntityPlayer player) {
        if (!(player instanceof EntityPlayerMP) || player.world == null) {
            return;
        }
        FamilyTree tree = FamilyTree.get(player.world);
        FamilyTreeNode self = tree.getOrCreate(player.getUniqueID(), player.getName(),
                mca.enums.EnumGender.UNASSIGNED, true);
        Set<UUID> children = new HashSet<>(self.getChildren());
        Set<UUID> grandchildren = new HashSet<>();
        for (UUID childId : children) {
            FamilyTreeNode child = tree.get(childId);
            if (child != null) {
                grandchildren.addAll(child.getChildren());
            }
        }
        grandchildren.removeAll(children);
        FAMILY.trigger((EntityPlayerMP) player, children.size(), grandchildren.size());
    }

    public static void triggerVillagerFate(EntityPlayer player, String cause, Rank relation) {
        if (player instanceof EntityPlayerMP && cause != null && relation != null) {
            VILLAGER_FATE.trigger((EntityPlayerMP) player, cause, relation);
        }
    }

    public static String villagerCause(EntityVillagerMCA villager) {
        if (villager == null) {
            return "minecraft:villager";
        }
        mca.enums.EnumGender gender = mca.enums.EnumGender.byId(villager.get(EntityVillagerMCA.GENDER));
        return gender == mca.enums.EnumGender.FEMALE ? "mca:female_villager" : "mca:male_villager";
    }

    private static MinMaxBounds readBounds(JsonObject json, String key) {
        return json.has(key) ? MinMaxBounds.deserialize(json.get(key)) : MinMaxBounds.UNBOUNDED;
    }

    public abstract static class BaseTrigger<T extends ICriterionInstance> implements ICriterionTrigger<T> {
        private final ResourceLocation id;
        private final Map<PlayerAdvancements, Set<ICriterionTrigger.Listener<T>>> listeners = new HashMap<>();

        protected BaseTrigger(String path) {
            this.id = new ResourceLocation("mca", path);
        }

        @Override
        public ResourceLocation getId() {
            return id;
        }

        @Override
        public void addListener(PlayerAdvancements playerAdvancements, ICriterionTrigger.Listener<T> listener) {
            Set<ICriterionTrigger.Listener<T>> set = listeners.get(playerAdvancements);
            if (set == null) {
                set = new HashSet<>();
                listeners.put(playerAdvancements, set);
            }
            set.add(listener);
        }

        @Override
        public void removeListener(PlayerAdvancements playerAdvancements, ICriterionTrigger.Listener<T> listener) {
            Set<ICriterionTrigger.Listener<T>> set = listeners.get(playerAdvancements);
            if (set != null && set.remove(listener) && set.isEmpty()) {
                listeners.remove(playerAdvancements);
            }
        }

        @Override
        public void removeAllListeners(PlayerAdvancements playerAdvancements) {
            listeners.remove(playerAdvancements);
        }

        protected void fire(EntityPlayerMP player, Predicate<T> predicate) {
            if (player == null) {
                return;
            }
            PlayerAdvancements advancements = player.getAdvancements();
            Set<ICriterionTrigger.Listener<T>> set = listeners.get(advancements);
            if (set == null || set.isEmpty()) {
                return;
            }
            List<ICriterionTrigger.Listener<T>> matched = null;
            for (ICriterionTrigger.Listener<T> listener : set) {
                if (predicate.test(listener.getCriterionInstance())) {
                    if (matched == null) {
                        matched = new ArrayList<>();
                    }
                    matched.add(listener);
                }
            }
            if (matched != null) {
                for (ICriterionTrigger.Listener<T> listener : matched) {
                    listener.grantCriterion(advancements);
                }
            }
        }
    }

    public static class CountTrigger extends BaseTrigger<CountTrigger.Instance> {
        public CountTrigger(String path) {
            super(path);
        }

        @Override
        public Instance deserializeInstance(JsonObject json, JsonDeserializationContext context) {
            return new Instance(getId(), readBounds(json, "count"));
        }

        public void trigger(EntityPlayerMP player, int count) {
            fire(player, instance -> instance.count.test(count));
        }

        public static class Instance extends AbstractCriterionInstance {
            final MinMaxBounds count;

            public Instance(ResourceLocation id, MinMaxBounds count) {
                super(id);
                this.count = count;
            }
        }
    }

    public static class GenericEventTrigger extends BaseTrigger<GenericEventTrigger.Instance> {
        public GenericEventTrigger() {
            super("generic_event");
        }

        @Override
        public Instance deserializeInstance(JsonObject json, JsonDeserializationContext context) {
            return new Instance(getId(), JsonUtils.getString(json, "event", ""));
        }

        public void trigger(EntityPlayerMP player, String event) {
            fire(player, instance -> instance.event.equals(event));
        }

        public static class Instance extends AbstractCriterionInstance {
            final String event;

            public Instance(ResourceLocation id, String event) {
                super(id);
                this.event = event == null ? "" : event;
            }
        }
    }

    public static class ChildAgeStateChangeTrigger extends BaseTrigger<ChildAgeStateChangeTrigger.Instance> {
        public ChildAgeStateChangeTrigger() {
            super("child_age_state_change");
        }

        @Override
        public Instance deserializeInstance(JsonObject json, JsonDeserializationContext context) {
            return new Instance(getId(), JsonUtils.getString(json, "state", ""));
        }

        public void trigger(EntityPlayerMP player, String state) {
            fire(player, instance -> instance.state.equals(state));
        }

        public static class Instance extends AbstractCriterionInstance {
            final String state;

            public Instance(ResourceLocation id, String state) {
                super(id);
                this.state = state == null ? "" : state;
            }
        }
    }

    public static class HeartsTrigger extends BaseTrigger<HeartsTrigger.Instance> {
        public HeartsTrigger() {
            super("hearts");
        }

        @Override
        public Instance deserializeInstance(JsonObject json, JsonDeserializationContext context) {
            return new Instance(getId(), readBounds(json, "hearts"), readBounds(json, "increase"),
                    JsonUtils.getString(json, "source", ""));
        }

        public void trigger(EntityPlayerMP player, int hearts, int increase, String source) {
            fire(player, instance -> instance.hearts.test(hearts)
                    && instance.increase.test(increase)
                    && (instance.source.isEmpty() || instance.source.equals(source)));
        }

        public static class Instance extends AbstractCriterionInstance {
            final MinMaxBounds hearts;
            final MinMaxBounds increase;
            final String source;

            public Instance(ResourceLocation id, MinMaxBounds hearts, MinMaxBounds increase, String source) {
                super(id);
                this.hearts = hearts;
                this.increase = increase;
                this.source = source == null ? "" : source;
            }
        }
    }

    public static class RankTrigger extends BaseTrigger<RankTrigger.Instance> {
        public RankTrigger() {
            super("rank");
        }

        @Override
        public Instance deserializeInstance(JsonObject json, JsonDeserializationContext context) {
            return new Instance(getId(), Rank.fromName(JsonUtils.getString(json, "rank", "peasant")));
        }

        public void trigger(EntityPlayerMP player, Rank rank) {
            fire(player, instance -> instance.rank == rank);
        }

        public static class Instance extends AbstractCriterionInstance {
            final Rank rank;

            public Instance(ResourceLocation id, Rank rank) {
                super(id);
                this.rank = rank;
            }
        }
    }

    public static class FamilyTrigger extends BaseTrigger<FamilyTrigger.Instance> {
        public FamilyTrigger() {
            super("family");
        }

        @Override
        public Instance deserializeInstance(JsonObject json, JsonDeserializationContext context) {
            return new Instance(getId(), readBounds(json, "children"), readBounds(json, "grandchildren"));
        }

        public void trigger(EntityPlayerMP player, int children, int grandchildren) {
            fire(player, instance -> instance.children.test(children) && instance.grandchildren.test(grandchildren));
        }

        public static class Instance extends AbstractCriterionInstance {
            final MinMaxBounds children;
            final MinMaxBounds grandchildren;

            public Instance(ResourceLocation id, MinMaxBounds children, MinMaxBounds grandchildren) {
                super(id);
                this.children = children;
                this.grandchildren = grandchildren;
            }
        }
    }

    public static class VillagerFateTrigger extends BaseTrigger<VillagerFateTrigger.Instance> {
        public VillagerFateTrigger() {
            super("villager_fate");
        }

        @Override
        public Instance deserializeInstance(JsonObject json, JsonDeserializationContext context) {
            return new Instance(getId(), JsonUtils.getString(json, "cause", ""),
                    Rank.fromName(JsonUtils.getString(json, "user_relation", "peasant")));
        }

        public void trigger(EntityPlayerMP player, String cause, Rank relation) {
            fire(player, instance -> instance.cause.equals(cause) && relation.isAtLeast(instance.userRelation));
        }

        public static class Instance extends AbstractCriterionInstance {
            final String cause;
            final Rank userRelation;

            public Instance(ResourceLocation id, String cause, Rank userRelation) {
                super(id);
                this.cause = cause == null ? "" : cause;
                this.userRelation = userRelation;
            }
        }
    }
}
