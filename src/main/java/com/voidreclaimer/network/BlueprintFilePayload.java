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
@net.neoforged.fml.common.EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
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
            ask(player, payload.owner(), payload.file());
        }
    }

    /**
     * {@code player} asks for {@code owner}'s {@code file}, as the payload does. Each answer reads the file from disk and sends up to
     * {@link Data#MAX_BYTES}, so at most one goes to a player in any {@link #ANSWER_TICKS} ticks ({@link AskLimit}): an ask inside the window
     * waits in the player's queue and is answered in turn as windows end (blueprint-file-ask-unlimited). A client asks for each file only
     * once, so no ask is dropped but a repeat of one already waiting, and asks past {@link #MAX_WAITING} different files (a client that lies).
     */
    public static void ask(ServerPlayer player, String owner, String file) {
        java.util.LinkedHashSet<Ask> queue = WAITING.get(player.getUUID());
        if (queue == null) {
            queue = new java.util.LinkedHashSet<>();
            WAITING.put(player.getUUID(), queue);
        }
        if (queue.size() < MAX_WAITING) {
            queue.add(new Ask(owner, file));
        }
        if (LIMIT.ask(player.getUUID(), player.server.getTickCount())) {
            answerNext(player);
        }
    }

    /** The fewest ticks the server keeps between two files sent to one player: a server limit, not how often a client asks. */
    public static final int ANSWER_TICKS = 10;
    /** The most different files one player's asks wait for at once; one past it is dropped. */
    public static final int MAX_WAITING = 32;
    private static final AskLimit LIMIT = new AskLimit(ANSWER_TICKS);
    /** Each player's asks not answered yet, oldest first; forgotten at logout and emptied at the server's stop. Server thread only. */
    private static final PlayerCache<java.util.LinkedHashSet<Ask>> WAITING = PlayerCache.create("blueprint file asks");

    private record Ask(String owner, String file) {
    }

    /** Whether any ask of {@code player}'s waits. */
    public static boolean waiting(java.util.UUID player) {
        java.util.Set<Ask> queue = WAITING.get(player);
        return queue != null && !queue.isEmpty();
    }

    private static void answerNext(ServerPlayer player) {
        java.util.LinkedHashSet<Ask> queue = WAITING.get(player.getUUID());
        if (queue == null || queue.isEmpty()) {
            return;
        }
        Ask next = queue.removeFirst();
        if (queue.isEmpty()) {
            WAITING.remove(player.getUUID());
        }
        BlueprintFiles.answer(player, next.owner(), next.file());
    }

    /** As a player's window ends, its next waiting ask is answered; one still waiting after that opens the next window's wait. */
    @net.neoforged.bus.api.SubscribeEvent
    static void onServerTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        net.minecraft.server.MinecraftServer server = event.getServer();
        long now = server.getTickCount();
        for (java.util.UUID id : LIMIT.due(now)) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null) {
                answerNext(player);
            }
        }
        for (java.util.UUID id : WAITING.players()) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player == null) {
                WAITING.remove(id);
            } else if (LIMIT.ask(id, now)) {
                answerNext(player);
            }
        }
    }

    @net.neoforged.bus.api.SubscribeEvent
    static void onLogout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        LIMIT.forget(event.getEntity().getUUID());
    }

    @net.neoforged.bus.api.SubscribeEvent
    static void onServerStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event) {
        LIMIT.clear();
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
