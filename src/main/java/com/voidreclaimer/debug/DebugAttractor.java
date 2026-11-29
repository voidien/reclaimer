package com.voidreclaimer.debug;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.network.DebugAttractorPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.space.OrbitMath;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3d;

/**
 * A test black hole for trying orbits before the real ones are built (the owner's ask of 2026-11-08; the real ones come after
 * Station Anchor A2, `docs/design/plans.md`). One point in a level that pulls ships, as a step of the ship layer, with the strength the
 * planned black holes will have for its edge radius ({@link OrbitMath}), drawn on clients with the Interstellar look
 * ({@code client/render/DebugBlackHole}, drawn by {@code BlackHoleLook}). It pulls ships only: no bodies, no edge, no danger. Kept with the level until cleared, so an
 * orbit survives a restart. Set by {@code debug attractor} and the orbit scene.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class DebugAttractor {
    /** A pull's centre and its edge radius, in blocks. */
    public record Attractor(Vec3 centre, double edge) {
        public static final Codec<Attractor> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Vec3.CODEC.fieldOf("centre").forGetter(Attractor::centre),
                Codec.DOUBLE.fieldOf("edge").forGetter(Attractor::edge)).apply(instance, Attractor::new));

        public double strength() {
            return OrbitMath.strength(edge);
        }

        public double reach() {
            return OrbitMath.REACH * edge;
        }
    }

    /** Ships to send off at a speed once Sable has made their bodies: a new ship has none until its next physics step. */
    private static final Map<UUID, Vec3> LAUNCHES = new ConcurrentHashMap<>();

    private DebugAttractor() {}

    @Nullable
    public static Attractor of(ServerLevel level) {
        List<Attractor> all = level.getData(ModAttachments.DEBUG_ATTRACTOR);
        return all.isEmpty() ? null : all.get(0);
    }

    /** Sets or clears the level's attractor and tells everyone there. */
    public static void set(ServerLevel level, @Nullable Attractor attractor) {
        level.setData(ModAttachments.DEBUG_ATTRACTOR, attractor == null ? List.of() : List.of(attractor));
        PacketDistributor.sendToPlayersInDimension(level, payload(attractor));
    }

    /** {@code debug attractor here <edge>}: a test black hole at the player's feet, in the level they are in. */
    public static int here(CommandSourceStack source, double edge) {
        Attractor attractor = new Attractor(source.getPosition(), edge);
        set(source.getLevel(), attractor);
        source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "A test black hole, edge %.0f, pulls vessels up to %.0f blocks out; a circular orbit 60 out goes %.2f blocks a second. Clear it with debug attractor clear",
                edge, attractor.reach(), OrbitMath.circularSpeed(attractor.strength(), 60))), true);
        return 1;
    }

    /** {@code debug attractor clear}. */
    public static int clear(CommandSourceStack source) {
        boolean had = of(source.getLevel()) != null;
        set(source.getLevel(), null);
        source.sendSuccess(() -> Component.literal(had ? "Test black hole cleared" : "There was no test black hole here"), true);
        return had ? 1 : 0;
    }

    /** {@code debug attractor}: where this level's test black hole is. */
    public static int show(CommandSourceStack source) {
        Attractor attractor = of(source.getLevel());
        if (attractor == null) {
            source.sendSuccess(() -> Component.literal("No test black hole here; set one with debug attractor here <edge>"), false);
            return 0;
        }
        Vec3 c = attractor.centre();
        source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "Test black hole at %.1f %.1f %.1f, edge %.0f, strength %.0f, reach %.0f, %.0f blocks from you",
                c.x, c.y, c.z, attractor.edge(), attractor.strength(), attractor.reach(), c.distanceTo(source.getPosition()))), false);
        return 1;
    }

    /** Sends {@code ship} off at {@code velocity} (blocks a second, the world's axes) once its body is made. */
    public static void launch(ServerSubLevel ship, Vec3 velocity) {
        LAUNCHES.put(ship.getUniqueId(), velocity);
    }

    /**
     * A step of the ship layer: a pending launch, then the pull toward the level's attractor over the step's {@code seconds}. Gives the
     * pull's change in speed, in blocks a second, which the ship's blocks don't feel ({@code ship/motion/ShipG}); a launch is a speed given on purpose, so {@code ShipSpeed.set} has the reading leave it out too.
     */
    public static Vec3 pull(ServerLevel level, ServerSubLevel ship, RigidBodyHandle handle, double seconds) {
        Vec3 launch = LAUNCHES.remove(ship.getUniqueId());
        if (launch != null) {
            ShipSpeed.set(ship, launch);
        }
        Attractor attractor = of(level);
        if (attractor == null) {
            return Vec3.ZERO;
        }
        Vector3d at = ship.logicalPose().position();
        Vec3 change = OrbitMath.pull(attractor.centre(), new Vec3(at.x, at.y, at.z), attractor.strength(), attractor.reach(), seconds);
        if (change != Vec3.ZERO) {
            handle.addLinearAndAngularVelocity(new Vector3d(change.x, change.y, change.z), new Vector3d());
        }
        return change;
    }

    private static DebugAttractorPayload payload(@Nullable Attractor attractor) {
        return attractor == null ? DebugAttractorPayload.NONE
                : new DebugAttractorPayload(true, attractor.centre().x, attractor.centre().y, attractor.centre().z, (float) attractor.edge());
    }

    private static void tell(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, payload(of(player.serverLevel())));
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            tell(player);
        }
    }

    @SubscribeEvent
    static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            tell(player);
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        LAUNCHES.clear();
    }
}
