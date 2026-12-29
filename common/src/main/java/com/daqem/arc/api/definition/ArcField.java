package com.daqem.arc.api.definition;

import com.google.gson.JsonElement;
import net.minecraft.resources.Identifier;

import java.util.List;

/** A JSON property. Null bounds/defaults/pickers mean unspecified. Type describes one element for lists. */
public record ArcField(String name, String labelKey, String descriptionKey, Type type,
                       boolean list, boolean required, JsonElement defaultValue, String defaultFrom,
                       Double min, Double max, List<String> choices, Identifier registry, boolean tags,
                       List<ArcField> children) {
    public enum Type {
        BOOLEAN, INTEGER, NUMBER, STRING, ENUM, IDENTIFIER, ITEM, BLOCK, EFFECT, ENCHANTMENT,
        OBJECT, CONDITION, REWARD, NUMBER_PROVIDER
    }

    public ArcField {
        choices = List.copyOf(choices);
        children = List.copyOf(children);
        if (defaultValue != null) defaultValue = defaultValue.deepCopy();
    }

    @Override public JsonElement defaultValue() { return defaultValue == null ? null : defaultValue.deepCopy(); }
}
