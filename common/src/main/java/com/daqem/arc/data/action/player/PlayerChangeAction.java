package com.daqem.arc.data.action.player;

import com.daqem.arc.api.action.*;
import com.daqem.arc.api.action.holder.IActionHolderType;
import com.daqem.arc.api.condition.ICondition;
import com.daqem.arc.api.reward.IReward;
import com.google.gson.JsonObject;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.function.Supplier;

/** Parameter-free action. The change details are supplied as event data. */
public final class PlayerChangeAction extends AbstractAction {
    private final IActionType<PlayerChangeAction> type;

    private PlayerChangeAction(IActionType<PlayerChangeAction> type, Identifier id, Identifier owner,
                               IActionHolderType<?> ownerType, List<IReward> rewards, List<ICondition> conditions) {
        super(id, owner, ownerType, rewards, conditions);
        this.type = type;
    }

    @Override public IActionType<PlayerChangeAction> getType() { return type; }

    public record Serializer(Supplier<IActionType<PlayerChangeAction>> type) implements IActionSerializer<PlayerChangeAction> {
        @Override public PlayerChangeAction fromJson(Identifier id, JsonObject json, Identifier owner,
                                                   IActionHolderType<?> ownerType, List<IReward> rewards, List<ICondition> conditions) {
            return new PlayerChangeAction(type.get(), id, owner, ownerType, rewards, conditions);
        }

        @Override public PlayerChangeAction fromNetwork(Identifier id, RegistryFriendlyByteBuf buf, Identifier owner,
                                                      IActionHolderType<?> ownerType, List<IReward> rewards, List<ICondition> conditions) {
            return new PlayerChangeAction(type.get(), id, owner, ownerType, rewards, conditions);
        }
    }
}
