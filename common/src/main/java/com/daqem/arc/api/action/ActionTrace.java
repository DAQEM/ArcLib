package com.daqem.arc.api.action;

import com.daqem.arc.api.action.holder.IActionHolder;
import com.daqem.arc.api.condition.ConditionEvaluator;
import com.daqem.arc.api.condition.ICondition;
import com.daqem.arc.api.reward.IReward;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Opt-in record of how real events were processed for selected actions, so operators and integrations
 * can explain why an action did or did not fire. Only server players are traced. Untraced actions cost
 * one map lookup per dispatch while any trace is active, and nothing otherwise.
 */
public final class ActionTrace {
    private static final Map<UUID, Map<Identifier, Summary>> TRACES = new ConcurrentHashMap<>();

    private ActionTrace() {}

    public enum Outcome { FIRED, HOLDER_BLOCKED, CONDITIONS_FAILED }

    /** Whether a reward passed its chance roll and ran. */
    public record RewardOutcome(IReward reward, boolean applied) {}

    /**
     * One processed event. {@code conditions} is a side-effect-free preview taken before the real check.
     * {@code failedCondition} is the first condition that failed the real check, which can differ from the
     * preview for random conditions.
     */
    public record Entry(long gameTime, Identifier holder, Outcome outcome, @Nullable ICondition failedCondition,
                        ConditionEvaluator.Result conditions, List<RewardOutcome> rewards) {}

    /** Counts since tracing started, and the most recent event. */
    public record Summary(int events, int fired, @Nullable Entry last) {}

    /** Starts or restarts tracing an action for a player. */
    public static void start(Player player, Identifier action) {
        TRACES.computeIfAbsent(player.getUUID(), id -> new ConcurrentHashMap<>()).put(action, new Summary(0, 0, null));
    }

    /** Stops tracing and returns whether the action was traced. */
    public static boolean stop(Player player, Identifier action) {
        var traces = TRACES.get(player.getUUID());
        if (traces == null || traces.remove(action) == null) return false;
        if (traces.isEmpty()) TRACES.remove(player.getUUID());
        return true;
    }

    /** Stops every trace of a player, for example when they leave. */
    public static void clear(Player player) {
        TRACES.remove(player.getUUID());
    }

    public static boolean isTracing(Player player, Identifier action) {
        if (TRACES.isEmpty()) return false;
        var traces = TRACES.get(player.getUUID());
        return traces != null && traces.containsKey(action);
    }

    public static Optional<Summary> get(Player player, Identifier action) {
        var traces = TRACES.get(player.getUUID());
        return Optional.ofNullable(traces == null ? null : traces.get(action));
    }

    @ApiStatus.Internal
    public static void record(Player player, IAction action, IActionHolder holder, Outcome outcome,
                              @Nullable ICondition failed, ConditionEvaluator.Result conditions,
                              List<RewardOutcome> rewards) {
        var traces = TRACES.get(player.getUUID());
        if (traces == null) return;
        var entry = new Entry(player.level().getGameTime(), holder.getIdentifier(), outcome, failed, conditions,
                List.copyOf(rewards));
        traces.computeIfPresent(action.getIdentifier(), (id, summary) -> new Summary(summary.events() + 1,
                summary.fired() + (outcome == Outcome.FIRED ? 1 : 0), entry));
    }
}
