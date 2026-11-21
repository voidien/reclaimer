package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.ship.jump.JumpList;
import com.voidreclaimer.ship.jump.JumpPlaces;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: from the jump list (jump drive PR 5), jump the vessel I am aboard to my place {@code place}, or, with {@code cancel},
 * stop its spool. The server checks it all again; the action bar says what came of it.
 */
public record ChooseJumpPayload(String place, boolean cancel) implements CustomPacketPayload {
    public static final Type<ChooseJumpPayload> TYPE = new Type<>(VoidReclaimer.id("choose_jump"));
    public static final StreamCodec<ByteBuf, ChooseJumpPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(JumpPlaces.LONGEST_NAME * 4), ChooseJumpPayload::place,
            ByteBufCodecs.BOOL, ChooseJumpPayload::cancel,
            ChooseJumpPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(ChooseJumpPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player && !player.isSpectator()) {
            JumpList.choose(player, payload.place(), payload.cancel());
        }
    }
}
