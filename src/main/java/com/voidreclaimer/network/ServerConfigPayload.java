package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: the server's whole {@code void_reclaimer-common.toml}, as its bytes (the owner's idea n1211w-idea-config-sync).
 * Flight, turning and much else run on each player's machine from that file, so a player whose numbers differ from the server's is pulled
 * back. Sent by {@code ConfigSync} on login and again when the server's file is reloaded; a player on their own world (singleplayer, or
 * the host of a LAN world) is never sent it, and the client takes it into memory only, never into the player's own file.
 */
public record ServerConfigPayload(byte[] toml) implements CustomPacketPayload {
    public static final Type<ServerConfigPayload> TYPE = new Type<>(VoidReclaimer.id("server_config"));

    /** The most bytes sent: a client-bound custom payload is cut off at 1 MiB, and the file is about 42 KB. */
    public static final int MOST_BYTES = 1_000_000;

    public static final StreamCodec<ByteBuf, ServerConfigPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.byteArray(MOST_BYTES), ServerConfigPayload::toml,
            ServerConfigPayload::new);

    /** Client-side receiver, installed by the client entrypoint; keeps this class free of client references. */
    public static volatile Consumer<ServerConfigPayload> clientHandler = payload -> {};

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(ServerConfigPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
