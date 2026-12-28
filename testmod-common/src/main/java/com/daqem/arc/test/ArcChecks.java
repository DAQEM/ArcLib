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
import com.daqem.arc.api.definition.ArcCodecs;
import com.daqem.arc.api.action.IActionSerializer;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import net.minecraft.network.RegistryFriendlyByteBuf;

import java.util.List;

final class ArcChecks {
    static void check(boolean passed, String message) {
        if (!passed) throw new AssertionError(message);
    }

    static void run(ArcPlayer player) throws Exception {
        var registry = player.arc$getLevel().registryAccess();
        var ops = registry.createSerializationContext(JsonOps.INSTANCE);
        var definitions = ArcCodecs.definitions(TestMod.getId("example"));
        check(definitions.size() > 150, "incomplete Arc registry");
        check(ArcCodecs.NUMBER_PROVIDER.parse(ops, new JsonObject()).error().isPresent(), "invalid provider accepted");
        var loaded = ActionHolderManager.getInstance().getActions();
        check(loaded.size() >= 45, "missing datapack fixtures");
        for (var loadedAction : loaded) {
            var codec = ArcCodecs.action(loadedAction.getIdentifier());
            var encoded = codec.encodeStart(ops, loadedAction).getOrThrow();
            var decoded = codec.parse(ops, encoded).getOrThrow();
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registry);
            try {
                IActionSerializer.toNetwork(loadedAction, buffer);
                var network = IActionSerializer.fromNetwork(buffer);
                check(!buffer.isReadable(), "trailing packet data");
                check(encoded.equals(codec.encodeStart(ops, network).getOrThrow()), "packet mismatch " + encoded);
                IActionSerializer.toNetwork(loadedAction, buffer);
                int length = buffer.readableBytes();
                IActionSerializer.toNetwork(decoded, buffer);
                check(buffer.readableBytes() == 2 * length && buffer.readSlice(length).equals(buffer.readSlice(length)),
                        "wire mismatch " + encoded);
            } finally {
                buffer.release();
            }
        }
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
