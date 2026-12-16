package com.daqem.arc.networking;

import com.daqem.arc.Arc;
import com.daqem.arc.api.action.IAction;
import com.daqem.arc.api.action.IActionSerializer;
import com.daqem.knot.api.codec.StreamCodec;
import com.daqem.knot.networking.CustomPacketPayload;
import net.minecraft.network.FriendlyByteBuf;
import org.jetbrains.annotations.NotNull;

public record ClientboundActionScreenPacket(IAction action) implements CustomPacketPayload {

    public static final Type<@NotNull ClientboundActionScreenPacket> TYPE = new Type<>(Arc.API.getId("clientbound_action_screen_packet"));

    public static final StreamCodec<FriendlyByteBuf, ClientboundActionScreenPacket> STREAM_CODEC = StreamCodec.composite(
            IActionSerializer.STREAM_CODEC,
            ClientboundActionScreenPacket::action,
            ClientboundActionScreenPacket::new
    );

    @Override
    public @NotNull Type<? extends @NotNull CustomPacketPayload> type() {
        return TYPE;
    }
}
