package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.link.WreckFinder;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server to client, once a second to a body with a Wreck Finder: its marks in this level. */
public record WreckFinderPayload(List<WreckFinder.Mark> marks) implements CustomPacketPayload {
    public static final Type<WreckFinderPayload> TYPE = new Type<>(VoidReclaimer.id("wreck_finder"));
    private static final StreamCodec<ByteBuf, WreckFinder.Mark> MARK = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, mark -> mark.at().x,
            ByteBufCodecs.DOUBLE, mark -> mark.at().y,
            ByteBufCodecs.DOUBLE, mark -> mark.at().z,
            ByteBufCodecs.BOOL, WreckFinder.Mark::wreck,
            ByteBufCodecs.BOOL, WreckFinder.Mark::home,
            (x, y, z, wreck, home) -> new WreckFinder.Mark(new Vec3(x, y, z), wreck, home));
    public static final StreamCodec<ByteBuf, WreckFinderPayload> STREAM_CODEC = MARK.apply(ByteBufCodecs.list()).map(WreckFinderPayload::new, WreckFinderPayload::marks);

    /** Client-side receiver, installed by the client entrypoint. Keeps this common class free of client-only references. */
    public static volatile Consumer<WreckFinderPayload> clientHandler = payload -> {};

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(WreckFinderPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
