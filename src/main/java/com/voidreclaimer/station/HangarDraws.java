package com.voidreclaimer.station;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.ship.motion.ShipKeeper;
import com.voidreclaimer.ship.motion.ShipKinematics;
import com.voidreclaimer.ship.motion.ShipHistory;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelObserver;
import dev.ryanhcode.sable.platform.SableEventPlatform;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * The ships hangar pads draw in, and those they have just let go, per level: a step of the ship layer ({@code ship/motion/ShipLayer}, after
 * the Repair Bays' hold, before the speed limit). Each physics step a ship on its way in is given the speed and spin its way in asks for
 * ({@link HangarRules#way}), on top of the carrier's own at that place, by no more than {@link #PULL} at once, so it comes in gently on a
 * carrier that flies and turns too. A ship let go gets the carrier's speed and the pad's push, once. Kept while the level is loaded, never
 * saved: a pad that loads with a ship over it looks at it afresh.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class HangarDraws {
    /** The most a ship's speed is changed on its way in, in blocks a second squared, and its spin, in radians a second squared. */
    static final double PULL = 8.0;
    static final double TWIST = 4.0;
    /** Ticks a push waits for its ship's body before it is forgotten. */
    private static final int PUSH_TICKS = 40;

    /** A ship on its way in: the pad's working cradle, the carrier, and where it is to rest. */
    static final class Draw {
        final HangarCradleBlockEntity cradle;
        final UUID carrier;
        final HangarRules.Berth berth;
        final Direction facing;
        final double longest;
        final long since;
        int pushTicks;
        private boolean linedUp;
        private boolean arrived;

        Draw(HangarCradleBlockEntity cradle, UUID carrier, HangarRules.Berth berth, Direction facing, double longest, long since) {
            this.cradle = cradle;
            this.carrier = carrier;
            this.berth = berth;
            this.facing = facing;
            this.longest = longest;
            this.since = since;
        }

        /** Whether the ship lies in its berth, so it can be docked. */
        boolean arrived() {
            return arrived;
        }
    }

    /** A ship let go: pushed off {@code carrier} the way {@code facing} points in its frame. */
    private record Push(UUID carrier, Direction facing, long since) {}

    private static final Map<LevelAccessor, Map<UUID, Draw>> DRAWS = new ConcurrentHashMap<>();
    private static final Map<LevelAccessor, Map<UUID, Push>> PUSHES = new ConcurrentHashMap<>();

    private HangarDraws() {}

    static void start(ServerLevel level, UUID ship, Draw draw) {
        DRAWS.computeIfAbsent(level, key -> new ConcurrentHashMap<>()).put(ship, draw);
    }

    /** {@code cradle} draws {@code ship} no more; it goes on as it moves. */
    static void stop(Level level, UUID ship, HangarCradleBlockEntity cradle) {
        Map<UUID, Draw> draws = DRAWS.get(level);
        if (draws != null) {
            draws.computeIfPresent(ship, (id, draw) -> draw.cradle == cradle ? null : draw);
        }
    }

    /** How the ship is being drawn in, or null when no pad draws it. */
    @Nullable
    static Draw of(Level level, UUID ship) {
        Map<UUID, Draw> draws = DRAWS.get(level);
        return draws == null ? null : draws.get(ship);
    }

    /** Whether a hangar pad draws {@code ship} in now: its Helms leave their thrusters alone meanwhile. */
    public static boolean isDrawn(Level level, UUID ship) {
        return of(level, ship) != null;
    }

    /** {@code ship}, just let go, leaves {@code carrier} at the pad's push at its first physics step. */
    static void push(ServerLevel level, UUID ship, UUID carrier, Direction facing) {
        PUSHES.computeIfAbsent(level, key -> new ConcurrentHashMap<>()).put(ship, new Push(carrier, facing, level.getGameTime()));
    }

    /** How fast {@code carrier} goes at {@code point}, a place in the world, its spin counted, in blocks a second. */
    static Vec3 speedAt(ServerSubLevel carrier, Vec3 point) {
        RigidBodyHandle body = RigidBodyHandle.of(carrier);
        return body == null || !body.isValid() ? Vec3.ZERO
                : ShipKinematics.pointVelocity(vec(body.getLinearVelocity(new Vector3d())), vec(body.getAngularVelocity(new Vector3d())), ShipHistory.centreOfMass(carrier), point);
    }

    /** One physics step of {@code seconds} for {@code ship} (from {@code ShipLayer}, after the Repair Bays' hold and before the speed limit). */
    public static void step(ServerLevel level, ServerSubLevel ship, RigidBodyHandle handle, double seconds) {
        Map<UUID, Push> pushes = PUSHES.get(level);
        Push push = pushes == null ? null : pushes.remove(ship.getUniqueId());
        if (push != null && level.getGameTime() - push.since() <= PUSH_TICKS && Holds.ship(level, push.carrier()) instanceof ServerSubLevel carrier) {
            Vec3 out = turned(carrier, Vec3.atLowerCornerOf(push.facing().getNormal()).scale(Config.HANGAR_PUSH_SPEED.get()));
            Vec3 wanted = speedAt(carrier, ShipHistory.centreOfMass(ship)).add(out);
            handle.addLinearAndAngularVelocity(joml(wanted).sub(handle.getLinearVelocity(new Vector3d())),
                    spinOf(carrier).sub(handle.getAngularVelocity(new Vector3d())));
            return;
        }
        Draw draw = of(level, ship.getUniqueId());
        if (draw == null || draw.cradle.isRemoved() || ship.getMassTracker() == null || !(Holds.ship(level, draw.carrier) instanceof ServerSubLevel carrier)) {
            return;
        }
        var heavy = ship.getMassTracker().getCenterOfMass();
        Vec3 centre = ShipHistory.centreOfMass(ship);
        Vec3 off = draw.berth.rest(new Vec3(heavy.x(), heavy.y(), heavy.z())).subtract(carrier.logicalPose().transformPositionInverse(centre));
        HangarRules.Way way = HangarRules.way(off, lies(carrier, ship), draw.berth.turn(), draw.facing, draw.longest, draw.linedUp, Config.HANGAR_DRAW_SPEED.get());
        draw.linedUp = way.linedUp();
        draw.arrived = way.arrived();
        Vector3d speed = joml(speedAt(carrier, centre).add(turned(carrier, way.linear()))).sub(handle.getLinearVelocity(new Vector3d()));
        Vector3d spin = spinOf(carrier).add(joml(turned(carrier, way.angular()))).sub(handle.getAngularVelocity(new Vector3d()));
        handle.addLinearAndAngularVelocity(most(speed, PULL * seconds), most(spin, TWIST * seconds));
        // Slowed on purpose: the keeper would otherwise give a slow ship its speeds back.
        ShipKeeper.letRest(ship, true, true);
    }

    /** How {@code ship} lies in {@code carrier}'s frame. */
    static Quaterniond lies(ServerSubLevel carrier, ServerSubLevel ship) {
        return new Quaterniond(carrier.logicalPose().orientation()).conjugate().mul(new Quaterniond(ship.logicalPose().orientation()));
    }

    static Vector3d spinOf(ServerSubLevel ship) {
        RigidBodyHandle body = RigidBodyHandle.of(ship);
        return body == null || !body.isValid() ? new Vector3d() : new Vector3d(body.getAngularVelocity(new Vector3d()));
    }

    /** A way in {@code carrier}'s frame, as the world has it. */
    private static Vec3 turned(ServerSubLevel carrier, Vec3 way) {
        return vec(new Quaterniond(carrier.logicalPose().orientation()).transform(joml(way)));
    }

    private static Vector3d most(Vector3d change, double most) {
        double length = change.length();
        return length <= most ? change : change.mul(most / length);
    }

    private static Vector3d joml(Vec3 v) {
        return new Vector3d(v.x, v.y, v.z);
    }

    private static Vec3 vec(org.joml.Vector3dc v) {
        return new Vec3(v.x(), v.y(), v.z());
    }

    /** Called when the mod is constructed: a ship removed or unloaded, or docked, is drawn no more. */
    public static void init() {
        SableEventPlatform.INSTANCE.onSubLevelContainerReady((level, container) -> {
            if (level instanceof ServerLevel server) {
                container.addObserver(new SubLevelObserver() {
                    @Override
                    public void onSubLevelRemoved(SubLevel ship, SubLevelRemovalReason reason) {
                        for (var kept : java.util.List.of(DRAWS, PUSHES)) {
                            if (kept.get(server) instanceof Map<?, ?> ships) {
                                ships.remove(ship.getUniqueId());
                            }
                        }
                    }
                });
            }
        });
    }

    @SubscribeEvent
    static void onLevelUnload(LevelEvent.Unload event) {
        DRAWS.remove(event.getLevel());
        PUSHES.remove(event.getLevel());
    }
}
