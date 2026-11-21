package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.ship.jump.JumpDrives;
import com.voidreclaimer.ship.jump.JumpList;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: the jump list (jump drive PR 5), the answer to {@link AskJumpListPayload}: the player's places with each one's
 * distance, cost and why not, read from one vessel, and that vessel's drives.
 *
 * @param rows        the places, marks first, then known places, then Backup Cores
 * @param aboard      whether the list was read from a vessel; off one every row says {@code no_vessel}
 * @param pool        the Jump Drives aboard and what they hold together; none off a vessel
 * @param spool       the place the vessel is spooling for, or empty
 * @param spoolTicks  ticks to its jump; 0 once it waits only for the far end
 * @param drive       the Jump Drive the list was asked at, if any, so the screen can ask again the same way
 */
public record JumpListPayload(List<JumpList.Row> rows, boolean aboard, JumpDrives.Pool pool, String spool, int spoolTicks, Optional<BlockPos> drive)
        implements CustomPacketPayload {
    public static final Type<JumpListPayload> TYPE = new Type<>(VoidReclaimer.id("jump_list"));
    public static final StreamCodec<ByteBuf, JumpListPayload> STREAM_CODEC = StreamCodec.composite(
            JumpList.Row.STREAM_CODEC.apply(ByteBufCodecs.list(JumpList.MOST_ROWS)), JumpListPayload::rows,
            ByteBufCodecs.BOOL, JumpListPayload::aboard,
            JumpDrives.Pool.STREAM_CODEC, JumpListPayload::pool,
            ByteBufCodecs.STRING_UTF8, JumpListPayload::spool,
            ByteBufCodecs.VAR_INT, JumpListPayload::spoolTicks,
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs::optional), JumpListPayload::drive,
            JumpListPayload::new);

    public JumpListPayload {
        rows = List.copyOf(rows);
    }

    /** Client-side receiver, installed by the client entrypoint. Keeps this common class free of client-only references. */
    public static volatile Consumer<JumpListPayload> clientHandler = payload -> {};

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(JumpListPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
