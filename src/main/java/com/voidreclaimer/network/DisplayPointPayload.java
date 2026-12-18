package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.marks.display.DisplayPoints;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client to server: the player's look landed on (or left) an interactive object a program drew on a display, or the player used
 * while looking at one ({@code display-events-world}). Never trusted: {@link DisplayPoints} checks it all again before a computer hears
 * of it. An empty {@code layer} and {@code id} is a look that left every object of {@code computer}; {@code hit} is in world coordinates.
 */
public record DisplayPointPayload(DisplayPoints.Kind kind, ResourceLocation display, int computer, String layer, String id, Vec3 hit)
        implements CustomPacketPayload {
    public static final Type<DisplayPointPayload> TYPE = new Type<>(VoidReclaimer.id("display_point"));
    /** The longest layer or id read: names over 32 characters are refused when drawn, so this only bounds a bad packet. */
    private static final int LONGEST_NAME = 64;

    public static final StreamCodec<ByteBuf, DisplayPointPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                FriendlyByteBuf out = new FriendlyByteBuf(buf);
                out.writeByte(payload.kind.ordinal());
                out.writeResourceLocation(payload.display);
                out.writeVarInt(payload.computer);
                out.writeUtf(payload.layer, LONGEST_NAME);
                out.writeUtf(payload.id, LONGEST_NAME);
                out.writeDouble(payload.hit.x);
                out.writeDouble(payload.hit.y);
                out.writeDouble(payload.hit.z);
            },
            buf -> {
                FriendlyByteBuf in = new FriendlyByteBuf(buf);
                int ordinal = in.readByte();
                DisplayPoints.Kind[] kinds = DisplayPoints.Kind.values();
                if (ordinal < 0 || ordinal >= kinds.length) {
                    throw new IllegalArgumentException("unknown display point kind " + ordinal);
                }
                return new DisplayPointPayload(kinds[ordinal], in.readResourceLocation(), in.readVarInt(), in.readUtf(LONGEST_NAME),
                        in.readUtf(LONGEST_NAME), new Vec3(in.readDouble(), in.readDouble(), in.readDouble()));
            });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(DisplayPointPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            DisplayPoints.receive(player, payload.kind, payload.display, payload.computer, payload.layer, payload.id, payload.hit);
        }
    }
}
