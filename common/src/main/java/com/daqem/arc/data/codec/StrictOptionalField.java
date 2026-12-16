package com.daqem.arc.data.codec;

import com.mojang.serialization.*;

import java.util.Optional;
import java.util.stream.Stream;

/**
 * An optional field that is an error when it is present but invalid.
 * <p>
 * {@link Codec#optionalFieldOf(String)} only does that since Minecraft 1.20.5. Before, it silently ignores an invalid
 * value, which hides mistakes in a datapack.
 */
public final class StrictOptionalField<A> extends MapCodec<Optional<A>> {

    private final String name;
    private final Codec<A> elementCodec;

    private StrictOptionalField(String name, Codec<A> elementCodec) {
        this.name = name;
        this.elementCodec = elementCodec;
    }

    public static <A> MapCodec<Optional<A>> of(String name, Codec<A> elementCodec) {
        return new StrictOptionalField<>(name, elementCodec);
    }

    public static <A> MapCodec<A> of(String name, Codec<A> elementCodec, A defaultValue) {
        return of(name, elementCodec).xmap(
                value -> value.orElse(defaultValue),
                value -> value.equals(defaultValue) ? Optional.empty() : Optional.of(value)
        );
    }

    @Override
    public <T> DataResult<Optional<A>> decode(DynamicOps<T> ops, MapLike<T> input) {
        T value = input.get(this.name);
        return value == null ? DataResult.success(Optional.empty()) : this.elementCodec.parse(ops, value).map(Optional::of);
    }

    @Override
    public <T> RecordBuilder<T> encode(Optional<A> input, DynamicOps<T> ops, RecordBuilder<T> prefix) {
        return input.isPresent() ? prefix.add(this.name, this.elementCodec.encodeStart(ops, input.get())) : prefix;
    }

    @Override
    public <T> Stream<T> keys(DynamicOps<T> ops) {
        return Stream.of(ops.createString(this.name));
    }
}
