package com.daqem.arc.data;

import com.mojang.serialization.DynamicOps;
import net.minecraft.core.HolderLookup;

public class RegistryOpsContext {
    private static volatile HolderLookup.Provider PROVIDER;
    private static final ScopedValue<net.minecraft.resources.RegistryOps<?>> CURRENT = ScopedValue.newInstance();

    public static <T> T withOps(DynamicOps<?> ops, java.util.function.Supplier<T> work) {
        if (ops instanceof net.minecraft.resources.RegistryOps<?> registries) {
            return ScopedValue.where(CURRENT, registries).call(work::get);
        }
        return work.get();
    }

    public static void set(HolderLookup.Provider provider) {
        PROVIDER = provider;
    }

    public static <T> DynamicOps<T> getOps(DynamicOps<T> delegate) {
        if (CURRENT.isBound()) return CURRENT.get().withParent(delegate);
        if (PROVIDER != null) {
            return PROVIDER.createSerializationContext(delegate);
        }
        return delegate;
    }
}