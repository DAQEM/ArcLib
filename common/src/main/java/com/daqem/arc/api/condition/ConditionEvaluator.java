package com.daqem.arc.api.condition;

import com.daqem.arc.api.action.data.IActionDataType;
import com.daqem.arc.api.action.result.ActionResult;
import com.daqem.arc.api.player.ArcPlayer;
import com.daqem.arc.data.ActionData;
import com.daqem.arc.data.condition.AndCondition;
import com.daqem.arc.data.condition.OrCondition;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/** Diagnostic evaluation. Checks all branches, never dispatches an action or consumes distance progress. */
public final class ConditionEvaluator {
    private ConditionEvaluator() {}

    public enum Status { PASS, FAIL, MISSING, ERROR }

    public record Check(ICondition condition, Status status, Component explanation, List<Check> children) {
        public boolean passed() { return status == Status.PASS; }
    }

    public record Result(boolean passed, List<Check> checks) {}

    public static Result evaluate(ArcPlayer player, List<? extends ICondition> conditions) {
        return evaluate(new ActionData(player, null, Map.of()), conditions);
    }

    public static Result evaluate(ActionData context, List<? extends ICondition> conditions) {
        var checks = conditions.stream().map(condition -> check(context, condition)).toList();
        return new Result(checks.stream().allMatch(Check::passed), checks);
    }

    public static Check check(ActionData context, ICondition condition) {
        List<Check> children = List.of();
        Status status;
        String detail = "";
        if (condition instanceof OrCondition group) {
            children = evaluate(context, group.getConditions()).checks();
            boolean all = group instanceof AndCondition;
            Status decisive = all ? Status.FAIL : Status.PASS;
            status = all ? Status.PASS : Status.FAIL;
            for (Check child : children) {
                if (child.status == decisive) {
                    status = decisive;
                    break;
                }
                if (child.status == Status.ERROR || child.status == Status.MISSING) status = child.status;
            }
        } else {
            Preview preview = new Preview(context);
            try {
                status = condition.isMet(preview) ? Status.PASS : Status.FAIL;
            } catch (RuntimeException error) {
                status = Status.ERROR;
                detail = error.getClass().getSimpleName();
            }
            if (preview.missing != null) {
                status = Status.MISSING;
                detail = preview.missing.toString();
            }
        }
        if (condition.isInverted()) {
            status = switch (status) {
                case PASS -> Status.FAIL;
                case FAIL -> Status.PASS;
                default -> status;
            };
        }
        Component name = condition.getName();
        Component explanation = Component.literal(detail);
        if (status == Status.FAIL) {
            try {
                ConditionDescription description = condition.describe();
                name = description.name();
                explanation = description.text();
            } catch (RuntimeException ignored) {
                // A custom presentation must not prevent the remaining checks from running.
                explanation = Component.literal(condition.getType().getIdentifier().toString());
            }
        }
        Component message = Component.translatable("arc.check." + status.name().toLowerCase(java.util.Locale.ROOT),
                name, explanation);
        return new Check(condition, status, message, children);
    }

    private static final class Preview extends ActionData {
        private final ActionData source;
        private Identifier missing;

        Preview(ActionData source) {
            super(source.getPlayer(), source.getActionType(), Map.of());
            this.source = source;
            setSourceActionHolder(source.getSourceActionHolder());
        }

        @Override public boolean isPreview() { return true; }
        @Override public double nextRandomDouble() { return ThreadLocalRandom.current().nextDouble(); }
        @Override public ActionResult sendToAction() { throw new IllegalStateException("Cannot dispatch a preview"); }

        @Override
        public <T> T getData(IActionDataType<T> key) {
            T value = source.getData(key);
            if (value == null && key != IActionDataType.WORLD
                    && !(key == IActionDataType.ITEM_STACK && source.getData(IActionDataType.ITEM) != null)) {
                missing = key.getIdentifier();
            }
            return value;
        }
    }
}
