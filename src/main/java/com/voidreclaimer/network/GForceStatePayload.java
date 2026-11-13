package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.flight.GForce;
import com.voidreclaimer.flight.GForceTrack;
import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: what the player's body feels, for the HUD's G-force meter (G-force, step 4): this tick's reading and the held load,
 * in g and rounded to {@link GForce#SHOWN_STEP}, and the two limits the server's config sets ({@code gforce.heldLimit},
 * {@code gforce.instantLimit}). The server's meter is the one truth, whoever measured the body, so a seat, a hold and the body's own flight
 * all show the same way. Sent by {@code GForceMeter} only when one of the four changes ({@link GForceTrack#tell}), so a body at rest sends
 * nothing.
 */
public record GForceStatePayload(float reading, float load, float heldLimit, float instantLimit) implements CustomPacketPayload {
    public static final Type<GForceStatePayload> TYPE = new Type<>(VoidReclaimer.id("g_force_state"));

    /** Nothing heard yet: a client that has had no word shows nothing (the limits of 0 mean none known). */
    public static final GForceStatePayload NONE = new GForceStatePayload(0f, 0f, 0f, 0f);

    public static final StreamCodec<ByteBuf, GForceStatePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, GForceStatePayload::reading,
            ByteBufCodecs.FLOAT, GForceStatePayload::load,
            ByteBufCodecs.FLOAT, GForceStatePayload::heldLimit,
            ByteBufCodecs.FLOAT, GForceStatePayload::instantLimit,
            GForceStatePayload::new);

    /** Client-side receiver, installed by the client entrypoint; keeps this class free of client references. */
    public static volatile Consumer<GForceStatePayload> clientHandler = payload -> {};

    /** What {@code track} says now, as the HUD is told it. */
    public static GForceStatePayload of(GForceTrack track, double heldLimit, double instantLimit) {
        return new GForceStatePayload((float) GForce.shown(track.reading()), (float) GForce.shown(track.load()), (float) heldLimit,
                (float) instantLimit);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(GForceStatePayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
