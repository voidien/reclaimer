package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: every black hole found in deep space (black holes Phase 3, {@code blackhole/BlackHoleWatch}), and whether the player
 * is there ({@code here}): the HUD's marks show only in deep space, the Signal Map from anywhere, Earth too (the owner's answer of
 * 2026-11-14). Sent within a second of the player joining, and whenever the list or {@code here} changes.
 */
public record KnownBlackHolesPayload(List<Known> holes, boolean here) implements CustomPacketPayload {
    public static final KnownBlackHolesPayload NONE = new KnownBlackHolesPayload(List.of(), false);
    public static final Type<KnownBlackHolesPayload> TYPE = new Type<>(VoidReclaimer.id("known_black_holes"));

    /** A found black hole: its middle, its edge's radius in blocks, and its kind's id. */
    public record Known(Vec3 centre, double edge, ResourceLocation kind) {}

    private static final StreamCodec<ByteBuf, Known> KNOWN = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, known -> known.centre().x,
            ByteBufCodecs.DOUBLE, known -> known.centre().y,
            ByteBufCodecs.DOUBLE, known -> known.centre().z,
            ByteBufCodecs.DOUBLE, Known::edge,
            ResourceLocation.STREAM_CODEC, Known::kind,
            (x, y, z, edge, kind) -> new Known(new Vec3(x, y, z), edge, kind));
    public static final StreamCodec<ByteBuf, KnownBlackHolesPayload> STREAM_CODEC =
            StreamCodec.composite(KNOWN.apply(ByteBufCodecs.list()), KnownBlackHolesPayload::holes, ByteBufCodecs.BOOL, KnownBlackHolesPayload::here,
                    KnownBlackHolesPayload::new);

    /** The same list, as told to a player who is in deep space ({@code here}) or not. */
    public KnownBlackHolesPayload seenFrom(boolean here) {
        return here == this.here ? this : new KnownBlackHolesPayload(holes, here);
    }

    /** Client-side receiver, installed by the client entrypoint. Keeps this common class free of client-only references. */
    public static volatile Consumer<KnownBlackHolesPayload> clientHandler = payload -> {};

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(KnownBlackHolesPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
