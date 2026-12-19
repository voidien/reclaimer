package com.voidreclaimer.ship;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blockwear.BlockWear;
import com.voidreclaimer.body.CrashRules;
import com.voidreclaimer.earth.ShipPortalTravel;
import com.voidreclaimer.network.ClosingWarningPayload;
import com.voidreclaimer.ship.motion.ShipCatchUp;
import com.voidreclaimer.station.SensorRay;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.mixinterface.clip_overwrite.ClipContextExtension;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3d;

/**
 * The collision warning (crash damage PR 4; the owner's answer of 2026-12-18, `docs/design/ships-and-stations.md`, "Crash damage: the
 * feel, the warning and the Repair Bay"): every {@link #EVERY} ticks a piloted vessel looks ahead along its motion, and when it would
 * meet something faster than the softer of the two blocks breaks ({@link CrashRules#speedFor}), everyone aboard is told the time to
 * impact ({@link ClosingWarningPayload}); the client sounds the alarm under three seconds. The look is its own, not the fast-ship sweep's:
 * one clip from each point of a 3 x 3 x 3 lattice in the vessel's box along its motion, past its own blocks, to {@link ClosingMath#reach},
 * never into an unloaded chunk; a hit counts only where a clip back along the way meets the vessel's own hull, which gives the gap and the
 * vessel's block that would meet it. It assumes what is ahead stands still, and the vessel keeps its speed: a vessel braking hard is warned
 * early.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ClosingWarning {
    private ClosingWarning() {}

    /** Ticks between looks. */
    public static final int EVERY = 5;
    /** Points of the lattice a side. */
    static final int LATTICE = 3;

    /** What a vessel's look found: seconds to impact, the closing speed and the speed that breaks the softer block. */
    public record Closing(double seconds, double closing, double breakSpeed, String met) {}

    /** A look and the server tick it was made in. */
    private record Looked(int tick, @Nullable Closing closing) {}

    /** This tick's looks, so the pilots' warning and the computers' (and a script asking) share one. */
    private static final Map<UUID, Looked> LOOKED = new HashMap<>();

    /** {@link #look}, made at most once a server tick for a vessel. */
    @Nullable
    public static Closing lookOnce(ServerLevel level, ServerSubLevel ship) {
        int tick = level.getServer().getTickCount();
        Looked looked = LOOKED.get(ship.getUniqueId());
        if (looked == null || looked.tick() != tick) {
            if (LOOKED.size() > 256) {
                LOOKED.values().removeIf(old -> old.tick() != tick);
            }
            looked = new Looked(tick, look(level, ship));
            LOOKED.put(ship.getUniqueId(), looked);
        }
        return looked.closing();
    }

    /** The vessels warned at their last look, so the end of a warning is told once. */
    private static final Map<UUID, ServerSubLevel> WARNED = new HashMap<>();

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        CrashTripwire.guard(event.getServer(), "ClosingWarning tick", () -> tick(event));
    }

    private static void tick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % EVERY != 0) {
            return;
        }
        Map<UUID, ServerSubLevel> piloted = new LinkedHashMap<>();
        Map<UUID, ServerLevel> levels = new HashMap<>();
        for (ServerLevel level : event.getServer().getAllLevels()) {
            for (ServerPlayer player : level.players()) {
                if (player.getVehicle() instanceof HelmSeat seat) {
                    ServerSubLevel ship = Ships.shipAt(level, seat.helmPos());
                    if (ship != null) {
                        piloted.put(ship.getUniqueId(), ship);
                        levels.put(ship.getUniqueId(), level);
                    }
                }
            }
        }
        Map<UUID, ServerSubLevel> warned = new HashMap<>();
        for (Map.Entry<UUID, ServerSubLevel> entry : piloted.entrySet()) {
            ServerLevel level = levels.get(entry.getKey());
            Closing closing = lookOnce(level, entry.getValue());
            if (closing != null && ClosingMath.warns(closing.closing(), closing.breakSpeed(), closing.seconds())) {
                warned.put(entry.getKey(), entry.getValue());
                tell(level, entry.getValue(), new ClosingWarningPayload((float) closing.seconds(), (float) closing.closing()));
            }
        }
        for (Map.Entry<UUID, ServerSubLevel> entry : WARNED.entrySet()) {
            ServerSubLevel ship = entry.getValue();
            if (!warned.containsKey(entry.getKey()) && !ship.isRemoved() && ship.getLevel() instanceof ServerLevel level) {
                tell(level, ship, ClosingWarningPayload.CLEAR);
            }
        }
        WARNED.clear();
        WARNED.putAll(warned);
    }

    private static void tell(ServerLevel level, ServerSubLevel ship, ClosingWarningPayload payload) {
        for (ServerPlayer player : ShipPortalTravel.crewOf(level, ship)) {
            PacketDistributor.sendToPlayer(player, payload);
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        WARNED.clear();
        LOOKED.clear();
    }

    /**
     * What {@code ship} would meet first along its motion, within its look ahead, or null when nothing (or it goes no faster than the
     * safe speed, under which a hit breaks nothing). Public for the tests and the CC method to come.
     */
    @Nullable
    public static Closing look(ServerLevel level, ServerSubLevel ship) {
        RigidBodyHandle body = RigidBodyHandle.of(ship);
        if (ship.isRemoved() || body == null || !body.isValid()) {
            return null;
        }
        Vector3d v = body.getLinearVelocity(new Vector3d());
        double speed = v.length();
        double safe = Config.CRASH_SAFE_SPEED.get();
        if (speed <= safe) {
            return null;
        }
        Vec3 dir = new Vec3(v.x / speed, v.y / speed, v.z / speed);
        double reach = ClosingMath.reach(speed);
        AABB box = ShipCatchUp.box(ship);
        double back = Math.sqrt(box.getXsize() * box.getXsize() + box.getYsize() * box.getYsize() + box.getZsize() * box.getZsize());
        double gap = Double.POSITIVE_INFINITY;
        BlockState ours = null;
        BlockState theirs = null;
        BlockPos oursAt = null;
        BlockPos theirsAt = null;
        for (int i = 0; i < LATTICE; i++) {
            for (int j = 0; j < LATTICE; j++) {
                for (int k = 0; k < LATTICE; k++) {
                    Vec3 from = new Vec3(lerp(box.minX, box.maxX, i), lerp(box.minY, box.maxY, j), lerp(box.minZ, box.maxZ, k));
                    double end = SensorRay.loadedReach(from, dir, reach, (cx, cz) -> level.getChunkSource().hasChunk(cx, cz));
                    if (end <= 0.0) {
                        continue;
                    }
                    ClipContext ahead = new ClipContext(from, from.add(dir.scale(end)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                            CollisionContext.empty());
                    ((ClipContextExtension) (Object) ahead).sable$setIgnoredSubLevel(ship);
                    BlockHitResult met = level.clip(ahead);
                    if (met.getType() != HitResult.Type.BLOCK) {
                        continue;
                    }
                    Vec3 at = world(level, met);
                    // Back along the way, the vessel's own blocks only: the hull that would meet it, if any does along this line.
                    ClipContext home = new ClipContext(at, at.subtract(dir.scale(at.distanceTo(from) + back)), ClipContext.Block.COLLIDER,
                            ClipContext.Fluid.NONE, CollisionContext.empty());
                    ((ClipContextExtension) (Object) home).sable$setIgnoreMainLevel(true);
                    ((ClipContextExtension) (Object) home).sable$setSubLevelIgnoring(other -> other != ship);
                    BlockHitResult own = level.clip(home);
                    if (own.getType() != HitResult.Type.BLOCK) {
                        continue;
                    }
                    double between = world(level, own).distanceTo(at);
                    if (between < gap) {
                        gap = between;
                        oursAt = own.getBlockPos();
                        theirsAt = met.getBlockPos();
                        ours = level.getBlockState(oursAt);
                        theirs = level.getBlockState(theirsAt);
                    }
                }
            }
        }
        if (ours == null) {
            return null;
        }
        double mass = ship.getMassTracker() == null ? ShipCrash.NO_MASS : ship.getMassTracker().getMass();
        double softer = Math.min(hardness(level, oursAt, ours), hardness(level, theirsAt, theirs));
        double breakSpeed = softer == Double.POSITIVE_INFINITY ? Double.POSITIVE_INFINITY : CrashRules.speedFor(softer, mass, safe);
        String met = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(theirs.getBlock()).toString();
        return new Closing(ClosingMath.secondsTo(gap, speed), speed, breakSpeed, met);
    }

    /** A block's hardness to a crash; one no crash breaks counts as infinitely hard. */
    private static double hardness(ServerLevel level, BlockPos pos, BlockState state) {
        float destroy = state.getDestroySpeed(level, pos);
        return destroy < 0f ? Double.POSITIVE_INFINITY : BlockWear.crashHardness(state, destroy);
    }

    /** Where a clip met a block, in the world: a vessel's hit comes back in its plot's coordinates. */
    private static Vec3 world(ServerLevel level, BlockHitResult hit) {
        SubLevel on = Ships.shipAt(level, hit.getBlockPos());
        return on == null ? hit.getLocation() : on.logicalPose().transformPosition(hit.getLocation());
    }

    private static double lerp(double min, double max, int step) {
        // Kept a hair inside the box, so a point on its face is not on the face of a block ahead.
        double inset = Math.min(0.05, (max - min) / 4.0);
        return min + inset + (max - min - 2.0 * inset) * step / (LATTICE - 1);
    }
}
