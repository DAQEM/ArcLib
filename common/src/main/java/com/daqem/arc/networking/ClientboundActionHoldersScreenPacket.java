package com.daqem.arc.networking;

import com.daqem.arc.Arc;
import com.daqem.arc.api.action.holder.IActionHolder;
import com.daqem.arc.api.action.holder.IActionHolderSerializer;
import com.daqem.knot.api.codec.ByteBufCodecs;
import com.daqem.knot.api.codec.StreamCodec;
import com.daqem.knot.networking.CustomPacketPayload;
import net.minecraft.network.FriendlyByteBuf;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public record ClientboundActionHoldersScreenPacket(List<IActionHolder> actionHolders) implements CustomPacketPayload {

    public static final Type<@NotNull ClientboundActionHoldersScreenPacket> TYPE = new Type<>(Arc.API.getId("clientbound_action_holders_screen_packet"));

    public static final StreamCodec<FriendlyByteBuf, ClientboundActionHoldersScreenPacket> STREAM_CODEC = StreamCodec.composite(
            IActionHolderSerializer.STREAM_CODEC.apply(ByteBufCodecs.list()),
            ClientboundActionHoldersScreenPacket::actionHolders,
            ClientboundActionHoldersScreenPacket::new
    );

    @Override
    public @NotNull Type<? extends @NotNull CustomPacketPayload> type() {
        return TYPE;
    }
}
