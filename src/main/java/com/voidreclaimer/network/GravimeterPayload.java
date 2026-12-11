package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.space.OrbitPlot;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: what a body's Gravimeter reads ({@code blackhole/Gravimeter}, black holes Phase 3), the nearest black hole in its
 * range or none; and, with the Orbital Computer fitted, the orbit of the vessel the player is aboard ({@code blackhole/BlackHoleOrbits},
 * the Orbital Computer PR 2), or none. Sent when either changes; none once the module comes out, the power fails or the body leaves deep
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
     * The orbit of the vessel the player is aboard, from its last judged look: the black hole whose reach holds it, as {@link OrbitPlot}
     * reads one, and the vessel's middle and velocity, enough for {@link OrbitPlot#readout} and {@link OrbitPlot#path}.
     */
    public record Vessel(OrbitPlot.Hole hole, Vec3 at, Vec3 velocity) {}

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
    private static final StreamCodec<ByteBuf, Vessel> VESSEL = StreamCodec.composite(
            HOLE, Vessel::hole,
            VEC3, Vessel::at,
            VEC3, Vessel::velocity,
            Vessel::new);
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
