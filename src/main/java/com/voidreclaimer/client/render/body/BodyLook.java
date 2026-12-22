package com.voidreclaimer.client.render.body;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.api.body.SectionStats;
import com.voidreclaimer.body.BodyData;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.joml.Quaternionf;
import software.bernie.geckolib.cache.object.GeoBone;

/**
 * Pure rules of how a body is drawn, kept free of rendering classes so they can be unit-tested: which art rig a chassis uses,
 * the bone names parts attach to, which animation plays, and how a casing material is painted into a body texture.
 */
public final class BodyLook {
    /** The rig of a body whose chassis has none of its own. */
    public static final ResourceLocation DEFAULT_RIG = VoidReclaimer.id("drone");
    private static final ResourceLocation MECH_RIG = VoidReclaimer.id("mech");
    private static final ResourceLocation COLOSSUS_RIG = VoidReclaimer.id("colossus");

    /** Side of the casing swatch in the top-left corner of every body and section texture. */
    public static final int SWATCH = 16;

    private BodyLook() {}

    /**
     * The rig for a chassis: the one under its own id when there is one ({@code there}: a {@code body_rigs} file, or a composed rig's model),
     * else ours of the same name, else the Drone's.
     */
    public static ResourceLocation rig(@Nullable ResourceLocation chassis, Predicate<ResourceLocation> there) {
        if (chassis == null) {
            return DEFAULT_RIG;
        }
        ResourceLocation ours = VoidReclaimer.id(chassis.getPath());
        return there.test(chassis) ? chassis : there.test(ours) ? ours : DEFAULT_RIG;
    }

    /** The rig for a body whose core section is {@code core}: the one of the chassis it names. */
    public static ResourceLocation rig(@Nullable SectionStats core, Predicate<ResourceLocation> there) {
        return rig(core == null ? null : core.chassis().map(ResourceKey::location).orElse(null), there);
    }

    /** Whether the rig turns with the look pitch (flyers nose up and down; the upright Mech and Colossus only turn). */
    public static boolean pitches(ResourceLocation rig) {
        return !upright(rig);
    }

    /**
     * The yaw a body's model faces when nothing poses it: a heavy body's heading while it turns with its weight in flight, upright walker
     * or flyer alike, so a Colossus's model shows where the body really points as the view runs ahead of it (Colossus PR 4); otherwise a
     * flyer its view, and an upright walker its own body turn, as vanilla eases it.
     */
    public static float facingYaw(boolean pitches, boolean turning, float headingYaw, float viewYaw, float bodyYaw) {
        return turning ? headingYaw : pitches ? viewYaw : bodyYaw;
    }

    /** The rigs of the bodies that stand and walk, with their origin at the pelvis: the Mech, and the Colossus that is its shape at scale 5. */
    public static boolean upright(ResourceLocation rig) {
        return MECH_RIG.equals(rig) || COLOSSUS_RIG.equals(rig);
    }

    /**
     * Hides every shape of a module's model but {@code part}: the bones right under its top ones, one for each body it was modelled for.
     * Gives the bones it hid, for the caller to show again; none when the model has no such shape, which then draws whole.
     */
    static List<GeoBone> hideOtherShapes(List<GeoBone> top, String part) {
        List<GeoBone> shapes = top.stream().flatMap(bone -> bone.getChildBones().stream()).toList();
        if (shapes.stream().noneMatch(bone -> bone.getName().equals(part))) {
            return List.of();
        }
        List<GeoBone> others = shapes.stream().filter(bone -> !bone.getName().equals(part) && !bone.isHidden()).toList();
        others.forEach(bone -> bone.setHidden(true));
        return others;
    }

    /**
     * The model and texture a section is drawn with where a rig's place names a {@code look} ({@link BodyRigSpec.Mount#look}): its own name with
     * that ending when it has such a twin ({@code made}), else its own. So a pack is clean on a clean body once its clean model is made, and
     * no code or item says so.
     */
    public static String sectionModel(String name, java.util.Optional<String> look, java.util.function.Predicate<String> made) {
        return look.map(name::concat).filter(made).orElse(name);
    }

    /** Name of the bone a module sits on in the body rig: {@code mount_core_1} on the core, {@code head__mount_sensor_1} elsewhere. */
    public static String rigMountBone(String coreSocket, BodyData.Mount mount) {
        String local = sectionMountBone(mount);
        return mount.socket().equals(coreSocket) ? local : mount.socket() + "__" + local;
    }

    /** Name of the same mount inside a section's own model: {@code mount_thruster_1}. Indexes in names count from 1. */
    public static String sectionMountBone(BodyData.Mount mount) {
        return "mount_" + mount.kind().getSerializedName() + "_" + (mount.index() + 1);
    }

    /** True for the cap bones that plug an empty socket ({@code cap_head}). They are hidden once the socket has a section. */
    public static boolean isCap(String bone) {
        return bone.startsWith("cap_");
    }

    /** Rig bone that holds a socket's section ({@code socket id = bone name}). */
    public static String socketBone(String socket) {
        return socket;
    }

    /** What the body is doing, for the animation controller. {@link #animation()} is the pose key in rig files and specs. */
    public enum Pose {
        IDLE("idle"), THRUST("thrust"), BRAKE("brake"), LOW_POWER("low_power"), BACK("back"),
        STRAFE_LEFT("strafe_left"), STRAFE_RIGHT("strafe_right"),
        /** On the ground (in a gravity field, or on a deck) and going somewhere on its own legs: a walker's walk, and its run while sprinting. */
        WALK("walk"), RUN("run");

        private final String animation;

        Pose(String animation) {
            this.animation = animation;
        }

        public String animation() {
            return animation;
        }
    }

    /** Pose key of the idle variant (the Mech's impatient fidget): played in place of {@code idle} on every other {@link #IDLE_VARIANT_TICKS} of standing still. */
    public static final String IDLE_LONG = "idle_long";
    public static final long IDLE_VARIANT_TICKS = 400;

    /** Whether a body that has been idle for {@code idleTicks} shows its idle variant: the plain idle for 20 s, the variant for 20 s, and so on. */
    public static boolean idleVariant(long idleTicks) {
        return idleTicks >= IDLE_VARIANT_TICKS && (idleTicks / IDLE_VARIANT_TICKS) % 2 == 1;
    }

    /**
     * Pose key of a body in a seat (an Uplink Seat's, a Helm's, Create's), played whatever the seat's ship does; a rig with no such animation
     * goes on showing how it moves.
     */
    public static final String SEATED = "seated";

    /** Where a rider is held, in blocks over its feet at scale 1: {@code Player.DEFAULT_VEHICLE_ATTACHMENT}. A Helm's seat holds it 0.6 over its block's floor. */
    private static final double RIDER_HIPS = 0.6;

    /**
     * How far down a sitting body is drawn, in blocks. An Uplink Seat's sitter ({@code onSeatTop}) has its feet on the seat's block, where a body
     * that can't sit stands; one that can sits in it, as high as it does in a Helm's chair, so one pose fits both: a rider's hips, 0.6 of a block
     * up at scale 1, stay at one height whatever its {@code scale} (vanilla's attachment for vehicles), so a smaller body's feet hang higher.
     */
    public static double seatDrop(boolean onSeatTop, boolean canSit, double scale) {
        return onSeatTop && canSit ? 1.0 - RIDER_HIPS * (1.0 - scale) : 0.0;
    }

    /** Pose key of the tool animation, played while the player swings. */
    public static final String MODULE_WORK = "module_work";

    /**
     * Pose keys to try, in order, for a pose a rig may not have an animation for: sideways and backward flight fall back to
     * thrust, a run falls back to a walk, everything falls back to idle.
     */
    public static List<String> fallbacks(Pose pose) {
        List<String> keys = new ArrayList<>();
        keys.add(pose.animation());
        if (pose == Pose.STRAFE_LEFT || pose == Pose.STRAFE_RIGHT || pose == Pose.BACK) {
            keys.add(Pose.THRUST.animation());
        }
        if (pose == Pose.RUN) {
            keys.add(Pose.WALK.animation());
        }
        if (pose != Pose.IDLE) {
            keys.add(Pose.IDLE.animation());
        }
        return keys;
    }

    /**
     * The pose keys the main animation looks for, in order: the tool animation while swinging (not in low power, nor when a layer of the rig
     * swings for it), the seat, the idle variant once its turn has come, then the pose and its fallbacks.
     */
    public static List<String> mainKeys(boolean swinging, boolean swingIsALayer, boolean seated, Pose pose, long idleTicks) {
        List<String> keys = new ArrayList<>();
        if (swinging && pose != Pose.LOW_POWER && !swingIsALayer) {
            keys.add(MODULE_WORK);
        }
        if (seated) {
            keys.add(SEATED);
        }
        if (pose == Pose.IDLE && idleVariant(idleTicks)) {
            keys.add(IDLE_LONG);
        }
        keys.addAll(fallbacks(pose));
        return keys;
    }

    /** The pose keys a layer looks for, in order: the tool animation while swinging (not in low power), then the pose and its fallbacks. */
    public static List<String> layerKeys(boolean swinging, Pose pose) {
        List<String> keys = new ArrayList<>();
        if (swinging && pose != Pose.LOW_POWER) {
            keys.add(MODULE_WORK);
        }
        keys.addAll(fallbacks(pose));
        return keys;
    }

    /** Change in speed (blocks per tick, per tick) that counts as thrusting or braking; below it the body just coasts. */
    public static final double ACCEL_THRESHOLD = 0.002;
    /** Speed (blocks per tick) below which braking has nothing left to slow. */
    public static final double REST_SPEED = 0.01;
    /** How much of the motion must be sideways or backward for the strafe and back poses. */
    public static final double DIRECTION_SHARE = 0.6;

    /** Part of a step ({@code dx, dz}) that points where the body faces ({@code yaw} in degrees); negative when moving backward. */
    public static double forward(double dx, double dz, float yaw) {
        double r = Math.toRadians(yaw);
        return -Math.sin(r) * dx + Math.cos(r) * dz;
    }

    /** Part of a step that points to the body's right; negative when moving left. */
    public static double lateral(double dx, double dz, float yaw) {
        double r = Math.toRadians(yaw);
        return -Math.cos(r) * dx - Math.sin(r) * dz;
    }

    /**
     * Picks the pose from how the body moves. Low power wins over everything; mostly sideways motion is a strafe, mostly
     * backward motion is flying back; otherwise speeding up is thrust, slowing down is braking, and a steady drift (or
     * standing still) is idle.
     *
     * @param forward the motion's part along the facing, per tick
     * @param lateral the motion's part to the right, per tick
     * @param thrusting whether the body is under thrust (a thrust key is held, or unknown); a steady cruise under thrust
     *                  keeps the thrust pose instead of dropping to idle once the speed stops changing
     */
    public static Pose pose(double speed, double previousSpeed, boolean lowPower, double forward, double lateral, boolean thrusting) {
        return pose(speed, previousSpeed, lowPower, forward, lateral, thrusting, false, false);
    }

    /**
     * What the body is doing. A body that {@code walking} (on the ground and going somewhere by its own legs, which the caller decides: a body
     * standing on a moving deck is not walking) and is moving at all walks, or runs when {@code sprinting}, whichever way it faces and
     * however the speed is changing: a walker's start and stop are its gait, not thrust and brake.
     */
    public static Pose pose(double speed, double previousSpeed, boolean lowPower, double forward, double lateral, boolean thrusting,
            boolean walking, boolean sprinting) {
        if (lowPower) {
            return Pose.LOW_POWER;
        }
        if (walking && speed > REST_SPEED) {
            return sprinting ? Pose.RUN : Pose.WALK;
        }
        if (speed > REST_SPEED) {
            if (Math.abs(lateral) > DIRECTION_SHARE * speed) {
                return lateral > 0 ? Pose.STRAFE_RIGHT : Pose.STRAFE_LEFT;
            }
            if (-forward > DIRECTION_SHARE * speed) {
                return Pose.BACK;
            }
        }
        double change = speed - previousSpeed;
        if (change > ACCEL_THRESHOLD) {
            return Pose.THRUST;
        }
        if (change < -ACCEL_THRESHOLD && previousSpeed > REST_SPEED) {
            return Pose.BRAKE;
        }
        if (thrusting && speed > REST_SPEED) {
            return Pose.THRUST;
        }
        return Pose.IDLE;
    }

    /** {@link #pose(double, double, boolean, double, double, boolean)} with no thrust key held. */
    public static Pose pose(double speed, double previousSpeed, boolean lowPower, double forward, double lateral) {
        return pose(speed, previousSpeed, lowPower, forward, lateral, false);
    }

    /** {@link #pose(double, double, boolean, double, double, boolean)} for a body moving straight ahead, with no thrust key held. */
    public static Pose pose(double speed, double previousSpeed, boolean lowPower) {
        return pose(speed, previousSpeed, lowPower, speed, 0.0, false);
    }

    /** Animation id inside a composed rig's animation file: {@code animation.<namespace>.<rig>.<state>}. */
    public static String animationName(ResourceLocation rig, String state) {
        return "animation." + rig.getNamespace() + "." + rig.getPath() + "." + state;
    }

    /**
     * Paints {@code swatch} (a square casing texture, any power-of-two side) over the casing swatch area of {@code base}: the
     * top-left {@link #SWATCH} square of an ARGB image {@code width} wide. A swatch of another size is sampled to fit. Returns a
     * new array; the inputs are not changed.
     */
    public static int[] paintCasing(int[] base, int width, int[] swatch, int swatchSide) {
        int[] out = base.clone();
        if (swatchSide <= 0 || swatch.length < swatchSide * swatchSide || width < SWATCH || base.length < width * SWATCH) {
            return out;
        }
        for (int y = 0; y < SWATCH; y++) {
            for (int x = 0; x < SWATCH; x++) {
                int sx = x * swatchSide / SWATCH;
                int sy = y * swatchSide / SWATCH;
                out[y * width + x] = swatch[sy * swatchSide + sx];
            }
        }
        return out;
    }

    /**
     * Lays a paint layer over a body's texture: each texel of {@code paint}, a neutral grey, is multiplied by {@code colour} and covers
     * the texel of {@code base} under it by its own alpha. The base's alpha stays, so paint never adds to the model's shape. Pixels and
     * colour are 8 bits a channel with alpha on top, the other three in the same order in all of them. A layer of another size is sampled
     * to fit. Returns a new array; the inputs are not changed.
     */
    public static int[] paintOver(int[] base, int width, int[] paint, int paintWidth, int colour) {
        int[] out = base.clone();
        if (width <= 0 || paintWidth <= 0 || paint.length < paintWidth) {
            return out;
        }
        int height = base.length / width;
        int paintHeight = paint.length / paintWidth;
        for (int i = 0; i < width * height; i++) {
            int over = paint[(i / width) * paintHeight / height * paintWidth + (i % width) * paintWidth / width];
            int alpha = over >>> 24;
            if (alpha == 0) {
                continue;
            }
            int texel = base[i] & 0xFF000000;
            for (int shift = 0; shift < 24; shift += 8) {
                int painted = (over >> shift & 0xFF) * (colour >> shift & 0xFF) / 255;
                texel |= ((base[i] >> shift & 0xFF) * (255 - alpha) + painted * alpha) / 255 << shift;
            }
            out[i] = texel;
        }
        return out;
    }

    /**
     * Hides a bone's own cubes and leaves its children drawn: a Mech's {@code root} is its pelvis and also carries its chest. GeckoLib's
     * {@code setHidden} hides the children too, so the second call is what makes this work.
     */
    public static void hideAlone(GeoBone bone, boolean hidden) {
        bone.setHidden(hidden);
        bone.setChildrenHidden(false);
    }

    /**
     * The model's turn: to where the body looks, and down by {@code pitch}. The rig's own {@code rigYaw} comes first, so its nose is at
     * local -Z when the pitch is applied, whichever way the model was built. Positive pitch looks down, as vanilla's does.
     */
    public static Quaternionf turn(float yaw, float pitch, float rigYaw) {
        return turn(yaw, pitch, 0f, rigYaw);
    }

    /**
     * {@link #turn(float, float, float)}, rolled by {@code roll} degrees about the look, positive to the right as a flight roll is
     * ({@code flight/FlightAttitude}): the model's up is then the body's rolled up, the axes its thrust goes along and its camera shows.
     */
    public static Quaternionf turn(float yaw, float pitch, float roll, float rigYaw) {
        return new Quaternionf()
                .rotationY((float) Math.toRadians(180f - yaw))
                .rotateX((float) Math.toRadians(-pitch))
                .rotateZ((float) Math.toRadians(-roll))
                .rotateY((float) Math.toRadians(rigYaw));
    }
}
