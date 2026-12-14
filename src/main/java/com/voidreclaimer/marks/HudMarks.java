package com.voidreclaimer.marks;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModCodecs;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.Tag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * A player's "show on HUD" pins (the Control Panel, `docs/design/ui.md`): the blocks they asked to see marked on the HUD, at most
 * {@link #MOST_PINS} that can be read (the owner's answer {@code n1203g-cp2-pin-17}: a 17th is refused, saying at most 16 show). Saved
 * with the player, kept on death and synced to them alone (the {@code hud_marks} attachment). Saved as a compound with named fields,
 * {@code pins} and {@code waypoints} (the player's own marks, Info/GPS's and the Jump Drive's: {@link Waypoints}, 2026-12-14); a save
 * with neither field reads as none.
 *
 * <p>A pin that can't be read, such as one a later version wrote in a form this one does not know, is kept as saved ({@link #unread}) and
 * written back after the rest (extensibility rule 9). It shows nothing, is never sent to the client and does not count against the cap,
 * so a player whose old pins can't be read can still pin 16. A pin in a gone mod's dimension reads (a dimension is a bare key), and
 * stays.
 */
public record HudMarks(List<Pin> pins, List<Tag> unread, Waypoints waypoints) {
    /** The most pins that show; one more is refused (the owner's answer {@code n1203g-cp2-pin-17}). */
    public static final int MOST_PINS = 16;
    public static final HudMarks NONE = new HudMarks(List.of(), List.of(), Waypoints.NONE);

    public static final Codec<HudMarks> CODEC = RecordCodecBuilder.create(marks -> marks.group(
            ModCodecs.keepingUnread(Pin.CODEC, "A HUD pin").lenientOptionalFieldOf("pins", ModCodecs.Kept.none())
                    .forGetter(m -> new ModCodecs.Kept<>(m.pins, m.unread)),
            ModCodecs.keepingUnread(Waypoint.CODEC, "A waypoint").lenientOptionalFieldOf("waypoints", ModCodecs.Kept.none())
                    .forGetter(m -> m.waypoints.kept())
    ).apply(marks, (kept, waypoints) -> new HudMarks(kept.read(), kept.unread(), Waypoints.of(waypoints))));

    /**
     * To the owner's client: the pins that can be read, the first {@link #MOST_PINS} of them (those that show); never the unread ones. A
     * list grown past the cap by pins that came back with their mod sends its first 16, so the packet stays bounded both ways.
     */
    public static final StreamCodec<ByteBuf, HudMarks> STREAM_CODEC = StreamCodec.composite(
            Pin.STREAM_CODEC.apply(ByteBufCodecs.list(MOST_PINS)), marks -> marks.pins.subList(0, Math.min(MOST_PINS, marks.pins.size())),
            Waypoints.STREAM_CODEC, HudMarks::waypoints,
            (pins, waypoints) -> new HudMarks(pins, List.of(), waypoints));

    /**
     * One pinned block.
     *
     * @param place     where the block was last known: a dimension and a position, a ship's block at its plot's position
     * @param id        the block's stable id ({@code control/BlockIdentity}), by which it is found again after a ship is assembled or
     *                  taken apart ({@code control/BlockFinder}); empty for a block that holds none, which stays place-based
     * @param lastWorld where the block last was in the world, for a pin aboard a ship the client cannot see (the owner's answer
     *                  {@code n1203g-cp2-pin-far}); empty until the server has seen it
     * @param kind      the block's id when last seen, for the mark's name; a gone mod's is kept as it is
     */
    public record Pin(GlobalPos place, Optional<UUID> id, Optional<Vec3> lastWorld, Optional<ResourceLocation> kind) {
        public static final Codec<Pin> CODEC = RecordCodecBuilder.create(pin -> pin.group(
                GlobalPos.MAP_CODEC.forGetter(Pin::place),
                UUIDUtil.CODEC.lenientOptionalFieldOf("id").forGetter(Pin::id),
                Vec3.CODEC.lenientOptionalFieldOf("last_world").forGetter(Pin::lastWorld),
                ModCodecs.ID.lenientOptionalFieldOf("kind").forGetter(Pin::kind)).apply(pin, Pin::new));

        private static final StreamCodec<ByteBuf, Vec3> VEC3 = StreamCodec.composite(
                ByteBufCodecs.DOUBLE, Vec3::x, ByteBufCodecs.DOUBLE, Vec3::y, ByteBufCodecs.DOUBLE, Vec3::z, Vec3::new);

        public static final StreamCodec<ByteBuf, Pin> STREAM_CODEC = StreamCodec.composite(
                GlobalPos.STREAM_CODEC, Pin::place,
                UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs::optional), Pin::id,
                VEC3.apply(ByteBufCodecs::optional), Pin::lastWorld,
                ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs::optional), Pin::kind,
                Pin::new);

        /** A pin of the block at {@code place} with nothing else known yet. */
        public static Pin at(GlobalPos place) {
            return new Pin(place, Optional.empty(), Optional.empty(), Optional.empty());
        }

        /** This pin with {@code world} as its last world point. */
        public Pin withLastWorld(Vec3 world) {
            return new Pin(place, id, Optional.of(world), kind);
        }

        /**
         * What is saved of {@code now}, this pin as just resolved: this pin itself when only its last world point moved, and by less than
         * {@code within} blocks, else {@code now}. A drifting ship's pin is then not saved and re-sent whole every second (its point goes
         * to the client in {@code PinPlaces}' small payload instead), while the saved point stays near enough for {@code BlockFinder}.
         */
        public Pin settled(Pin now, double within) {
            boolean onlyNear = place.equals(now.place) && id.equals(now.id) && kind.equals(now.kind)
                    && lastWorld.isPresent() && now.lastWorld.isPresent() && lastWorld.get().distanceToSqr(now.lastWorld.get()) < within * within;
            return onlyNear ? this : now;
        }

        /** Whether this pin and {@code other} name one block: the same id when both have one, else the same place. */
        public boolean sameBlock(Pin other) {
            if (id.isPresent() && other.id.isPresent()) {
                return id.equals(other.id);
            }
            return place.equals(other.place);
        }
    }

    public HudMarks {
        pins = List.copyOf(pins);
        unread = unread.stream().map(Tag::copy).toList();
    }

    /** These marks with {@code next} as the pins; the unread pins and the waypoints stay. */
    public HudMarks withPins(List<Pin> next) {
        return new HudMarks(next, unread, waypoints);
    }

    /** These marks with {@code next} as the waypoints; the pins stay. */
    public HudMarks withWaypoints(Waypoints next) {
        return new HudMarks(pins, unread, next);
    }

    /** Whether {@link #with} would refuse a new block: {@link #MOST_PINS} show already. */
    public boolean full() {
        return pins.size() >= MOST_PINS;
    }

    /**
     * Whether a pin names the same block as {@code pin} ({@link Pin#sameBlock}, the rule {@link #with} uses): a block that moved with its
     * ship and is found by its id still reads as pinned.
     */
    public boolean has(Pin pin) {
        return pins.stream().anyMatch(pin::sameBlock);
    }

    /**
     * With {@code pin}: one naming the same block ({@link Pin#sameBlock}) is replaced in its spot, so a pin that moved with its ship or
     * learnt its id keeps its order; a new block goes last. Empty when it is a new block and {@link #full()}: refused, never the oldest
     * dropped.
     */
    public Optional<HudMarks> with(Pin pin) {
        List<Pin> next = new ArrayList<>(pins);
        for (int i = 0; i < next.size(); i++) {
            if (next.get(i).sameBlock(pin)) {
                if (next.get(i).equals(pin)) {
                    return Optional.of(this);
                }
                next.set(i, pin);
                return Optional.of(withPins(next));
            }
        }
        if (full()) {
            return Optional.empty();
        }
        next.add(pin);
        return Optional.of(withPins(next));
    }

    /**
     * Without the pins naming the same block as {@code pin} ({@link Pin#sameBlock}): by its id when both have one, so a copy sharing its
     * place stays, else by place. The same marks when there is none. The unread pins stay.
     */
    public HudMarks without(Pin pin) {
        if (!has(pin)) {
            return this;
        }
        return withPins(pins.stream().filter(kept -> !kept.sameBlock(pin)).toList());
    }
}
