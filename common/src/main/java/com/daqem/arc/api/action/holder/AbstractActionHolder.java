package com.daqem.arc.api.action.holder;

import com.daqem.arc.api.action.ActionIndex;
import com.daqem.arc.api.action.IAction;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public abstract class AbstractActionHolder implements IActionHolder {

    protected final Identifier location;
    private final java.util.Set<ActionIndex> watchers =
            java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    @Override
    public boolean watchActions(ActionIndex index) {
        watchers.add(index);
        return true;
    }

    protected final void actionsChanged() {
        watchers.forEach(ActionIndex::invalidate);
        watchers.clear();
    }

    protected final Map<Identifier, IAction> actions = new HashMap<>();

    public AbstractActionHolder(Identifier location) {
        this.location = location;
    }

    @Override
    public IActionHolderSerializer<?> getSerializer() {
        return getType().getSerializer();
    }

    @Override
    public Identifier getIdentifier() {
        return location;
    }

    @Override
    public List<IAction> getActions() {
        return new ArrayList<>(actions.values());
    }

    @Override
    public void addAction(IAction action) {
        actionsChanged();
        this.actions.put(action.getIdentifier(), action);
    }

    @Override
    public void addActions(List<IAction> actionHolderActions) {
        actionHolderActions.forEach(this::addAction);
    }

    @Override
    public void removeAction(IAction action) {
        actionsChanged();
        this.actions.remove(action.getIdentifier());
    }

    @Override
    public void clearActions() {
        actionsChanged();
        this.actions.clear();
    }
}
