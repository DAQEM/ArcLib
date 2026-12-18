package com.daqem.arc.model;

import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArcItemStackTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void acceptsOnlyAnId() {
        ItemStack itemStack = parse("\"minecraft:apple\"").result().orElseThrow().getItemStack();
        assertTrue(itemStack.is(Items.APPLE));
        assertEquals(1, itemStack.getCount());
    }

    @Test
    void acceptsTheTagAsObjectAndAsString() {
        for (String tag : new String[]{
                "{\"Enchantments\": [{\"id\": \"minecraft:sharpness\", \"lvl\": 3}]}",
                "\"{Enchantments:[{id:\\\"minecraft:sharpness\\\",lvl:3s}]}\""
        }) {
            ItemStack itemStack = parse("{\"id\": \"minecraft:diamond_sword\", \"tag\": " + tag + "}").result().orElseThrow().getItemStack();
            assertEquals(3, EnchantmentHelper.getItemEnchantmentLevel(Enchantments.SHARPNESS, itemStack));
        }
    }

    @Test
    void survivesEncoding() {
        ItemStack itemStack = new ItemStack(Items.BOW, 1);
        itemStack.enchant(Enchantments.POWER_ARROWS, 4);
        var json = ArcItemStack.CODEC.encodeStart(JsonOps.INSTANCE, new ArcItemStack(itemStack)).result().orElseThrow();
        ItemStack decoded = ArcItemStack.CODEC.parse(JsonOps.INSTANCE, json).result().orElseThrow().getItemStack();
        assertEquals(4, EnchantmentHelper.getItemEnchantmentLevel(Enchantments.POWER_ARROWS, decoded));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "\"minecraft:air\"",
            "\"minecraft:unknown\"",
            "{\"id\": \"minecraft:air\"}",
            "{\"id\": \"minecraft:apple\", \"count\": 0}",
            "{\"id\": \"minecraft:apple\", \"count\": 100}",
            "{\"id\": \"minecraft:apple\", \"count\": \"two\"}",
            "{\"id\": \"minecraft:apple\", \"tag\": \"{\"}",
            "{\"count\": 2}"
    })
    void rejectsInvalidItems(String json) {
        assertTrue(parse(json).error().isPresent());
    }

    private static DataResult<ArcItemStack> parse(String json) {
        return ArcItemStack.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json));
    }
}
