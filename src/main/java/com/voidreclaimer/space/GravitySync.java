package com.voidreclaimer.space;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.network.GravityFieldsPayload;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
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
    private record Told(ResourceKey<Level> dimension, Set<Sent> fields) {}

    /** What each player was last sent. Server thread only. */
    private static final Map<UUID, Told> TOLD = new HashMap<>();

    private GravitySync() {}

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
     * Sends {@code player} the fields near it when they are not the ones it was last sent, or it has changed dimension since; true when
     * it sent.
     */
    public static boolean tell(ServerPlayer player) {
        ResourceKey<Level> here = player.level().dimension();
        Told was = TOLD.get(player.getUUID());
        boolean sameDimension = was != null && was.dimension().equals(here);
        Set<Sent> now = near(GravityFields.fields(player.level()), player.position(), sameDimension ? was.fields() : Set.of());
        if (!needsSending(was == null ? null : was.dimension(), was == null ? null : was.fields(), here, now)) {
            return false;
        }
        TOLD.put(player.getUUID(), new Told(here, now));
        PacketDistributor.sendToPlayer(player, new GravityFieldsPayload(List.copyOf(now)));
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
