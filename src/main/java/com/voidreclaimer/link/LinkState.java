package com.voidreclaimer.link;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.tether.TetherData;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Where a player's mind is, saved in their player file. The player file is the one store of record while linked.
 *
 * <p>Bodies are held as the raw tag {@link BodySnapshot#save} wrote, not as a parsed snapshot. An attachment that fails to read
 * is dropped by NeoForge with a log line, and with it a main body; a tag always reads, and {@link BodySnapshot#load} then says
 * whether it is whole.
 *
 * @param link     the shell the player is in, if any
 * @param outboxes shells put back in the world that may not have reached the disk yet, at most one each, see {@link Outbox}
 * @param shells   every shell the player has owned, at most one entry each, see {@link KnownShell}
 * @param docks    the frames the main body is docked in, outermost first, see {@link Dock}; empty with nothing docked, and for a save
 *                 from before the field
 */
public record LinkState(Optional<Link> link, List<Outbox> outboxes, List<KnownShell> shells, List<Dock> docks) {
    public static final LinkState NONE = new LinkState(Optional.empty(), List.of(), List.of(), List.of());

    public LinkState {
        docks = List.copyOf(docks);
    }

    /** Where a body was left. */
    public record Place(ResourceKey<Level> dimension, Vec3 position, float yaw, float pitch) {
        static final Codec<Place> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                // Level's own codec, not one of LinkState's statics: Place may be loaded first (LinkStateInitTest).
                Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(Place::dimension),
                Vec3.CODEC.fieldOf("position").forGetter(Place::position),
                Codec.FLOAT.optionalFieldOf("yaw", 0f).forGetter(Place::yaw),
                Codec.FLOAT.optionalFieldOf("pitch", 0f).forGetter(Place::pitch)
        ).apply(instance, Place::new));
    }

    /**
     * Where on a ship a body was left through its own Uplink (i046): the ship's id and the spot in the ship's frame. The link's {@code from}
     * is carried along with the ship from it ({@link BodyUplink}), as a seat aboard a ship carries it, so a parked ship that moves later
     * takes the body with it instead of leaving it floating where the ship was. {@code facing} is the way the body looked, as a unit vector in
     * the ship's frame ({@link AboardFacing}), so a ship that turns later turns the body with it; empty for a save from before the field
     * (2026-11-28), whose body keeps the facing it had in the world, and for one that can't be read, which costs only the facing.
     */
    public record Aboard(UUID ship, Vec3 local, Optional<Vec3> facing) {
        static final Codec<Aboard> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("ship").forGetter(Aboard::ship),
                Vec3.CODEC.fieldOf("local").forGetter(Aboard::local),
                Vec3.CODEC.lenientOptionalFieldOf("facing").forGetter(Aboard::facing)
        ).apply(instance, Aboard::new));

        public Aboard(UUID ship, Vec3 local) {
            this(ship, local, Optional.empty());
        }
    }

    /**
     * A player in a shell.
     *
     * @param shell the shell's entity id, which it keeps when it is put back
     * @param epoch this link's number on the shell: a copy of the shell with an older one is stale
     * @param home  the main body, as a tag
     * @param from  where the main body was left
     * @param seat  the id of the Uplink Seat this link started from, if it started from one
     * @param since the game time the link began, which a seat's charge is worked out from
     * @param shielded whether that seat has an Ion Shield Upgrade, as it last said
     * @param seatEnd  the game time the seat was lost, or 0 while it stands: the seat's charge ends there. A seat a ship only moved says
     *                 it stands again (see {@link Links#seatFound}), which puts this back to 0
     * @param drone    when the body flown is one of the player's helper drones (drone takeover), the drone's whole saved tag as it was
     *                 taken, which every way out makes it again from; empty for a shell, and for a save from before the field
     * @param aboard   the ship the main body was left on through its own Uplink, and where on it, which carries {@code from} along; empty
     *                 off a ship, for a seat's link (the seat carries it), and for a save from before the field; a value that can't be read
     *                 is read as empty too, so a bad one costs only the ride and never the link, which holds the main body
     * @param reach    how far the link carries from {@code from}, in blocks, when it was made through a short-range Uplink the body wears
     *                 ({@link BodyUplink#shortRange}): nothing adds to it. Kept from the moment the link was made. Empty for a seat, an Uplink
     *                 Module and a save from before the field, whose range is a seat's; a value that can't be read is read as empty too
     */
    public record Link(UUID shell, long epoch, CompoundTag home, Place from, Optional<UUID> seat, long since, boolean shielded, long seatEnd,
                       Optional<CompoundTag> drone, Optional<Aboard> aboard, Optional<Double> reach) {
        static final Codec<Link> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("shell").forGetter(Link::shell),
                Codec.LONG.fieldOf("epoch").forGetter(Link::epoch),
                CompoundTag.CODEC.fieldOf("home").forGetter(Link::home),
                Place.CODEC.fieldOf("from").forGetter(Link::from),
                UUIDUtil.CODEC.optionalFieldOf("seat").forGetter(Link::seat),
                Codec.LONG.optionalFieldOf("since", 0L).forGetter(Link::since),
                Codec.BOOL.optionalFieldOf("shielded", false).forGetter(Link::shielded),
                Codec.LONG.optionalFieldOf("seat_end", 0L).forGetter(Link::seatEnd),
                CompoundTag.CODEC.optionalFieldOf("drone").forGetter(Link::drone),
                Aboard.CODEC.lenientOptionalFieldOf("aboard").forGetter(Link::aboard),
                Codec.doubleRange(0.0, com.voidreclaimer.api.body.UplinkStats.MOST).lenientOptionalFieldOf("reach").forGetter(Link::reach)
        ).apply(instance, Link::new));

        public Link(UUID shell, long epoch, CompoundTag home, Place from) {
            this(shell, epoch, home, from, Optional.empty(), 0L);
        }

        /** This link with the main body's tag {@code value}, the rest as it is. */
        public Link withHome(CompoundTag value) {
            return new Link(shell, epoch, value, from, seat, since, shielded, seatEnd, drone, aboard, reach);
        }

        public Link(UUID shell, long epoch, CompoundTag home, Place from, Optional<UUID> seat) {
            this(shell, epoch, home, from, seat, 0L);
        }

        public Link(UUID shell, long epoch, CompoundTag home, Place from, Optional<UUID> seat, long since) {
            this(shell, epoch, home, from, seat, since, false);
        }

        public Link(UUID shell, long epoch, CompoundTag home, Place from, Optional<UUID> seat, long since, boolean shielded) {
            this(shell, epoch, home, from, seat, since, shielded, 0L);
        }

        public Link(UUID shell, long epoch, CompoundTag home, Place from, Optional<UUID> seat, long since, boolean shielded, long seatEnd) {
            this(shell, epoch, home, from, seat, since, shielded, seatEnd, Optional.empty());
        }

        public Link(UUID shell, long epoch, CompoundTag home, Place from, Optional<UUID> seat, long since, boolean shielded, long seatEnd,
                    Optional<CompoundTag> drone) {
            this(shell, epoch, home, from, seat, since, shielded, seatEnd, drone, Optional.empty());
        }

        public Link(UUID shell, long epoch, CompoundTag home, Place from, Optional<UUID> seat, long since, boolean shielded, long seatEnd,
                    Optional<CompoundTag> drone, Optional<Aboard> aboard) {
            this(shell, epoch, home, from, seat, since, shielded, seatEnd, drone, aboard, Optional.empty());
        }

        /** This link, made through an Uplink that carries only {@code value} blocks, or through one with a seat's range (empty). */
        public Link withReach(Optional<Double> value) {
            return new Link(shell, epoch, home, from, seat, since, shielded, seatEnd, drone, aboard, value);
        }

        /** The same link, with the main body carried to {@code position} in the level it was left in. */
        Link carriedTo(Vec3 position) {
            return carriedTo(from.dimension(), position);
        }

        /**
         * The same link, with the main body carried to {@code position} in {@code dimension}: a ship through the Atmospheric Portal takes
         * a seat aboard it, and the body with it, to another level.
         */
        Link carriedTo(ResourceKey<Level> dimension, Vec3 position) {
            return carriedTo(dimension, position, from.yaw(), from.pitch());
        }

        /** The same link, with the main body carried to {@code position} and turned to {@code yaw} and {@code pitch}: a ship it rides turned. */
        Link carriedTo(ResourceKey<Level> dimension, Vec3 position, float yaw, float pitch) {
            return new Link(shell, epoch, home, new Place(dimension, position, yaw, pitch), seat, since, shielded, seatEnd, drone, aboard, reach);
        }

        /** The same link, with the main body left on {@code value}'s ship, or on none. */
        Link withAboard(Optional<Aboard> value) {
            return new Link(shell, epoch, home, from, seat, since, shielded, seatEnd, drone, value, reach);
        }

        Link withShielded(boolean value) {
            return new Link(shell, epoch, home, from, seat, since, value, seatEnd, drone, aboard, reach);
        }

        Link withSeatEnd(long value) {
            return new Link(shell, epoch, home, from, seat, since, shielded, value, drone, aboard, reach);
        }

        /**
         * The same link to another body, at its own link number: a hop. The main body's seat and the seat's charge go on as they were. The
         * drone's tag belongs to the body left, so it does not come along: {@code newDrone} is the tag of the drone taken, if a drone is.
         * {@code newHome} is the main body, with anything a drone body left held added to it.
         */
        Link withShell(UUID value, long newEpoch, CompoundTag newHome, Optional<CompoundTag> newDrone) {
            return new Link(value, newEpoch, newHome, from, seat, since, shielded, seatEnd, newDrone, aboard, reach);
        }

        /** Whether the body flown is a helper drone's, not a shell's. */
        public boolean flyingADrone() {
            return drone.isPresent();
        }
    }

    /**
     * A shell put back in the world. Saving players does not save entities: a shell reaches the disk with its chunk, so a crash
     * right after waking would lose it, and the player file no longer holds it. This copy stays until the shell is known to be
     * on disk, and rebuilds it if it is not.
     *
     * @param shell the shell's entity id
     * @param epoch the shell's epoch
     * @param body  the shell's body, as a tag
     * @param at    where the shell was put
     * @param saved whether the shell has been through a save of its level already, see {@link Outboxes}
     * @param made  whether this is a wreck as it stands, its parts already among its items, so that bringing it back makes nothing of them again
     * @param drone when the body put back is a helper drone, the drone's whole saved tag as it was made again, which a crash rebuilds it
     *              from ({@link Outboxes}); {@code body} is then the body it was flown as. Empty for a shell, and for a save from before
     */
    public record Outbox(UUID shell, long epoch, CompoundTag body, Place at, boolean saved, boolean made, Optional<CompoundTag> drone) {
        public Outbox(UUID shell, long epoch, CompoundTag body, Place at, boolean saved) {
            this(shell, epoch, body, at, saved, false);
        }

        public Outbox(UUID shell, long epoch, CompoundTag body, Place at, boolean saved, boolean made) {
            this(shell, epoch, body, at, saved, made, Optional.empty());
        }

        /** This outbox with the shell's body tag {@code value}, the rest as it is. */
        public Outbox withBody(CompoundTag value) {
            return new Outbox(shell, epoch, value, at, saved, made, drone);
        }

        static final Codec<Outbox> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("shell").forGetter(Outbox::shell),
                Codec.LONG.fieldOf("epoch").forGetter(Outbox::epoch),
                CompoundTag.CODEC.fieldOf("body").forGetter(Outbox::body),
                Place.CODEC.fieldOf("at").forGetter(Outbox::at),
                Codec.BOOL.optionalFieldOf("saved", false).forGetter(Outbox::saved),
                Codec.BOOL.optionalFieldOf("made", false).forGetter(Outbox::made),
                CompoundTag.CODEC.optionalFieldOf("drone").forGetter(Outbox::drone)
        ).apply(instance, Outbox::new));

        /** The same outbox, its body now at {@code position}, not yet seen there in a save: a put-back drone that went on with its job. */
        Outbox movedTo(Vec3 position) {
            return new Outbox(shell, epoch, body, new Place(at.dimension(), position, at.yaw(), at.pitch()), saved, made, drone);
        }

        /** Through one save, and {@code position} is where the shell was then. */
        Outbox seenInASave(Vec3 position) {
            return new Outbox(shell, epoch, body, new Place(at.dimension(), position, at.yaw(), at.pitch()), true, made, drone);
        }
    }

    /**
     * A shell as its owner last knew it. An entry outlives the shell's outbox, and the shell: a crash can leave a copy of a shell on
     * disk in a chunk nobody visits for months, and this is what tells that copy from the shell. An outbox only ends once the newest
     * copy is on disk or the shell is destroyed, so with no outbox left, anything older than this entry, or any copy of a shell that
     * is gone, is left over.
     *
     * @param shell   the shell's entity id
     * @param epoch   the newest link number it has had
     * @param at      where it was last seen, updated when its level saves
     * @param wrecked whether it is a wreck
     * @param gone    whether it has been destroyed for good
     * @param relays  whether it wears a Range Module with the power for it, as it was left or as it last changed while loaded, so while
     *                dormant it passes the signal on where {@code at} says ({@link RangeModule#nodes}); false for a save from before the field
     * @param drone   whether this is one of the owner's helper drones ({@link DroneRows}), not a shell: its link number is the drone's own
     *                ({@code HelperDrone.linkEpoch}), it is never a wreck, it is on the seat's picker and the hop's (drone takeover 2c)
     *                but not on the death screen's list, the maps or the wreck marks; false for a save from before the field
     * @param climbed whether it is gone because its owner climbed into it ({@link Climbs}): the body left took its place and its number on
     *                the list ({@link #withClimb}), so this row counts for no number; false for a save from before the field
     */
    public record KnownShell(UUID shell, long epoch, Place at, boolean wrecked, boolean gone, Optional<Place> oldCopy, boolean missing, boolean relays,
                             boolean drone, boolean climbed) {
        public KnownShell(UUID shell, long epoch, Place at, boolean wrecked, boolean gone, Optional<Place> oldCopy, boolean missing, boolean relays,
                          boolean drone) {
            this(shell, epoch, at, wrecked, gone, oldCopy, missing, relays, drone, false);
        }

        public KnownShell(UUID shell, long epoch, Place at, boolean wrecked, boolean gone) {
            this(shell, epoch, at, wrecked, gone, Optional.empty(), false, false, false);
        }

        public KnownShell(UUID shell, long epoch, Place at, boolean wrecked, boolean gone, Optional<Place> oldCopy, boolean missing) {
            this(shell, epoch, at, wrecked, gone, oldCopy, missing, false, false);
        }

        public KnownShell(UUID shell, long epoch, Place at, boolean wrecked, boolean gone, Optional<Place> oldCopy, boolean missing, boolean relays) {
            this(shell, epoch, at, wrecked, gone, oldCopy, missing, relays, false);
        }

        /** One of the owner's helper drones standing at {@code at}, last taken over at link number {@code epoch} (0 if never). */
        public static KnownShell drone(UUID drone, long epoch, Place at) {
            return new KnownShell(drone, epoch, at, false, false, Optional.empty(), false, false, true);
        }

        static final Codec<KnownShell> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("shell").forGetter(KnownShell::shell),
                Codec.LONG.fieldOf("epoch").forGetter(KnownShell::epoch),
                Place.CODEC.fieldOf("at").forGetter(KnownShell::at),
                Codec.BOOL.optionalFieldOf("wrecked", false).forGetter(KnownShell::wrecked),
                Codec.BOOL.optionalFieldOf("gone", false).forGetter(KnownShell::gone),
                // Lenient: this is a hint, and a bad one must not cost the entry.
                Place.CODEC.lenientOptionalFieldOf("old_copy").forGetter(KnownShell::oldCopy),
                Codec.BOOL.optionalFieldOf("missing", false).forGetter(KnownShell::missing),
                Codec.BOOL.optionalFieldOf("relays", false).forGetter(KnownShell::relays),
                Codec.BOOL.optionalFieldOf("drone", false).forGetter(KnownShell::drone),
                Codec.BOOL.optionalFieldOf("climbed", false).forGetter(KnownShell::climbed)
        ).apply(instance, KnownShell::new));

        /** Last seen at {@code place}: it was moved with its owner away ({@link BodiesAway}). So it is not missing, nor is an old copy the one to find. */
        KnownShell seenAt(Place place) {
            return new KnownShell(shell, epoch, place, wrecked, gone, Optional.empty(), false, relays, drone);
        }

        /** With an older copy seen standing at {@code place}, or none. */
        KnownShell withOldCopy(Optional<Place> place) {
            return new KnownShell(shell, epoch, at, wrecked, gone, place, missing, relays, drone, climbed);
        }

        /** With a link's look for the shell, where the list said, having found {@code value}: nothing there. */
        KnownShell withMissing(boolean value) {
            return new KnownShell(shell, epoch, at, wrecked, gone, oldCopy, value, relays, drone, climbed);
        }

        /** With whether it passes the signal on while dormant: {@code value} for a shell, never for a wreck or a shell that is gone. */
        KnownShell withRelays(boolean value) {
            return new KnownShell(shell, epoch, at, wrecked, gone, oldCopy, missing, value && !wrecked && !gone && !drone, drone, climbed);
        }

        /** Whether the picker offers the old copy: only once a link has looked for the shell and it was not there. */
        public boolean recoverable() {
            return !wrecked && !gone && missing && oldCopy.isPresent();
        }

        KnownShell destroyed() {
            return new KnownShell(shell, epoch, at, wrecked, true, Optional.empty(), false, false, drone, climbed);
        }
    }

    /**
     * A frame the main body is docked in as its core (the modular body, {@link Docks}). The frame left the world, and its body is the
     * outer part of the one the player wears; its row on the list says gone meanwhile, so a copy a crash leaves on disk gives way, and an
     * undock puts it back under the same id, row and picker number. What is the frame's own and not in that body waits here.
     *
     * @param frame       the frame's entity id, which it keeps
     * @param epoch       the frame's link number when it docked, so the undock's is newer than any copy of it on disk even when its row
     *                    could not be read
     * @param health      the docked body's own health, which it takes back on an undock: the two fly on the frame's
     * @param frameEnergy the frame's own charge, which it takes back on an undock: the two run on the docked core's
     * @param frameTether  the frame's own tether, which it takes back on an undock: the two keep the docked body's (L76)
     * @param frameEffects the frame's own effects, each as {@code MobEffectInstance.save} wrote it and held as a parked shell holds them,
     *                     which it takes back on an undock: the two keep the docked body's (L76)
     */
    public record Dock(UUID frame, long epoch, float health, float frameEnergy, TetherData frameTether, List<CompoundTag> frameEffects) {
        public Dock {
            frameEffects = frameEffects.stream().map(CompoundTag::copy).toList();
        }

        /** A dock from before the frame's tether and effects were kept, or one that keeps none. */
        public Dock(UUID frame, long epoch, float health, float frameEnergy) {
            this(frame, epoch, health, frameEnergy, TetherData.NONE, List.of());
        }

        @Override
        public List<CompoundTag> frameEffects() {
            return frameEffects.stream().map(CompoundTag::copy).toList();
        }

        /** This dock with the frame's own tether {@code value}, the rest as it is. */
        public Dock withFrameTether(TetherData value) {
            return new Dock(frame, epoch, health, frameEnergy, value, frameEffects);
        }

        static final Codec<Dock> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("frame").forGetter(Dock::frame),
                Codec.LONG.optionalFieldOf("epoch", 0L).forGetter(Dock::epoch),
                Codec.FLOAT.optionalFieldOf("health", 0f).forGetter(Dock::health),
                Codec.FLOAT.optionalFieldOf("frame_energy", 0f).forGetter(Dock::frameEnergy),
                // Lenient: a tether that can't be read costs the tether, never the dock's health and charge.
                TetherData.CODEC.lenientOptionalFieldOf("frame_tether", TetherData.NONE).forGetter(Dock::frameTether),
                // Kept as saved, one by one, as a shell keeps them: an effect of a mod that has gone stays in the list.
                CompoundTag.CODEC.listOf().lenientOptionalFieldOf("frame_effects", List.of()).forGetter(Dock::frameEffects)
        ).apply(instance, Dock::new));
    }

    public static final Codec<LinkState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Link.CODEC.optionalFieldOf("link").forGetter(LinkState::link),
            com.voidreclaimer.registry.ModCodecs.eachOnItsOwn(Outbox.CODEC, "a link outbox").lenientOptionalFieldOf("outboxes", List.of()).forGetter(LinkState::outboxes),
            com.voidreclaimer.registry.ModCodecs.eachOnItsOwn(KnownShell.CODEC, "a known shell").lenientOptionalFieldOf("shells", List.of()).forGetter(LinkState::shells),
            // Lenient: an entry that can't be read costs the health and charge it kept, never the body, which an undock still parts.
            com.voidreclaimer.registry.ModCodecs.eachOnItsOwn(Dock.CODEC, "a dock").lenientOptionalFieldOf("docks", List.of()).forGetter(LinkState::docks)
    ).apply(instance, LinkState::new));

    public boolean linked() {
        return link.isPresent();
    }

    public LinkState withLink(Link value) {
        return new LinkState(Optional.of(value), outboxes, shells, docks);
    }

    public LinkState withoutLink() {
        return new LinkState(Optional.empty(), outboxes, shells, docks);
    }

    /** The copy of {@code shell} waiting for the disk, if any. */
    public Optional<Outbox> outbox(UUID shell) {
        return outboxes.stream().filter(outbox -> outbox.shell().equals(shell)).findFirst();
    }

    /** Replaces any older copy of the same shell. */
    public LinkState withOutbox(Outbox value) {
        List<Outbox> all = new ArrayList<>(withoutOutbox(value.shell()).outboxes);
        all.add(value);
        return new LinkState(link, List.copyOf(all), shells, docks);
    }

    public LinkState withoutOutbox(UUID shell) {
        return new LinkState(link, outboxes.stream().filter(outbox -> !outbox.shell().equals(shell)).toList(), shells, docks);
    }

    /** What is known of {@code shell}, if anything. */
    public Optional<KnownShell> known(UUID shell) {
        return shells.stream().filter(known -> known.shell().equals(shell)).findFirst();
    }

    /** Replaces what was known of the same shell. Keeps its place in the list, so the list reads in the order the shells were first met. */
    public LinkState withKnown(KnownShell value) {
        List<KnownShell> all = new ArrayList<>(shells);
        int found = all.stream().map(KnownShell::shell).toList().indexOf(value.shell());
        if (found < 0) {
            all.add(value);
        } else {
            all.set(found, value);
        }
        return new LinkState(link, outboxes, List.copyOf(all), docks);
    }

    /**
     * With {@code entered} gone, as its owner climbed into it, and {@code left}, the body climbed out of, in its place on the list, with
     * its number: swapping between the same bodies uses no new ones. The entered one's row stays, right after it: a copy of it a crash left in a
     * chunk is told by that row.
     */
    public LinkState withClimb(KnownShell entered, KnownShell left) {
        KnownShell gone = entered.destroyed();
        gone = new KnownShell(gone.shell(), gone.epoch(), gone.at(), gone.wrecked(), true, Optional.empty(), false, false, gone.drone(), true);
        List<KnownShell> all = new ArrayList<>(shells);
        int found = all.stream().map(KnownShell::shell).toList().indexOf(gone.shell());
        if (found < 0) {
            found = all.size();
            all.add(gone);
        } else {
            all.set(found, gone);
        }
        all.add(found, left);
        return new LinkState(link, outboxes, List.copyOf(all), docks);
    }

    /** The body its owner left as they climbed into {@code entered}: the row before that one's. Empty when it is not one they climbed into. */
    public Optional<UUID> leftFor(UUID entered) {
        for (int i = 1; i < shells.size(); i++) {
            if (shells.get(i).climbed() && shells.get(i).shell().equals(entered)) {
                return Optional.of(shells.get(i - 1).shell());
            }
        }
        return Optional.empty();
    }

    /** Each row's number on the pickers, in the list's order: they count from 1, one that is gone too, so no other body takes its number. */
    public List<Integer> numbers() {
        List<Integer> numbers = new ArrayList<>();
        int number = 0;
        for (KnownShell known : shells) {
            number += known.climbed() ? 0 : 1;
            numbers.add(number);
        }
        return numbers;
    }

    /** Without anything known of {@code shell}. Only a drone's row is ever taken off: a shell's stays for good, gone or not. */
    public LinkState withoutKnown(UUID shell) {
        return new LinkState(link, outboxes, shells.stream().filter(known -> !known.shell().equals(shell)).toList(), docks);
    }

    /** With {@code value} as the innermost frame the main body is docked in. */
    public LinkState withDock(Dock value) {
        List<Dock> all = new ArrayList<>(docks);
        all.add(value);
        return new LinkState(link, outboxes, shells, all);
    }

    /** With {@code value} as the outboxes, in that order, the rest as it is. */
    public LinkState withOutboxes(List<Outbox> value) {
        return new LinkState(link, List.copyOf(value), shells, docks);
    }

    /** With {@code value} as the docks, outermost first, the rest as it is. */
    public LinkState withDocks(List<Dock> value) {
        return new LinkState(link, outboxes, shells, List.copyOf(value));
    }

    /** Without the innermost dock, which an undock ends. */
    public LinkState withoutInnermostDock() {
        return docks.isEmpty() ? this : new LinkState(link, outboxes, shells, docks.subList(0, docks.size() - 1));
    }

    /** With nothing docked: the main body is a new one. */
    public LinkState withoutDocks() {
        return docks.isEmpty() ? this : new LinkState(link, outboxes, shells, List.of());
    }
}
