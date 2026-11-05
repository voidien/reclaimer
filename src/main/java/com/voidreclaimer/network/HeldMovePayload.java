package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.space.hold.Holds;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server, each tick a player walks in a ship's frame ({@code space.hold}): where its feet are in the ship's own coordinates,
 * and its speed there. The server takes the move through its own sweep of the body among the ship's blocks ({@link Holds#acceptMove}), so a
 * claim into a wall stops at the wall, and places the body in the world by its own copy of the ship's pose. A world position would carry
 * the ship's motion as the client saw it, which the server would count again.
 */
public record HeldMovePayload(UUID ship, Direction up, Vec3 feet, Vec3 velocity) implements CustomPacketPayload {
    public static final Type<HeldMovePayload> TYPE = new Type<>(VoidReclaimer.id("held_move"));

    public static final StreamCodec<FriendlyByteBuf, HeldMovePayload> STREAM_CODEC = StreamCodec.of(HeldMovePayload::write, HeldMovePayload::read);

    private static void write(FriendlyByteBuf buf, HeldMovePayload payload) {
        buf.writeUUID(payload.ship);
        buf.writeByte(payload.up.get3DDataValue());
        buf.writeVec3(payload.feet);
        buf.writeVec3(payload.velocity);
    }

    private static HeldMovePayload read(FriendlyByteBuf buf) {
        return new HeldMovePayload(buf.readUUID(), Direction.from3DDataValue(buf.readByte()), buf.readVec3(), buf.readVec3());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(HeldMovePayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            Holds.acceptMove(player, payload);
        }
    }
}
