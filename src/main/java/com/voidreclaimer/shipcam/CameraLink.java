package com.voidreclaimer.shipcam;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The Hull Camera a Feed Card is linked to (ship cameras PR 3, {@code cam-feed-card}): the camera's id, which stays with the camera when
 * its ship moves or is reassembled, and its name as it was when the card was linked, for the tooltip only (it is not updated when the
 * camera is renamed; the camera's own name is the true one).
 *
 * @param camera the camera's id ({@link CameraRules#NO_ID} is never stored by the card; a crafted one reads as unlinked, {@link #linked})
 * @param label  the camera's name at link time, if it had one
 */
public record CameraLink(int camera, Optional<String> label) {
    public static final Codec<CameraLink> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("camera").forGetter(CameraLink::camera),
            Codec.STRING.lenientOptionalFieldOf("label").forGetter(CameraLink::label)
    ).apply(instance, CameraLink::new));
    public static final StreamCodec<ByteBuf, CameraLink> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CameraLink::camera,
            ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8), CameraLink::label,
            CameraLink::new);

    /** The label as a block's name takes it ({@link com.voidreclaimer.control.BlockNames#clean}: at most 32 characters), whatever a crafted card says. */
    public CameraLink {
        label = label.map(com.voidreclaimer.control.BlockNames::clean).filter(name -> !name.isEmpty());
    }

    /** Whether it names a camera: a crafted or broken card with an id of {@link CameraRules#NO_ID} or below names none. */
    public boolean linked() {
        return camera > CameraRules.NO_ID;
    }
}
