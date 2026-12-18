package com.daqem.arc.model;

import com.daqem.knot.api.codec.ByteBufCodecs;
import com.daqem.knot.api.codec.KnotStreamCodecs;
import com.daqem.knot.api.codec.StreamCodec;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.enchantment.Enchantment;

public record ArcEnchantment(Enchantment enchantment, int level) {

    public static final Codec<ArcEnchantment> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    BuiltInRegistries.ENCHANTMENT.byNameCodec().fieldOf("id").forGetter(ArcEnchantment::enchantment),
                    Codec.intRange(1, 255).fieldOf("level").forGetter(ArcEnchantment::level)
            ).apply(instance, ArcEnchantment::new)
    );

    public static final StreamCodec<FriendlyByteBuf, ArcEnchantment> STREAM_CODEC = StreamCodec.composite(
            KnotStreamCodecs.ENCHANTMENT,
            ArcEnchantment::enchantment,
            ByteBufCodecs.INT,
            ArcEnchantment::level,
            ArcEnchantment::new
    );
}
