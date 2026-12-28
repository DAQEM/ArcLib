package com.daqem.arc.api.condition;

import com.daqem.arc.data.ActionData;
import net.minecraft.network.chat.Component;

public interface ICondition {

    IConditionType<? extends ICondition> getType();

    IConditionSerializer<? extends ICondition> getSerializer();

    boolean isMet(ActionData actionData);

    boolean isInverted();

    default net.minecraft.world.item.ItemStack getIcon() {
        return net.minecraft.world.item.Items.PAPER.getDefaultInstance();
    }

    default ConditionDescription describe() {
        return ConditionDescription.describe(this);
    }

    Component getName();

    Component getDescription(Object... args);

    Component getDescription();
}
