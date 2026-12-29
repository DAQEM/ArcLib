package com.daqem.arc.test;

import com.daqem.arc.api.action.IAction;
import com.daqem.arc.api.action.IActionSerializer;
import com.daqem.arc.api.condition.ICondition;
import com.daqem.arc.api.condition.IConditionSerializer;
import com.daqem.arc.api.definition.*;
import com.daqem.arc.api.math.INumberProvider;
import com.daqem.arc.api.math.INumberProviderSerializer;
import com.daqem.arc.api.reward.IReward;
import com.daqem.arc.api.reward.IRewardSerializer;
import com.google.gson.*;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.util.GsonHelper;

import java.util.ArrayList;

/** Build a minimal valid example from each serializer's advertised fields, then cross the packet boundary. */
final class DefinitionChecks {
    static void run(RegistryAccess registries) {
        var errors = new ArrayList<String>();
        for (var definition : ArcCodecs.definitions(TestMod.getId("example"))) {
            try {
                verify(definition, registries);
            } catch (RuntimeException | AssertionError error) {
                errors.add(definition.kind() + " " + definition.id() + " " + error);
            }
        }
        ArcChecks.check(errors.isEmpty(), errors.toString());
    }

    private static <T> void verify(ArcDefinition<T> definition, RegistryAccess registries) {
        ArcChecks.check(definition.supportsEncoding(), "missing field encoder");
        var json = new JsonObject();
        json.addProperty("type", definition.id().toString());
        for (var field : definition.fields()) {
            switch (field.type()) {
                case ITEM, BLOCK, EFFECT, ENCHANTMENT ->
                        ArcChecks.check(field.children().stream().anyMatch(f -> f.name().equals("id") && f.registry() != null),
                                "missing template picker");
            }
            if (field.required()) json.add(field.name(), sample(field));
        }
        switch (definition.id().getPath()) {
            case "in_area" -> json.addProperty("radius", 5);
            case "item_in_inventory", "item_in_hand", "remove_item" -> json.addProperty("item", "minecraft:stone");
        }
        var ops = registries.createSerializationContext(JsonOps.INSTANCE);
        var codec = definition.codec();
        T value = codec.parse(ops, json).getOrThrow();
        var canonical = codec.encodeStart(ops, value).getOrThrow();
        var copy = codec.parse(ops, canonical).getOrThrow();
        ArcChecks.check(canonical.equals(codec.encodeStart(ops, copy).getOrThrow()), "unstable encoding");
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        var id = TestMod.getId("example");
        try {
            var packet = switch (value) {
                case IAction action -> {
                    IActionSerializer.toNetwork(action, buffer);
                    yield ArcCodecs.action(id).encodeStart(ops, IActionSerializer.fromNetwork(buffer));
                }
                case ICondition condition -> {
                    IConditionSerializer.toNetwork(condition, buffer, id);
                    yield ArcCodecs.condition(id).encodeStart(ops, IConditionSerializer.fromNetwork(buffer));
                }
                case IReward reward -> {
                    IRewardSerializer.toNetwork(reward, buffer, id);
                    yield ArcCodecs.reward(id).encodeStart(ops, IRewardSerializer.fromNetwork(buffer));
                }
                case INumberProvider provider -> {
                    INumberProviderSerializer.toNetwork(provider, buffer);
                    yield ArcCodecs.NUMBER_PROVIDER.encodeStart(ops, INumberProviderSerializer.fromNetworkStatic(buffer));
                }
                default -> throw new AssertionError(definition.id());
            };
            ArcChecks.check(!buffer.isReadable() && canonical.equals(packet.getOrThrow()), "packet mismatch " + canonical);
        } finally {
            buffer.release();
        }
    }

    private static JsonElement sample(ArcField field) {
        if (field.list()) return new JsonArray();
        return switch (field.type()) {
            case BOOLEAN -> new JsonPrimitive(true);
            case INTEGER, NUMBER, NUMBER_PROVIDER -> new JsonPrimitive(1);
            case ENUM -> new JsonPrimitive(field.choices().getFirst());
            case STRING -> new JsonPrimitive("test");
            case OBJECT -> GsonHelper.parse("{\"type\":\"arc:player\",\"id\":\"arc:player\"}");
            case ITEM, BLOCK -> new JsonPrimitive("minecraft:stone");
            case ENCHANTMENT -> GsonHelper.parse("{\"id\":\"minecraft:fortune\",\"level\":1}");
            case EFFECT -> new JsonPrimitive("minecraft:speed");
            case IDENTIFIER -> new JsonPrimitive("minecraft:" + switch (field.name()) {
                case "entity_type" -> "cow";
                case "sound" -> "entity.cow.hurt";
                case "effect" -> "speed";
                case "stat" -> "jump";
                case "dimension" -> "overworld";
                default -> "stone";
            });
            default -> throw new AssertionError(field.name());
        };
    }
}
