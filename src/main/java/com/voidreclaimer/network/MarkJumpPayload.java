package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.ship.jump.JumpList;
import com.voidreclaimer.ship.jump.JumpPlaces;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: from the jump list, mark where I am as {@code name} ("Mark here"), or with {@code forget} take that mark off. The
 * server marks or refuses ({@link JumpList#mark}), says so on the action bar and sends the list again, read as it was asked at
 * {@code drive}.
 */
public record MarkJumpPayload(String name, boolean forget, Optional<BlockPos> drive) implements CustomPacketPayload {
    public static final Type<MarkJumpPayload> TYPE = new Type<>(VoidReclaimer.id("mark_jump"));
    public static final StreamCodec<ByteBuf, MarkJumpPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(JumpPlaces.LONGEST_NAME * 4), MarkJumpPayload::name,
            ByteBufCodecs.BOOL, MarkJumpPayload::forget,
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs::optional), MarkJumpPayload::drive,
            MarkJumpPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(MarkJumpPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player && !player.isSpectator()) {
            JumpList.mark(player, payload.name(), payload.forget(), payload.drive().orElse(null));
        }
    }
}
