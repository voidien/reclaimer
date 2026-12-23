package com.voidreclaimer.client.render.body;

import com.mojang.blaze3d.vertex.PoseStack;
import com.voidreclaimer.VoidReclaimer;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import javax.annotation.Nullable;
import org.joml.Matrix4f;
import org.slf4j.Logger;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.EasingType;
import software.bernie.geckolib.animation.keyframe.AnimationPoint;
import software.bernie.geckolib.animation.keyframe.BoneAnimation;
import software.bernie.geckolib.animation.keyframe.Keyframe;
import software.bernie.geckolib.animation.keyframe.KeyframeStack;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.loading.math.MathParser;
import software.bernie.geckolib.loading.math.MathValue;
import software.bernie.geckolib.loading.math.MolangQueries;
import software.bernie.geckolib.loading.math.value.Constant;
import software.bernie.geckolib.loading.object.BakedAnimations;
import software.bernie.geckolib.util.RenderUtil;

/**
 * The {@code idle} animation of a module's model: {@code animations/module/<item path>.animation.json} beside its
 * {@code geo/module/<item path>.geo.json}, the animation named {@code idle} or ending in {@code .idle}. It always loops.
 *
 * <p>The model is drawn as its still part, and one piece for each bone the animation moves. No piece ever changes within itself, so each
 * stays one mesh on the graphics card ({@link BodyGpuParts}) and only its pose is new each frame. The pose is worked out from the time alone:
 * nothing is kept for a body, so two of one module never share a state, and the model's bones are back at rest before anything is drawn.
 *
 * <p>Render thread only. What is worked out for a model is dropped when GeckoLib loads its files again.
 */
final class ModuleIdle {
    private static final Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    /** The still part's name to {@link BodyGpuParts}; a piece's is its bone's after one stroke, so no bone can have this one. */
    static final String STILL = "//";
    /** Modules move on bodies nearer than this many blocks, times the body's scale when that is over 1: beyond it a gear is a few pixels. */
    static final double RANGE = 48.0;
    private static final Map<BakedGeoModel, ModuleIdle> KNOWN = new IdentityHashMap<>();
    /** What a model with no idle has in {@link #KNOWN}. */
    private static final ModuleIdle NONE = new ModuleIdle(List.of(), List.of(), List.of());
    @Nullable
    private static Map<?, ?> loaded;

    private final List<Mover> movers;
    private final List<Piece> pieces;
    private final List<Hide> still;

    private ModuleIdle(List<Mover> movers, List<Piece> pieces, List<Hide> still) {
        this.movers = movers;
        this.pieces = pieces;
        this.still = still;
    }

    /** Whether the modules of a body of scale {@code scale} move, seen from the square root of {@code distanceSqr} blocks. */
    static boolean near(double distanceSqr, float scale) {
        double range = RANGE * Math.max(1f, scale);
        return distanceSqr <= range * range;
    }

    /** The idle of the module model {@code model} of the item path {@code path}, or null when it has none. */
    @Nullable
    static ModuleIdle of(BakedGeoModel model, String path) {
        Map<?, BakedAnimations> now = GeckoLibCache.getBakedAnimations();
        if (now != loaded) {
            KNOWN.clear();
            loaded = now;
        }
        ModuleIdle idle = KNOWN.get(model);
        if (idle == null) {
            idle = make(model, now.get(VoidReclaimer.id("animations/module/" + path + ".animation.json")));
            KNOWN.put(model, idle == null ? NONE : idle);
        }
        return idle == NONE ? null : idle;
    }

    /** The idle in {@code animations} for {@code model}, or null: no file, no idle in it, or one that moves no bone the model has. */
    @Nullable
    static ModuleIdle make(BakedGeoModel model, @Nullable BakedAnimations animations) {
        Animation animation = animations == null ? null : animations.animations().entrySet().stream()
                .filter(entry -> entry.getKey().equals("idle") || entry.getKey().endsWith(".idle"))
                .min(Map.Entry.comparingByKey()).map(Map.Entry::getValue).orElse(null);
        if (animation == null || !(animation.length() > 0.0)) {
            return null;
        }
        List<Mover> movers = new ArrayList<>();
        Set<GeoBone> moved = new HashSet<>();
        for (BoneAnimation track : animation.boneAnimations()) {
            GeoBone bone = BoneIndex.bone(model, track.boneName()).orElse(null);
            if (bone != null && moved.add(bone)) {
                movers.add(new Mover(bone, animation.length(), track));
            }
        }
        if (movers.isEmpty()) {
            return null;
        }
        List<Hide> still = new ArrayList<>();
        moved.forEach(bone -> still.add(new Hide(bone, true)));
        List<Piece> pieces = new ArrayList<>();
        for (Mover mover : movers) {
            List<Hide> others = new ArrayList<>();
            if (alone(model.topLevelBones(), way(mover.bone), mover.bone, moved, others)) {
                pieces.add(new Piece(mover.bone, way(mover.bone), others));
            }
        }
        return new ModuleIdle(movers, pieces, still);
    }

    /** Collects in {@code others} what to hide so that only {@code bone} shows, with what hangs on it but for the bones that move of themselves; whether anything of it has a shape. */
    private static boolean alone(List<GeoBone> level, List<GeoBone> way, GeoBone bone, Set<GeoBone> moved, List<Hide> others) {
        boolean shape = false;
        for (GeoBone at : level) {
            if (at == bone) {
                shape = shape(at, moved, others);
            } else if (way.contains(at)) {
                others.add(new Hide(at, false));
                shape |= alone(at.getChildBones(), way, bone, moved, others);
            } else {
                others.add(new Hide(at, true));
            }
        }
        return shape;
    }

    private static boolean shape(GeoBone bone, Set<GeoBone> moved, List<Hide> others) {
        boolean shape = !bone.getCubes().isEmpty();
        for (GeoBone child : bone.getChildBones()) {
            if (moved.contains(child)) {
                others.add(new Hide(child, true));
            } else {
                shape |= shape(child, moved, others);
            }
        }
        return shape;
    }

    /** From the model's top bone down to {@code bone}. */
    private static List<GeoBone> way(GeoBone bone) {
        List<GeoBone> way = new ArrayList<>();
        for (GeoBone at = bone; at != null; at = at.getParent()) {
            way.addFirst(at);
        }
        return way;
    }

    /** Works out where each piece stands {@code ticks} into the idle; false when the file can't be played, and the module then stands still until its files are loaded again. */
    boolean pose(BakedGeoModel model, double ticks) {
        try {
            for (Mover mover : movers) {
                mover.move(ticks);
            }
            for (Piece piece : pieces) {
                piece.place();
            }
            return true;
        } catch (RuntimeException e) {
            // A file of a pack's own may ask for something a module has not got (a query of the animated entity).
            LOGGER.warn("A module's idle animation can't be played, so it stands still (bone {})", movers.getFirst().bone.getName(), e);
            KNOWN.put(model, NONE);
            return false;
        } finally {
            movers.forEach(Mover::rest);
        }
    }

    List<Piece> pieces() {
        return pieces;
    }

    /** The model without the pieces that move, until it is closed. */
    Hidden still() {
        return new Hidden(still);
    }

    private record Hide(GeoBone bone, boolean children) {}

    /** Bones hidden for one draw, put back as it closes: a model is shared by every body that wears it. */
    static final class Hidden implements AutoCloseable {
        private final List<Hide> bones;
        private final boolean[] was;

        private Hidden(List<Hide> bones) {
            this.bones = bones;
            was = new boolean[bones.size() * 2];
            for (int i = 0; i < bones.size(); i++) {
                GeoBone bone = bones.get(i).bone();
                was[2 * i] = bone.isHidden();
                was[2 * i + 1] = bone.isHidingChildren();
                bone.setHidden(true);
                bone.setChildrenHidden(bones.get(i).children());
            }
        }

        @Override
        public void close() {
            for (int i = 0; i < bones.size(); i++) {
                bones.get(i).bone().setHidden(was[2 * i]);
                bones.get(i).bone().setChildrenHidden(was[2 * i + 1]);
            }
        }
    }

    /** A bone the idle moves, with what hangs on it but for the bones that move of themselves. */
    static final class Piece {
        private final GeoBone bone;
        private final String name;
        private final List<GeoBone> way;
        private final List<Hide> others;
        /** Back from where the bone stands at rest, which is how its mesh is written. */
        private final Matrix4f fromRest;
        private final Matrix4f pose = new Matrix4f();
        private boolean seen;

        private Piece(GeoBone bone, List<GeoBone> way, List<Hide> others) {
            this.bone = bone;
            this.way = way;
            this.others = others;
            name = "/" + bone.getName();
            fromRest = stands().invert();
        }

        private Matrix4f stands() {
            PoseStack stack = new PoseStack();
            way.forEach(at -> RenderUtil.prepMatrixForBone(stack, at));
            return new Matrix4f(stack.last().pose());
        }

        private void place() {
            pose.set(stands());
            // Scaled to nothing, it has no way back from its pose: not drawn.
            seen = Math.abs(pose.determinant3x3()) > 1.0e-9f;
            pose.mul(fromRest);
        }

        String name() {
            return name;
        }

        /** What to put before the model's own pose so that the piece, as its mesh has it, stands where the idle has it. */
        Matrix4f pose() {
            return pose;
        }

        /** Whether it is drawn at all: not scaled to nothing, nor part of a shape the rig hides. */
        boolean seen() {
            if (!seen || bone.isHidden()) {
                return false;
            }
            for (int i = 0; i < way.size() - 1; i++) {
                if (way.get(i).isHidingChildren()) {
                    return false;
                }
            }
            return true;
        }

        /** The model with nothing shown but this piece, until it is closed. */
        Hidden alone() {
            return new Hidden(others);
        }
    }

    /** One bone's track, played as GeckoLib's controller plays it: turns on top of the bone's own, moves and scales in place of them. */
    private static final class Mover {
        private final GeoBone bone;
        private final double length;
        private final float[] rest;
        /** Turn, move and scale, each on x, y and z; null where the track has none. */
        private final Channel[] channels = new Channel[9];

        private Mover(GeoBone bone, double length, BoneAnimation track) {
            this.bone = bone;
            this.length = length;
            rest = new float[] {bone.getRotX(), bone.getRotY(), bone.getRotZ(), bone.getPosX(), bone.getPosY(), bone.getPosZ(),
                    bone.getScaleX(), bone.getScaleY(), bone.getScaleZ()};
            channels(track.rotationKeyFrames(), 0);
            channels(track.positionKeyFrames(), 3);
            channels(track.scaleKeyFrames(), 6);
        }

        private void channels(KeyframeStack<Keyframe<MathValue>> stack, int from) {
            List<List<Keyframe<MathValue>>> axes = List.of(stack.xKeyframes(), stack.yKeyframes(), stack.zKeyframes());
            for (int axis = 0; axis < 3; axis++) {
                if (!axes.get(axis).isEmpty()) {
                    channels[from + axis] = new Channel(axes.get(axis), from == 0, from == 0 && axis < 2);
                }
            }
        }

        private void move(double ticks) {
            double at = ticks - Math.floor(ticks / length) * length;
            set(value(0, at) + rest[0], value(1, at) + rest[1], value(2, at) + rest[2],
                    channels[3] == null ? rest[3] : value(3, at), channels[4] == null ? rest[4] : value(4, at), channels[5] == null ? rest[5] : value(5, at),
                    channels[6] == null ? rest[6] : value(6, at), channels[7] == null ? rest[7] : value(7, at), channels[8] == null ? rest[8] : value(8, at));
        }

        private float value(int channel, double at) {
            return channels[channel] == null ? 0f : (float) channels[channel].at(at);
        }

        private void rest() {
            set(rest[0], rest[1], rest[2], rest[3], rest[4], rest[5], rest[6], rest[7], rest[8]);
        }

        private void set(float rotX, float rotY, float rotZ, float posX, float posY, float posZ, float scaleX, float scaleY, float scaleZ) {
            bone.updateRotation(rotX, rotY, rotZ);
            bone.updatePosition(posX, posY, posZ);
            bone.updateScale(scaleX, scaleY, scaleZ);
        }
    }

    /** One axis of a track. GeckoLib turns constant angles into radians as it loads them, and the ones worked out by a formula as it plays them. */
    private record Channel(List<Keyframe<MathValue>> frames, boolean angle, boolean flipped) {
        double at(double ticks) {
            double start = 0.0;
            for (Keyframe<MathValue> frame : frames) {
                if (ticks < start + frame.length()) {
                    return in(frame, ticks - start, ticks);
                }
                start += frame.length();
            }
            Keyframe<MathValue> last = frames.getLast();
            return in(last, last.length(), ticks);
        }

        private double in(Keyframe<MathValue> frame, double into, double ticks) {
            return EasingType.lerpWithOverride(new AnimationPoint(frame, into, frame.length(), value(frame.startValue(), ticks), value(frame.endValue(), ticks)), null);
        }

        private double value(MathValue value, double ticks) {
            if (value instanceof Constant) {
                return value.get();
            }
            MathParser.setVariable(MolangQueries.ANIM_TIME, () -> ticks / 20.0);
            double given = value.get();
            return !angle ? given : Math.toRadians(flipped ? -given : given);
        }
    }
}
