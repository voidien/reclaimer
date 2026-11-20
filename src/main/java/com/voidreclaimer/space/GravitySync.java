package com.voidreclaimer.space;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.network.GravityFieldsPayload;
import io.netty.buffer.ByteBuf;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ChunkTrackingView;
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
 * The server's gravity fields, sent to each player (i084, the Gravity Sync Calls page taken as recommended by the owner's briefing of
 * 2026-11-19, https://claude.ai/artifact/PxaYdt9GACdfgbTvkKbx9Q). A client knows only the sources in the chunks it was sent, so a field
 * reaching in from beyond its view distance, from a vessel it can't see yet, or from a chunk a ticket keeps loaded far off is missing
 * there. Each player is sent the placed sources (Gravity Generators, Dense Cores and any addon's; the asteroids' natural fields already
 * agree, both sides working them out from the seed and the rock's wear) whose shape comes within {@link #NEAR} blocks of it, in their
 * vessel's own blocks, whenever that set changes, again on a change of dimension, and once when a player first comes. One already sent is kept until it is {@link #KEEP}
 * blocks further off.
 *
 * <p>Gravity sync PR 2 of 3: the player's own client flies by this list ({@link GravityFields#fields}), each field placed by its own view
 * of the vessel, and {@code /vrphoto fields} sets it beside the fields its own loaded generators would make.
 *
 * <p>A field on a vessel not {@link #FAR_MARGIN} chunks inside the player's view comes with the vessel's place ({@link Far}; the owner's
 * answer of 2026-11-19, Running page row {@code n1119f-grav-unseen-vessel}), sent again whenever it moves {@link #FAR_MOVE} or turns
 * enough that a field's middle would ({@link #FAR_TURN} at most) from the place last sent, so a game that hasn't got that vessel still
 * places the field. A game that has it goes by its own view of it.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class GravitySync {
    /** How far past a field's reach a player is still sent it, so a fast approach between two sends stays covered. */
    public static final double NEAR = 64.0;

    /**
     * How much further a field already sent stays in reach, so a body on the line, or held on a vessel whose pose wobbles across it, isn't
     * sent the whole list each time it crosses (the review of PR 1).
     */
    public static final double KEEP = 8.0;

    /** How far, in blocks, a far vessel moves from the place last sent before it is sent again. */
    public static final double FAR_MOVE = 0.25;

    /**
     * How far, in radians, a far vessel turns from the place last sent before it is sent again: about a degree, or less on a vessel whose
     * field lies far from the point it turns on, so that no field's middle moves {@link #FAR_MOVE} or more unsent.
     */
    public static final double FAR_TURN = Math.toRadians(1.0);

    /**
     * How many chunks inside the player's view distance a vessel's middle must lie for its game to surely have it, so its place need not
     * be sent (at least the 3 x 3 round the player). A chunk that has just come into the view is not sent at once, and the vessel on it
     * comes after that (the review of this PR), so near the edge the place is sent too: a game that has the vessel goes by its own.
     */
    public static final int FAR_MARGIN = 2;

    /**
     * A field as sent: its source's middle and the way it faces in its vessel's own blocks (the world's, for one in the world), so it
     * stays the same while the vessel flies and each side places it by its own view of the vessel.
     *
     * @param ship the vessel it is on, or empty in the world
     * @param box  a box field's width, height and depth, or empty for a sphere
     */
    public record Sent(GravityMode mode, Optional<UUID> ship, Vec3 localCentre, Direction facing, double radius, double strength, Optional<Vec3> box) {
        public static final StreamCodec<ByteBuf, Sent> STREAM_CODEC = StreamCodec.of(Sent::write, Sent::read);

        /** This field placed in the world by its vessel's {@code pose} as this side sees it (null for one in the world). */
        public GravityFields.Field placed(@Nullable dev.ryanhcode.sable.companion.math.Pose3dc pose) {
            return GravityFields.place(mode, localCentre, facing, radius, strength, ship.orElse(null), pose, box.orElse(null));
        }

        public static Sent of(GravityFields.Field field) {
            return new Sent(field.mode(), Optional.ofNullable(field.ship()), field.localCentre(), field.facing(), field.radius(), field.strength(),
                    field.box() == null ? Optional.empty() : Optional.of(new Vec3(field.box().width(), field.box().height(), field.box().depth())));
        }

        private static void write(ByteBuf buf, Sent sent) {
            buf.writeBoolean(sent.mode == GravityMode.POINT);
            buf.writeBoolean(sent.ship.isPresent());
            sent.ship.ifPresent(id -> UUIDUtil.STREAM_CODEC.encode(buf, id));
            vec(buf, sent.localCentre);
            Direction.STREAM_CODEC.encode(buf, sent.facing);
            buf.writeDouble(sent.radius);
            buf.writeDouble(sent.strength);
            buf.writeBoolean(sent.box.isPresent());
            sent.box.ifPresent(sides -> vec(buf, sides));
        }

        private static Sent read(ByteBuf buf) {
            GravityMode mode = buf.readBoolean() ? GravityMode.POINT : GravityMode.PLANE;
            Optional<UUID> ship = buf.readBoolean() ? Optional.of(UUIDUtil.STREAM_CODEC.decode(buf)) : Optional.empty();
            Vec3 localCentre = vec(buf);
            Direction facing = Direction.STREAM_CODEC.decode(buf);
            double radius = buf.readDouble();
            double strength = buf.readDouble();
            Optional<Vec3> box = buf.readBoolean() ? Optional.of(vec(buf)) : Optional.empty();
            return new Sent(mode, ship, localCentre, facing, radius, strength, box);
        }

        static void vec(ByteBuf buf, Vec3 v) {
            buf.writeDouble(v.x);
            buf.writeDouble(v.y);
            buf.writeDouble(v.z);
        }

        static Vec3 vec(ByteBuf buf) {
            return new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        }
    }

    /**
     * The place of a vessel the player's game may not have (Running page row {@code n1119f-grav-unseen-vessel}): the parts of its pose,
     * sent with the fields when the vessel is not surely among the chunks the player is sent. A game goes by it only while it has no
     * vessel of that id itself ({@link GravityFields#poseOf}).
     */
    public record Far(UUID ship, Vec3 position, double qx, double qy, double qz, double qw, Vec3 rotationPoint, Vec3 scale) {
        public static final StreamCodec<ByteBuf, Far> STREAM_CODEC = StreamCodec.of(Far::write, Far::read);

        public static Far of(UUID ship, dev.ryanhcode.sable.companion.math.Pose3dc pose) {
            var at = pose.position();
            var turn = pose.orientation();
            var point = pose.rotationPoint();
            var scale = pose.scale();
            return new Far(ship, new Vec3(at.x(), at.y(), at.z()), turn.x(), turn.y(), turn.z(), turn.w(), new Vec3(point.x(), point.y(), point.z()),
                    new Vec3(scale.x(), scale.y(), scale.z()));
        }

        /** This place as a pose, to place a field by. */
        public dev.ryanhcode.sable.companion.math.Pose3d pose() {
            return new dev.ryanhcode.sable.companion.math.Pose3d(new org.joml.Vector3d(position.x, position.y, position.z),
                    new org.joml.Quaterniond(qx, qy, qz, qw), new org.joml.Vector3d(rotationPoint.x, rotationPoint.y, rotationPoint.z),
                    new org.joml.Vector3d(scale.x, scale.y, scale.z));
        }

        /**
         * Whether this place is {@link #FAR_MOVE} or more from {@code was}, turned far enough that a field {@code lever} blocks from the
         * point it turns on moves that much ({@link #FAR_TURN} at most), or scaled or pivoted otherwise.
         */
        boolean movedFrom(Far was, double lever) {
            return position.distanceTo(was.position) >= FAR_MOVE || turnedFrom(was) >= turnEnough(lever)
                    || rotationPoint.distanceTo(was.rotationPoint) > 1.0E-6 || scale.distanceTo(was.scale) > 1.0E-6;
        }

        /** The angle, in radians, between this place's orientation and {@code was}'s: the same turn whichever sign each is written with. */
        double turnedFrom(Far was) {
            double lengths = Math.sqrt((qx * qx + qy * qy + qz * qz + qw * qw)
                    * (was.qx * was.qx + was.qy * was.qy + was.qz * was.qz + was.qw * was.qw));
            if (lengths < 1.0E-12) {
                return 0.0;
            }
            double dot = Math.abs(qx * was.qx + qy * was.qy + qz * was.qz + qw * was.qw) / lengths;
            return 2.0 * Math.acos(Math.min(1.0, dot));
        }

        private static void write(ByteBuf buf, Far far) {
            UUIDUtil.STREAM_CODEC.encode(buf, far.ship);
            Sent.vec(buf, far.position);
            buf.writeDouble(far.qx);
            buf.writeDouble(far.qy);
            buf.writeDouble(far.qz);
            buf.writeDouble(far.qw);
            Sent.vec(buf, far.rotationPoint);
            Sent.vec(buf, far.scale);
        }

        private static Far read(ByteBuf buf) {
            UUID ship = UUIDUtil.STREAM_CODEC.decode(buf);
            Vec3 position = Sent.vec(buf);
            double qx = buf.readDouble();
            double qy = buf.readDouble();
            double qz = buf.readDouble();
            double qw = buf.readDouble();
            return new Far(ship, position, qx, qy, qz, qw, Sent.vec(buf), Sent.vec(buf));
        }
    }

    /**
     * What a player was last sent, and in which dimension; on which server tick it went, the tick of the first send since the player came,
     * and how many sends that makes ({@code debug gravsync}, the owner's idea n1119f-debug-gravsync).
     */
    public record Told(ResourceKey<Level> dimension, Set<Sent> fields, Map<UUID, Far> far, long tick, long firstTick, int sends) {}

    /** What each player was last sent. Server thread only. */
    private static final Map<UUID, Told> TOLD = new HashMap<>();

    private GravitySync() {}

    /** What {@code player} was last sent, or empty while it has been sent nothing since it came. Server thread only. */
    public static Optional<Told> told(UUID player) {
        return Optional.ofNullable(TOLD.get(player));
    }

    /** Those of {@code fields} whose shape comes within {@link #NEAR} blocks of {@code at}, as sent. */
    public static List<Sent> near(List<GravityFields.Field> fields, Vec3 at) {
        return List.copyOf(near(fields, at, Set.of()));
    }

    /** {@link #near}, with the fields in {@code kept} still in reach out to {@link #KEEP} blocks further. */
    private static Set<Sent> near(List<GravityFields.Field> fields, Vec3 at, Set<Sent> kept) {
        Set<Sent> out = new LinkedHashSet<>();
        for (GravityFields.Field field : fields) {
            double distance = field.centre().distanceTo(at);
            if (reaches(distance, field.radius(), false)) {
                out.add(Sent.of(field));
            } else if (!kept.isEmpty() && reaches(distance, field.radius(), true)) {
                Sent sent = Sent.of(field);
                if (kept.contains(sent)) {
                    out.add(sent);
                }
            }
        }
        return out;
    }

    /**
     * Whether a field of {@code radius} whose source is {@code distance} blocks off is near enough to send: within {@link #NEAR} of its
     * reach, or {@link #KEEP} more for one already sent ({@code kept}).
     */
    static boolean reaches(double distance, double radius, boolean kept) {
        return distance <= radius + NEAR + (kept ? KEEP : 0.0);
    }

    /**
     * Whether a player last sent {@code was} in {@code wasDimension} (both null when it was never sent any) is to be sent {@code now} in
     * {@code here}: a set that differs, or another dimension. Compared as sets: the generators are kept in a hash set, so the same fields
     * can come in another order. A player never sent any is sent its list, an empty one too: until a list comes its game makes the
     * fields from its own generators, which no addon is asked about ({@code GravityFieldEvent} is the server's), so a field an addon
     * cancels would be felt there.
     */
    static <D> boolean needsSending(@Nullable D wasDimension, @Nullable Set<Sent> was, D here, Set<Sent> now) {
        return was == null || !here.equals(wasDimension) || !was.equals(now);
    }

    /**
     * Whether the far vessels' places are to be sent again: another set of far vessels, or one {@link Far#movedFrom moved} from the place
     * last sent. A vessel creeping by less each tick is sent once its drift from the last place sent adds up.
     */
    static boolean farMoved(Map<UUID, Far> was, Map<UUID, Far> now, Collection<Sent> fields) {
        if (!was.keySet().equals(now.keySet())) {
            return true;
        }
        for (Map.Entry<UUID, Far> entry : now.entrySet()) {
            if (entry.getValue().movedFrom(was.get(entry.getKey()), lever(entry.getValue(), fields))) {
                return true;
            }
        }
        return false;
    }

    /** The turn that moves a point {@code lever} blocks from the turning point by {@link #FAR_MOVE}, and never more than {@link #FAR_TURN}. */
    static double turnEnough(double lever) {
        return lever > FAR_MOVE / FAR_TURN ? FAR_MOVE / lever : FAR_TURN;
    }

    /** How far the middle of {@code far}'s vessel's furthest field among {@code fields} lies from the point the vessel turns on, scaled. */
    static double lever(Far far, Collection<Sent> fields) {
        double most = 0.0;
        double scale = Math.max(Math.abs(far.scale().x), Math.max(Math.abs(far.scale().y), Math.abs(far.scale().z)));
        for (Sent sent : fields) {
            if (sent.ship().isPresent() && sent.ship().get().equals(far.ship())) {
                most = Math.max(most, sent.localCentre().distanceTo(far.rotationPoint()) * scale);
            }
        }
        return most;
    }

    /**
     * Whether a player whose game is sent {@code view} surely has the vessel whose middle is in chunk ({@code x}, {@code z}): it lies
     * {@link #FAR_MARGIN} chunks inside the view distance, and in the 3 x 3 round the player at least.
     */
    static boolean surelyHas(ChunkTrackingView view, int x, int z) {
        return view instanceof ChunkTrackingView.Positioned at
                && ChunkTrackingView.isWithinDistance(at.center().x, at.center().z, Math.max(1, at.viewDistance() - FAR_MARGIN), x, z, false);
    }

    /**
     * The places of the vessels of {@code fields} whose middle is not {@link #surelyHas surely} among the chunks {@code player} is sent,
     * so its game may not have them: each vessel once, in the order its first field comes.
     */
    static Map<UUID, Far> far(ServerPlayer player, Set<Sent> fields) {
        Map<UUID, Far> out = new LinkedHashMap<>();
        ChunkTrackingView view = player.getChunkTrackingView();
        for (Sent sent : fields) {
            UUID id = sent.ship().orElse(null);
            if (id == null || out.containsKey(id)) {
                continue;
            }
            var ship = com.voidreclaimer.space.hold.Holds.ship(player.level(), id);
            if (ship == null) {
                continue;
            }
            var at = ship.logicalPose().position();
            if (!surelyHas(view, SectionPos.blockToSectionCoord(at.x()), SectionPos.blockToSectionCoord(at.z()))) {
                out.put(id, Far.of(id, ship.logicalPose()));
            }
        }
        return out;
    }

    /**
     * Sends {@code player} the fields near it when they are not the ones it was last sent, it has changed dimension since, or a far vessel
     * among them has {@link #farMoved moved}; true when it sent.
     */
    public static boolean tell(ServerPlayer player) {
        ResourceKey<Level> here = player.level().dimension();
        Told was = TOLD.get(player.getUUID());
        boolean sameDimension = was != null && was.dimension().equals(here);
        Set<Sent> now = near(GravityFields.fields(player.level()), player.position(), sameDimension ? was.fields() : Set.of());
        Map<UUID, Far> far = far(player, now);
        if (!needsSending(was == null ? null : was.dimension(), was == null ? null : was.fields(), here, now) && !farMoved(was.far(), far, now)) {
            return false;
        }
        long tick = player.server.getTickCount();
        TOLD.put(player.getUUID(), new Told(here, now, far, tick, was == null ? tick : was.firstTick(), was == null ? 1 : was.sends() + 1));
        PacketDistributor.sendToPlayer(player, new GravityFieldsPayload(List.copyOf(now), List.copyOf(far.values())));
        return true;
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            tell(player);
        }
    }

    /** A player who comes back is sent its fields again: its game forgot them as it left. */
    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        TOLD.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        TOLD.clear();
    }
}
