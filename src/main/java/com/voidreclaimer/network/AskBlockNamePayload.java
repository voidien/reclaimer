package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.control.BlockNames;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: the name of the block at {@code pos}, which the player looks at with goggles on (names-look-sync, the Control Panel
 * plan's PR 24, the owner's answer {@code cp-names-row-label}). The answer is a {@link BlockNamePayload} with {@link BlockNames#name}, or
 * none when the block has no name of its own.
 *
 * <p>A client can send any place, so the server reads only a block in the player's reach (distance only, as vanilla's click checks):
 * the reach check comes first ({@code Player.canInteractWithBlock}, which Sable makes work for a block aboard a ship), then the chunk must
 * be loaded now ({@code getChunkNow}, never one still loading), and only then is the block entity read, without creating one. A place out
 * of reach, in a chunk not loaded or with no block entity is answered nothing, and nothing is loaded.
 *
 * <p>At most one answer per player in any {@link #ANSWER_TICKS} ticks ({@link AskLimit}): an ask inside the window is answered as it ends,
 * for the last place asked, with reach and loading checked again then; places asked between are dropped, and the client asks again for a
 * place it still looks at. The limit and the waiting places ({@link PlayerCache}) forget a player who logs out, and everyone when the server stops.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public record AskBlockNamePayload(BlockPos pos) implements CustomPacketPayload {
    public static final Type<AskBlockNamePayload> TYPE = new Type<>(VoidReclaimer.id("ask_block_name"));
    public static final StreamCodec<ByteBuf, AskBlockNamePayload> STREAM_CODEC = BlockPos.STREAM_CODEC.map(AskBlockNamePayload::new,
            AskBlockNamePayload::pos);
    /** The fewest ticks the server keeps between two answers to one player: a server limit, not how often a client asks. */
    public static final int ANSWER_TICKS = 5;
    /** How far past their own reach a player may be, as vanilla's own checks of a click allow. */
    public static final double SLACK = 1.0;
    private static final AskLimit LIMIT = new AskLimit(ANSWER_TICKS);
    /** The last place each player asked for inside its window, answered as the window ends. */
    private static final PlayerCache<BlockPos> WAITING = PlayerCache.create("block name ask");

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(AskBlockNamePayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            ask(player, payload.pos());
        }
    }

    /** {@code player} asks for the name at {@code pos}, as the payload does: answered now, as its window ends, or never. */
    public static void ask(ServerPlayer player, BlockPos pos) {
        BlockPos place = pos.immutable();
        if (LIMIT.ask(player.getUUID(), player.server.getTickCount())) {
            WAITING.remove(player.getUUID());
            answer(player, place);
        } else if (LIMIT.waiting(player.getUUID())) {
            WAITING.put(player.getUUID(), place);
        }
    }

    /** Whether the limit holds anything for {@code player}: an open window or a waiting ask. */
    public static boolean held(UUID player) {
        return LIMIT.holds(player) || WAITING.get(player) != null;
    }

    /**
     * The name the player is answered for {@code pos}: empty when nothing is sent (out of reach, not loaded, no block entity), else the
     * block's own name, or none. Server thread only.
     */
    public static Optional<BlockNamePayload> read(ServerPlayer player, BlockPos pos) {
        if (player.isSpectator() || !player.isAlive() || !player.canInteractWithBlock(pos, SLACK)) {
            return Optional.empty();
        }
        Level level = player.level();
        if (level.isOutsideBuildHeight(pos)) {
            return Optional.empty();
        }
        // Only a chunk loaded now (getChunkNow): isLoaded counts a chunk still loading, and getBlockEntity would then finish it here.
        LevelChunk chunk = level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()),
                SectionPos.blockToSectionCoord(pos.getZ()));
        if (chunk == null) {
            return Optional.empty();
        }
        // CHECK: a read never creates a block entity.
        BlockEntity blockEntity = chunk.getBlockEntity(pos, LevelChunk.EntityCreationType.CHECK);
        if (blockEntity == null) {
            return Optional.empty();
        }
        String name = BlockNames.name(blockEntity);
        Optional<String> sent = name == null || name.isEmpty() ? Optional.empty()
                : Optional.of(ControlRowsPayload.cap(name, BlockNamePayload.NAME_CHARS));
        return Optional.of(new BlockNamePayload(pos, sent));
    }

    private static void answer(ServerPlayer player, BlockPos pos) {
        read(player, pos).ifPresent(answer -> PacketDistributor.sendToPlayer(player, answer));
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        for (UUID id : LIMIT.due(server.getTickCount())) {
            BlockPos pos = WAITING.remove(id);
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null && pos != null) {
                answer(player, pos);
            }
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LIMIT.forget(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        LIMIT.clear();
    }
}
