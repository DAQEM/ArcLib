package com.daqem.arc.api.definition;

import com.daqem.arc.api.condition.ICondition;
import com.daqem.arc.api.condition.IConditionSerializer;
import com.daqem.arc.api.reward.IReward;
import com.daqem.arc.api.reward.IRewardSerializer;
import com.daqem.arc.data.RegistryOpsContext;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.util.GsonHelper;

import java.util.function.Function;

/** Optional wire format for new types only. Reuses the declared JSON fields after Arc's standard header. */
public interface FieldSerializer<T> extends Definable<T> {
    int MAX_LENGTH = 262144;

    @Override void define(ArcFields<T> fields);

    default void writeFields(RegistryFriendlyByteBuf buf, T value) {
        var fields = new ArcFields<T>();
        define(fields);
        var json = new JsonObject();
        RegistryOpsContext.withOps(RegistryOps.create(JsonOps.INSTANCE, buf.registries()), () -> {
            fields.write(value, json);
            return null;
        });
        buf.writeUtf(json.toString(), MAX_LENGTH);
    }

    default T readFields(RegistryFriendlyByteBuf buf, Function<JsonObject, T> reader) {
        return RegistryOpsContext.withOps(RegistryOps.create(JsonOps.INSTANCE, buf.registries()),
                () -> reader.apply(GsonHelper.parse(buf.readUtf(MAX_LENGTH))));
    }

    interface Condition<T extends ICondition> extends IConditionSerializer<T>, FieldSerializer<T> {
        @Override
        default T fromNetwork(Identifier id, RegistryFriendlyByteBuf buf, boolean inverted) {
            return readFields(buf, json -> fromJson(id, json, inverted));
        }

        @Override
        default void toNetwork(RegistryFriendlyByteBuf buf, T condition) {
            IConditionSerializer.super.toNetwork(buf, condition);
            writeFields(buf, condition);
        }
    }

    interface Reward<T extends IReward> extends IRewardSerializer<T>, FieldSerializer<T> {
        @Override
        default T fromNetwork(RegistryFriendlyByteBuf buf, double chance, int priority) {
            return readFields(buf, json -> fromJson(json, chance, priority));
        }

        @Override
        default void toNetwork(RegistryFriendlyByteBuf buf, T reward) {
            IRewardSerializer.super.toNetwork(buf, reward);
            writeFields(buf, reward);
        }
    }
}
