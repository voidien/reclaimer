package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blueprint.BlueprintFiles;
import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: Create's client is showing a schematic whose file it does not have in its own {@code schematics/} folder (a blueprint
 * the server saved, {@code blueprint/ShipBlueprints}), so it asks the server for the file the server prints from. The server answers with
 * {@link Data}, only for a schematic the player carries ({@link BlueprintFiles#answer}).
 *
 * @param owner the schematic's owner, the folder of Create's uploaded schematics it is in
 * @param file  the file's name in that folder
 */
public record BlueprintFilePayload(String owner, String file) implements CustomPacketPayload {
    public static final Type<BlueprintFilePayload> TYPE = new Type<>(VoidReclaimer.id("blueprint_file"));
    /** The longest owner or file name sent: a player's name is 16 characters, and Create names a file after its slug. */
    public static final int MAX_NAME = 256;
    public static final StreamCodec<ByteBuf, BlueprintFilePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(MAX_NAME), BlueprintFilePayload::owner,
            ByteBufCodecs.stringUtf8(MAX_NAME), BlueprintFilePayload::file,
            BlueprintFilePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(BlueprintFilePayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            BlueprintFiles.answer(player, payload.owner(), payload.file());
        }
    }

    /**
     * Server to client: a schematic file as the server keeps it (gzipped NBT, as on disk), sent as a blueprint is saved and when the client
     * asks. Empty bytes mean the server won't send it (not carried, no such file, or larger than {@link #MAX_BYTES}), so the client stops
     * asking until it leaves the world.
     */
    public record Data(String owner, String file, byte[] bytes) implements CustomPacketPayload {
        public static final Type<Data> TYPE = new Type<>(VoidReclaimer.id("blueprint_file_data"));
        /** The largest file sent, a little under a packet's megabyte. Create's own limit for an uploaded schematic is 256 KB by default. */
        public static final int MAX_BYTES = 1_000_000;
        public static final StreamCodec<ByteBuf, Data> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(MAX_NAME), Data::owner,
                ByteBufCodecs.stringUtf8(MAX_NAME), Data::file,
                ByteBufCodecs.byteArray(MAX_BYTES), Data::bytes,
                Data::new);

        /** Client-side receiver, installed by the client entrypoint. Keeps this common class free of client-only references. */
        public static volatile Consumer<Data> clientHandler = data -> {};

        /** The server won't send this file. */
        public static Data refused(String owner, String file) {
            return new Data(owner, file, new byte[0]);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        static void handle(Data data, IPayloadContext context) {
            clientHandler.accept(data);
        }
    }
}
