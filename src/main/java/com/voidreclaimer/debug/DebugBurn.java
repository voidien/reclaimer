package com.voidreclaimer.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.BlackHolePull;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.space.OrbitMath;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3d;

/**
 * {@code debug burn [ship]} and {@code debug burn off} (the owner's Build it on idea n1210u-idea-debug-burn): {@link OrbitBurn}, which
 * takes the launch scene's deck into orbit, armed on any vessel, the named one or else the one nearest, round what pulls it (the real
 * black hole whose reach it is in, else the test black hole). The burn keeps the way the vessel already goes round, is capped at a
 * Drone's thrust and ends by itself; the one who armed it is told how it ended. Kept only while the server runs; nothing is saved.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class DebugBurn {
    /** Who armed each burn by command, told when it ends. */
    private static final Map<UUID, Armed> ARMED = new ConcurrentHashMap<>();

    private record Armed(ServerLevel level, String name, CommandSourceStack source) {}

    /** What pulls a vessel: its centre, GM and how it is named. */
    public record Pull(Vec3 centre, double gm, String about) {}

    private DebugBurn() {}

    /** What pulls a vessel at {@code at}: the real black hole whose reach it is in, else the test black hole if in its reach, else null. */
    @Nullable
    public static Pull pullAt(ServerLevel level, Vec3 at) {
        BlackHoles.Hole hole = BlackHolePull.nearest(level, at.x, at.z);
        if (hole != null && hole.centre().distanceTo(at) <= hole.reach()) {
            return new Pull(hole.centre(), hole.strength(), "the " + hole.kindId().getPath() + " black hole");
        }
        DebugAttractor.Attractor attractor = DebugAttractor.of(level);
        if (attractor != null && attractor.centre().distanceTo(at) <= attractor.reach()) {
            return new Pull(attractor.centre(), attractor.strength(), "the test black hole");
        }
        return null;
    }

    /** {@code debug burn [ship]}: arms a burn on the vessel named {@code name} (null: the one nearest the source). */
    public static int start(CommandSourceStack source, @Nullable String name) {
        ServerLevel level = source.getLevel();
        ServerSubLevel ship = find(level, source.getPosition(), name);
        if (ship == null) {
            source.sendFailure(Component.literal(name == null ? "No vessel loaded in this level" : "No loaded vessel named " + name));
            return 0;
        }
        String label = ShipSpeed.vessel(ship.getName(), ship.getUniqueId());
        Vector3d at = ship.logicalPose().position();
        Vec3 here = new Vec3(at.x, at.y, at.z);
        Pull pull = pullAt(level, here);
        if (pull == null) {
            source.sendFailure(Component.literal(label + " is in the reach of no black hole, real or test: nothing to orbit"));
            return 0;
        }
        double r = pull.centre().distanceTo(here);
        double circular = OrbitMath.circularSpeed(pull.gm(), r);
        double gravity = pull.gm() / (r * r);
        OrbitBurn.arm(ship, pull.centre(), pull.gm(), OrbitBurn.CAP);
        ARMED.put(ship.getUniqueId(), new Armed(level, label, source));
        String warn = gravity >= OrbitBurn.CAP ? String.format(Locale.ROOT, "; the pull here, %.1f b/s², beats the cap: it will not hold", gravity) : "";
        source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "%s burns toward a circle of %.1f blocks round %s at %.2f b/s, the way it goes round (anticlockwise from above if at rest), "
                        + "at most %.0f b/s², done within %.2f b/s or after %.0f s%s. debug burn off stops it; debug orbit reads it",
                label, r, pull.about(), circular, OrbitBurn.CAP, OrbitBurn.CUT_OFF, OrbitBurn.MOST_SECONDS, warn)), false);
        return 1;
    }

    /** {@code debug burn off}: stops every burn armed by this command, saying so for each. */
    public static int off(CommandSourceStack source) {
        int had = 0;
        for (UUID ship : List.copyOf(ARMED.keySet())) {
            Armed armed = ARMED.remove(ship);
            if (armed != null && OrbitBurn.burning(ship)) {
                OrbitBurn.forget(ship);
                had++;
                source.sendSuccess(() -> Component.literal(armed.name() + ": burn stopped"), false);
            }
        }
        if (had == 0) {
            source.sendSuccess(() -> Component.literal("No burn of debug burn is running"), false);
        }
        return had;
    }

    @Nullable
    private static ServerSubLevel find(ServerLevel level, Vec3 from, @Nullable String name) {
        if (name == null) {
            return ShipSpeed.nearest(level, from).orElse(null);
        }
        List<ServerSubLevel> ships = new ArrayList<>();
        for (var sub : SubLevelContainer.getContainer(level).getAllSubLevels()) {
            if (sub instanceof ServerSubLevel ship && !ship.isRemoved() && name.equals(ship.getName())) {
                ships.add(ship);
            }
        }
        return ships.stream().min(Comparator.comparingDouble(ship -> {
            Vector3d at = ship.logicalPose().position();
            return from.distanceToSqr(at.x, at.y, at.z);
        })).orElse(null);
    }

    /** Tells whoever armed a burn how it ended: in orbit, given up, or its vessel gone. */
    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        if (ARMED.isEmpty()) {
            return;
        }
        for (Map.Entry<UUID, Armed> entry : List.copyOf(ARMED.entrySet())) {
            UUID id = entry.getKey();
            Armed armed = entry.getValue();
            if (OrbitBurn.burning(id)) {
                continue;
            }
            ARMED.remove(id);
            OrbitBurn.Ended ended = OrbitBurn.ended(id);
            var sub = SubLevelContainer.getContainer(armed.level()).getSubLevel(id);
            if (ended == null || !(sub instanceof ServerSubLevel ship) || ship.isRemoved()) {
                armed.source().sendSuccess(() -> Component.literal(armed.name() + ": its burn ended with the vessel gone"), false);
                continue;
            }
            Vector3d at = ship.logicalPose().position();
            RigidBodyHandle handle = RigidBodyHandle.of(ship);
            double speed = handle == null ? 0 : handle.getLinearVelocity(new Vector3d()).length();
            Pull pull = pullAt(armed.level(), new Vec3(at.x, at.y, at.z));
            String where = pull == null ? "out of every reach" : String.format(Locale.ROOT, "%.1f blocks out round %s, at %.2f b/s of the circle's %.2f",
                    pull.centre().distanceTo(new Vec3(at.x, at.y, at.z)), pull.about(), speed,
                    OrbitMath.circularSpeed(pull.gm(), pull.centre().distanceTo(new Vec3(at.x, at.y, at.z))));
            String line = String.format(Locale.ROOT, "%s: %s after %.2f s of burning, %s", armed.name(),
                    ended.reached() ? "in orbit" : "gave up", ended.seconds(), where);
            VoidReclaimer.LOGGER.info("Debug burn: {}", line);
            armed.source().sendSuccess(() -> Component.literal(line), false);
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        ARMED.clear();
    }
}
