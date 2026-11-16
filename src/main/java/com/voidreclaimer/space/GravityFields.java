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
 * The Gravity Generators loaded in each level, on both sides, and the fields they make. A client needs them as much as the server: the
 * local player's movement is worked out on the client. A generator on a ship is in the ship's plot, so its middle and facing are turned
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
            HeldFalling.fieldsChanged(level);
        }
    }

    /** A generator left: broken, or its chunk unloaded. */
    public static <T extends BlockEntity & com.voidreclaimer.api.gravity.GravitySource> void remove(T generator) {
        Level level = generator.getLevel();
        Loaded loaded = level == null ? null : LEVELS.get(level);
        if (loaded != null) {
            loaded.generators.remove(generator);
            loaded.tick = Long.MIN_VALUE;
            HeldFalling.fieldsChanged(level);
        }
    }

    /** A generator was switched, on or off or set anew: work the fields out again. */
    public static void changed(Level level) {
        Loaded loaded = level == null ? null : LEVELS.get(level);
        if (loaded != null) {
            loaded.tick = Long.MIN_VALUE;
            HeldFalling.fieldsChanged(level);
        }
    }

    /** How many generators {@code level} has loaded, lit or not: for the debug readout, beside {@link #fields}. */
    public static int generators(Level level) {
        Loaded loaded = LEVELS.get(level);
        return loaded == null ? 0 : loaded.generators.size();
    }

    /** Every generator's field running in {@code level} now; a big asteroid's own gravity is not among them ({@link #at}). */
    public static List<Field> fields(Level level) {
        Loaded loaded = LEVELS.get(level);
        if (loaded == null || loaded.generators.isEmpty()) {
            return List.of();
        }
        long now = level.getGameTime();
        if (loaded.tick != now) {
            loaded.fields = build(level, loaded.generators);
            loaded.index = FieldIndex.of(loaded.fields);
            loaded.tick = now;
        }
        return loaded.fields;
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
            made = asked(level, generator, ship, made);
            if (made == null) {
                continue;
            }
            // An addon's numbers are held to what a generator's may be (api.gravity.GravitySource); our own are within them already.
            double strength = GravityField.strength(made.strength());
            com.voidreclaimer.api.gravity.GravitySource.Sides sides = made.point() ? null : made.sides();
            Direction facing = made.facing() == null ? Direction.UP : made.facing();
            Vec3 centre = Vec3.atCenterOf(pos);
            Vec3 localCentre = centre;
            Vec3 up = new Vec3(facing.getStepX(), facing.getStepY(), facing.getStepZ());
            Vec3[] axes = sides != null ? GravityField.boxAxes(facing) : null;
            if (ship != null) {
                centre = ship.logicalPose().transformPosition(centre);
                up = ship.logicalPose().transformNormal(up).normalize();
                if (axes != null) {
                    axes = new Vec3[] {ship.logicalPose().transformNormal(axes[0]).normalize(), ship.logicalPose().transformNormal(axes[1]).normalize()};
                }
            }
            GravityField.Box box = axes == null ? null : new GravityField.Box(axes[0], axes[1], side(sides.width()), side(sides.height()), side(sides.depth()));
            double reach = box == null ? side(made.radius()) : GravityField.boxReach(box.width(), box.height(), box.depth());
            out.add(new Field(made.point() ? GravityMode.POINT : GravityMode.PLANE, centre, up, reach, strength, ship == null ? null : ship.getUniqueId(), facing, localCentre, box));
        }
        return List.copyOf(out);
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
