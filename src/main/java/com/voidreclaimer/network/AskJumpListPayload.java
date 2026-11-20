package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.ship.jump.JumpList;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: show me my jump list (jump drive PR 5), read from the vessel I am aboard, or else from the vessel carrying the Jump
 * Drive at {@code drive} when it is within reach. The answer is a {@link JumpListPayload}; the player's own places only.
 */
public record AskJumpListPayload(Optional<BlockPos> drive) implements CustomPacketPayload {
    public static final Type<AskJumpListPayload> TYPE = new Type<>(VoidReclaimer.id("ask_jump_list"));
    public static final StreamCodec<ByteBuf, AskJumpListPayload> STREAM_CODEC = BlockPos.STREAM_CODEC.apply(ByteBufCodecs::optional)
            .map(AskJumpListPayload::new, AskJumpListPayload::drive);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(AskJumpListPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player && !player.isSpectator()) {
            PacketDistributor.sendToPlayer(player, JumpList.payloadFor(player, payload.drive().orElse(null)));
        }
    }
}
