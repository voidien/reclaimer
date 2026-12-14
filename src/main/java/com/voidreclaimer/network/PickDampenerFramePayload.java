package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.flight.DampenerPick;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: the body's dampener frame key, with the vessel the client aims at, or none for deep space ({@link DampenerPick}).
 * The server checks the vessel itself, so a client naming a vessel out of reach or gone changes nothing, and answers with its verdict
 * ({@link DampenerFrameVerdictPayload}), from which alone the client takes the frame.
 */
public record PickDampenerFramePayload(Optional<UUID> vessel) implements CustomPacketPayload {
    public static final Type<PickDampenerFramePayload> TYPE = new Type<>(VoidReclaimer.id("pick_dampener_frame"));
    public static final StreamCodec<ByteBuf, PickDampenerFramePayload> STREAM_CODEC =
            ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC).map(PickDampenerFramePayload::new, PickDampenerFramePayload::vessel);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Runs on the server thread. */
    static void handle(PickDampenerFramePayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            rule(player, payload);
        }
    }

    /** Rules on {@code payload} for {@code player} and sends them the verdict, the frame taken or a refusal. Public for tests. */
    public static void rule(ServerPlayer player, PickDampenerFramePayload payload) {
        boolean taken = DampenerPick.pick(player, payload.vessel().orElse(null));
        PacketDistributor.sendToPlayer(player, new DampenerFrameVerdictPayload(taken, taken ? payload.vessel() : Optional.empty()));
    }
}
