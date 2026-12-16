package com.daqem.arc.api.math;

import com.daqem.arc.data.serializer.ArcSerializer;
import com.daqem.arc.registry.ArcRegistry;
import com.google.gson.JsonObject;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.Objects;

public interface INumberProviderSerializer<T extends INumberProvider> extends ArcSerializer {

    T fromJson(JsonObject jsonObject);

    T fromNetwork(FriendlyByteBuf friendlyByteBuf);

    static INumberProvider fromNetworkStatic(FriendlyByteBuf friendlyByteBuf) {
        ResourceLocation resourceLocation = friendlyByteBuf.readResourceLocation();
        return ArcRegistry.NUMBER_PROVIDER.getOptional(resourceLocation).orElseThrow(
                () -> new IllegalArgumentException("Unknown number provider serializer " + resourceLocation)
        ).getSerializer().fromNetwork(friendlyByteBuf);
    }

    @SuppressWarnings("unchecked")
    static <T extends INumberProvider> void toNetwork(T provider, FriendlyByteBuf friendlyByteBuf) {
        friendlyByteBuf.writeResourceLocation(Objects.requireNonNull(ArcRegistry.NUMBER_PROVIDER.getKey(provider.getType())));
        ((INumberProviderSerializer<T>) provider.getSerializer()).toNetwork(friendlyByteBuf, provider);
    }

    default void toNetwork(FriendlyByteBuf friendlyByteBuf, T type) {
    }
}