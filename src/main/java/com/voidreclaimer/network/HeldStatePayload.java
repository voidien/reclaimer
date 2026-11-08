package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: an entity is held in a ship's frame ({@code space.hold}), or no longer is. The client places it by its own copy of the
 * ship's pose and draws it turned to the frame's up, so a body on a moving ship's wall stays on the wall between the server's position
 * updates. Sent when a hold starts or ends, every few ticks while it lasts, and when a player starts seeing the entity. {@code exactUp} is
 * the hold's up exactly (a point field's turns as the body goes round), a unit vector in the ship's coordinates: the receiver keeps
 * {@code up}'s axis instead of one with no length or not finite.
 */
public record HeldStatePayload(int entity, boolean held, UUID ship, Direction up, double pull, Vec3 feet, Vec3 velocity, boolean grounded,
        Vec3 exactUp, boolean lift) implements CustomPacketPayload {
    public static final Type<HeldStatePayload> TYPE = new Type<>(VoidReclaimer.id("held_state"));
    private static final UUID NONE = new UUID(0L, 0L);

    public static final StreamCodec<FriendlyByteBuf, HeldStatePayload> STREAM_CODEC = StreamCodec.of(HeldStatePayload::write, HeldStatePayload::read);

    /** Client-side receiver, installed by the client entrypoint; keeps this class free of client references. */
    public static volatile Consumer<HeldStatePayload> clientHandler = payload -> {};

    /** A held body was let go; {@code lift} if it is lifted clear of the ship first, which a hand-off to another frame is not. */
    public static HeldStatePayload letGo(int entity, boolean lift) {
        return new HeldStatePayload(entity, false, NONE, Direction.UP, 0.0, Vec3.ZERO, Vec3.ZERO, false, Vec3.ZERO, lift);
    }

    /** A held body's frame. */
    public static HeldStatePayload held(int entity, UUID ship, Direction up, double pull, Vec3 feet, Vec3 velocity, boolean grounded, Vec3 exactUp) {
        return new HeldStatePayload(entity, true, ship, up, pull, feet, velocity, grounded, exactUp, false);
    }

    private static void write(FriendlyByteBuf buf, HeldStatePayload payload) {
        buf.writeVarInt(payload.entity);
        buf.writeBoolean(payload.held);
        if (!payload.held) {
            buf.writeBoolean(payload.lift);
        } else {
            buf.writeUUID(payload.ship);
            buf.writeByte(payload.up.get3DDataValue());
            buf.writeDouble(payload.pull);
            buf.writeVec3(payload.feet);
            buf.writeVec3(payload.velocity);
            buf.writeBoolean(payload.grounded);
            buf.writeVec3(payload.exactUp);
        }
    }

    private static HeldStatePayload read(FriendlyByteBuf buf) {
        int entity = buf.readVarInt();
        if (!buf.readBoolean()) {
            return letGo(entity, buf.readBoolean());
        }
        return held(entity, buf.readUUID(), Direction.from3DDataValue(buf.readByte()), buf.readDouble(), buf.readVec3(), buf.readVec3(), buf.readBoolean(),
                buf.readVec3());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(HeldStatePayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
