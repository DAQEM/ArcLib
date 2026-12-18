package com.daqem.arc.api;

import com.daqem.arc.model.ArcItemStack;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ComponentMatchTypeTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void noneIgnoresTheTag() {
        ItemStack named = new ItemStack(Items.DIAMOND_SWORD).setHoverName(Component.literal("Sword"));
        assertTrue(ComponentMatchType.NONE.matches(new ItemStack(Items.DIAMOND_SWORD), named));
    }

    @Test
    void exactIgnoresNoDamageButNotDamage() {
        // A new sword has the tag {Damage:0}, one from a recipe or the creative menu can have no tag at all
        ItemStack target = new ItemStack(Items.DIAMOND_SWORD);
        ItemStack withoutTag = new ItemStack(Items.DIAMOND_SWORD);
        withoutTag.setTag(null);
        assertTrue(ComponentMatchType.EXACT.matches(target, withoutTag));
        assertTrue(ComponentMatchType.EXACT.matches(withoutTag, target));

        ItemStack damaged = new ItemStack(Items.DIAMOND_SWORD);
        damaged.setDamageValue(5);
        assertFalse(ComponentMatchType.EXACT.matches(target, damaged));
    }

    @Test
    void exactRejectsOtherItemsAndExtraData() {
        assertFalse(ComponentMatchType.EXACT.matches(new ItemStack(Items.APPLE), new ItemStack(Items.STICK)));
        ItemStack named = new ItemStack(Items.APPLE).setHoverName(Component.literal("Fruit"));
        assertFalse(ComponentMatchType.EXACT.matches(new ItemStack(Items.APPLE), named));
    }

    @Test
    void jsonNumbersMatchRealEnchantments() {
        ItemStack target = parse("{\"id\": \"minecraft:bow\", \"tag\": {\"Enchantments\": [{\"id\": \"minecraft:power\", \"lvl\": 3}]}}");
        ItemStack bow = new ItemStack(Items.BOW);
        bow.enchant(Enchantments.POWER_ARROWS, 3);
        assertTrue(ComponentMatchType.EXACT.matches(target, bow));
        assertTrue(ComponentMatchType.CONTAINS.matches(target, bow));

        ItemStack weaker = new ItemStack(Items.BOW);
        weaker.enchant(Enchantments.POWER_ARROWS, 2);
        assertFalse(ComponentMatchType.EXACT.matches(target, weaker));
        assertFalse(ComponentMatchType.CONTAINS.matches(target, weaker));
    }

    @Test
    void containsAllowsExtraData() {
        ItemStack target = new ItemStack(Items.LEATHER_HELMET).setHoverName(Component.literal("Hat"));
        ItemStack current = target.copy();
        current.getOrCreateTagElement(ItemStack.TAG_DISPLAY).putInt(ItemStack.TAG_COLOR, 0xFF0000);
        current.enchant(Enchantments.UNBREAKING, 1);
        assertTrue(ComponentMatchType.CONTAINS.matches(target, current));
        assertFalse(ComponentMatchType.CONTAINS.matches(current, target));
        assertFalse(ComponentMatchType.EXACT.matches(target, current));
    }

    private static ItemStack parse(String json) {
        return ArcItemStack.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).result().orElseThrow().getItemStack();
    }
}
