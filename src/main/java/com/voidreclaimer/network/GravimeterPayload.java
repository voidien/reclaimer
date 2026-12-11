package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.space.OrbitPlot;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: what a body's Gravimeter reads ({@code blackhole/Gravimeter}, black holes Phase 3), the nearest black hole in its
 * range or none; and, with the Orbital Computer fitted, the orbit of the vessel the player is aboard ({@code blackhole/BlackHoleOrbits},
 * the Orbital Computer PR 2; round a big rock, {@code blackhole/OrbitalComputer#vessel}), or none. Sent when either changes; none once the module comes out, the power fails or the body leaves deep
 * space. A body's own orbit is not sent: the client works it out each frame, as it flies.
 */
public record GravimeterPayload(Optional<Reading> reading, Optional<Vessel> vessel) implements CustomPacketPayload {
    public static final GravimeterPayload NONE = new GravimeterPayload(Optional.empty(), Optional.empty());
    public static final Type<GravimeterPayload> TYPE = new Type<>(VoidReclaimer.id("gravimeter"));

    /** A reading with no vessel's orbit. */
    public GravimeterPayload(Optional<Reading> reading) {
        this(reading, Optional.empty());
    }

    /**
     * The orbit of the vessel the player is aboard: the black hole whose reach holds it, from its last judged look, or else the big rock
     * whose natural gravity pulls it, its pull as the vessel feels it (one of them, the other null), as {@link OrbitPlot} reads them, and
     * the vessel's middle and velocity, enough for {@link OrbitPlot#readout} and {@link OrbitPlot#path}.
     */
    public record Vessel(@Nullable OrbitPlot.Hole hole, @Nullable OrbitPlot.Rock rock, Vec3 at, Vec3 velocity) {
        public Vessel {
            if ((hole == null) == (rock == null)) {
                throw new IllegalArgumentException("a vessel's orbit goes round a black hole or a rock, one of them: " + hole + ", " + rock);
            }
        }

        /** Round a black hole. */
        public Vessel(OrbitPlot.Hole hole, Vec3 at, Vec3 velocity) {
            this(hole, null, at, velocity);
        }

        /** Round a big rock. */
        public Vessel(OrbitPlot.Rock rock, Vec3 at, Vec3 velocity) {
            this(null, rock, at, velocity);
        }
    }

    /** The black hole read: its middle, its edge's radius in blocks, its kind's id, and whether it is near enough for a full mark. */
    public record Reading(Vec3 centre, double edge, ResourceLocation kind, boolean full) {}

    private static final StreamCodec<ByteBuf, Reading> READING = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, reading -> reading.centre().x,
            ByteBufCodecs.DOUBLE, reading -> reading.centre().y,
            ByteBufCodecs.DOUBLE, reading -> reading.centre().z,
            ByteBufCodecs.DOUBLE, Reading::edge,
            ResourceLocation.STREAM_CODEC, Reading::kind,
            ByteBufCodecs.BOOL, Reading::full,
            (x, y, z, edge, kind, full) -> new Reading(new Vec3(x, y, z), edge, kind, full));
    private static final StreamCodec<ByteBuf, Vec3> VEC3 = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, Vec3::x,
            ByteBufCodecs.DOUBLE, Vec3::y,
            ByteBufCodecs.DOUBLE, Vec3::z,
            Vec3::new);
    private static final StreamCodec<ByteBuf, OrbitPlot.Hole> HOLE = StreamCodec.composite(
            VEC3, OrbitPlot.Hole::centre,
            ByteBufCodecs.DOUBLE, OrbitPlot.Hole::gm,
            ByteBufCodecs.DOUBLE, OrbitPlot.Hole::edge,
            ByteBufCodecs.DOUBLE, OrbitPlot.Hole::reach,
            OrbitPlot.Hole::new);
    private static final StreamCodec<ByteBuf, OrbitPlot.Rock> ROCK = StreamCodec.composite(
            VEC3, OrbitPlot.Rock::centre,
            ByteBufCodecs.DOUBLE, OrbitPlot.Rock::acceleration,
            ByteBufCodecs.DOUBLE, OrbitPlot.Rock::radius,
            ByteBufCodecs.DOUBLE, OrbitPlot.Rock::reach,
            OrbitPlot.Rock::new);
    private static final StreamCodec<ByteBuf, Vessel> VESSEL = StreamCodec.composite(
            ByteBufCodecs.optional(HOLE), vessel -> Optional.ofNullable(vessel.hole()),
            ByteBufCodecs.optional(ROCK), vessel -> Optional.ofNullable(vessel.rock()),
            VEC3, Vessel::at,
            VEC3, Vessel::velocity,
            (hole, rock, at, velocity) -> new Vessel(hole.orElse(null), rock.orElse(null), at, velocity));
    public static final StreamCodec<ByteBuf, GravimeterPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(READING), GravimeterPayload::reading,
            ByteBufCodecs.optional(VESSEL), GravimeterPayload::vessel,
            GravimeterPayload::new);

    /** Client-side receiver, installed by the client entrypoint. Keeps this common class free of client-only references. */
    public static volatile Consumer<GravimeterPayload> clientHandler = payload -> {};

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(GravimeterPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
