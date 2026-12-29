package com.daqem.arc.api.definition;

import com.daqem.arc.api.ComponentMatchType;
import com.daqem.arc.api.ComparisonType;
import com.daqem.arc.api.action.IAction;
import com.daqem.arc.api.action.holder.IActionHolder;
import com.daqem.arc.api.condition.ICondition;
import com.daqem.arc.api.math.INumberProvider;
import com.daqem.arc.api.reward.IReward;
import com.daqem.arc.data.ActionManager;
import com.daqem.arc.data.RegistryOpsContext;
import com.daqem.arc.data.math.CalculateNumberProvider;
import com.daqem.arc.data.math.ConstantNumberProvider;
import com.daqem.arc.model.*;
import com.daqem.arc.registry.ArcRegistry;
import com.google.gson.*;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.block.Block;

import java.util.*;
import java.util.function.Function;

import static com.daqem.arc.api.definition.ArcField.Type.*;

/** Registry-dispatched codecs for Arc's existing JSON format. Action ids come from the enclosing resource. */
public final class ArcCodecs {
    private ArcCodecs() {}

    public static Codec<IAction> action(Identifier id) {
        return codec(element -> ActionManager.fromJson(id, element.getAsJsonObject()));
    }

    public static Codec<IAction> inline(Identifier id, IActionHolder owner) {
        return codec(element -> ActionManager.fromJson(id, element.getAsJsonObject(), owner));
    }

    public static Codec<ICondition> condition(Identifier id) {
        return codec(element -> ArcRegistry.CONDITION.getOptional(type(element)).orElseThrow(
                () -> new JsonParseException("Unknown condition " + type(element)))
                .getSerializer().fromJson(id, element.getAsJsonObject()));
    }

    public static Codec<IReward> reward(Identifier id) {
        return codec(element -> ArcRegistry.REWARD.getOptional(type(element)).orElseThrow(
                () -> new JsonParseException("Unknown reward " + type(element)))
                .getSerializer().fromJson(id, element.getAsJsonObject()));
    }

    public static final Codec<INumberProvider> NUMBER_PROVIDER = codec(element -> {
        if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
            return new ConstantNumberProvider(element.getAsDouble());
        }
        return ArcRegistry.NUMBER_PROVIDER.getOptional(type(element)).orElseThrow(
                () -> new JsonParseException("Unknown number provider " + type(element)))
                .getSerializer().fromJson(element.getAsJsonObject());
    });

    private static Identifier type(JsonElement element) {
        return Identifier.parse(net.minecraft.util.GsonHelper.getAsString(element.getAsJsonObject(), "type"));
    }

    private static <A> Codec<A> codec(Function<JsonElement, A> reader) {
        return new Codec<>() {
            @Override
            public <T> DataResult<Pair<A, T>> decode(DynamicOps<T> ops, T input) {
                try {
                    A value = RegistryOpsContext.withOps(ops, () -> reader.apply(ops.convertTo(JsonOps.INSTANCE, input)));
                    return DataResult.success(Pair.of(value, ops.empty()));
                } catch (RuntimeException error) {
                    return DataResult.error(error::toString);
                }
            }

            @Override
            public <T> DataResult<T> encode(A input, DynamicOps<T> ops, T prefix) {
                try {
                    JsonElement value = RegistryOpsContext.withOps(ops, () -> json(input));
                    return Codec.PASSTHROUGH.encode(new Dynamic<>(JsonOps.INSTANCE, value), ops, prefix);
                } catch (RuntimeException error) {
                    return DataResult.error(error::toString);
                }
            }
        };
    }

    /** Snapshot after registry initialization. Includes third-party registrations. */
    public static List<ArcDefinition<?>> definitions(Identifier resourceId) {
        List<ArcDefinition<?>> entries = new ArrayList<>();
        ArcRegistry.ACTION.forEach(t -> entries.add(definition(ArcDefinition.Kind.ACTION, t.getIdentifier(), t.getSerializer(), action(resourceId))));
        ArcRegistry.CONDITION.forEach(t -> entries.add(definition(ArcDefinition.Kind.CONDITION, t.getIdentifier(), t.getSerializer(), condition(resourceId))));
        ArcRegistry.REWARD.forEach(t -> entries.add(definition(ArcDefinition.Kind.REWARD, t.getIdentifier(), t.getSerializer(), reward(resourceId))));
        ArcRegistry.NUMBER_PROVIDER.forEach(t -> entries.add(definition(ArcDefinition.Kind.NUMBER_PROVIDER, t.getIdentifier(), t.getSerializer(), NUMBER_PROVIDER)));
        return List.copyOf(entries);
    }

    private static <T> ArcDefinition<T> definition(ArcDefinition.Kind kind, Identifier id, Definable<?> serializer, Codec<T> codec) {
        String prefix = id.getNamespace() + "." + kind.name().toLowerCase(Locale.ROOT) + ".";
        if (kind == ArcDefinition.Kind.NUMBER_PROVIDER) prefix += "definition.";
        var declared = fields(kind, serializer);
        return new ArcDefinition<>(kind, id, prefix + id.getPath(), prefix + "description." + id.getPath(),
                declared.descriptors(), codec.validate(value -> id.equals(identifier(value)) || isLegacyAlias(kind, id, value)
                        ? DataResult.success(value) : DataResult.error(() -> "Expected " + id)), declared.supportsEncoding(id));
    }

    private static boolean isLegacyAlias(ArcDefinition.Kind kind, Identifier id, Object value) {
        return kind == ArcDefinition.Kind.CONDITION && id.toString().equals("arc:exp_level")
                && identifier(value).toString().equals("arc:exp_cost");
    }

    private static Identifier identifier(Object value) {
        return switch (value) {
            case IAction a -> a.getType().getIdentifier();
            case ICondition c -> c.getType().getIdentifier();
            case IReward r -> r.getType().getIdentifier();
            case INumberProvider p -> p.getType().getIdentifier();
            default -> throw new IllegalArgumentException("Unknown Arc value");
        };
    }

    private static <T> ArcFields<T> fields(ArcDefinition.Kind kind, Definable<T> serializer) {
        ArcFields<T> fields = new ArcFields<>();
        switch (kind) {
            case ACTION -> {
                ArcFields<IAction> holder = new ArcFields<>();
                holder.field("type", IDENTIFIER, a -> a.getActionHolderType().getIdentifier()).picker("arc:action_holder", false);
                holder.field("id", IDENTIFIER, IAction::getActionHolderLocation);
                fields.field("holder", OBJECT, a -> {
                    JsonObject object = new JsonObject();
                    holder.write((IAction) a, object);
                    return object;
                }).children(holder);
                fields.field("conditions", CONDITION, a -> ((IAction) a).getConditions()).emptyList();
                fields.field("rewards", REWARD, a -> ((IAction) a).getRewards()).emptyList();
            }
            case CONDITION -> fields.field("inverted", BOOLEAN, c -> ((ICondition) c).isInverted()).optional(false);
            case REWARD -> {
                fields.field("chance", NUMBER, r -> ((IReward) r).getChance()).optional(100).range(0, 100);
                fields.field("priority", INTEGER, r -> ((IReward) r).getPriority()).optional(1);
            }
            case NUMBER_PROVIDER -> {}
        }
        serializer.define(fields);
        return fields;
    }

    @SuppressWarnings("unchecked")
    private static <T> JsonElement object(ArcDefinition.Kind kind, Definable<T> serializer, Object value) {
        JsonObject out = new JsonObject();
        out.addProperty("type", identifier(value).toString());
        var declared = fields(kind, serializer);
        if (!declared.supportsEncoding(identifier(value))) {
            throw new IllegalArgumentException("Serializer for " + identifier(value) + " must implement define() to encode its fields");
        }
        declared.write((T) value, out);
        return out;
    }

    private static <T> JsonElement encode(Codec<T> codec, T value) {
        return codec.encodeStart(RegistryOpsContext.getOps(JsonOps.INSTANCE), value).getOrThrow();
    }

    static JsonElement json(Object value) {
        return switch (value) {
            case IAction a -> object(ArcDefinition.Kind.ACTION, a.getSerializer(), a);
            case ICondition c -> object(ArcDefinition.Kind.CONDITION, c.getSerializer(), c);
            case IReward r -> object(ArcDefinition.Kind.REWARD, r.getSerializer(), r);
            case INumberProvider p -> object(ArcDefinition.Kind.NUMBER_PROVIDER, p.getSerializer(), p);
            case JsonElement e -> e.deepCopy();
            case Number n -> new JsonPrimitive(n);
            case Boolean b -> new JsonPrimitive(b);
            case String s -> new JsonPrimitive(s);
            case Identifier id -> new JsonPrimitive(id.toString());
            case ResourceKey<?> key -> json(key.identifier());
            case ComparisonType c -> json(c.getSymbol());
            case ComponentMatchType c -> json(c.getSerializedName());
            case Enum<?> e -> json(e.name().toLowerCase(Locale.ROOT));
            case ItemStackTemplate i -> encode(ItemStackTemplate.CODEC, i);
            case ArcItemStack i -> encode(ArcItemStack.CODEC, i);
            case ArcBlockState b -> encode(ArcBlockState.CODEC, b);
            case ArcEnchantment e -> encode(ArcEnchantment.CODEC, e);
            case EntityDataProperty p -> encode(EntityDataProperty.CODEC, p);
            case Block b -> json(BuiltInRegistries.BLOCK.getKey(b));
            case EntityType<?> t -> json(BuiltInRegistries.ENTITY_TYPE.getKey(t));
            case MobEffect e -> json(BuiltInRegistries.MOB_EFFECT.getKey(e));
            case MobEffectInstance e -> encode(MobEffectInstance.CODEC, e);
            case CalculateNumberProvider.Modifier m -> {
                JsonObject modifier = new JsonObject();
                modifier.add("operator", json(m.operator()));
                modifier.add("value", json(m.value()));
                yield modifier;
            }
            case Iterable<?> values -> {
                JsonArray array = new JsonArray();
                for (Object element : values) array.add(json(element));
                yield array;
            }
            default -> throw new IllegalArgumentException("Supply JSON for " + value.getClass());
        };
    }
}
