package com.daqem.arc.api.definition;

import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;

import java.util.List;

/** Registry entry exposed to forms and documentation generators. */
public record ArcDefinition<T>(Kind kind, Identifier id, String labelKey, String descriptionKey,
                               List<ArcField> fields, Codec<T> codec, boolean supportsEncoding) {
    public ArcDefinition(Kind kind, Identifier id, String labelKey, String descriptionKey,
                         List<ArcField> fields, Codec<T> codec) {
        this(kind, id, labelKey, descriptionKey, fields, codec, true);
    }

    public enum Kind { ACTION, CONDITION, REWARD, NUMBER_PROVIDER }

    public ArcDefinition {
        fields = List.copyOf(fields);
    }
}
