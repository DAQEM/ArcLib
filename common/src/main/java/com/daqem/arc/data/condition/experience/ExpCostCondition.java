package com.daqem.arc.data.condition.experience;

import com.daqem.arc.api.definition.ArcFields;
import com.daqem.arc.api.definition.ArcField.Type;
import com.daqem.arc.api.ComparisonType;
import com.daqem.arc.api.action.data.IActionDataType;
import com.daqem.arc.api.condition.AbstractCondition;
import com.daqem.arc.api.condition.IConditionSerializer;
import com.daqem.arc.api.condition.IConditionType;
import com.daqem.arc.api.math.INumberProvider;
import com.daqem.arc.api.math.INumberProviderSerializer;
import com.daqem.arc.data.ActionData;
import com.daqem.arc.data.math.ConstantNumberProvider;
import com.google.gson.JsonObject;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class ExpCostCondition extends AbstractCondition {

    private final INumberProvider level;
    private final ComparisonType comparisonType;

    public ExpCostCondition(boolean inverted, INumberProvider level, ComparisonType comparisonType) {
        super(inverted);
        this.level = level;
        this.comparisonType = comparisonType;
    }

    @Override
    public Component getDescription() {
        return getDescription(comparisonType.getSymbol(), level.getDescription());
    }

    @Override
    public boolean isMet(ActionData actionData) {
        Integer expLevel = actionData.getData(IActionDataType.EXP_COST);
        return expLevel != null && comparisonType.compare(expLevel, Math.round(this.level.resolve(actionData)));
    }

    public INumberProvider getLevel() {
        return level;
    }

    public ComparisonType getComparisonType() {
        return comparisonType;
    }

    @Override
    public IConditionType<?> getType() {
        return IConditionType.EXP_COST;
    }

    public static class Serializer implements IConditionSerializer<ExpCostCondition> {

        @Override
        public void define(ArcFields<ExpCostCondition> fields) {
            fields.field("level", Type.NUMBER_PROVIDER, v -> v.level).optional(0.0);
            fields.field("comparison", Type.ENUM, v -> v.comparisonType).choices(ComparisonType.class).optional(ComparisonType.EQUAL);
        }

        @Override
        public ExpCostCondition fromJson(Identifier location, JsonObject jsonObject, boolean inverted) {
            return new ExpCostCondition(
                    inverted,
                    getNumberProvider(jsonObject, "level", new ConstantNumberProvider(0.0)),
                    getComparisonType(jsonObject, "comparison", ComparisonType.EQUAL)
            );
        }

        @Override
        public ExpCostCondition fromNetwork(Identifier location, RegistryFriendlyByteBuf friendlyByteBuf, boolean inverted) {
            return new ExpCostCondition(
                    inverted,
                    INumberProviderSerializer.fromNetworkStatic(friendlyByteBuf),
                    friendlyByteBuf.readEnum(ComparisonType.class)
            );
        }

        @Override
        public void toNetwork(RegistryFriendlyByteBuf friendlyByteBuf, ExpCostCondition type) {
            IConditionSerializer.super.toNetwork(friendlyByteBuf, type);
            INumberProviderSerializer.toNetwork(type.level, friendlyByteBuf);
            friendlyByteBuf.writeEnum(type.comparisonType);
        }
    }
}