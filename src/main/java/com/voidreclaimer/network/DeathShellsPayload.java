package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.link.ShellRow;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client, just before the death screen: the shells a player could wake in, and whether the death left nothing behind
 * ({@code #void_reclaimer:leaves_no_wreck}, a black hole's edge), so the screen's line can say so (the owner's call {@code n1118g-bh-death-line}).
 */
public record DeathShellsPayload(List<ShellRow> rows, boolean nothingCameBack) implements CustomPacketPayload {
    public static final Type<DeathShellsPayload> TYPE = new Type<>(VoidReclaimer.id("death_shells"));
    public static final StreamCodec<ByteBuf, DeathShellsPayload> STREAM_CODEC = StreamCodec.composite(
            ShellRow.STREAM_CODEC.apply(ByteBufCodecs.list()), DeathShellsPayload::rows,
            ByteBufCodecs.BOOL, DeathShellsPayload::nothingCameBack,
            DeathShellsPayload::new);

    /** Client-side receiver, installed by the client entrypoint. Keeps this common class free of client-only references. */
    public static volatile Consumer<DeathShellsPayload> clientHandler = payload -> {};

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(DeathShellsPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
