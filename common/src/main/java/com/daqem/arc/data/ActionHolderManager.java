package com.daqem.arc.data;

import com.daqem.arc.api.IArcRegistryAccessor;
import com.daqem.arc.api.action.IAction;
import com.daqem.arc.api.action.ActionIndex;
import com.daqem.arc.api.action.holder.IActionHolder;
import com.daqem.arc.api.action.holder.IActionHolderType;
import net.minecraft.resources.Identifier;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

public class ActionHolderManager implements IArcRegistryAccessor {

    private final Map<IActionHolderType<?>, Map<Identifier, IAction>> actions = new ConcurrentHashMap<>();
    private final Map<IActionHolderType<?>, Map<Identifier, IActionHolder>> actionHolders = new ConcurrentHashMap<>();

    private final Map<Identifier, IAction> dynamic = new ConcurrentHashMap<>();
    private final Map<Identifier, IAction> files = new ConcurrentHashMap<>();
    private static final ActionHolderManager INSTANCE = new ActionHolderManager();

    private ActionHolderManager() {
    }

    public static ActionHolderManager getInstance() {
        return INSTANCE;
    }

    public void registerActionHolders(List<IActionHolder> actionHolders) {
        for (IActionHolder actionHolder : actionHolders) {
            IActionHolder previous = this.actionHolders.computeIfAbsent(actionHolder.getType(), mapFunc -> new ConcurrentHashMap<>())
                    .put(actionHolder.getIdentifier(), actionHolder);
            if (previous != null && previous != actionHolder) previous.clearActions();

            List<IAction> actionsForHolder = getActionsForHolder(actionHolder);
            actionHolder.clearActions();
            actionHolder.addActions(actionsForHolder);
        }
    }

    public void registerActions(List<IAction> actions) {
        for (IAction action : actions) {
            files.put(action.getIdentifier(), action);
            if (!dynamic.containsKey(action.getIdentifier())) replace(action);
        }
    }

    /** Game thread. A dynamic id shadows a pack definition until removed, including across reloads. */
    public void registerDynamic(IAction action) {
        dynamic.put(action.getIdentifier(), action);
        replace(action);
    }

    public boolean removeDynamic(Identifier id) {
        IAction old = dynamic.remove(id);
        if (old == null) return false;
        detach(old);
        IAction file = files.get(id);
        if (file != null) replace(file);
        return true;
    }

    private Optional<IActionHolder> owner(IAction action) {
        return Optional.ofNullable(actionHolders.getOrDefault(action.getActionHolderType(), Map.of())
                .get(action.getActionHolderLocation()));
    }

    private void detach(IAction old) {
        actions.get(old.getActionHolderType()).remove(old.getIdentifier());
        owner(old).ifPresent(holder -> holder.removeAction(old));
    }

    private void replace(IAction action) {
        getAction(action.getIdentifier()).ifPresent(this::detach);
        actions.computeIfAbsent(action.getActionHolderType(), ignored -> new ConcurrentHashMap<>())
                .put(action.getIdentifier(), action);
        owner(action).ifPresent(holder -> holder.addAction(action));
    }

    public void reloadActions(List<IAction> loaded) {
        clearEffective();
        registerActions(loaded);
        dynamic.values().forEach(this::replace);
    }

    public void unregisterHolder(IActionHolder holder) {
        var registered = actionHolders.get(holder.getType());
        if (registered != null && registered.remove(holder.getIdentifier(), holder)) {
            holder.clearActions();
            ActionIndex.invalidateAll();
        }
    }

    public void clearAllActionHoldersForType(IActionHolderType<?> type) {
        var removed = actionHolders.remove(type);
        if (removed != null) removed.values().forEach(IActionHolder::clearActions);
        ActionIndex.invalidateAll();
    }

    public void clearAllActions() {
        dynamic.clear();
        clearEffective();
    }

    private void clearEffective() {
        ActionIndex.invalidateAll();
        files.clear();
        actions.clear();
        actionHolders.values().forEach(holderMap -> holderMap.values().forEach(IActionHolder::clearActions));
    }

    public List<IActionHolder> getActionHolders(List<Identifier> actionHolderLocations) {
        return actionHolderLocations.stream()
                .map(this::getActionHolder)
                .filter(Optional::isPresent)
                .map(Optional::get)
                .collect(Collectors.toList());
    }

    public Optional<IActionHolder> getActionHolder(IActionHolderType<?> type, Identifier location) {
        return Optional.ofNullable(actionHolders.getOrDefault(type, Map.of()).get(location));
    }

    public Optional<IActionHolder> getActionHolder(Identifier location) {
        for (Map<Identifier, IActionHolder> actionHolderMap : actionHolders.values()) {
            if (actionHolderMap.containsKey(location)) {
                return Optional.of(actionHolderMap.get(location));
            }
        }
        return Optional.empty();
    }

    private List<IAction> getActionsForHolder(IActionHolder actionHolder) {
        return actions.getOrDefault(actionHolder.getType(), Collections.emptyMap())
                .values().stream()
                .filter(action -> action.getActionHolderLocation().equals(actionHolder.getIdentifier()))
                .collect(Collectors.toList());
    }

    public Optional<IAction> getAction(Identifier actionLocation) {
        for (Map<Identifier, IAction> actionMap : actions.values()) {
            if (actionMap.containsKey(actionLocation)) {
                return Optional.of(actionMap.get(actionLocation));
            }
        }
        return Optional.empty();
    }

    public List<String> getActionLocationStrings() {
        return actions.values().stream()
                .flatMap(map -> map.keySet().stream())
                .map(Identifier::toString)
                .collect(Collectors.toList());
    }

    public List<IAction> getActions() {
        return actions.values().stream()
                .flatMap(map -> map.values().stream())
                .collect(Collectors.toList());
    }

    public List<IActionHolder> getActionHolders() {
        return actionHolders.values().stream()
                .flatMap(map -> map.values().stream())
                .collect(Collectors.toList());
    }
}
