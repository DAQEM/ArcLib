package com.daqem.arc.api.definition;

import com.daqem.arc.api.ComparisonType;
import com.google.gson.JsonObject;

import java.util.List;

import static com.daqem.arc.api.definition.ArcField.Type.*;

/** Object forms of the vanilla and Arc templates. Short identifiers and tags remain leaf values. */
final class TemplateFields {
    private TemplateFields() {}

    static List<ArcField> children(ArcField.Type type) {
        var fields = new ArcFields<JsonObject>();
        switch (type) {
            case ITEM -> {
                fields.field("id", IDENTIFIER, o -> o.get("id")).picker("item", false);
                fields.field("count", INTEGER, o -> o.get("count")).optional(1).range(1, 99);
                fields.field("components", OBJECT, o -> o.get("components")).optional(new JsonObject());
            }
            case BLOCK -> {
                fields.field("id", IDENTIFIER, o -> o.get("id")).picker("block", false);
                var property = new ArcFields<JsonObject>();
                property.field("name", STRING, o -> o.get("name"));
                property.field("value", STRING, o -> o.get("value"));
                property.field("comparison_type", ENUM, o -> o.get("comparison_type")).choices(ComparisonType.class);
                fields.field("properties", OBJECT, o -> o.get("properties")).list().children(property);
            }
            case EFFECT -> {
                fields.field("id", IDENTIFIER, o -> o.get("id")).picker("mob_effect", false);
                fields.field("amplifier", INTEGER, o -> o.get("amplifier")).optional(0).range(0, 255);
                fields.field("duration", INTEGER, o -> o.get("duration")).optional(0);
                fields.field("ambient", BOOLEAN, o -> o.get("ambient")).optional(false);
                fields.field("show_particles", BOOLEAN, o -> o.get("show_particles")).optional(true);
                fields.field("show_icon", BOOLEAN, o -> o.get("show_icon")).derived("show_particles");
                fields.field("hidden_effect", OBJECT, o -> o.get("hidden_effect")).optional();
            }
            case ENCHANTMENT -> {
                fields.field("id", IDENTIFIER, o -> o.get("id")).picker("enchantment", false);
                fields.field("level", INTEGER, o -> o.get("level")).range(1, 255);
            }
            default -> { return List.of(); }
        }
        return fields.descriptors();
    }
}
