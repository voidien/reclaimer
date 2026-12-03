package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.link.FarMenus;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: show me my far screens list (far machine screens, PR 3). The answer is a {@link FarScreenListPayload} with every row
 * as {@link FarMenus#rows} reads it now; the list's own player only, so it tells nothing of anyone else's. A spectator is answered an empty
 * list, so a screen that asked is never left waiting.
 *
 * <p>At most one answer per player in any {@link #ANSWER_TICKS} ticks ({@link AskLimit}, {@code far-ask-limit}): the Control tab asks
 * again every 2 s while open (the owner's answer {@code cp-live-rows}), and a client that asks faster gets one answer as the window ends,
 * never none. The limit forgets a player who logs out, and everyone when the server stops.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public record AskFarScreensPayload() implements CustomPacketPayload {
    public static final Type<AskFarScreensPayload> TYPE = new Type<>(VoidReclaimer.id("ask_far_screens"));
    public static final StreamCodec<ByteBuf, AskFarScreensPayload> STREAM_CODEC = StreamCodec.unit(new AskFarScreensPayload());
    /** The fewest ticks the server keeps between two answers to one player: a server limit, not a refresh period. */
    public static final int ANSWER_TICKS = 10;
    private static final AskLimit LIMIT = new AskLimit(ANSWER_TICKS);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(AskFarScreensPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            ask(player);
        }
    }

    /** {@code player} asks for its list, as the payload does: answered now, or as its window ends. */
    public static void ask(ServerPlayer player) {
        if (LIMIT.ask(player.getUUID(), player.server.getTickCount())) {
            answer(player);
        }
    }

    /** Whether the limit holds anything for {@code player}: an open window or a waiting ask. */
    public static boolean held(UUID player) {
        return LIMIT.holds(player);
    }

    private static void answer(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new FarScreenListPayload(player.isSpectator() ? List.of() : FarMenus.rows(player)));
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        for (UUID id : LIMIT.due(server.getTickCount())) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null) {
                answer(player);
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
