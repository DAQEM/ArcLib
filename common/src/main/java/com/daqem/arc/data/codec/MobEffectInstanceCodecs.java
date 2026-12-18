package com.daqem.arc.data.codec;

import com.daqem.knot.api.codec.KnotStreamCodecs;
import com.daqem.knot.api.codec.StreamCodec;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;

import java.util.Optional;

/**
 * The codecs that {@link MobEffectInstance} has itself since Minecraft 1.20.5. Its NBT methods can't be used instead,
 * as those lose an amplifier above 127.
 */
public final class MobEffectInstanceCodecs {

    public static final Codec<MobEffectInstance> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    BuiltInRegistries.MOB_EFFECT.byNameCodec().fieldOf("id").forGetter(MobEffectInstance::getEffect),
                    Details.MAP_CODEC.forGetter(Details::of)
            ).apply(instance, (effect, details) -> details.create(effect))
    );

    public static final StreamCodec<FriendlyByteBuf, MobEffectInstance> STREAM_CODEC = StreamCodec.composite(
            KnotStreamCodecs.MOB_EFFECT,
            MobEffectInstance::getEffect,
            StreamCodec.of(Details::write, Details::read),
            Details::of,
            (effect, details) -> details.create(effect)
    );

    private MobEffectInstanceCodecs() {
    }

    private record Details(int amplifier, int duration, boolean ambient, boolean showParticles, boolean showIcon, Optional<Details> hiddenEffect) {

        private static final MapCodec<Details> MAP_CODEC = RecordCodecBuilder.mapCodec(instance ->
                instance.group(
                        StrictOptionalField.of("amplifier", ExtraCodecs.intRange(0, 255), 0).forGetter(Details::amplifier),
                        StrictOptionalField.of("duration", Codec.INT, 0).forGetter(Details::duration),
                        StrictOptionalField.of("ambient", Codec.BOOL, false).forGetter(Details::ambient),
                        StrictOptionalField.of("show_particles", Codec.BOOL, true).forGetter(Details::showParticles),
                        StrictOptionalField.of("show_icon", Codec.BOOL).forGetter(details -> Optional.of(details.showIcon())),
                        StrictOptionalField.of("hidden_effect", ExtraCodecs.lazyInitializedCodec(() -> Details.CODEC)).forGetter(Details::hiddenEffect)
                ).apply(instance, (amplifier, duration, ambient, showParticles, showIcon, hiddenEffect) ->
                        new Details(amplifier, duration, ambient, showParticles, showIcon.orElse(showParticles), hiddenEffect))
        );
        private static final Codec<Details> CODEC = MAP_CODEC.codec();

        private static Details of(MobEffectInstance effect) {
            return new Details(
                    effect.getAmplifier(),
                    effect.getDuration(),
                    effect.isAmbient(),
                    effect.isVisible(),
                    effect.showIcon(),
                    Optional.ofNullable(effect.hiddenEffect).map(Details::of)
            );
        }

        private MobEffectInstance create(MobEffect effect) {
            return new MobEffectInstance(
                    effect,
                    this.duration,
                    this.amplifier,
                    this.ambient,
                    this.showParticles,
                    this.showIcon,
                    this.hiddenEffect.map(details -> details.create(effect)).orElse(null),
                    effect.createFactorData()
            );
        }

        private static void write(FriendlyByteBuf buf, Details details) {
            buf.writeVarInt(details.amplifier);
            buf.writeVarInt(details.duration);
            buf.writeBoolean(details.ambient);
            buf.writeBoolean(details.showParticles);
            buf.writeBoolean(details.showIcon);
            buf.writeOptional(details.hiddenEffect, Details::write);
        }

        private static Details read(FriendlyByteBuf buf) {
            return new Details(
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readBoolean(),
                    buf.readBoolean(),
                    buf.readBoolean(),
                    buf.readOptional(Details::read)
            );
        }
    }
}
