package com.daqem.arc.data.codec;

import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import net.minecraft.SharedConstants;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MobEffectInstanceCodecsTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void usesTheDefaultsOfMinecraft() {
        MobEffectInstance effect = parse("{\"id\": \"minecraft:speed\", \"show_particles\": false}").result().orElseThrow();
        assertEquals(MobEffects.MOVEMENT_SPEED, effect.getEffect());
        assertEquals(0, effect.getAmplifier());
        assertEquals(0, effect.getDuration());
        assertFalse(effect.isAmbient());
        assertFalse(effect.isVisible());
        assertFalse(effect.showIcon(), "the icon follows the particles when it is not set");
    }

    @Test
    void keepsEverythingThroughJsonAndNetwork() {
        MobEffectInstance hidden = new MobEffectInstance(MobEffects.JUMP, 900, 1);
        MobEffectInstance effect = new MobEffectInstance(MobEffects.JUMP, 100, 255, true, false, true, hidden, MobEffects.JUMP.createFactorData());

        var json = MobEffectInstanceCodecs.CODEC.encodeStart(JsonOps.INSTANCE, effect).result().orElseThrow();
        assertSame(effect, MobEffectInstanceCodecs.CODEC.parse(JsonOps.INSTANCE, json).result().orElseThrow());

        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            MobEffectInstanceCodecs.STREAM_CODEC.encode(buf, effect);
            assertSame(effect, MobEffectInstanceCodecs.STREAM_CODEC.decode(buf));
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"amplifier\": 1}",
            "{\"id\": \"minecraft:unknown\"}",
            "{\"id\": \"minecraft:speed\", \"amplifier\": 256}",
            "{\"id\": \"minecraft:speed\", \"amplifier\": -1}",
            "{\"id\": \"minecraft:speed\", \"duration\": \"long\"}",
            "{\"id\": \"minecraft:speed\", \"hidden_effect\": {\"amplifier\": 256}}"
    })
    void rejectsInvalidEffects(String json) {
        assertTrue(parse(json).error().isPresent());
    }

    private static DataResult<MobEffectInstance> parse(String json) {
        return MobEffectInstanceCodecs.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json));
    }

    private static void assertSame(MobEffectInstance expected, MobEffectInstance actual) {
        assertEquals(expected, actual);
        assertEquals(expected.isVisible(), actual.isVisible());
        assertEquals(expected.showIcon(), actual.showIcon());
        assertNotNull(actual.hiddenEffect);
        assertEquals(expected.hiddenEffect, actual.hiddenEffect);
    }
}
