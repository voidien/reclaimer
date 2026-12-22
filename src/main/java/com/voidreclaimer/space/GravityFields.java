package com.voidreclaimer.space;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * The Gravity Generators loaded in each level, on both sides, and the fields they make. The server's are the fields; the player's own
 * client flies by the list the server sends it ({@link GravitySync}, {@link #clientSent}) and makes its own only until the first list
 * comes, and for any other client level. A generator on a ship is in the ship's plot, so its middle and facing are turned
 * into the world through the ship's pose, and its field turns with the ship. The fields are worked out once a tick per level, and listed
 * by place ({@link FieldIndex}), so what pulls at a point ({@link #at}, {@link #pull}) is read from the fields near it, not from them all.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class GravityFields {
    /**
     * One running generator's field this tick, in the world. A field on a ship also says which ship, and where it is and which way its
     * generator faces in that ship's own coordinates, which is the frame a body held by it lives in ({@code space.hold}).
     *
     * @param ship        the ship it is on, or null in the world
     * @param facing      the face its generator stands on points this way: in the ship's coordinates on a ship, the world's otherwise
     * @param localCentre the generator's middle in the ship's coordinates on a ship, the world's otherwise
     * @param radius      the sphere's radius; for a box field, the radius of the sphere that holds the whole box
     * @param box         a box field's sides in the world, or null for a sphere
     */
    public record Field(GravityMode mode, Vec3 centre, Vec3 up, double radius, double strength, @javax.annotation.Nullable java.util.UUID ship,
                        Direction facing, Vec3 localCentre, @javax.annotation.Nullable GravityField.Box box) {
        public Vec3 pull(Vec3 at) {
            return box != null ? GravityField.pullBox(centre, up, box, strength, at) : GravityField.pull(mode, centre, up, radius, strength, at);
        }

        /** Whether {@code at} is inside the field's shape: its sphere, or its box. */
        public boolean holds(Vec3 at) {
            return at.distanceToSqr(centre) <= radius * radius && (box == null || GravityField.inBox(centre, up, box, at));
        }
    }

    /** The most a source's radius or a box's side may be, whoever made it: the config's own ceiling for a generator's radius. */
    public static final double MOST_REACH = 256.0;

    private static final class Loaded {
        final Set<BlockEntity> generators = ConcurrentHashMap.newKeySet();
        long tick = Long.MIN_VALUE;
        List<Field> fields = List.of();
        FieldIndex index = FieldIndex.EMPTY;
    }

    /** Each level is only read on its own thread, the server's or the client's, but both put generators in this map. */
    private static final Map<LevelAccessor, Loaded> LEVELS = new ConcurrentHashMap<>();

    private GravityFields() {}

    /** A generator came into its level: placed, or its chunk loaded. */
    public static <T extends BlockEntity & com.voidreclaimer.api.gravity.GravitySource> void add(T generator) {
        Level level = generator.getLevel();
        // Fields are only read in deep space; a level elsewhere, or one never unloaded (Ponder's, Create's render worlds), keeps none.
        if (level != null && ModDimensions.isDeepSpace(level)) {
            Loaded loaded = LEVELS.computeIfAbsent(level, key -> new Loaded());
            loaded.generators.add(generator);
            loaded.tick = Long.MIN_VALUE;
            heldChanged(level);
        }
    }

    /** A generator left: broken, or its chunk unloaded. */
    public static <T extends BlockEntity & com.voidreclaimer.api.gravity.GravitySource> void remove(T generator) {
        Level level = generator.getLevel();
        Loaded loaded = level == null ? null : LEVELS.get(level);
        if (loaded != null) {
            loaded.generators.remove(generator);
            loaded.tick = Long.MIN_VALUE;
            heldChanged(level);
        }
    }

    /** A generator was switched, on or off or set anew: work the fields out again. */
    public static void changed(Level level) {
        Loaded loaded = level == null ? null : LEVELS.get(level);
        if (loaded != null) {
            loaded.tick = Long.MIN_VALUE;
            heldChanged(level);
        }
    }

    /** What zero-G holds still in {@code level} (falling blocks, our poured fluids) is looked through again. */
    private static void heldChanged(Level level) {
        HeldFalling.fieldsChanged(level);
        com.voidreclaimer.machine.HeldFluids.fieldsChanged(level);
    }

    /** How many generators {@code level} has loaded, lit or not: for the debug readout, beside {@link #fields}. */
    public static int generators(Level level) {
        Loaded loaded = LEVELS.get(level);
        return loaded == null ? 0 : loaded.generators.size();
    }

    /**
     * On the player's own client, the fields the server last sent it ({@link GravitySync}, gravity sync PR 2), or null for any other
     * level (Ponder's, a render world) and on a server, where the generators loaded in the level make them. Installed by the client.
     */
    public static volatile java.util.function.Function<Level, List<GravitySync.Sent>> clientSent = level -> null;

    /**
     * On the player's own client, the place the server last sent of a vessel outside the chunks it is sent ({@link GravitySync.Far}), or
     * null for none. Installed by the client.
     */
    public static volatile java.util.function.Function<java.util.UUID, dev.ryanhcode.sable.companion.math.Pose3dc> clientFarPose = id -> null;

    /** The order every list of fields is in, on both sides, so overlapping fields add up alike: the world's first, then by vessel and place. */
    public static final java.util.Comparator<Field> ORDER = java.util.Comparator
            .comparing((Field field) -> field.ship(), java.util.Comparator.nullsFirst(java.util.Comparator.<java.util.UUID>naturalOrder()))
            .thenComparingDouble(field -> field.localCentre().x).thenComparingDouble(field -> field.localCentre().y)
            .thenComparingDouble(field -> field.localCentre().z).thenComparing(Field::facing).thenComparing(Field::mode)
            .thenComparingDouble(Field::radius).thenComparingDouble(Field::strength);

    /**
     * Every source's field running in {@code level} now, in {@link #ORDER}; a big asteroid's own gravity is not among them ({@link #at}).
     * On the server, the generators loaded in the level make them. On the player's own client they are the ones the server sent
     * ({@link #clientSent}), each placed by this game's own view of its vessel, so a field reaching in from beyond the view distance is
     * felt here too; one on a vessel this game hasn't got is placed by the place the server sent with it ({@link #poseOf}, Running page
     * row {@code n1119f-grav-unseen-vessel}), and left out when it sent none.
     */
    public static List<Field> fields(Level level) {
        List<GravitySync.Sent> sent = level.isClientSide() ? clientSent.apply(level) : null;
        Loaded loaded = sent != null ? LEVELS.computeIfAbsent(level, key -> new Loaded()) : LEVELS.get(level);
        if (loaded == null || (sent != null ? sent.isEmpty() : loaded.generators.isEmpty())) {
            return List.of();
        }
        long now = level.getGameTime();
        if (loaded.tick != now) {
            loaded.fields = sent != null ? placed(level, sent) : build(level, loaded.generators);
            loaded.index = FieldIndex.of(loaded.fields);
            loaded.tick = now;
        }
        return loaded.fields;
    }

    /**
     * This game's own fields in {@code level}, from the generators it has loaded, whatever the server sent: for {@code /vrphoto fields}
     * to set beside the server's. On a client no addon is asked ({@code GravityFieldEvent} is the server's), so an addon's change shows
     * there as a difference.
     */
    public static List<Field> ownFields(Level level) {
        Loaded loaded = LEVELS.get(level);
        return loaded == null || loaded.generators.isEmpty() ? List.of() : build(level, loaded.generators);
    }

    /**
     * The server's fields placed by this game's view of their vessels, or by the place the server sent for one it hasn't got; one with
     * neither is left out.
     */
    private static List<Field> placed(Level level, List<GravitySync.Sent> sent) {
        return placed(sent, id -> poseOf(id, own -> {
            SubLevel ship = com.voidreclaimer.space.hold.Holds.ship(level, own);
            return ship == null ? null : ship.logicalPose();
        }, clientFarPose));
    }

    /**
     * What places a field the server sent, as {@link #placed(Level, List)} does, for {@code /vrphoto fields} (n1127d-photo-fields-pose):
     * {@link #BY_WORLD} for one in the world, {@link #BY_OWN} for this game's own view of its vessel, {@link #BY_SERVER} for the place the
     * server sent of a vessel this game hasn't got, {@link #BY_NONE} with neither (the field is left out).
     */
    public static String placedBy(Level level, GravitySync.Sent field) {
        return placedBy(field.ship(), own -> {
            SubLevel ship = com.voidreclaimer.space.hold.Holds.ship(level, own);
            return ship == null ? null : ship.logicalPose();
        }, clientFarPose);
    }

    public static final String BY_WORLD = "world";
    public static final String BY_OWN = "own";
    public static final String BY_SERVER = "server";
    public static final String BY_NONE = "none";

    /** {@link #placedBy(Level, GravitySync.Sent)} with the vessels' own poses from {@code own} and the server's places from {@code far}, as {@link #poseOf} takes them. */
    static String placedBy(java.util.Optional<java.util.UUID> ship, java.util.function.Function<java.util.UUID, dev.ryanhcode.sable.companion.math.Pose3dc> own,
            java.util.function.Function<java.util.UUID, dev.ryanhcode.sable.companion.math.Pose3dc> far) {
        if (ship.isEmpty()) {
            return BY_WORLD;
        }
        if (own.apply(ship.get()) != null) {
            return BY_OWN;
        }
        return far.apply(ship.get()) != null ? BY_SERVER : BY_NONE;
    }

    /**
     * The pose to place a field on vessel {@code id} by: this game's own view of it ({@code own}) while it has the vessel, else the place
     * the server sent ({@code far}); null with neither.
     */
    @javax.annotation.Nullable
    static dev.ryanhcode.sable.companion.math.Pose3dc poseOf(java.util.UUID id,
            java.util.function.Function<java.util.UUID, dev.ryanhcode.sable.companion.math.Pose3dc> own,
            java.util.function.Function<java.util.UUID, dev.ryanhcode.sable.companion.math.Pose3dc> far) {
        var pose = own.apply(id);
        return pose != null ? pose : far.apply(id);
    }

    /** {@link #placed(Level, List)} with each vessel's pose from {@code poses}, which gives null for one this game hasn't got. */
    static List<Field> placed(List<GravitySync.Sent> sent, java.util.function.Function<java.util.UUID, dev.ryanhcode.sable.companion.math.Pose3dc> poses) {
        List<Field> out = new ArrayList<>(sent.size());
        for (GravitySync.Sent one : sent) {
            if (one.ship().isEmpty()) {
                out.add(one.placed(null));
                continue;
            }
            var pose = poses.apply(one.ship().get());
            if (pose != null) {
                out.add(one.placed(pose));
            }
        }
        out.sort(ORDER);
        return List.copyOf(out);
    }

    /**
     * The fields running in {@code level} now whose sphere holds {@code at}: the generators' in {@link #fields}' order, then those of big
     * asteroids ({@link NaturalFields}), which no generator makes and {@link #fields} does not list. All that can pull there. Ask this,
     * not {@link #fields}, for what happens at a place: it reads only the fields near it.
     */
    public static List<Field> at(Level level, Vec3 at) {
        List<Field> made = fields(level).isEmpty() ? List.of() : LEVELS.get(level).index.at(at);
        List<Field> natural = NaturalFields.at(level, at);
        if (natural.isEmpty()) {
            return made;
        }
        if (made.isEmpty()) {
            return natural;
        }
        List<Field> both = new ArrayList<>(made);
        both.addAll(natural);
        return both;
    }

    /** The pull at {@code at}, every field added up to no more than normal gravity: zero where no field reaches. */
    public static Vec3 pull(Level level, Vec3 at) {
        // A spinning ship throws what is aboard outward (Phase 5): no field, so it holds nothing in a frame, it only pushes.
        return GravityField.add(fieldsOnly(level, at), SpinFields.pull(level, at));
    }

    /**
     * The pull of the fields alone at {@code at}, the made and the natural ones, without a spinning ship's throw: gravity as G-force reads
     * it. A body turning with a ship is really pushed round by its deck, which an accelerometer feels, so that throw is no gravity.
     */
    public static Vec3 fieldsOnly(Level level, Vec3 at) {
        Vec3 total = Vec3.ZERO;
        for (Field field : at(level, at)) {
            total = GravityField.add(total, field.pull(at));
        }
        return total;
    }

    private static List<Field> build(Level level, Set<BlockEntity> generators) {
        List<Field> out = new ArrayList<>();
        for (BlockEntity generator : generators) {
            if (generator.isRemoved() || generator.getLevel() != level) {
                continue;
            }
            com.voidreclaimer.api.gravity.GravitySource.Made made = ((com.voidreclaimer.api.gravity.GravitySource) generator).made();
            if (made == null) {
                continue;
            }
            BlockPos pos = generator.getBlockPos();
            SubLevel ship = Ships.shipAt(level, pos);
            if (ship != null && ship.isRemoved() || ship == null && Ships.inPlots(level, pos)) {
                continue;
            }
            // Addons answer on the server only: a client flies by what the server made and sent (gravity sync).
            made = level.isClientSide() ? made : asked(level, generator, ship, made);
            if (made == null) {
                continue;
            }
            // An addon's numbers are held to what a generator's may be (api.gravity.GravitySource); our own are within them already.
            double strength = GravityField.strength(made.strength());
            com.voidreclaimer.api.gravity.GravitySource.Sides sides = made.point() ? null : made.sides();
            Direction facing = made.facing() == null ? Direction.UP : made.facing();
            Vec3 boxSides = sides == null ? null : new Vec3(side(sides.width()), side(sides.height()), side(sides.depth()));
            double reach = boxSides == null ? side(made.radius()) : GravityField.boxReach(boxSides.x, boxSides.y, boxSides.z);
            out.add(place(made.point() ? GravityMode.POINT : GravityMode.PLANE, Vec3.atCenterOf(pos), facing, reach, strength,
                    ship == null ? null : ship.getUniqueId(), ship == null ? null : ship.logicalPose(), boxSides));
        }
        out.sort(ORDER);
        return List.copyOf(out);
    }

    /**
     * A source's field placed in the world: its middle and facing in its vessel's own blocks (the world's for one in the world), turned
     * by the vessel's {@code pose} (null in the world). The one place both sides make a field, the server from its generators and a
     * client from what the server sent.
     *
     * @param reach the sphere's radius; for a box, the radius of the sphere that holds it
     * @param sides a box's width, height and depth, or null for a sphere
     */
    static Field place(GravityMode mode, Vec3 localCentre, Direction facing, double reach, double strength, @javax.annotation.Nullable java.util.UUID ship,
            @javax.annotation.Nullable dev.ryanhcode.sable.companion.math.Pose3dc pose, @javax.annotation.Nullable Vec3 sides) {
        Vec3 centre = localCentre;
        Vec3 up = new Vec3(facing.getStepX(), facing.getStepY(), facing.getStepZ());
        Vec3[] axes = sides != null ? GravityField.boxAxes(facing) : null;
        if (pose != null) {
            centre = pose.transformPosition(centre);
            up = pose.transformNormal(up).normalize();
            if (axes != null) {
                axes = new Vec3[] {pose.transformNormal(axes[0]).normalize(), pose.transformNormal(axes[1]).normalize()};
            }
        }
        GravityField.Box box = axes == null ? null : new GravityField.Box(axes[0], axes[1], sides.x, sides.y, sides.z);
        return new Field(mode, centre, up, reach, strength, ship, facing, localCentre, box);
    }

    /** Where the handlers' exceptions already logged were thrown: one that throws every tick must not fill the log. */
    private static final Set<String> THROWN = ConcurrentHashMap.newKeySet();

    /**
     * The field {@code source} makes once addons have had their say ({@link com.voidreclaimer.api.event.GravityFieldEvent}): its own,
     * another, or null for none. A handler that throws is logged once and the source keeps its own field.
     */
    @javax.annotation.Nullable
    private static com.voidreclaimer.api.gravity.GravitySource.Made asked(Level level, BlockEntity source, @javax.annotation.Nullable SubLevel ship,
            com.voidreclaimer.api.gravity.GravitySource.Made made) {
        var event = new com.voidreclaimer.api.event.GravityFieldEvent(level, source, ship == null ? null : ship.getUniqueId(), made);
        try {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(event);
        } catch (RuntimeException | LinkageError | StackOverflowError thrown) {
            StackTraceElement[] trace = thrown.getStackTrace();
            if (THROWN.add(thrown.getClass().getName() + " at " + (trace.length == 0 ? "?" : trace[0].toString()))) {
                com.voidreclaimer.VoidReclaimer.LOGGER.error("A handler of GravityFieldEvent threw; the source at {} keeps its own field", source.getBlockPos(), thrown);
            }
            return made;
        }
        return event.isCanceled() ? null : event.getMade();
    }

    /** A radius or a box's side as a field may have it: from 0 to {@link #MOST_REACH}, and 0 for a number that is none. */
    static double side(double asked) {
        return Double.isNaN(asked) ? 0.0 : Math.max(0.0, Math.min(MOST_REACH, asked));
    }

    @SubscribeEvent
    static void onLevelUnload(LevelEvent.Unload event) {
        LEVELS.remove(event.getLevel());
    }
}
