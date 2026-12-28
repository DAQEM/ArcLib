package com.daqem.arc.test;

import com.daqem.arc.api.action.ActionIndex;
import com.daqem.arc.api.action.IActionType;
import com.daqem.arc.api.action.data.ActionDataBuilder;
import com.daqem.arc.api.player.ArcPlayer;
import com.daqem.arc.api.condition.ConditionEvaluator;
import com.daqem.arc.api.action.data.IActionDataType;
import com.daqem.arc.data.condition.AndCondition;
import com.daqem.arc.data.condition.combat.CriticalHitCondition;
import com.daqem.arc.api.player.holder.PlayerActionHolder;
import com.daqem.arc.data.ActionHolderManager;
import com.daqem.arc.data.ActionManager;
import com.google.gson.JsonObject;

import java.util.List;

final class ArcChecks {
    static void check(boolean passed, String message) {
        if (!passed) throw new AssertionError(message);
    }

    static void run(ArcPlayer player) throws Exception {
        var critical = new CriticalHitCondition(true);
        var group = new AndCondition(true, List.of(critical));
        var preview = ConditionEvaluator.evaluate(player, List.of(group));
        check(!preview.passed() && preview.checks().getFirst().children().getFirst().status()
                == ConditionEvaluator.Status.MISSING, "inverted missing context passed");
        var supplied = new ActionDataBuilder(player, IActionType.JUMP)
                .withData(IActionDataType.IS_CRITICAL_HIT, true).build();
        check(ConditionEvaluator.evaluate(supplied, List.of(group)).passed(), "nested inversion");
        check(!critical.describe().icon().isEmpty(), "missing icon");
        var owner = new PlayerActionHolder(TestMod.getId("team"));
        var json = new JsonObject();
        json.addProperty("type", "arc:on_jump");
        var action = ActionManager.fromJson(TestMod.getId("jump"), json, owner);
        check(!json.has("holder"), "modified inline input");
        var manager = ActionHolderManager.getInstance();
        manager.registerDynamic(action);
        manager.registerActionHolders(List.of(owner));
        var index = player.arc$actionIndex();
        int before = index.actions(player, IActionType.JUMP).size();
        try (var route = ActionIndex.route(p -> List.of(owner, owner))) {
            var bucket = index.actions(player, IActionType.JUMP);
            check(bucket.size() == before + 1 && bucket.getLast().action() == action, "route duplicated or out of order");
            json.addProperty("type", "arc:on_walk");
            for (int i = 0; i < 2000; i++) owner.addAction(ActionManager.fromJson(TestMod.getId("walk_" + i), json, owner));
            bucket = index.actions(player, IActionType.JUMP);
            check(index.actions(player, IActionType.WALK).size() >= 2000, "missing walk subscriptions");
            long start = System.nanoTime();
            for (int i = 0; i < 100000; i++) {
                check(index.actions(player, IActionType.JUMP) == bucket, "rebuilt stable bucket");
            }
            TestMod.LOGGER.info("100k indexed lookups with 2k unrelated actions took {} ns", System.nanoTime() - start);
            var data = new ActionDataBuilder(player, IActionType.JUMP).build();
            data.sendToAction();
            check(data.getSourceActionHolder() == owner, "shared holder not dispatched");
            check(manager.removeDynamic(action.getIdentifier()), "failed removal");
            check(index.actions(player, IActionType.JUMP).size() == before, "stale bucket");
        } finally {
            manager.removeDynamic(action.getIdentifier());
            manager.unregisterHolder(owner);
        }
    }
}
