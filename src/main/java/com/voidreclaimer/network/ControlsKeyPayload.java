package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.ship.CrewControls;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client to server: the controls key, pressed in a vessel's chair. It says only that: the server decides what the press does ({@link CrewControls}). */
public record ControlsKeyPayload() implements CustomPacketPayload {
    public static final ControlsKeyPayload INSTANCE = new ControlsKeyPayload();
    public static final Type<ControlsKeyPayload> TYPE = new Type<>(VoidReclaimer.id("controls_key"));
    public static final StreamCodec<ByteBuf, ControlsKeyPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Runs on the server thread. */
    static void handle(ControlsKeyPayload payload, IPayloadContext context) {
        // A press looks through the vessel for its stations: a flood of them is dropped.
        if (context.player() instanceof ServerPlayer player && ControlSettingPayload.spend(player)) {
            CrewControls.key(player);
        }
    }
}
