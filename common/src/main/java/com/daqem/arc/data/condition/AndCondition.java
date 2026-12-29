package com.daqem.arc.data.condition;

import com.daqem.arc.api.condition.ICondition;
import com.daqem.arc.api.condition.IConditionType;
import com.daqem.arc.data.ActionData;

import java.util.List;

public final class AndCondition extends OrCondition {
    public AndCondition(boolean inverted, List<ICondition> conditions) {
        super(inverted, conditions);
    }

    @Override
    public boolean isMet(ActionData data) {
        return getConditions().stream().allMatch(child -> child.isMet(data) != child.isInverted());
    }

    @Override public IConditionType<?> getType() { return IConditionType.AND; }

    public static final class Serializer extends GroupSerializer<AndCondition> {
        @Override
        protected AndCondition create(boolean inverted, List<ICondition> conditions) {
            return new AndCondition(inverted, conditions);
        }
    }
}
