package com.daqem.arc.api.action.holder;

import com.daqem.arc.api.action.ActionIndex;
import com.daqem.arc.api.action.IAction;
import com.daqem.arc.data.ActionData;
import net.minecraft.resources.Identifier;

import java.util.List;

public interface IActionHolder {

    /** Return true only if every change calls index.invalidate(). */
    default boolean watchActions(ActionIndex index) {
        return false;
    }

    Identifier getIdentifier();

    List<IAction> getActions();

    void addAction(IAction action);

    void removeAction(IAction action);

    void clearActions();

    IActionHolderType<?> getType();

    IActionHolderSerializer<?> getSerializer();

    default boolean passedHolderCondition(ActionData actionData) {
        return true;
    }

    void addActions(List<IAction> actionHolderActions);
}
