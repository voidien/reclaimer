package com.voidreclaimer.network;

import com.voidreclaimer.VoidReclaimer;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: what a Vessel Sensor aboard saw for a wearer of the HUD Link Mk II ({@code station/SensorContacts}), once a second while
 * one pays for its scan: how far it reaches, and the vessels in that reach this client does not hear of itself. Whole each time; a client
 * that gets none for two seconds sees as far as the Mk II alone again.
 */
public record SensorContactsPayload(int reach, List<Far> far) implements CustomPacketPayload {
    /**
     * One vessel: Sable's id for it, its middle in the world, its velocity in blocks a second, its longest side (0: not known), whether it is
     * a loose rock, and whether it is put away, so that this is where it was last seen.
     */
    public record Far(UUID id, Vec3 at, Vec3 velocity, float across, boolean rock, boolean lastSeen) {
        private static final StreamCodec<ByteBuf, Vec3> VEC3 = StreamCodec.composite(ByteBufCodecs.DOUBLE, Vec3::x, ByteBufCodecs.DOUBLE, Vec3::y,
                ByteBufCodecs.DOUBLE, Vec3::z, Vec3::new);
        public static final StreamCodec<ByteBuf, Far> STREAM_CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Far::id, VEC3, Far::at, VEC3, Far::velocity,
                ByteBufCodecs.FLOAT, Far::across, ByteBufCodecs.BOOL, Far::rock, ByteBufCodecs.BOOL, Far::lastSeen, Far::new);
    }

    public static final Type<SensorContactsPayload> TYPE = new Type<>(VoidReclaimer.id("sensor_contacts"));
    public static final StreamCodec<ByteBuf, SensorContactsPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SensorContactsPayload::reach, Far.STREAM_CODEC.apply(ByteBufCodecs.list()), SensorContactsPayload::far,
            SensorContactsPayload::new);

    /** Client-side receiver, installed by the client entrypoint; keeps this class free of client references. */
    public static volatile Consumer<SensorContactsPayload> clientHandler = payload -> {};

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handle(SensorContactsPayload payload, IPayloadContext context) {
        clientHandler.accept(payload);
    }
}
