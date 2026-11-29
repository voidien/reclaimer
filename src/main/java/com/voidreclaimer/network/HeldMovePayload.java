package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.space.hold.Holds;
import java.util.UUID;
import javax.annotation.Nullable;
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
 *
 * <p>{@code sweptUp} is the up the client's box stood along for this move, in the ship's coordinates ({@code Hold.sweptUp}); null where
 * it has none yet. Off its face's axis the server turns its own box to it, not to the up it worked out at its own last tick, when it is
 * near enough that one ({@link com.voidreclaimer.space.hold.HoldRule#claimedUp}): moves that come bunched then turn as the client's did.
 *
 * <p>{@code deck}: a player held to the world's blocks that stands on a ship's deck claims its {@code feet} in that deck's own
 * coordinates, and the server places them by its own copy of the deck's pose (the owner's answer {@code n1129b-held-deck-coords}): its
 * client rides a copy of the deck drawn several ticks behind the server's, and feet in the world would carry that lag. Null for any
 * other: {@code feet} are in the frame's coordinates.
 */
public record HeldMovePayload(UUID ship, Direction up, Vec3 feet, Vec3 velocity, @Nullable Vec3 sweptUp, @Nullable UUID deck) implements CustomPacketPayload {
    /** A move with no swept up: the server turns its box to its own exact up. */
    public HeldMovePayload(UUID ship, Direction up, Vec3 feet, Vec3 velocity) {
        this(ship, up, feet, velocity, null, null);
    }

    /** A move in its frame's coordinates, on no deck. */
    public HeldMovePayload(UUID ship, Direction up, Vec3 feet, Vec3 velocity, @Nullable Vec3 sweptUp) {
        this(ship, up, feet, velocity, sweptUp, null);
    }

    public static final Type<HeldMovePayload> TYPE = new Type<>(VoidReclaimer.id("held_move"));

    public static final StreamCodec<FriendlyByteBuf, HeldMovePayload> STREAM_CODEC = StreamCodec.of(HeldMovePayload::write, HeldMovePayload::read);

    private static void write(FriendlyByteBuf buf, HeldMovePayload payload) {
        buf.writeUUID(payload.ship);
        buf.writeByte(payload.up.get3DDataValue());
        buf.writeVec3(payload.feet);
        buf.writeVec3(payload.velocity);
        buf.writeBoolean(payload.sweptUp != null);
        if (payload.sweptUp != null) {
            buf.writeVec3(payload.sweptUp);
        }
        buf.writeBoolean(payload.deck != null);
        if (payload.deck != null) {
            buf.writeUUID(payload.deck);
        }
    }

    private static HeldMovePayload read(FriendlyByteBuf buf) {
        UUID ship = buf.readUUID();
        Direction up = Direction.from3DDataValue(buf.readByte());
        Vec3 feet = buf.readVec3();
        Vec3 velocity = buf.readVec3();
        Vec3 sweptUp = buf.readBoolean() ? buf.readVec3() : null;
        return new HeldMovePayload(ship, up, feet, velocity, sweptUp, buf.readBoolean() ? buf.readUUID() : null);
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
