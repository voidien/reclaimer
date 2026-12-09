package com.voidreclaimer.space;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Gravity at a point, its total and each source (IDEA-004, row {@code n1207a-gravity-readout}): the fields (a Gravity Generator's, an
 * addon's, a big asteroid's own), a spinning ship's throw, a black hole's pull and a body's Mag Boots, for the gravity overlay and the CC
 * readouts. Read only: nothing in the game moves by it; each source is the one the game itself applies ({@link GravityFields#pull},
 * {@code BlackHoleGravity.perTick}, {@code Holds.BOOTS_PULL}). Every pull is in blocks per tick squared, as {@link GravityField#NORMAL}.
 */
public final class GravityAt {
    /** A Gravity Generator's field, or an addon's ({@code api.gravity.GravitySource}). */
    public static final String FIELD = "field";
    /** A big asteroid's own field ({@link NaturalFields}). */
    public static final String ASTEROID = "asteroid";
    /** A spinning ship's throw outward ({@link SpinFields}). */
    public static final String SPIN = "spin";
    /** A black hole's pull ({@code blackhole.BlackHoleGravity}). */
    public static final String BLACK_HOLE = "black_hole";
    /** A body's Mag Boots, toward the block they hold to. */
    public static final String BOOTS = "boots";

    private GravityAt() {}

    /**
     * One source's pull at the point: {@code kind} one of this class's constants, {@code from} what makes it (a ship's id, a
     * generator's block, empty for the world's own), {@code pull} its pull there.
     */
    public record Source(String kind, String from, Vec3 pull) {
        /** Its pull as a share of normal gravity. */
        public double share() {
            return pull.length() / GravityField.NORMAL;
        }
    }

    /** The total pull at a point and each source that adds to it, in the order {@link #sum} took them. */
    public record Reading(Vec3 total, List<Source> sources) {
        public static final Reading NONE = new Reading(Vec3.ZERO, List.of());

        /** The total as a share of normal gravity. */
        public double share() {
            return total.length() / GravityField.NORMAL;
        }
    }

    /**
     * The sources' total, as the game adds them: the fields ({@link #FIELD}, {@link #ASTEROID}) one after another and the spins one
     * after another, each capped at normal gravity, then both together capped again ({@link GravityFields#pull}); a black hole's pull and
     * the boots are on top of that, uncapped, as the game gives them apart. A source of another kind is added as it is. Pure.
     */
    public static Reading sum(List<Source> sources) {
        Vec3 fields = Vec3.ZERO;
        Vec3 spins = Vec3.ZERO;
        Vec3 rest = Vec3.ZERO;
        for (Source source : sources) {
            switch (source.kind()) {
                case FIELD, ASTEROID -> fields = GravityField.add(fields, source.pull());
                case SPIN -> spins = GravityField.add(spins, source.pull());
                default -> rest = rest.add(source.pull());
            }
        }
        return new Reading(GravityField.add(fields, spins).add(rest), List.copyOf(sources));
    }

    /**
     * Gravity at {@code at} in {@code level}, read on either side (a client by what the server sent it): every field whose sphere holds
     * the point, every spinning ship around it, the nearest black hole, and {@code body}'s Mag Boots while they hold it (null for a point
     * with no body). Sources that pull nothing there are left out. Nothing anywhere but deep space.
     */
    public static Reading at(Level level, Vec3 at, @Nullable Entity body) {
        if (!ModDimensions.isDeepSpace(level)) {
            return Reading.NONE;
        }
        List<Source> sources = new ArrayList<>();
        List<GravityFields.Field> made = GravityFields.fields(level);
        for (GravityFields.Field field : GravityFields.at(level, at)) {
            Vec3 pull = field.pull(at);
            if (pull.lengthSqr() > 0.0) {
                String from = field.ship() != null ? field.ship().toString() : "";
                sources.add(new Source(made.contains(field) ? FIELD : ASTEROID, from, pull));
            }
        }
        for (SpinFields.Spun spun : SpinFields.at(level, at)) {
            if (spun.pull().lengthSqr() > 0.0) {
                sources.add(new Source(SPIN, spun.ship().toString(), spun.pull()));
            }
        }
        Vec3 hole = com.voidreclaimer.blackhole.BlackHoleGravity.perTickAt(level, at);
        if (hole.lengthSqr() > 0.0) {
            sources.add(new Source(BLACK_HOLE, "", hole));
        }
        Vec3 boots = body == null ? Vec3.ZERO : bootsPull(body);
        if (boots.lengthSqr() > 0.0) {
            Source source = new Source(BOOTS, com.voidreclaimer.space.hold.Holds.of(body).ship.toString(), boots);
            sources.add(source);
        }
        return sum(sources);
    }

    /** Gravity on {@code body} at the middle of its box, its boots included ({@link #at}). */
    public static Reading on(Entity body) {
        return at(body.level(), body.getBoundingBox().getCenter(), body);
    }

    /** The pull of {@code body}'s Mag Boots in the world, toward the face they hold to; none while they don't hold it. */
    private static Vec3 bootsPull(Entity body) {
        com.voidreclaimer.space.hold.Hold hold = com.voidreclaimer.space.hold.Holds.of(body);
        if (hold == null || !hold.boots) {
            return Vec3.ZERO;
        }
        dev.ryanhcode.sable.companion.math.Pose3dc pose = com.voidreclaimer.space.hold.Holds.pose(body.level(), hold.ship);
        return pose == null ? Vec3.ZERO : pose.transformNormal(hold.exactUp).normalize().scale(-hold.pull);
    }
}
