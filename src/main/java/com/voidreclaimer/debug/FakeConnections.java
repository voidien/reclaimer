package com.voidreclaimer.debug;

import com.mojang.authlib.GameProfile;
import com.voidreclaimer.network.SensorEchoPayload;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.neoforged.neoforge.network.payload.SyncAttachmentsPayload;
import net.neoforged.neoforge.network.registration.ChannelAttributes;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/**
 * A real {@link ServerPlayer} on a connection with no client behind it, joined through the normal login path ({@code placeNewPlayer}):
 * the test players' ({@code gametest/TestPlayers}) and the stand-in's ({@link StandIns}). The server does not tick such a connection, so
 * the player's own tick ({@code doTick}) runs only when something calls it; everything the server sends it is handed to {@code sent} and
 * dropped.
 */
public final class FakeConnections {
    private FakeConnections() {}

    public static ServerPlayer join(MinecraftServer server, ServerLevel level, GameProfile profile, Consumer<Object> sent) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        ServerPlayer player = new ServerPlayer(server, level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        EmbeddedChannel channel = new EmbeddedChannel(connection);
        // An EmbeddedChannel keeps every outbound message until something reads it, so each packet the server sends a
        // test player (every chunk, every sync) would stay in memory for the whole run; CI ran out of heap that way.
        // Nothing reads them: drop them at the head of the pipeline.
        channel.pipeline().addFirst("drop_outbound", new ChannelOutboundHandlerAdapter() {
            @Override
            public void write(ChannelHandlerContext context, Object message, ChannelPromise promise) {
                sent.accept(message);
                ReferenceCountUtil.release(message);
                promise.setSuccess();
            }
        });
        // The fake connection skips NeoForge's channel negotiation; declare every registered play payload, ours and
        // other mods' (Create sends its own on login). Internal NeoForge API.
        ChannelAttributes.getOrCreateAdHocChannels(connection).addAll(playPayloadIds());
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        return player;
    }

    @SuppressWarnings("unchecked")
    private static Set<ResourceLocation> playPayloadIds() {
        try {
            Field field = NetworkRegistry.class.getDeclaredField("PAYLOAD_REGISTRATIONS");
            field.setAccessible(true);
            Map<ConnectionProtocol, Map<ResourceLocation, ?>> registrations = (Map<ConnectionProtocol, Map<ResourceLocation, ?>>) field.get(null);
            Set<ResourceLocation> ids = new HashSet<>(registrations.getOrDefault(ConnectionProtocol.PLAY, Map.of()).keySet());
            ids.add(SyncAttachmentsPayload.TYPE.id());
            ids.add(SensorEchoPayload.TYPE.id());
            return ids;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Can't read NeoForge payload registrations", e);
        }
    }
}
