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
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

public class EntityTypeCondition extends AbstractCondition {

    private final EntityType<?> entityType;

    public EntityTypeCondition(boolean inverted, EntityType<?> entityType) {
        super(inverted);
        this.entityType = entityType;
    }

    @Override
    public Component getDescription() {
        return getDescription(entityType.getDescription());
    }

    @Override
    public boolean isMet(ActionData actionData) {
        Entity entity = actionData.getData(IActionDataType.ENTITY);
        return entity != null && entity.getType() == entityType;
    }

    @Override
    public IConditionType<?> getType() {
        return IConditionType.ENTITY_TYPE;
    }

    public EntityType<?> getEntityType() {
        return entityType;
    }

    public static class Serializer implements IConditionSerializer<EntityTypeCondition> {

        @Override
        public void define(ArcFields<EntityTypeCondition> fields) {
            fields.field("entity_type", Type.IDENTIFIER, v -> v.entityType).picker("entity_type", false);
        }

        @Override
        public EntityTypeCondition fromJson(Identifier location, JsonObject jsonObject, boolean inverted) {
            return new EntityTypeCondition(
                    inverted,
                    getEntityType(jsonObject, "entity_type"));
        }

        @Override
        public EntityTypeCondition fromNetwork(Identifier location, RegistryFriendlyByteBuf friendlyByteBuf, boolean inverted) {
            return new EntityTypeCondition(
                    inverted,
                    BuiltInRegistries.ENTITY_TYPE.byId(friendlyByteBuf.readVarInt()));
        }

        @Override
        public void toNetwork(RegistryFriendlyByteBuf friendlyByteBuf, EntityTypeCondition type) {
            IConditionSerializer.super.toNetwork(friendlyByteBuf, type);
            friendlyByteBuf.writeVarInt(BuiltInRegistries.ENTITY_TYPE.getId(type.entityType));
        }
    }
}
