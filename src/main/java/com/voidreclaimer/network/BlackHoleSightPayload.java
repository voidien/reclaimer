package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: every black hole within its kind's sight of the player (black holes Phase 3 PR 2, {@code blackhole/BlackHoleSight}),
 * found or not, for the far disc and ring ({@code client/render/BlackHoleFar}). Only in deep space; {@link #NONE} elsewhere. Sent once a
 * second at most, and only when the list changes.
 */
public record BlackHoleSightPayload(List<Seen> holes) implements CustomPacketPayload {
    public static final BlackHoleSightPayload NONE = new BlackHoleSightPayload(List.of());
    public static final Type<BlackHoleSightPayload> TYPE = new Type<>(VoidReclaimer.id("black_hole_sight"));

    /** A black hole in sight: its middle, its edge's radius and how far off its kind is seen, in blocks. */
    public record Seen(Vec3 centre, double edge, double sight) {}

    private static final StreamCodec<ByteBuf, Seen> SEEN = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, seen -> seen.centre().x,
            ByteBufCodecs.DOUBLE, seen -> seen.centre().y,
            ByteBufCodecs.DOUBLE, seen -> seen.centre().z,
            ByteBufCodecs.DOUBLE, Seen::edge,
            ByteBufCodecs.DOUBLE, Seen::sight,
            (x, y, z, edge, sight) -> new Seen(new Vec3(x, y, z), edge, sight));
    public static final StreamCodec<ByteBuf, BlackHoleSightPayload> STREAM_CODEC =
            SEEN.apply(ByteBufCodecs.list()).map(BlackHoleSightPayload::new, BlackHoleSightPayload::holes);

    /** Client-side receiver, installed by the client entrypoint. Keeps this common class free of client-only references. */
    public static volatile Consumer<BlackHoleSightPayload> clientHandler = payload -> {};

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(BlackHoleSightPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
