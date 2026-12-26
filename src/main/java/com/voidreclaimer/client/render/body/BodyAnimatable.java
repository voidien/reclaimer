package com.voidreclaimer.client.render.body;

import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.flight.FlightInput;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.registry.ModAttachments;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoReplacedEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.loading.object.BakedAnimations;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The single animatable GeckoLib uses for every body (one instance cache entry per entity). Its controller plays the rig's
 * {@code idle}, {@code thrust}, {@code brake} or {@code low_power} animation, picked by {@link BodyLook#pose}, and
 * {@code module_work} while the wearer swings (using a tool), {@code seated} in a seat ({@link BodyLook#mainKeys}).
 */
public final class BodyAnimatable implements GeoReplacedEntity {
    public static final BodyAnimatable INSTANCE = new BodyAnimatable();

    /** A pose is kept this many ticks, so a one-tick wobble in speed doesn't flick the animation back and forth. */
    private static final int HOLD_TICKS = 4;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final Map<Integer, Motion> motions = new HashMap<>();
    private final WearerClock clock = new WearerClock();

    private BodyAnimatable() {}

    /** Per-entity memory of the last speed and the pose being held. */
    private static final class Motion {
        int tick = Integer.MIN_VALUE;
        double speed;
        double previousSpeed;
        BodyLook.Pose pose = BodyLook.Pose.IDLE;
        int heldUntil;
        /** Tick of the wearer's clock the current idle began, or -1 while not idle. */
        int idleSince = -1;
    }

    @Override
    public EntityType<?> getReplacingEntityType() {
        return EntityType.PLAYER;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new Controller(this, "body", this::play));
        // Layers added after the main controller overwrite the bones they animate; the rest stays with the main animation.
        for (int i = 0; i < BodyRigSpec.MAX_LAYERS; i++) {
            int index = i;
            controllers.add(new Controller(this, "layer" + i, state -> playLayer(index, state)));
        }
    }

    /** Runs an animation as GeckoLib does, or holds it at one moment for a picture ({@link HeldPose}) once it has eased in. */
    private static final class Controller extends AnimationController<BodyAnimatable> {
        Controller(BodyAnimatable body, String name, AnimationController.AnimationStateHandler<BodyAnimatable> handler) {
            super(body, name, 6, handler);
        }

        @Override
        protected double adjustTick(double tick) {
            // Always asked: it is what starts an animation's own time.
            double running = super.adjustTick(tick);
            HeldPose held = BodyRenderer.heldPose();
            return held == null || getAnimationState() != State.RUNNING || getCurrentAnimation() == null ? running
                    : held.tick(getCurrentAnimation().animation().length());
        }
    }

    private PlayState playLayer(int index, AnimationState<BodyAnimatable> state) {
        Entity entity = state.getData(DataTickets.ENTITY);
        BodyRenderer.Frame frame = BodyRenderer.frame();
        HeldPose held = BodyRenderer.heldPose();
        if (!(entity instanceof LivingEntity wearer) || frame == null || frame.spec() == null || held == null && BodyRenderer.holdsStill()) {
            return PlayState.STOP;
        }
        BodyLook.Pose pose = pose(wearer);
        ResourceLocation file = frame.animationResource();
        for (String key : held != null ? held.layerKeys() : BodyLook.layerKeys(wearer.swinging, pose)) {
            String name = frame.spec().layerAnimation(index, key);
            if (name != null && hasAnimation(file, name)) {
                return state.setAndContinue(RawAnimation.begin().thenLoop(name));
            }
        }
        return PlayState.STOP;
    }

    private PlayState play(AnimationState<BodyAnimatable> state) {
        Entity entity = state.getData(DataTickets.ENTITY);
        if (!(entity instanceof LivingEntity wearer)) {
            return PlayState.STOP;
        }
        BodyRenderer.Frame frame = BodyRenderer.frame();
        if (frame == null) {
            return PlayState.STOP;
        }
        BodyLook.Pose pose = pose(wearer);
        AnimationController<BodyAnimatable> controller = state.getController();
        HeldPose held = BodyRenderer.heldPose();
        if (held == null && BodyRenderer.holdsStill()) {
            // The idle's first frame, not the bare model: a Mech's animations fold its hammer and its thrusters' flames away, and with
            // none playing they all show. Held once it has eased in, so the easing itself is not held half way.
            String idle = animation(frame, BodyLook.fallbacks(BodyLook.Pose.IDLE));
            if (idle == null) {
                return PlayState.STOP;
            }
            PlayState playing = state.setAndContinue(RawAnimation.begin().thenLoop(idle));
            // Read after the idle is set: setting another one starts it easing in. Speed 0 during that easing reads as its first tick
            // twice, and GeckoLib then drops the animation for good and the body stands bare (held-idle-stuck).
            controller.setAnimationSpeed(controller.getAnimationState() == AnimationController.State.RUNNING ? 0.0 : 1.0);
            return playing;
        }
        if (controller.getAnimationSpeed() == 0.0) {
            // Let go: it eases back in from the held frame.
            controller.setAnimationSpeed(1.0);
            controller.forceAnimationReset();
        }
        boolean layered = frame.spec() != null && frame.spec().hasLayerFor(BodyLook.MODULE_WORK);
        String name = animation(frame, held != null ? held.mainKeys(layered)
                : BodyLook.mainKeys(wearer.swinging, layered, seated(wearer), pose, idleTicks(wearer)));
        return name == null ? PlayState.STOP : state.setAndContinue(RawAnimation.begin().thenLoop(name));
    }

    /** The first of {@code keys} the body's rig has an animation for, or null. */
    @Nullable
    private static String animation(BodyRenderer.Frame frame, List<String> keys) {
        ResourceLocation file = frame.animationResource();
        for (String key : keys) {
            String name = frame.spec() != null ? frame.spec().animation(key) : BodyLook.animationName(frame.rig(), key);
            if (name != null && hasAnimation(file, name)) {
                return name;
            }
        }
        return null;
    }

    private static boolean hasAnimation(ResourceLocation file, String name) {
        BakedAnimations animations = GeckoLibCache.getBakedAnimations().get(file);
        return animations != null && animations.getAnimation(name) != null;
    }

    /** Whether the wearer is in a seat: a rider, or the body left in an Uplink Seat ({@link #inUplinkSeat}). One in a Bunk lies straight, as it stands. */
    static boolean seated(LivingEntity wearer) {
        return wearer.isPassenger() && !(wearer.getVehicle() instanceof com.voidreclaimer.ship.HelmSeat seat && seat.inBunk()) || inUplinkSeat(wearer);
    }

    /** Whether this is the main body shown in an Uplink Seat while its mind is away: it stands on the seat's top and rides nothing. */
    static boolean inUplinkSeat(LivingEntity wearer) {
        return wearer instanceof BodyHost host && host.role() == HostRole.MIRROR;
    }

    private BodyLook.Pose pose(LivingEntity wearer) {
        Motion motion = motions.computeIfAbsent(wearer.getId(), id -> new Motion());
        int tick = tick(wearer);
        if (motion.tick != tick) {
            Vec3 step = wearer.position().subtract(wearer.xo, wearer.yo, wearer.zo);
            motion.previousSpeed = motion.speed;
            motion.speed = step.length();
            motion.tick = tick;
            float yaw = wearer instanceof net.minecraft.world.entity.player.Player player ? com.voidreclaimer.body.BodyTurning.of(player).yaw() : wearer.getYRot();
            BodyLook.Pose now = BodyLook.pose(motion.speed, motion.previousSpeed, lowPower(wearer),
                    BodyLook.forward(step.x, step.z, yaw), BodyLook.lateral(step.x, step.z, yaw), thrusting(wearer), walking(wearer), wearer.isSprinting());
            if (now != motion.pose && (tick >= motion.heldUntil || now == BodyLook.Pose.LOW_POWER)) {
                motion.pose = now;
                motion.heldUntil = tick + HOLD_TICKS;
            } else if (now == motion.pose) {
                motion.heldUntil = tick + HOLD_TICKS;
            }
        }
        if (motion.pose != BodyLook.Pose.IDLE) {
            motion.idleSince = -1;
        } else if (motion.idleSince < 0) {
            motion.idleSince = tick;
        }
        return motion.pose;
    }

    /** How long the body has been idle, in ticks (0 when it is not). */
    private long idleTicks(LivingEntity wearer) {
        Motion motion = motions.get(wearer.getId());
        return motion == null || motion.idleSince < 0 ? 0 : Math.max(0, tick(wearer) - motion.idleSince);
    }

    /** A player on their energy; a host with nobody in it is asleep, unless it stands for a player who is only away. */
    static boolean lowPower(LivingEntity wearer) {
        if (wearer instanceof BodyHost host) {
            return host.role().dormant();
        }
        return wearer instanceof Player player && !Energy.canPowerSystems(player);
    }

    /**
     * Whether the wearer is walking: on the ground and going somewhere by their own legs. For the local player a movement key says so, so a body
     * standing still on a moving deck is not walking; another player's steady motion on the ground counts.
     */
    private static boolean walking(LivingEntity wearer) {
        if (!wearer.onGround()) {
            return false;
        }
        if (wearer instanceof net.minecraft.client.player.LocalPlayer local) {
            // Vanilla's movement keys while the thrusters are off (a walker's own legs), the flight keys otherwise.
            FlightInput flight = local.getData(ModAttachments.FLIGHT_INPUT);
            return local.input.forwardImpulse != 0 || local.input.leftImpulse != 0 || flight.forwardAxis() != 0 || flight.strafeAxis() != 0;
        }
        return true;
    }

    /** The local player's held keys; other players' input isn't known here, so their steady motion counts as thrust. Hosts have no keys. */
    private static boolean thrusting(LivingEntity wearer) {
        return wearer instanceof Player player && (!player.isLocalPlayer() || player.getData(ModAttachments.FLIGHT_INPUT).isThrusting());
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public double getTick(Object entity) {
        return entity instanceof Entity e ? tick(e) : 0;
    }

    /** The wearer's time ({@link WearerClock}): what the poses are held by and what GeckoLib runs the animations on. */
    int tick(Entity wearer) {
        return clock.at(wearer, wearer.getId(), wearer.tickCount);
    }
}
