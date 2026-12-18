package com.voidreclaimer.shipcam;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModCodecs;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.Tag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.joml.Matrix4d;

/**
 * A player's pinned camera panels ({@code cam-card-wall}, ship cameras PR 10): each a Hull Camera's feed pinned on a block's face with a
 * Feed Card by a player with a HUD Link Mk II, in the frame of the vessel the block is on (or the world's), private to that player. Saved
 * with the player, kept on death and synced to that player alone (the {@code wall_pins} attachment), as a compound with one field,
 * {@code pins}; a save without it reads as none.
 *
 * <p>A pin that can't be read (a later version's, a hand edit with its up along its face) is kept as saved ({@link #unread}) and written
 * back after the rest (extensibility rule 9); it shows nothing, is never sent and does not count against the cap. A pin in a gone mod's
 * dimension reads (a dimension is a bare key) and stays. Pure, so a unit test reads it.
 */
public record WallPins(List<Pin> pins, List<Tag> unread) {
    public static final WallPins NONE = new WallPins(List.of(), List.of());
    /** The most pins sent to the client: the config cap's own most, so a list longer than the cap now (the cap lowered) still goes. */
    public static final int MOST_SENT = 64;
    /** A panel's width in blocks, the {@code display} API's own default feed width; its height is a picture's 9 to 16 of it. */
    public static final double WIDE = 1.6;
    /** How far a panel stands off its face, in blocks: clear of the block's own face at any distance. */
    public static final double OFF_FACE = 0.02;

    public WallPins {
        pins = List.copyOf(pins);
        unread = unread.stream().map(Tag::copy).toList();
    }

    public static final Codec<WallPins> CODEC = RecordCodecBuilder.create(saved -> saved.group(
            ModCodecs.keepingUnread(Pin.CODEC, "A pinned camera panel").lenientOptionalFieldOf("pins", ModCodecs.Kept.none())
                    .forGetter(p -> new ModCodecs.Kept<>(p.pins, p.unread))
    ).apply(saved, kept -> new WallPins(kept.read(), kept.unread())));

    /** To the owner's client: the pins that can be read, the first {@link #MOST_SENT}; never the unread ones. */
    public static final StreamCodec<ByteBuf, WallPins> STREAM_CODEC = Pin.STREAM_CODEC.apply(ByteBufCodecs.list(MOST_SENT))
            .map(pins -> new WallPins(pins, List.of()), p -> p.pins.subList(0, Math.min(MOST_SENT, p.pins.size())));

    /**
     * One pinned panel.
     *
     * @param place  the block it is pinned on: a dimension and a position, a vessel's block at its plot's position
     * @param face   the face it is pinned on, the way the picture looks out, in the frame of the block's vessel (or the world's)
     * @param up     the way the picture's top edge points, in the same frame; never along {@code face}
     * @param camera the camera's id, from 1
     * @param vessel the id of the vessel (Sable sub-level) the block was on when pinned, or empty in the world; once that vessel is gone
     *               the pin is dropped ({@link WallPinning})
     */
    public record Pin(GlobalPos place, Direction face, Direction up, int camera, Optional<UUID> vessel) {
        public static final Codec<Pin> CODEC = RecordCodecBuilder.<Pin>create(pin -> pin.group(
                GlobalPos.MAP_CODEC.forGetter(Pin::place),
                Direction.CODEC.fieldOf("face").forGetter(Pin::face),
                Direction.CODEC.fieldOf("up").forGetter(Pin::up),
                Codec.INT.fieldOf("camera").forGetter(Pin::camera),
                UUIDUtil.CODEC.lenientOptionalFieldOf("vessel").forGetter(Pin::vessel)).apply(pin, Pin::new))
                .validate(Pin::checked);

        public static final StreamCodec<ByteBuf, Pin> STREAM_CODEC = StreamCodec.composite(
                GlobalPos.STREAM_CODEC, Pin::place,
                Direction.STREAM_CODEC, Pin::face,
                Direction.STREAM_CODEC, Pin::up,
                ByteBufCodecs.VAR_INT, Pin::camera,
                UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs::optional), Pin::vessel,
                Pin::new);

        /** A pin read from a save is kept only as it could have been made: its up square to its face, and a camera from 1. */
        private static DataResult<Pin> checked(Pin pin) {
            if (pin.up.getAxis() == pin.face.getAxis()) {
                return DataResult.error(() -> "its up " + pin.up + " lies along its face " + pin.face);
            }
            return pin.camera > CameraRules.NO_ID ? DataResult.success(pin) : DataResult.error(() -> "it names no camera: " + pin.camera);
        }

        /** Whether it is the pin on {@code face} of the block at {@code place}. */
        public boolean on(GlobalPos place, Direction face) {
            return this.place.equals(place) && this.face == face;
        }

        /** This pin showing camera {@code other}. */
        public Pin showing(int other) {
            return new Pin(place, face, up, other, vessel);
        }

        /**
         * Fills {@code out} with the panel's space in its frame (the vessel's blocks, or the world): its middle {@link #OFF_FACE} out of
         * the face's middle, its x to a viewer's left, its y the picture's up and its z into the face, as the {@code world} display's feed
         * lies in its layer (the picture facing the layer's -z, so a viewer looking along +z sees it the right way round).
         */
        public Matrix4d toFrame(Matrix4d out) {
            BlockPos pos = place.pos();
            double reach = 0.5 + OFF_FACE;
            // The viewer's right is up across out; the layer's x is the other way.
            int rightX = up.getStepY() * face.getStepZ() - up.getStepZ() * face.getStepY();
            int rightY = up.getStepZ() * face.getStepX() - up.getStepX() * face.getStepZ();
            int rightZ = up.getStepX() * face.getStepY() - up.getStepY() * face.getStepX();
            return out.set(
                    -rightX, -rightY, -rightZ, 0,
                    up.getStepX(), up.getStepY(), up.getStepZ(), 0,
                    -face.getStepX(), -face.getStepY(), -face.getStepZ(), 0,
                    pos.getX() + 0.5 + face.getStepX() * reach, pos.getY() + 0.5 + face.getStepY() * reach,
                    pos.getZ() + 0.5 + face.getStepZ() * reach, 1);
        }
    }

    /** What {@link #with} did. */
    public enum Outcome {
        /** A new pin. */
        PINNED,
        /** The face had a pin of another camera: it shows the new one now. */
        CHANGED,
        /** The face had a pin of this camera already: nothing changed. */
        SAME,
        /** The player has {@code most} pins already: refused, nothing changed. */
        FULL
    }

    /** What {@link #with} gives back: the outcome and the pins after it (these pins themselves when nothing changed). */
    public record Pinned(Outcome outcome, WallPins after) {}

    /**
     * {@code pin} added, at most {@code most} pins in all: a face that has a pin already has it changed to {@code pin}'s camera (or kept
     * when it is the same camera), which the cap does not count; a new one past the cap is refused. Unread pins take no room.
     */
    public Pinned with(Pin pin, int most) {
        for (int i = 0; i < pins.size(); i++) {
            Pin had = pins.get(i);
            if (had.on(pin.place(), pin.face())) {
                if (had.camera() == pin.camera()) {
                    return new Pinned(Outcome.SAME, this);
                }
                List<Pin> next = new ArrayList<>(pins);
                next.set(i, had.showing(pin.camera()));
                return new Pinned(Outcome.CHANGED, new WallPins(next, unread));
            }
        }
        if (pins.size() >= most) {
            return new Pinned(Outcome.FULL, this);
        }
        List<Pin> next = new ArrayList<>(pins);
        next.add(pin);
        return new Pinned(Outcome.PINNED, new WallPins(next, unread));
    }

    /** The pin on {@code face} of the block at {@code place}, or null. */
    @Nullable
    public Pin at(GlobalPos place, Direction face) {
        for (Pin pin : pins) {
            if (pin.on(place, face)) {
                return pin;
            }
        }
        return null;
    }

    /** Without the pin on {@code face} of the block at {@code place}; these pins themselves when there is none. */
    public WallPins without(GlobalPos place, Direction face) {
        return keeping(pin -> !pin.on(place, face));
    }

    /** Only the pins {@code keep} keeps; these pins themselves when it keeps them all. The unread ones always stay. */
    public WallPins keeping(Predicate<Pin> keep) {
        List<Pin> next = pins.stream().filter(keep).toList();
        return next.size() == pins.size() ? this : new WallPins(next, unread);
    }
}
