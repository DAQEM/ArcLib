package com.daqem.arc.api.condition;

import com.daqem.arc.data.ActionData;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

public interface ICondition {

    IConditionType<? extends ICondition> getType();

    IConditionSerializer<? extends ICondition> getSerializer();

    boolean isMet(ActionData actionData);

    boolean isInverted();

    default ItemStack getIcon() {
        return Items.PAPER.getDefaultInstance();
    }

    /** Expand alternatives and tags against the current registries. Callers own the returned stacks. */
    default List<ItemStack> getIcons(RegistryAccess registries) {
        return List.of(describe().icon());
    }

    default ConditionDescription describe() {
        return ConditionDescription.describe(this);
    }

    Component getName();

    Component getDescription(Object... args);

    Component getDescription();
}
