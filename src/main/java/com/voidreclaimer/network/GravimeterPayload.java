package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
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
 * range or none. Sent when the reading changes; none once the module comes out, the power fails or the body leaves deep space.
 */
public record GravimeterPayload(Optional<Reading> reading) implements CustomPacketPayload {
    public static final GravimeterPayload NONE = new GravimeterPayload(Optional.empty());
    public static final Type<GravimeterPayload> TYPE = new Type<>(VoidReclaimer.id("gravimeter"));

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
    public static final StreamCodec<ByteBuf, GravimeterPayload> STREAM_CODEC =
            ByteBufCodecs.optional(READING).map(GravimeterPayload::new, GravimeterPayload::reading);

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
