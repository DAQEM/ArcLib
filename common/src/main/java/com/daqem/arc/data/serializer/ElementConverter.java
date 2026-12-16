package com.daqem.arc.data.serializer;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

public class ElementConverter<T> {

    private final Registry<T> registry;

    public ElementConverter(Registry<T> registry) {
        this.registry = registry;
    }

    public List<T> convertToElements(List<String> elements) {
        return elements.stream()
                .filter(elementLoc -> !elementLoc.startsWith("#"))
                .filter(elementLoc -> elementLoc.contains(":"))
                .map(convertToElement())
                .collect(Collectors.toList());
    }

    public List<TagKey<T>> convertToElementTags(List<String> elementTags) {
        return elementTags.stream()
                .filter(elementLoc -> elementLoc.startsWith("#"))
                .filter(elementLoc -> elementLoc.contains(":"))
                .map(replaceHashAndConvertToTag())
                .collect(Collectors.toList());
    }

    public T convertToElement(String element) {
        T type = registry.getOptional(new ResourceLocation(element)).orElse(null);

        if (type instanceof Block && element.equals("minecraft:air")) {
            return type;
        }
        else if (type instanceof Item && element.equals("minecraft:air")) {
            return type;
        }
        else if (type instanceof MobEffect && element.equals("minecraft:luck")) {
            return type;
        }
        else if (type instanceof EntityType<?> && element.equals("minecraft:pig")) {
            return type;
        }

        // This checks if the element is actually in the registry.
        else if (type == null) {
            throw new IllegalArgumentException(element + " could not be found in registry " + registry.key().location());
        }

        return type;
    }

    private Function<String, T> convertToElement() {
        return elementLoc -> registry.getOptional(
                new ResourceLocation(elementLoc)).orElseThrow(
                () -> new IllegalArgumentException(elementLoc + " could not be found in registry " + registry.key().location()));
    }

    private Function<String, TagKey<T>> replaceHashAndConvertToTag() {
        return elementLoc -> TagKey.create(
                registry.key(),
                new ResourceLocation(
                        elementLoc.replace("#", "")));
    }
}
