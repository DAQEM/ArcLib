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
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import java.util.ArrayList;
import java.util.List;

public class EntityTypesCondition extends AbstractCondition {

    private final List<EntityType<?>> entityTypes;

    public EntityTypesCondition(boolean inverted, List<EntityType<?>> entityTypes) {
        super(inverted);
        this.entityTypes = entityTypes;
    }

    @Override
    public Component getDescription() {
        return getDescription(entityTypes.stream().map(EntityType::getDescription)
                .reduce((a, b) -> ((MutableComponent) a).append(", ").append(b)).orElse(Component.literal("None")));
    }

    @Override
    public boolean isMet(ActionData actionData) {
        Entity entity = actionData.getData(IActionDataType.ENTITY);
        return entity != null && entityTypes.contains(entity.getType());
    }

    @Override
    public IConditionType<?> getType() {
        return IConditionType.ENTITY_TYPES;
    }

    public List<EntityType<?>> getEntityTypes() {
        return entityTypes;
    }

    public static class Serializer implements IConditionSerializer<EntityTypesCondition> {

        @Override
        public void define(ArcFields<EntityTypesCondition> fields) {
            fields.field("entity_types", Type.IDENTIFIER, v -> v.entityTypes).list().picker("entity_type", false);
        }

        @Override
        public EntityTypesCondition fromJson(Identifier location, JsonObject jsonObject, boolean inverted) {
            return new EntityTypesCondition(
                    inverted,
                    getEntityTypes(jsonObject, "entity_types"));
        }

        @Override
        public EntityTypesCondition fromNetwork(Identifier location, RegistryFriendlyByteBuf friendlyByteBuf, boolean inverted) {
            int entityTypesSize = friendlyByteBuf.readVarInt();

            List<EntityType<?>> entityTypes = new ArrayList<>();

            for (int i = 0; i < entityTypesSize; i++) {
                entityTypes.add(BuiltInRegistries.ENTITY_TYPE.byId(friendlyByteBuf.readVarInt()));
            }

            return new EntityTypesCondition(
                    inverted,
                    entityTypes);
        }

        @Override
        public void toNetwork(RegistryFriendlyByteBuf friendlyByteBuf, EntityTypesCondition type) {
            IConditionSerializer.super.toNetwork(friendlyByteBuf, type);
            friendlyByteBuf.writeVarInt(type.entityTypes.size());
            for (EntityType<?> entityType : type.entityTypes) {
                friendlyByteBuf.writeVarInt(BuiltInRegistries.ENTITY_TYPE.getId(entityType));
            }
        }
    }
}
