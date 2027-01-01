package com.daqem.arc.data.condition.entity;

import com.daqem.arc.api.definition.ArcFields;
import com.daqem.arc.api.definition.ArcField.Type;
import com.daqem.arc.api.action.data.IActionDataType;
import com.daqem.arc.api.condition.AbstractCondition;
import com.daqem.arc.api.condition.IConditionSerializer;
import com.daqem.arc.api.condition.IConditionType;
import com.daqem.arc.data.ActionData;
import com.google.gson.JsonObject;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import java.util.ArrayList;
import java.util.List;

public class EntityTypesCondition extends AbstractCondition {

    private final List<EntityType<?>> entityTypes;
    private final List<TagKey<EntityType<?>>> entityTypeTags;

    public EntityTypesCondition(boolean inverted, List<EntityType<?>> entityTypes) {
        this(inverted, entityTypes, List.of());
    }

    public EntityTypesCondition(boolean inverted, List<EntityType<?>> entityTypes, List<TagKey<EntityType<?>>> entityTypeTags) {
        super(inverted);
        this.entityTypes = List.copyOf(entityTypes);
        this.entityTypeTags = List.copyOf(entityTypeTags);
    }

    @Override
    public Component getDescription() {
        List<Component> names = new ArrayList<>();
        entityTypes.forEach(type -> names.add(type.getDescription()));
        entityTypeTags.forEach(tag -> names.add(Component.literal("#" + tag.location())));
        return getDescription(names.isEmpty() ? Component.literal("None") : ComponentUtils.formatList(names, Component.literal(", ")));
    }

    @Override
    public boolean isMet(ActionData actionData) {
        Entity entity = actionData.getData(IActionDataType.ENTITY);
        return entity != null && (entityTypes.contains(entity.getType()) || entityTypeTags.stream().anyMatch(entity.getType().builtInRegistryHolder()::is));
    }

    @Override
    public IConditionType<?> getType() {
        return IConditionType.ENTITY_TYPES;
    }

    public List<EntityType<?>> getEntityTypes() {
        return entityTypes;
    }

    public List<TagKey<EntityType<?>>> getEntityTypeTags() {
        return entityTypeTags;
    }

    public static class Serializer implements IConditionSerializer<EntityTypesCondition> {

        @Override
        public void define(ArcFields<EntityTypesCondition> fields) {
            fields.field("entity_types", Type.IDENTIFIER, v -> ArcFields.tagged(v.entityTypes, v.entityTypeTags)).list().picker("entity_type", true);
        }

        @Override
        public EntityTypesCondition fromJson(Identifier location, JsonObject jsonObject, boolean inverted) {
            return new EntityTypesCondition(
                    inverted,
                    getEntityTypes(jsonObject, "entity_types"),
                    getEntityTypeTags(jsonObject, "entity_types"));
        }

        @Override
        public EntityTypesCondition fromNetwork(Identifier location, RegistryFriendlyByteBuf friendlyByteBuf, boolean inverted) {
            int entityTypesSize = friendlyByteBuf.readVarInt();

            List<EntityType<?>> entityTypes = new ArrayList<>();

            for (int i = 0; i < entityTypesSize; i++) {
                entityTypes.add(BuiltInRegistries.ENTITY_TYPE.byId(friendlyByteBuf.readVarInt()));
            }

            List<TagKey<EntityType<?>>> entityTypeTags = new ArrayList<>();
            int tagCount = friendlyByteBuf.readVarInt();
            for (int i = 0; i < tagCount; i++) {
                entityTypeTags.add(TagKey.create(BuiltInRegistries.ENTITY_TYPE.key(), friendlyByteBuf.readIdentifier()));
            }

            return new EntityTypesCondition(
                    inverted,
                    entityTypes,
                    entityTypeTags);
        }

        @Override
        public void toNetwork(RegistryFriendlyByteBuf friendlyByteBuf, EntityTypesCondition type) {
            IConditionSerializer.super.toNetwork(friendlyByteBuf, type);
            friendlyByteBuf.writeVarInt(type.entityTypes.size());
            for (EntityType<?> entityType : type.entityTypes) {
                friendlyByteBuf.writeVarInt(BuiltInRegistries.ENTITY_TYPE.getId(entityType));
            }
            friendlyByteBuf.writeVarInt(type.entityTypeTags.size());
            type.entityTypeTags.forEach(tag -> friendlyByteBuf.writeIdentifier(tag.location()));
        }
    }
}
