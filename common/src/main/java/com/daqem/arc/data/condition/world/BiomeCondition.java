package com.daqem.arc.data.condition.world;

import com.daqem.arc.api.definition.ArcFields;
import com.daqem.arc.api.definition.ArcField.Type;
import com.daqem.arc.api.condition.AbstractCondition;
import com.daqem.arc.api.condition.IConditionSerializer;
import com.daqem.arc.api.condition.IConditionType;
import com.daqem.arc.data.ActionData;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.biome.Biome;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class BiomeCondition extends AbstractCondition {

    private final List<Identifier> biomes;

    private final List<TagKey<Biome>> tags;

    public BiomeCondition(boolean inverted, List<Identifier> biomes) {
        this(inverted, biomes, List.of());
    }

    public BiomeCondition(boolean inverted, List<Identifier> biomes, List<TagKey<Biome>> tags) {
        super(inverted);
        this.biomes = List.copyOf(biomes);
        this.tags = List.copyOf(tags);
    }

    @Override
    public Component getDescription() {
        String biomesString = ArcFields.tagged(biomes, tags).stream().map(Object::toString).collect(Collectors.joining(", "));
        return getDescription(biomesString);
    }

    @Override
    public boolean isMet(ActionData actionData) {
        Holder<Biome> biome = actionData.getPlayer().arc$getPlayer().level().getBiome(actionData.getPlayer().arc$getPlayer().blockPosition());
        return tags.stream().anyMatch(biome::is) || biome.unwrapKey().map(key -> biomes.contains(key.identifier())).orElse(false);
    }

    @Override
    public IConditionType<?> getType() {
        return IConditionType.BIOME;
    }

    public static class Serializer implements IConditionSerializer<BiomeCondition> {

        @Override
        public void define(ArcFields<BiomeCondition> fields) {
            fields.field("biomes", Type.IDENTIFIER, v -> ArcFields.tagged(v.biomes, v.tags)).list().picker("worldgen/biome", true);
        }

        @Override
        public BiomeCondition fromJson(Identifier location, JsonObject jsonObject, boolean inverted) {
            List<String> entries = new ArrayList<>();
            for (JsonElement element : jsonObject.getAsJsonArray("biomes")) entries.add(element.getAsString());
            return parse(inverted, entries);
        }

        private BiomeCondition parse(boolean inverted, List<String> entries) {
            List<Identifier> biomes = new ArrayList<>();
            List<TagKey<Biome>> tags = new ArrayList<>();
            for (String entry : entries) {
                if (entry.startsWith("#")) tags.add(TagKey.create(Registries.BIOME, Identifier.parse(entry.substring(1))));
                else biomes.add(Identifier.parse(entry));
            }
            return new BiomeCondition(inverted, biomes, tags);
        }

        @Override
        public BiomeCondition fromNetwork(Identifier location, RegistryFriendlyByteBuf buf, boolean inverted) {
            return parse(inverted, ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).decode(buf));
        }

        @Override
        public void toNetwork(RegistryFriendlyByteBuf friendlyByteBuf, BiomeCondition type) {
            IConditionSerializer.super.toNetwork(friendlyByteBuf, type);
            // Identifiers already use length-prefixed UTF on the wire.
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()).encode(friendlyByteBuf,
                    ArcFields.tagged(type.biomes, type.tags).stream().map(Object::toString).toList());
        }
    }
}