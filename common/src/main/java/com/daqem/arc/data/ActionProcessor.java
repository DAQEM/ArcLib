package com.daqem.arc.data;

import com.daqem.arc.Arc;
import com.daqem.arc.api.action.ActionTrace;
import com.daqem.arc.api.action.IAction;
import com.daqem.arc.api.action.holder.IActionHolder;
import com.daqem.arc.api.action.result.ActionResult;
import com.daqem.arc.api.condition.ConditionEvaluator;
import com.daqem.arc.api.condition.ICondition;
import com.daqem.arc.api.reward.IReward;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;

public class ActionProcessor {

    private static final ActionProcessor INSTANCE = new ActionProcessor();

    private ActionProcessor() {}

    public static ActionProcessor getInstance() {
        return INSTANCE;
    }

    public ActionResult process(IAction action, ActionData actionData) {
        IActionHolder sourceActionHolder = actionData.getPlayer().arc$getActionHolders().stream()
                .filter(holder -> holder.getType() == action.getActionHolderType()
                        && holder.getIdentifier().equals(action.getActionHolderLocation()))
                .findFirst()
                .orElse(null);

        if (sourceActionHolder == null) {
            // This can happen if an action is defined for a holder that the player doesn't have.
            // It's not an error, just a case where the action doesn't apply.
            return new ActionResult();
        }

        return process(action, actionData, sourceActionHolder);
    }

    ActionResult process(IAction action, ActionData actionData, IActionHolder sourceActionHolder) {
        actionData.setSourceActionHolder(sourceActionHolder);

        ActionResult result = new ActionResult();

        //noinspection resource
        if (actionData.getPlayer().arc$getLevel().isClientSide() && !action.shouldPerformOnClient()) {
            return result;
        }

        //noinspection resource
        Player player = actionData.getPlayer().arc$getLevel().isClientSide() ? null : actionData.getPlayer().arc$getPlayer();
        // The preview runs before the real check so that stateful conditions are seen as the event found them.
        ConditionEvaluator.Result preview = player != null && ActionTrace.isTracing(player, action.getIdentifier())
                ? ConditionEvaluator.evaluate(actionData, action.getConditions()) : null;

        if (!sourceActionHolder.passedHolderCondition(actionData)) {
            if (preview != null) ActionTrace.record(player, action, sourceActionHolder,
                    ActionTrace.Outcome.HOLDER_BLOCKED, null, preview, List.of());
            return result;
        }

        for (ICondition condition : action.getConditions()) {
            if (condition.isMet(actionData) == condition.isInverted()) {
                if (preview != null) ActionTrace.record(player, action, sourceActionHolder,
                        ActionTrace.Outcome.CONDITIONS_FAILED, condition, preview, List.of());
                return result;
            }
        }

        if (Arc.DEBUG) {
            Arc.API.LOGGER.info("Applying rewards for action: {}", action.getIdentifier());
        }
        List<ActionTrace.RewardOutcome> outcomes = preview == null ? null : new ArrayList<>();
        result = action.getRewards().stream()
                .sorted((r1, r2) -> Integer.compare(r2.getPriority(), r1.getPriority()))
                .map(reward -> applyReward(reward, actionData, outcomes))
                .reduce(new ActionResult(), ActionResult::merge);
        if (preview != null) ActionTrace.record(player, action, sourceActionHolder,
                ActionTrace.Outcome.FIRED, null, preview, outcomes);
        return result;
    }

    private ActionResult applyReward(IReward reward, ActionData actionData, List<ActionTrace.RewardOutcome> outcomes) {
        boolean passed = reward.passedChance(actionData);
        if (outcomes != null) outcomes.add(new ActionTrace.RewardOutcome(reward, passed));
        return passed ? reward.apply(actionData) : new ActionResult();
    }
}
