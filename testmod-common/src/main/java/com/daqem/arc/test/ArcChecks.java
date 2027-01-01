package com.daqem.arc.test;

import com.daqem.arc.api.action.ActionIndex;
import com.daqem.arc.api.action.IActionType;
import com.daqem.arc.api.action.data.ActionDataBuilder;
import com.daqem.arc.api.player.ArcPlayer;
import com.daqem.arc.api.condition.ConditionEvaluator;
import com.daqem.arc.api.condition.IConditionType;
import com.daqem.arc.api.player.ArcServerPlayer;
import com.daqem.arc.data.condition.entity.EntityTypesCondition;
import com.daqem.arc.data.condition.movement.DistanceCondition;
import com.daqem.arc.data.math.ConstantNumberProvider;
import net.minecraft.resources.Identifier;
import com.daqem.arc.api.action.data.IActionDataType;
import com.daqem.arc.data.condition.AndCondition;
import com.daqem.arc.data.condition.combat.CriticalHitCondition;
import com.daqem.arc.api.player.holder.PlayerActionHolder;
import com.daqem.arc.data.ActionHolderManager;
import com.daqem.arc.data.ActionManager;
import com.google.gson.JsonObject;
import com.daqem.arc.data.reward.item.RemoveItemReward;
import com.daqem.arc.data.reward.experience.RemoveXpReward;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerPlayer;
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
        DefinitionChecks.run(registry);
        var ops = registry.createSerializationContext(JsonOps.INSTANCE);
        var definitions = ArcCodecs.definitions(TestMod.getId("example"));
        check(definitions.size() > 150, "incomplete Arc registry");
        check(ArcCodecs.NUMBER_PROVIDER.parse(ops, new JsonObject()).error().isPresent(), "invalid provider accepted");
        var legacy = new CriticalHitCondition(false) {
            @Override public IConditionType<?> getType() {
                return new IConditionType<CriticalHitCondition>() {
                    public Identifier getIdentifier() { return TestMod.getId("legacy"); }
                    public Serializer getSerializer() { return new Serializer(); }
                };
            }
        };
        check(ArcCodecs.condition(TestMod.getId("legacy")).encodeStart(ops, legacy).error().isPresent(),
                "silently encoded a legacy serializer with unknown fields");
        var loaded = ActionHolderManager.getInstance().getActions();
        var example = ArcCodecs.action(TestMod.getId("state")).parse(ops, GsonHelper.parse("""
                {
                  "type":"arc:on_jump", "holder":{"type":"arc:player","id":"arc:player"},
                  "conditions":[
                    {"type":"arc:and", "conditions":[
                      {"type":"arc:in_area","x":0,"y":4,"z":0,"radius":8},
                      {"type":"arc:stat","stat":"minecraft:jump","value":0},
                      {"type":"arc:biome","biomes":["#minecraft:is_overworld"]},
                      {"type":"arc:has_advancement","id":"minecraft:story/root"}
                    ]},
                    {"type":"arc:item_in_inventory","items":["#minecraft:logs","minecraft:oak_log"],"count":3},
                    {"type":"arc:item_in_inventory","item":"minecraft:stone"}
                  ],
                  "rewards":[
                    {"type":"arc:remove_item","items":["#minecraft:logs"],"amount":3},
                    {"type":"arc:remove_xp","amount":{"type":"arc:calculate","base":1,
                      "modifiers":[{"operator":"add","value":1}]}}
                  ]
                }
                """)).getOrThrow();
        loaded.add(example);
        var dataForChecks = new ActionDataBuilder(player, IActionType.JUMP).build();
        var serverPlayer = (ServerPlayer) player;
        var inventory = serverPlayer.getInventory();
        var original = inventory.getItem(0);
        inventory.setItem(0, new ItemStack(Items.OAK_LOG, 2));
        var names = example.getConditions().get(1).getIcons(registry);
        check(names.stream().anyMatch(stack -> stack.is(Items.BIRCH_LOG)), "missing tag icons");
        names.getFirst().shrink(1);
        check(!example.getConditions().get(1).getIcons(registry).getFirst().isEmpty(), "icon mutated condition");
        var named = ArcCodecs.reward(TestMod.getId("named")).parse(ops, GsonHelper.parse("""
                {"type":"arc:remove_item","items":[{"id":"minecraft:oak_log",
                 "components":{"minecraft:custom_name":"special"}}],"check_components":"contains","amount":1}
                """)).getOrThrow();
        check(!((RemoveItemReward) named).tryRemove(dataForChecks), "ignored component mismatch");
        inventory.getItem(0).set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                net.minecraft.network.chat.Component.literal("special"));
        check(((RemoveItemReward) named).tryRemove(dataForChecks), "missing component match");
        inventory.setItem(0, new ItemStack(Items.OAK_LOG, 2));
        var remove = (RemoveItemReward) example.getRewards().getFirst();
        check(!remove.tryRemove(dataForChecks) && inventory.getItem(0).getCount() == 2, "partial removal");
        check(!example.getConditions().get(1).isMet(dataForChecks), "double-counted tag and id");
        inventory.setItem(0, new ItemStack(Items.OAK_LOG, 4));
        check(example.getConditions().get(1).isMet(dataForChecks), "missing tag match");
        check(remove.tryRemove(dataForChecks) && inventory.getItem(0).getCount() == 1, "wrong removal");
        inventory.setItem(0, original);
        var xp = (RemoveXpReward) example.getRewards().getLast();
        long points = RemoveXpReward.points(serverPlayer);
        serverPlayer.giveExperiencePoints(2);
        check(xp.tryRemove(dataForChecks) && RemoveXpReward.points(serverPlayer) == points, "wrong XP");
        var levels = (RemoveXpReward) ArcCodecs.reward(TestMod.getId("levels")).parse(ops, GsonHelper.parse("""
                {"type":"arc:remove_xp","amount":3,"levels":true}
                """)).getOrThrow();
        int initialLevel = serverPlayer.experienceLevel;
        serverPlayer.giveExperienceLevels(3);
        check(levels.tryRemove(dataForChecks) && serverPlayer.experienceLevel == initialLevel, "wrong XP levels");
        var checks = ConditionEvaluator.check(dataForChecks, example.getConditions().getFirst()).children();
        check(checks.get(0).passed() && checks.get(1).passed() && checks.get(2).passed(), "area/stat/biome " + checks);
        check(checks.get(3).passed(), "persistent advancement");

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
        var distance = new DistanceCondition(false, new ConstantNumberProvider(1));
        var distances = ((ArcServerPlayer) player).arc$getActionLastMetDistances();
        double initial = distances.getOrDefault(distance, 0.0);
        var movement = new ActionDataBuilder(player, IActionType.WALK)
                .withData(IActionDataType.DISTANCE_IN_CM, initial + 120.0).build();
        check(ConditionEvaluator.check(movement, distance).passed() && distances.getOrDefault(distance, 0.0) == initial,
                "preview consumed distance");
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
        heldItemsAndTrace(player, ops);
        entityTypeTags(player, ops);
    }

    private static void entityTypeTags(ArcPlayer player, com.mojang.serialization.DynamicOps<com.google.gson.JsonElement> ops) {
        var condition = (EntityTypesCondition) ArcCodecs.condition(TestMod.getId("undead")).parse(ops, GsonHelper.parse("""
                {"type":"arc:entity_types","entity_types":["#minecraft:undead","minecraft:pig"]}
                """)).getOrThrow();
        check(condition.getEntityTypes().equals(List.of(EntityTypes.PIG)) && condition.getEntityTypeTags().size() == 1,
                "entity type tag dropped " + condition.getEntityTypes() + " " + condition.getEntityTypeTags());
        var level = player.arc$getLevel();
        java.util.function.Predicate<EntityType<?>> met = type -> {
            Entity entity = type.create(level, EntitySpawnReason.COMMAND);
            check(entity != null, "could not create " + type);
            return condition.isMet(new ActionDataBuilder(player, IActionType.KILL_ENTITY)
                    .withData(IActionDataType.ENTITY, entity).build());
        };
        check(met.test(EntityTypes.ZOMBIE) && met.test(EntityTypes.SKELETON) && met.test(EntityTypes.PHANTOM), "entity type tag not matched");
        check(met.test(EntityTypes.PIG), "entity type id not matched");
        check(!met.test(EntityTypes.COW) && !met.test(EntityTypes.CREEPER), "entity type tag matched too much");
        var inverted = (EntityTypesCondition) ArcCodecs.condition(TestMod.getId("undead")).parse(ops, GsonHelper.parse("""
                {"type":"arc:entity_types","entity_types":["#minecraft:undead"],"inverted":true}
                """)).getOrThrow();
        var zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        check(!ConditionEvaluator.check(new ActionDataBuilder(player, IActionType.KILL_ENTITY)
                .withData(IActionDataType.ENTITY, zombie).build(), inverted).passed(), "inverted entity type tag");
    }

    private static void heldItemsAndTrace(ArcPlayer player, com.mojang.serialization.DynamicOps<com.google.gson.JsonElement> ops) {
        var serverPlayer = (ServerPlayer) player;
        var hand = ArcCodecs.condition(TestMod.getId("hand")).parse(ops, GsonHelper.parse("""
                {"type":"arc:item_in_hand","items":["#minecraft:logs","minecraft:stick"],"hand":"main_hand"}
                """)).getOrThrow();
        var legacyHand = ArcCodecs.condition(TestMod.getId("hand")).parse(ops, GsonHelper.parse("""
                {"type":"arc:item_in_hand","item":"minecraft:stick"}
                """)).getOrThrow();
        var data = new ActionDataBuilder(player, IActionType.JUMP).build();
        var held = serverPlayer.getMainHandItem().copy();
        try {
            serverPlayer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.BIRCH_LOG));
            check(hand.isMet(data) && !legacyHand.isMet(data), "held tag");
            check(hand.getIcons(player.arc$getLevel().registryAccess()).stream().anyMatch(s -> s.is(Items.OAK_LOG)), "held tag icons");
            serverPlayer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            check(hand.isMet(data) && legacyHand.isMet(data), "held alternative");
            serverPlayer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            check(!hand.isMet(data), "empty hand matched");

            // Trace a dispatched action that fails, then one that fires.
            var json = GsonHelper.parse("""
                    {"type":"arc:on_jump","holder":{"type":"arc:player","id":"arc:player"},
                     "conditions":[{"type":"arc:item_in_hand","item":"#minecraft:logs"}],
                     "rewards":[{"type":"arc:exp","min":0,"max":0}]}
                    """);
            var action = ArcCodecs.action(TestMod.getId("traced")).parse(ops, json).getOrThrow();
            var manager = ActionHolderManager.getInstance();
            manager.registerDynamic(action);
            try {
                com.daqem.arc.api.action.ActionTrace.start(serverPlayer, action.getIdentifier());
                new ActionDataBuilder(player, IActionType.JUMP).build().sendToAction();
                var summary = com.daqem.arc.api.action.ActionTrace.get(serverPlayer, action.getIdentifier()).orElseThrow();
                check(summary.events() == 1 && summary.fired() == 0 && summary.last().outcome()
                        == com.daqem.arc.api.action.ActionTrace.Outcome.CONDITIONS_FAILED
                        && summary.last().failedCondition() != null
                        && !summary.last().conditions().passed(), "failed trace " + summary);
                serverPlayer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_LOG));
                new ActionDataBuilder(player, IActionType.JUMP).build().sendToAction();
                summary = com.daqem.arc.api.action.ActionTrace.get(serverPlayer, action.getIdentifier()).orElseThrow();
                check(summary.events() == 2 && summary.fired() == 1 && summary.last().outcome()
                        == com.daqem.arc.api.action.ActionTrace.Outcome.FIRED
                        && summary.last().rewards().size() == 1 && summary.last().rewards().getFirst().applied(),
                        "fired trace " + summary);
                check(com.daqem.arc.api.action.ActionTrace.stop(serverPlayer, action.getIdentifier())
                        && !com.daqem.arc.api.action.ActionTrace.isTracing(serverPlayer, action.getIdentifier()), "trace stop");
            } finally {
                com.daqem.arc.api.action.ActionTrace.clear(serverPlayer);
                manager.removeDynamic(action.getIdentifier());
            }
        } finally {
            serverPlayer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, held);
        }
    }
}
