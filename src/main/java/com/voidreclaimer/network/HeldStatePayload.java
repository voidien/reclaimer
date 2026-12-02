package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import java.util.UUID;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;

/**
 * Server to client: an entity is held in a ship's frame ({@code space.hold}), or no longer is. The client places it by its own copy of the
 * ship's pose and draws it turned to the frame's up, so a body on a moving ship's wall stays on the wall between the server's position
 * updates. Sent when a hold starts or ends, every few ticks while it lasts, and when a player starts seeing the entity. {@code exactUp} is
 * the hold's up exactly (a point field's turns as the body goes round), a unit vector in the ship's coordinates: the receiver keeps
 * {@code up}'s axis instead of one with no length or not finite. {@code boots} and {@code spin} say what holds it where no field does: its
 * Mag Boots, or its ship's spin. A word with {@code markOnly} changes those two and the pull alone, sent when they change in a frame that stays: the
 * receiver's own player keeps its place and speed. {@code yaw} is a big body's yaw in its frame ({@code Hold.yaw}), NaN for any other: a
 * NaN is not sent. {@code placed} marks the word that starts a hold the server placed itself (a body it moved and stood there: a teleport,
 * a pull-back, a wake's stand, a park, a hold resumed from a save; {@code space.hold.ServerPlaced}): the receiver's own player takes the
 * word's feet and speed, not its own place read through its copy of the ship, which lags the server's. {@code lookFrom}, null in every
 * word but one, is the ship's orientation a crossing's exact turn starts from, sent only to the own client of a player that turn finds
 * held in the ship's frame ({@code Holds.lookAlong}): a hold of its own player with no look of its own measures the view it has by this
 * when it next ticks, so the hold carries the view through the turn ({@code space.hold.CrewLook}). Measured on the client, the look keeps
 * any turn its mouse made since. One heard while the hold's own word waits for its ship rides with that word ({@code PendingHold}).
 */
public record HeldStatePayload(int entity, boolean held, UUID ship, Direction up, double pull, Vec3 feet, Vec3 velocity, boolean grounded,
        Vec3 exactUp, boolean lift, boolean boots, boolean spin, boolean markOnly, float yaw, boolean placed, @Nullable Quaterniondc lookFrom)
        implements CustomPacketPayload {
    public static final Type<HeldStatePayload> TYPE = new Type<>(VoidReclaimer.id("held_state"));
    private static final UUID NONE = new UUID(0L, 0L);

    public static final StreamCodec<FriendlyByteBuf, HeldStatePayload> STREAM_CODEC = StreamCodec.of(HeldStatePayload::write, HeldStatePayload::read);

    /** Client-side receiver, installed by the client entrypoint; keeps this class free of client references. */
    public static volatile Consumer<HeldStatePayload> clientHandler = payload -> {};

    /** A held body was let go; {@code lift} if it is lifted clear of the ship first, which a hand-off to another frame is not. */
    public static HeldStatePayload letGo(int entity, boolean lift) {
        return new HeldStatePayload(entity, false, NONE, Direction.UP, 0.0, Vec3.ZERO, Vec3.ZERO, false, Vec3.ZERO, lift, false, false, false, Float.NaN, false, null);
    }

    /** A held body's frame. */
    public static HeldStatePayload held(int entity, UUID ship, Direction up, double pull, Vec3 feet, Vec3 velocity, boolean grounded, Vec3 exactUp,
            boolean boots, boolean spin, float yaw) {
        return new HeldStatePayload(entity, true, ship, up, pull, feet, velocity, grounded, exactUp, false, boots, spin, false, yaw, false, null);
    }

    /** This word, changing only what holds the body ({@code boots}, {@code spin}). */
    public HeldStatePayload onlyMark() {
        return new HeldStatePayload(entity, held, ship, up, pull, feet, velocity, grounded, exactUp, lift, boots, spin, true, yaw, placed, lookFrom);
    }

    /** This word, marked as starting a hold the server placed itself: its receiver's own player takes its feet and speed. */
    public HeldStatePayload placedByServer() {
        return new HeldStatePayload(entity, held, ship, up, pull, feet, velocity, grounded, exactUp, lift, boots, spin, markOnly, yaw, true, lookFrom);
    }

    /** This word, carrying {@code lookFrom}, the ship's orientation a crossing's exact turn starts from (a copy is kept). */
    public HeldStatePayload withLookFrom(Quaterniondc lookFrom) {
        return new HeldStatePayload(entity, held, ship, up, pull, feet, velocity, grounded, exactUp, lift, boots, spin, markOnly, yaw, placed,
                new Quaterniond(lookFrom));
    }

    private static final int BOOTS = 1;
    private static final int SPIN = 2;
    private static final int MARK_ONLY = 4;
    private static final int BIG = 8;
    private static final int PLACED = 16;
    private static final int LOOK = 32;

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
            buf.writeByte((payload.boots ? BOOTS : 0) | (payload.spin ? SPIN : 0) | (payload.markOnly ? MARK_ONLY : 0)
                    | (Float.isNaN(payload.yaw) ? 0 : BIG) | (payload.placed ? PLACED : 0) | (payload.lookFrom == null ? 0 : LOOK));
            if (!Float.isNaN(payload.yaw)) {
                buf.writeFloat(payload.yaw);
            }
            if (payload.lookFrom != null) {
                buf.writeDouble(payload.lookFrom.x());
                buf.writeDouble(payload.lookFrom.y());
                buf.writeDouble(payload.lookFrom.z());
                buf.writeDouble(payload.lookFrom.w());
            }
        }
    }

    private static HeldStatePayload read(FriendlyByteBuf buf) {
        int entity = buf.readVarInt();
        if (!buf.readBoolean()) {
            return letGo(entity, buf.readBoolean());
        }
        UUID ship = buf.readUUID();
        Direction up = Direction.from3DDataValue(buf.readByte());
        double pull = buf.readDouble();
        Vec3 feet = buf.readVec3();
        Vec3 velocity = buf.readVec3();
        boolean grounded = buf.readBoolean();
        Vec3 exactUp = buf.readVec3();
        int marks = buf.readByte();
        HeldStatePayload whole = held(entity, ship, up, pull, feet, velocity, grounded, exactUp, (marks & BOOTS) != 0, (marks & SPIN) != 0,
                (marks & BIG) != 0 ? buf.readFloat() : Float.NaN);
        HeldStatePayload marked = (marks & MARK_ONLY) != 0 ? whole.onlyMark() : whole;
        HeldStatePayload placed = (marks & PLACED) != 0 ? marked.placedByServer() : marked;
        return (marks & LOOK) != 0 ? placed.withLookFrom(new Quaterniond(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble())) : placed;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(HeldStatePayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
