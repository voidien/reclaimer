package com.voidreclaimer.space;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.network.ShipSpinsPayload;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Gravity sync PR 3 of 3 (i084): the server sends each player the spin of every vessel near it that turns fast enough to throw things
 * ({@link SpinGravity}), with the point it turns on, in its own blocks. A client read a vessel's spin from the poses it had seen over the
 * last 20 ticks ({@code ShipMotion.spin}), so while a spin changed its weight lagged the server's by up to a second; with the server's
 * spin it lags by a tick and the trip. A vessel is sent whose bounds come within {@link #NEAR} blocks of the player and that turns faster
 * than half the threshold ({@link #turnsEnough}), so one spinning up is sent before it pulls; any other the client takes as still.
 * One already sent is kept until it is {@link #KEEP} blocks further off or turns slower than {@link #KEPT_SHARE} of the threshold, so a
 * player on the edge, or a pilot holding a turn near the line, is not sent the list each time it crosses. Spin gravity is felt only in
 * deep space, so in any other dimension a player is sent one empty list and nothing is looked for. Sent again when that set changes,
 * when a spin or a centre {@link #differs} from what was sent, on a change of dimension, and once when a player first comes, so its
 * game goes by the server's from the start.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class SpinSync {
    /** How far past a vessel's bounds a player is still sent its spin: as far as the fields ({@link GravitySync#NEAR}). */
    public static final double NEAR = GravitySync.NEAR;

    /** How much further a vessel already sent is still sent, as the fields' ({@link GravitySync#KEEP}). */
    public static final double KEEP = GravitySync.KEEP;

    /** A vessel is first sent above half the spin threshold, and kept while above this share of it. */
    public static final double FIRST_SHARE = 0.5;

    /** A vessel already sent is kept while it turns faster than this share of the spin threshold. */
    public static final double KEPT_SHARE = 0.4;

    /** A spin is sent again once it has moved this far from the one sent, in radians a second, or {@link #SHARE} of it if more. */
    public static final double LEAST_CHANGE = 0.002;

    /** A spin is sent again once it has moved this share of the one sent: half a percent, a percent of the pull. */
    public static final double SHARE = 0.005;

    /** A centre is sent again once it has moved this far in the vessel's blocks, as a block is built or broken. */
    public static final double CENTRE_CHANGE = 0.01;

    /**
     * A vessel's spin as sent.
     *
     * @param spin   how it turns in the world, radians a second about each axis (Sable's own)
     * @param centre the point it turns on, its centre of mass, in its own blocks
     */
    public record Spin(UUID ship, Vec3 spin, Vec3 centre) {
        public static final StreamCodec<ByteBuf, Spin> STREAM_CODEC = StreamCodec.of(Spin::write, Spin::read);

        private static void write(ByteBuf buf, Spin sent) {
            UUIDUtil.STREAM_CODEC.encode(buf, sent.ship);
            vec(buf, sent.spin);
            vec(buf, sent.centre);
        }

        private static Spin read(ByteBuf buf) {
            return new Spin(UUIDUtil.STREAM_CODEC.decode(buf), vec(buf), vec(buf));
        }

        private static void vec(ByteBuf buf, Vec3 v) {
            buf.writeDouble(v.x);
            buf.writeDouble(v.y);
            buf.writeDouble(v.z);
        }

        private static Vec3 vec(ByteBuf buf) {
            return new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        }
    }

    /** What a player was last sent, and in which dimension. */
    private record Told(ResourceKey<Level> dimension, Map<UUID, Spin> spins) {}

    /** What each player was last sent. Server thread only. */
    private static final Map<UUID, Told> TOLD = new HashMap<>();

    private SpinSync() {}

    /**
     * Whether a vessel turning at {@code rate} radians a second is sent: faster than half the spin gravity threshold, or than
     * {@link #KEPT_SHARE} of it for one already sent ({@code kept}).
     */
    static boolean turnsEnough(double rate, double threshold, boolean kept) {
        return rate > Math.max(0.0, threshold) * (kept ? KEPT_SHARE : FIRST_SHARE);
    }

    /**
     * Whether a vessel is sent: one within {@link #NEAR} blocks ({@code close}), or one already sent ({@code kept}) still within
     * {@link #KEEP} more, that {@link #turnsEnough}.
     */
    static boolean sends(boolean close, boolean kept, double rate, double threshold) {
        return (close || kept) && turnsEnough(rate, threshold, kept);
    }

    /** Whether {@code now} has moved far enough from {@code was}, the one sent, to send again. */
    static boolean differs(Spin was, Spin now) {
        double moved = now.spin().distanceTo(was.spin());
        return moved > Math.max(LEAST_CHANGE, SHARE * was.spin().length()) || now.centre().distanceTo(was.centre()) > CENTRE_CHANGE;
    }

    /**
     * Whether a player last sent {@code was} in {@code wasDimension} (both null when it was never sent any) is to be sent {@code now} in
     * {@code here}: the first time, in another dimension, when other vessels are in it, or when one of them {@link #differs}.
     */
    static <D> boolean needsSending(@Nullable D wasDimension, @Nullable Map<UUID, Spin> was, D here, Map<UUID, Spin> now) {
        if (was == null || !here.equals(wasDimension) || !was.keySet().equals(now.keySet())) {
            return true;
        }
        for (Spin spin : now.values()) {
            if (differs(was.get(spin.ship()), spin)) {
                return true;
            }
        }
        return false;
    }

    /**
     * The vessels near {@code player} turning enough to send ({@link #sends}), each with its spin and centre as the server has them;
     * those in {@code kept} were sent last time. None outside deep space, where spin gravity is not felt.
     */
    public static Map<UUID, Spin> near(ServerPlayer player, Set<UUID> kept) {
        if (!ModDimensions.isDeepSpace(player.level())) {
            return Map.of();
        }
        double threshold = Config.SPIN_GRAVITY_THRESHOLD.get();
        List<SubLevelAccess> within = intersecting(player, NEAR);
        Set<UUID> close = new HashSet<>();
        within.forEach(access -> close.add(access.getUniqueId()));
        Map<UUID, Spin> out = new LinkedHashMap<>();
        for (SubLevelAccess access : kept.isEmpty() ? within : intersecting(player, NEAR + KEEP)) {
            UUID id = access.getUniqueId();
            boolean wasSent = kept.contains(id);
            if (!close.contains(id) && !wasSent) {
                continue;
            }
            Spin spin = access instanceof ServerSubLevel ship ? of(ship) : null;
            if (spin != null && sends(close.contains(id), wasSent, spin.spin().length(), threshold)) {
                out.put(id, spin);
            }
        }
        return out;
    }

    private static List<SubLevelAccess> intersecting(ServerPlayer player, double reach) {
        List<SubLevelAccess> out = new java.util.ArrayList<>();
        SableCompanion.INSTANCE.getAllIntersecting(player.level(), new BoundingBox3d(player.getBoundingBox().inflate(reach))).forEach(out::add);
        return out;
    }

    /** {@code ship}'s spin and centre as the server's spin gravity reads them ({@code SpinFields}); null when its body is gone. */
    @Nullable
    static Spin of(ServerSubLevel ship) {
        RigidBodyHandle body = RigidBodyHandle.of(ship);
        if (body == null || !body.isValid()) {
            return null;
        }
        org.joml.Vector3d spin = body.getAngularVelocity(new org.joml.Vector3d());
        var middle = ship.getMassTracker() == null ? null : ship.getMassTracker().getCenterOfMass();
        var point = middle != null ? middle : ship.logicalPose().rotationPoint();
        return new Spin(ship.getUniqueId(), new Vec3(spin.x, spin.y, spin.z), new Vec3(point.x(), point.y(), point.z()));
    }

    /** Sends {@code player} the spins near it when {@link #needsSending}; true when it sent. */
    public static boolean tell(ServerPlayer player) {
        ResourceKey<Level> here = player.level().dimension();
        Told was = TOLD.get(player.getUUID());
        Map<UUID, Spin> now = near(player, was == null || !here.equals(was.dimension()) ? Set.of() : was.spins().keySet());
        if (!needsSending(was == null ? null : was.dimension(), was == null ? null : was.spins(), here, now)) {
            return false;
        }
        TOLD.put(player.getUUID(), new Told(here, now));
        PacketDistributor.sendToPlayer(player, new ShipSpinsPayload(List.copyOf(now.values())));
        return true;
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            tell(player);
        }
    }

    /** A player who comes back is sent the spins again: its game forgot them as it left. */
    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        TOLD.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        TOLD.clear();
    }
}
