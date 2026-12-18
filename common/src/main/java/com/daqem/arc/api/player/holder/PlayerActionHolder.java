package com.daqem.arc.api.player.holder;

import com.daqem.arc.api.action.holder.AbstractActionHolder;
import com.daqem.arc.api.action.holder.IActionHolderSerializer;
import com.daqem.arc.api.action.holder.IActionHolderType;
import com.google.gson.JsonObject;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public final class PlayerActionHolder extends AbstractActionHolder {

    public PlayerActionHolder(ResourceLocation location) {
        super(location);
    }

    @Override
    public IActionHolderType<?> getType() {
        return IActionHolderType.PLAYER_ACTION_TYPE;
    }

    public static class Serializer implements IActionHolderSerializer<PlayerActionHolder> {

        @Override
        public PlayerActionHolder fromJson(JsonObject jsonObject, ResourceLocation location) {
            return new PlayerActionHolder(location);
        }

        @Override
        public PlayerActionHolder fromNetwork(FriendlyByteBuf friendlyByteBuf, ResourceLocation location) {
            return new PlayerActionHolder(location);
        }

        @Override
        public void toNetwork(FriendlyByteBuf friendlyByteBuf, PlayerActionHolder type) {
            IActionHolderSerializer.super.toNetwork(friendlyByteBuf, type);
        }
    }
}
