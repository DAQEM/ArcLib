package com.daqem.arc.data;

import com.daqem.arc.api.action.IActionType;
import com.daqem.arc.api.action.data.IActionData;
import com.daqem.arc.api.action.data.IActionDataType;
import com.daqem.arc.api.action.holder.IActionHolder;
import com.daqem.arc.api.action.result.ActionResult;
import com.daqem.arc.api.player.ArcPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

public class ActionData implements IActionData {

    private final ArcPlayer player;
    private final IActionType<?> actionType;
    private final Map<IActionDataType<?>, Object> actionData;
    private IActionHolder sourceActionHolder;

    public ActionData(ArcPlayer player, IActionType<?> actionType, Map<IActionDataType<?>, Object> actionData) {
        this.player = player;
        this.actionType = actionType;
        this.actionData = actionData;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> @Nullable T getData(IActionDataType<T> actionDataType) {
        return (T) this.actionData.get(actionDataType);
    }

    public boolean isPreview() { return false; }

    public double nextRandomDouble() { return player.arc$nextRandomDouble(); }

    @Override
    public ArcPlayer getPlayer() {
        return player;
    }

    @Override
    public IActionType<?> getActionType() {
        return actionType;
    }

    @Override
    public ActionResult sendToAction() {
        ActionResult result = new ActionResult();
        for (var entry : player.arc$actionIndex().actions(player, actionType)) {
            result.merge(ActionProcessor.getInstance().process(entry.action(), this, entry.holder()));
        }
        return result;
    }

    @Override
    public IActionHolder getSourceActionHolder() {
        return sourceActionHolder;
    }

    public void setSourceActionHolder(IActionHolder sourceActionHolder) {
        this.sourceActionHolder = sourceActionHolder;
    }

}
