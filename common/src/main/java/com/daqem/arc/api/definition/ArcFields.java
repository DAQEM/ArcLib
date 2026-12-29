package com.daqem.arc.api.definition;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.Identifier;

import java.util.*;
import java.util.function.Function;

/** Declare a field and its encoder together in a serializer's define() method. */
public final class ArcFields<T> {
    private final Map<String, Builder> fields = new LinkedHashMap<>();

    private boolean legacyReader;

    void markLegacyReader() { legacyReader = true; }

    boolean supportsEncoding(Identifier id) {
        // Built-in serializers without custom fields use only the standard header.
        return !legacyReader || id.getNamespace().equals(com.daqem.arc.Arc.MOD_ID);
    }

    public Builder field(String name, ArcField.Type type, Function<T, ?> getter) {
        Builder builder = new Builder(name, type, getter);
        if (fields.putIfAbsent(name, builder) != null) throw new IllegalArgumentException("Duplicate field " + name);
        return builder;
    }

    public List<ArcField> descriptors() {
        return fields.values().stream().map(Builder::build).toList();
    }

    void write(T value, JsonObject out) {
        for (Builder field : fields.values()) {
            Object property = field.getter.apply(value);
            if (property != null) out.add(field.name, ArcCodecs.json(property));
            else if (field.required) throw new IllegalArgumentException("Missing " + field.name);
        }
    }

    public static List<?> tagged(List<?> entries, List<? extends net.minecraft.tags.TagKey<?>> tags) {
        List<Object> result = new ArrayList<>(entries);
        for (var tag : tags) result.add("#" + tag.location());
        return result;
    }

    public final class Builder {
        private final String name;
        private final ArcField.Type type;
        private final Function<T, ?> getter;
        private String label, description, defaultFrom;
        private boolean required = true, list, tags;
        private JsonElement fallback;
        private Double min, max;
        private List<String> choices = List.of();
        private Identifier registry;
        private List<ArcField> children = List.of();

        private Builder(String name, ArcField.Type type, Function<T, ?> getter) {
            this.name = name;
            this.type = type;
            this.getter = getter;
            keys("arc.field." + name, "arc.field." + name + ".description");
        }

        public Builder keys(String label, String description) { this.label = label; this.description = description; return this; }
        public Builder optional() { required = false; return this; }
        public Builder optional(Object value) { fallback = ArcCodecs.json(value); return optional(); }
        public Builder derived(String expression) { defaultFrom = expression; return optional(); }
        public Builder list() { list = true; return this; }
        public Builder emptyList() { return list().optional(new JsonArray()); }
        public Builder range(double min, double max) { this.min = min; this.max = max; return this; }
        public Builder choices(String... choices) { this.choices = List.of(choices); return this; }
        public Builder choices(Class<? extends Enum<?>> type) {
            choices = Arrays.stream(type.getEnumConstants()).map(v -> ArcCodecs.json(v).getAsString()).toList();
            return this;
        }
        public Builder picker(String registry, boolean tags) {
            this.registry = Identifier.parse(registry);
            this.tags = tags;
            return this;
        }
        public Builder children(ArcFields<?> nested) { children = nested.descriptors(); return this; }

        private ArcField build() {
            return new ArcField(name, label, description, type, list, required, fallback, defaultFrom,
                    min, max, choices, registry, tags, children.isEmpty() ? TemplateFields.children(type) : children);
        }
    }
}
