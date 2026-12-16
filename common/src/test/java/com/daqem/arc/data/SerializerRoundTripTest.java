package com.daqem.arc.data;

import com.daqem.arc.api.action.IAction;
import com.daqem.arc.api.action.IActionSerializer;
import com.daqem.arc.api.condition.ICondition;
import com.daqem.arc.api.condition.IConditionSerializer;
import com.daqem.arc.api.math.INumberProvider;
import com.daqem.arc.api.math.INumberProviderSerializer;
import com.daqem.arc.api.reward.IReward;
import com.daqem.arc.api.reward.IRewardSerializer;
import com.daqem.arc.registry.ArcRegistry;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import io.netty.buffer.Unpooled;
import net.minecraft.SharedConstants;
import net.minecraft.core.Registry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import java.io.InputStreamReader;
import java.io.Reader;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Parses every type from JSON, sends it through a buffer like a packet does, and expects the same object on the other
 * side.
 */
class SerializerRoundTripTest {

    private static final ResourceLocation LOCATION = new ResourceLocation("test", "round_trip");
    private static JsonObject samples;

    @BeforeAll
    static void bootstrap() throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        ArcRegistry.init();
        // The loaders make a value available as soon as it is registered, Minecraft only does that when freezing
        Stream.of(ArcRegistry.ACTION, ArcRegistry.REWARD, ArcRegistry.CONDITION, ArcRegistry.ACTION_HOLDER, ArcRegistry.NUMBER_PROVIDER)
                .forEach(Registry::freeze);
        try (Reader reader = new InputStreamReader(Objects.requireNonNull(
                SerializerRoundTripTest.class.getResourceAsStream("/serializer_samples.json")), StandardCharsets.UTF_8)) {
            samples = GsonHelper.parse(reader);
        }
    }

    @TestFactory
    Stream<DynamicTest> conditions() {
        return samples("conditions", sample -> {
            ICondition condition = ArcRegistry.CONDITION.getOptional(type(sample)).orElseThrow().getSerializer().fromJson(LOCATION, sample);
            assertEquals(GsonHelper.getAsBoolean(sample, "inverted", false), condition.isInverted());
            assertRoundTrip(condition, (value, buf) -> IConditionSerializer.toNetwork(value, buf, LOCATION), IConditionSerializer::fromNetwork);
        });
    }

    @TestFactory
    Stream<DynamicTest> rewards() {
        return samples("rewards", sample -> {
            IReward reward = ArcRegistry.REWARD.getOptional(type(sample)).orElseThrow().getSerializer().fromJson(LOCATION, sample);
            assertEquals(GsonHelper.getAsDouble(sample, "chance", 100), reward.getChance());
            assertEquals(GsonHelper.getAsInt(sample, "priority", 1), reward.getPriority());
            assertRoundTrip(reward, (value, buf) -> IRewardSerializer.toNetwork(value, buf, LOCATION), IRewardSerializer::fromNetwork);
        });
    }

    @TestFactory
    Stream<DynamicTest> numberProviders() {
        return samples("number_providers", sample -> {
            INumberProvider provider = ArcRegistry.NUMBER_PROVIDER.getOptional(type(sample)).orElseThrow().getSerializer().fromJson(sample);
            assertRoundTrip(provider, INumberProviderSerializer::toNetwork, INumberProviderSerializer::fromNetworkStatic);
        });
    }

    @TestFactory
    Stream<DynamicTest> actions() {
        return ArcRegistry.ACTION.keySet().stream().sorted().map(type -> DynamicTest.dynamicTest(type.toString(), () -> {
            JsonObject json = action(type.toString());
            json.add("conditions", samples.getAsJsonArray("conditions"));
            json.add("rewards", samples.getAsJsonArray("rewards"));
            IAction action = ActionManager.fromJson(LOCATION, json);
            assertEquals(type, action.getType().getIdentifier());
            assertEquals(LOCATION, action.getIdentifier());
            assertEquals(new ResourceLocation("arc", "default"), action.getActionHolderLocation());
            assertRoundTrip(action, (value, buf) -> IActionSerializer.STREAM_CODEC.encode(buf, value), IActionSerializer.STREAM_CODEC::decode);
        }));
    }

    @Test
    void everyTypeHasASample() {
        assertSampled(ArcRegistry.CONDITION, "conditions");
        assertSampled(ArcRegistry.REWARD, "rewards");
        assertSampled(ArcRegistry.NUMBER_PROVIDER, "number_providers");
    }

    @Test
    void unknownTypesAreRejected() {
        assertThrows(JsonParseException.class, () -> ActionManager.fromJson(LOCATION, action("arc:unknown")));
        for (String list : List.of("conditions", "rewards")) {
            JsonObject json = action("arc:on_jump");
            json.add(list, GsonHelper.parseArray("[{\"type\": \"arc:unknown\"}]"));
            assertThrows(JsonParseException.class, () -> ActionManager.fromJson(LOCATION, json));
        }
    }

    private static JsonObject action(String type) {
        return GsonHelper.parse("{\"type\": \"%s\", \"holder\": {\"id\": \"arc:default\", \"type\": \"arc:player\"}}".formatted(type));
    }

    private static Stream<DynamicTest> samples(String key, SampleTest test) {
        return elements(key).map(sample -> DynamicTest.dynamicTest(sample.toString(), () -> test.run(sample)));
    }

    private static Stream<JsonObject> elements(String key) {
        JsonArray array = samples.getAsJsonArray(key);
        return StreamSupport.stream(array.spliterator(), false).map(JsonElement::getAsJsonObject);
    }

    private static ResourceLocation type(JsonObject sample) {
        return new ResourceLocation(GsonHelper.getAsString(sample, "type"));
    }

    private static void assertSampled(Registry<?> registry, String key) {
        Set<ResourceLocation> sampled = elements(key).map(SerializerRoundTripTest::type).collect(Collectors.toCollection(TreeSet::new));
        assertEquals(new TreeSet<>(registry.keySet()), sampled);
    }

    private static <T> void assertRoundTrip(T value, BiConsumer<T, FriendlyByteBuf> encoder, Function<FriendlyByteBuf, T> decoder) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            encoder.accept(value, buf);
            assertEquals(describe(value), describe(decoder.apply(buf)));
            assertEquals(0, buf.readableBytes(), "unread bytes");
        } finally {
            buf.release();
        }
    }

    /**
     * Lists every field, because most of the types have no equals method.
     */
    private static String describe(Object value) {
        if (value instanceof ItemStack itemStack) {
            return itemStack.save(new CompoundTag()).toString();
        }
        if (value instanceof MobEffectInstance effect) {
            return effect + ", visible=" + effect.isVisible() + ", icon=" + effect.showIcon() + ", hidden=" + describe(effect.hiddenEffect);
        }
        if (value instanceof List<?> list) {
            return list.stream().map(SerializerRoundTripTest::describe).toList().toString();
        }
        if (value == null || value instanceof Enum<?> || !value.getClass().getName().startsWith("com.daqem.arc.")) {
            return String.valueOf(value);
        }
        if (ArcRegistry.ACTION_HOLDER.stream().anyMatch(type -> type == value)) {
            return value.getClass().getName();
        }
        StringBuilder description = new StringBuilder(value.getClass().getSimpleName());
        for (Class<?> type = value.getClass(); type != Object.class; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers())) {
                    field.setAccessible(true);
                    try {
                        description.append(' ').append(field.getName()).append('=').append(describe(field.get(value)));
                    } catch (IllegalAccessException e) {
                        throw new AssertionError(e);
                    }
                }
            }
        }
        return description.toString();
    }

    @FunctionalInterface
    private interface SampleTest {
        void run(JsonObject sample);
    }
}
