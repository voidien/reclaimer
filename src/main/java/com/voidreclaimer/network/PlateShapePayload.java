package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.hull.PlateShape;
import com.voidreclaimer.hull.PlateShapeChoice;
import com.voidreclaimer.hull.Reshape;
import java.util.Optional;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server, from the shape wheel: the shape the player's next hull plates go in as (none for the whole block), or, with {@code placed}, the
 * shape the plate they aim at becomes ({@link Reshape}, which checks the plate, the reach and the right to build itself).
 */
public record PlateShapePayload(Optional<PlateShape> shape, Optional<BlockHitResult> placed) implements CustomPacketPayload {
    public static final Type<PlateShapePayload> TYPE = new Type<>(VoidReclaimer.id("plate_shape"));
    private static final StreamCodec<FriendlyByteBuf, BlockHitResult> AIM = StreamCodec.of(FriendlyByteBuf::writeBlockHitResult, FriendlyByteBuf::readBlockHitResult);
    public static final StreamCodec<FriendlyByteBuf, PlateShapePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(NeoForgeStreamCodecs.enumCodec(PlateShape.class)), PlateShapePayload::shape,
            ByteBufCodecs.optional(AIM), PlateShapePayload::placed, PlateShapePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Runs on the server thread. */
    static void handle(PlateShapePayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            take(player, payload);
        }
    }

    /** Does what {@code payload} asks for {@code player}. Public for tests. */
    public static void take(ServerPlayer player, PlateShapePayload payload) {
        if (payload.placed().isPresent()) {
            Reshape.at(player, payload.placed().get(), payload.shape().orElse(null));
        } else {
            PlateShapeChoice.set(player, payload.shape().orElse(null));
        }
    }
}
