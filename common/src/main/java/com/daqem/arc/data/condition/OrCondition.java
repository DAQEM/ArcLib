package com.daqem.arc.data.condition;

import com.daqem.arc.api.definition.ArcFields;
import com.daqem.arc.api.definition.ArcField.Type;
import com.daqem.arc.api.condition.AbstractCondition;
import com.daqem.arc.api.condition.ICondition;
import com.daqem.arc.api.condition.IConditionSerializer;
import com.daqem.arc.api.condition.IConditionType;
import com.daqem.arc.data.ActionData;
import com.daqem.arc.registry.ArcRegistry;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.util.GsonHelper;

import java.util.ArrayList;
import java.util.List;

public class OrCondition extends AbstractCondition {

    private final List<ICondition> conditions = new ArrayList<>();

    public OrCondition(boolean inverted, List<ICondition> conditions) {
        super(inverted);
        this.conditions.addAll(conditions);
    }

    @Override
    public boolean isMet(ActionData actionData) {
        return conditions.stream().anyMatch(condition -> condition.isMet(actionData) != condition.isInverted());
    }

    @Override
    public IConditionType<?> getType() {
        return IConditionType.OR;
    }

    public List<ICondition> getConditions() {
        return conditions;
    }

    public static class Serializer extends GroupSerializer<OrCondition> {
        @Override
        protected OrCondition create(boolean inverted, List<ICondition> conditions) {
            return new OrCondition(inverted, conditions);
        }
    }

    public abstract static class GroupSerializer<T extends OrCondition> implements IConditionSerializer<T> {
        protected abstract T create(boolean inverted, List<ICondition> conditions);

        @Override
        public void define(ArcFields<T> fields) {
            fields.field("conditions", Type.CONDITION, v -> v.getConditions()).list();
        }

        @Override
        @SuppressWarnings("unchecked")
        public T fromJson(Identifier location, JsonObject jsonObject, boolean inverted) {
            List<ICondition> tempConditions = new ArrayList<>();
            JsonArray jsonArray = GsonHelper.getAsJsonArray(jsonObject, "conditions");
            jsonArray.forEach(jsonElement -> {
                JsonObject conditionObject = jsonElement.getAsJsonObject();
                Identifier type = getIdentifier(conditionObject, "type");
                IConditionSerializer<ICondition> conditionSerializer = (IConditionSerializer<ICondition>) ArcRegistry.CONDITION
                        .getOptional(type)
                        .map(IConditionType::getSerializer)
                        .orElseThrow(() -> new JsonParseException("Unknown condition type: " + type));
                if (conditionSerializer == null) {
                    throw new JsonParseException("Unknown condition type: " + type);
                }
                tempConditions.add(conditionSerializer.fromJson(location, conditionObject));
            });
            return create(inverted, tempConditions);
        }

        @Override
        public T fromNetwork(Identifier location, RegistryFriendlyByteBuf friendlyByteBuf, boolean inverted) {
            List<ICondition> tempConditions = new ArrayList<>();
            int size = friendlyByteBuf.readVarInt();
            for (int i = 0; i < size; i++) {
                ICondition condition = IConditionSerializer.fromNetwork(friendlyByteBuf);
                if (condition != null) {
                    tempConditions.add(condition);
                }
            }

            return create(
                    inverted, tempConditions);
        }

        @Override
        public void toNetwork(RegistryFriendlyByteBuf friendlyByteBuf, T type) {
            IConditionSerializer.super.toNetwork(friendlyByteBuf, type);
            friendlyByteBuf.writeVarInt(type.getConditions().size());
            type.getConditions().forEach(condition ->
                    IConditionSerializer.toNetwork(condition, friendlyByteBuf, condition.getType().getIdentifier()));
        }
    }
}
