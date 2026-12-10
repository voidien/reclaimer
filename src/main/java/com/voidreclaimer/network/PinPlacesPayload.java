package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.marks.HudMarks;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: where each of the player's HUD pins is in the world now (pin-positions-sync, the Control Panel plan's PR 49; the
 * owner's answer {@code cp-pin-far}: a pin far away is still shown, at its last world point sent about once a second). One entry per pin
 * that has a point, by the pin's place as the synced {@code hud_marks} holds it; sent by {@link com.voidreclaimer.marks.PinPlaces} only
 * when a point moved, the whole list each time, so the client's copy is replaced, never patched. At most {@link HudMarks#MOST_PINS}.
 */
public record PinPlacesPayload(List<Place> places) implements CustomPacketPayload {
    public static final Type<PinPlacesPayload> TYPE = new Type<>(VoidReclaimer.id("pin_places"));

    /** A pin's place (a ship's block at its plot's position) and where that is in the world now, or was when last seen. */
    public record Place(GlobalPos place, Vec3 world) {
        // Here, not in the payload: the payload's codec is made from this one, so a field of the payload read here would be met mid-init.
        private static final StreamCodec<ByteBuf, Vec3> VEC3 = StreamCodec.composite(
                ByteBufCodecs.DOUBLE, Vec3::x, ByteBufCodecs.DOUBLE, Vec3::y, ByteBufCodecs.DOUBLE, Vec3::z, Vec3::new);

        public static final StreamCodec<ByteBuf, Place> STREAM_CODEC = StreamCodec.composite(
                GlobalPos.STREAM_CODEC, Place::place,
                VEC3, Place::world,
                Place::new);
    }

    public static final StreamCodec<ByteBuf, PinPlacesPayload> STREAM_CODEC = StreamCodec.composite(
            Place.STREAM_CODEC.apply(ByteBufCodecs.list(HudMarks.MOST_PINS)), PinPlacesPayload::places,
            PinPlacesPayload::new);

    /** Client-side receiver, installed by the client entrypoint (the HUD's pin layer), so the dedicated server never loads a client class. */
    public static volatile Consumer<PinPlacesPayload> clientHandler = payload -> {};

    public PinPlacesPayload {
        places = List.copyOf(places);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(PinPlacesPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
