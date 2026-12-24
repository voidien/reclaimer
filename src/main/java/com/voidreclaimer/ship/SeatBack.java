package com.voidreclaimer.ship;

import com.simibubi.create.AllEntityTypes;
import com.simibubi.create.content.contraptions.actors.seat.SeatBlock;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.CrewAway;
import com.voidreclaimer.flight.ShipFrame;
import com.voidreclaimer.link.WorldWrites;
import com.voidreclaimer.ship.motion.RejoinPlace;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Holds;
import com.voidreclaimer.space.hold.LoginLoad;
import com.voidreclaimer.space.hold.SavedHold;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * A player who logged out in a Create seat aboard a vessel sits in it again at the login, once the vessel is loaded (seat-back-at-login).
 *
 * <p>Vanilla saves the seat with its rider, and a Create seat aboard stands at its place in the vessel's plot, millions of blocks out. At
 * the login it is made again there before the vessel is loaded, finds no seat block under it and goes, and its rider was left in the plot:
 * the vessel was lost to them, and their client was thrown out at its next long teleport ("Cannot drop chunks in plot"). So the seat is
 * taken off what the login reads ({@link #atLoad}, a save from before this too; the save itself is as it was), the player comes back at
 * their own saved place, beside the vessel in the world, and is seated by a new seat as soon as the vessel is there. The Helm's own seat
 * ({@link HelmSeat}) is saved at its place in the world and waits for its vessel itself.
 *
 * <p>The wait is {@link HelmSeat}'s: the vessel's last place held loaded ({@link LoginLoad}), for {@link SavedHold#WAIT_UNLOADED} ticks at
 * most, given up when the vessel is gone for good, when its seat is broken or taken, or when the player moves off. The player then floats
 * where they logged out. Server thread.
 *
 * <p>Whatever else in the plot carries a rider is another matter, a minecart or a seat that a running bearing or piston moves: vanilla would
 * write the whole of it, blocks and cargo too, into the player's own save and take it off the vessel. So its rider gets off it as they log
 * out or the server stops ({@link #getOff}), it stays aboard, and their save keeps the vessel and their place on it instead ({@link #BESIDE}).
 * At the login they wait as one in a seat does, and are put at that place ({@link RejoinPlace}). Every save made while they still ride it
 * keeps to the same: the vehicle is written with the vessel ({@link #staysAboard}) and their place with them ({@link #saveRiding}), so a
 * crash leaves one of each.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class SeatBack {
    /**
     * A player to be seated: the level, the seat's block in the plot, and the vessel, when the crew ledger names it. Or, with no seat, one to
     * be put at {@code place} aboard the vessel.
     */
    private static final class Wait {
        final ResourceKey<Level> level;
        @Nullable
        final BlockPos seat;
        @Nullable
        final RejoinPlace.Place place;
        /** Whether {@link RejoinPlace} has been asked to put them there. */
        boolean asked;
        @Nullable
        final UUID vessel;
        /** Where their save has them, beside the vessel in the world. */
        final Vec3 from;
        /** The tick the player was first seen in the game, or -1 before; the chunk held loaded for them, or null. */
        int since = -1;
        @Nullable
        ChunkPos loading;

        Wait(ResourceKey<Level> level, @Nullable BlockPos seat, @Nullable RejoinPlace.Place place, @Nullable UUID vessel, Vec3 from) {
            this.level = level;
            this.seat = seat;
            this.place = place;
            this.vessel = vessel;
            this.from = from;
        }
    }

    /** Blocks from their saved place a seat with no line in the crew ledger may be ({@link #theirs}): a ship at speed, a second or two on. */
    private static final double NEAR = 32.0;

    /** In a player's own persistent data, from the logout that took them off what they rode aboard until they are back: the vessel and their place on it. */
    static final String BESIDE = "void_reclaimer:rode_aboard";
    private static final String VESSEL = "vessel", PLACE = "place";

    private static final Map<UUID, Wait> WAITING = new HashMap<>();

    private SeatBack() {}

    /** Whether {@code player} waits to be seated again. */
    public static boolean waiting(UUID player) {
        return WAITING.containsKey(player);
    }

    /**
     * What a login is to read of {@code saved}, {@code player}'s own save: without its vehicle when that is a Create seat in a vessel's plot,
     * and the player is then seated later; else {@code saved} itself.
     */
    public static CompoundTag atLoad(ServerPlayer player, CompoundTag saved) {
        WAITING.remove(player.getUUID());
        CompoundTag vehicle = saved.getCompound("RootVehicle").getCompound("Entity");
        ResourceLocation where = ResourceLocation.tryParse(saved.getString("Dimension"));
        if (where == null) {
            return saved;
        }
        ServerLevel level = player.server.getLevel(ResourceKey.create(Registries.DIMENSION, where));
        CompoundTag beside = player.getPersistentData().getCompound(BESIDE);
        if (level != null && beside.hasUUID(VESSEL)) {
            RejoinPlace.Place.CODEC.parse(NbtOps.INSTANCE, beside.get(PLACE)).result().ifPresent(place ->
                    WAITING.put(player.getUUID(), new Wait(level.dimension(), null, place, beside.getUUID(VESSEL), player.position())));
        }
        if (vehicle.isEmpty()) {
            return saved;
        }
        var at = vehicle.getList("Pos", Tag.TAG_DOUBLE);
        if (level == null || at.size() != 3) {
            return saved;
        }
        BlockPos seat = BlockPos.containing(at.getDouble(0), at.getDouble(1), at.getDouble(2));
        if (!Ships.inPlots(level, seat) || EntityType.by(vehicle).filter(type -> type == AllEntityTypes.SEAT.get()).isEmpty()) {
            return saved;
        }
        Optional<CrewAway.Aboard> line = CrewAway.of(player.server, player.getUUID());
        // One a black hole took the vessel of is taken with it (CrewAway), not seated.
        if (line.flatMap(CrewAway.Aboard::lost).isEmpty()) {
            WAITING.put(player.getUUID(), new Wait(level.dimension(), seat, null, line.map(CrewAway.Aboard::vessel).orElse(null),
                    player.position()));
        }
        CompoundTag without = saved.copy();
        without.remove("RootVehicle");
        return without;
    }

    /** Last, so that the crew ledger still sees them aboard; the player's save comes right after this event. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && getOff(player) && !player.serverLevel().noSave()) {
            // On the disk before their own file, so the two agree on where they got off.
            WorldWrites.vessels(player.serverLevel());
        }
    }

    /** Before a dedicated server's stop writes the players' files, which it does with everyone still here; a logout after it finds them off. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onServerStopping(ServerStoppingEvent event) {
        List.copyOf(event.getServer().getPlayerList().getPlayers()).forEach(SeatBack::getOff);
    }

    /**
     * Whether {@code vehicle}, carrying anyone, is written and stays with the vessel whose plot it stands in and never goes with a player on
     * it. Not a Create seat a player sits in, which is nothing without them and is made again at the login; one with a mob in it is. Asked by every save and logout alone.
     */
    public static boolean staysAboard(Entity vehicle) {
        return vehicle.level() instanceof ServerLevel level && vehicle.isVehicle()
                && !(vehicle.getType() == AllEntityTypes.SEAT.get() && vehicle.getFirstPassenger() instanceof ServerPlayer)
                && Ships.inPlots(level, vehicle.blockPosition());
    }

    /**
     * Writes into {@code saved}, {@code player}'s own save being made, their place aboard if they ride what {@link #staysAboard}: as a logout
     * would, but they ride on.
     */
    public static void saveRiding(ServerPlayer player, CompoundTag saved) {
        Entity root = player.getRootVehicle();
        if (!player.isPassenger() || !staysAboard(root)) {
            return;
        }
        ServerLevel level = player.serverLevel();
        ServerSubLevel ship = Ships.shipAt(level, root.blockPosition());
        if (ship == null) {
            return;
        }
        Vec3 at = inWorld(player, ship);
        ListTag pos = new ListTag();
        pos.add(DoubleTag.valueOf(at.x));
        pos.add(DoubleTag.valueOf(at.y));
        pos.add(DoubleTag.valueOf(at.z));
        saved.put("Pos", pos);
        CompoundTag own = saved.getCompound("NeoForgeData");
        beside(ship, RejoinPlace.placeOf(player, at, ship)).ifPresent(beside -> {
            own.put(BESIDE, beside);
            saved.put("NeoForgeData", own);
        });
    }

    /** Where {@code player}, riding something aboard {@code ship}, is in the world: one who got on this very tick is in the plot still, until what they ride has ticked. */
    private static Vec3 inWorld(ServerPlayer player, @Nullable ServerSubLevel ship) {
        return ship != null && Ships.inPlots(player.serverLevel(), player.blockPosition()) ? ship.logicalPose().transformPosition(player.position()) : player.position();
    }

    /** What {@link #BESIDE} holds for {@code place} on {@code ship}. */
    private static Optional<CompoundTag> beside(ServerSubLevel ship, RejoinPlace.Place place) {
        return RejoinPlace.Place.CODEC.encodeStart(NbtOps.INSTANCE, place).result().map(written -> {
            CompoundTag beside = new CompoundTag();
            beside.putUUID(VESSEL, ship.getUniqueId());
            beside.put(PLACE, written);
            return beside;
        });
    }

    /**
     * Takes {@code player} off what they ride if it stands in a vessel's plot and is no plain Create seat, leaving it aboard, and writes their
     * place on the vessel down for the login; whether it did.
     */
    private static boolean getOff(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos under = player.getRootVehicle().blockPosition();
        if (!player.isPassenger() || player.getVehicle().getType() == AllEntityTypes.SEAT.get() || !Ships.inPlots(level, under)) {
            return false;
        }
        ServerSubLevel ship = Ships.shipAt(level, under);
        Vec3 at = inWorld(player, ship);
        player.stopRiding();
        if (player.isPassenger()) {
            return false;
        }
        player.setPos(at);
        if (ship != null) {
            RejoinPlace.at(player, ship).flatMap(place -> beside(ship, place)).ifPresent(beside -> player.getPersistentData().put(BESIDE, beside));
            // Still its crew, for the ledger's line as the stop saves them (CrewAway.remember).
            ShipFrame.carried(player, ship.getUniqueId(), Vec3.ZERO);
        }
        return true;
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        for (Iterator<Map.Entry<UUID, Wait>> it = WAITING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Wait> entry = it.next();
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(entry.getKey());
            ServerLevel level = event.getServer().getLevel(entry.getValue().level);
            String end = level == null ? "their level is gone" : step(level, player, entry.getValue(), event.getServer().getTickCount());
            if (end != null) {
                it.remove();
                if (player != null) {
                    player.getPersistentData().remove(BESIDE);
                }
                VoidReclaimer.LOGGER.info("[seat back] {}: {}", player == null ? entry.getKey() : player.getGameProfile().getName(), end);
            }
        }
    }

    /** One tick of {@code wait}: how it ended, or null while it goes on. */
    @Nullable
    private static String step(ServerLevel level, @Nullable ServerPlayer player, Wait wait, int now) {
        if (player == null) {
            return stop(level, wait, null, "left before their vessel was there");
        }
        if (wait.since < 0) {
            wait.since = now;
            // Moved at the login already, by another mod's say or a command: that place stands. Later a catch-up may carry them (ShipCatchUp).
            if (movedOff(player, wait)) {
                return "was moved as they came back";
            }
        }
        var ship = wait.vessel == null ? Ships.shipAt(level, wait.seat) : Holds.ship(level, wait.vessel);
        if (ship != null) {
            // Its ticket is left to lapse while the rider's own chunks take the vessel over, as a Helm's.
            if (player.level() != level || !player.isAlive() || player.isPassenger() || player.isSpectator()) {
                return "not free to sit any more";
            }
            if (wait.place != null) {
                return putBeside(level, player, wait, ship.getUniqueId());
            }
            if (!Ships.sameShipAt(level, wait.seat, ship.getUniqueId()) || !(level.getBlockState(wait.seat).getBlock() instanceof SeatBlock)
                    || SeatBlock.isSeatOccupied(level, wait.seat)) {
                return "the vessel is here, but their seat is gone or taken";
            }
            Vec3 at = ship.logicalPose().transformPosition(Vec3.atBottomCenterOf(wait.seat));
            if (!theirs(wait.vessel != null, ModDimensions.isDeepSpace(level), at.distanceTo(wait.from))) {
                return "another vessel has their seat's place now";
            }
            SeatBlock.sitDown(level, wait.seat, player);
            if (!player.isPassenger()) {
                return "the seat did not take them";
            }
            tellPlace(level, player);
            return "back in their seat aboard " + ship.getUniqueId();
        }
        if (wait.vessel != null && Holds.gone(level, wait.vessel)) {
            return stop(level, wait, player, "their vessel is gone");
        }
        if (player.level() != level || !player.isAlive() || player.isPassenger() || movedOff(player, wait)) {
            return stop(level, wait, player, "went on from where they came back");
        }
        if (now - wait.since >= SavedHold.WAIT_UNLOADED) {
            return stop(level, wait, player, "their vessel did not come");
        }
        if (wait.loading == null && wait.vessel != null) {
            wait.loading = LoginLoad.lastPlace(level, wait.vessel);
        }
        if (wait.loading != null) {
            LoginLoad.hold(level, wait.loading, player.getUUID());
        }
        return null;
    }

    /** Has {@link RejoinPlace} put them at their place, once their client has answered the login, and holds the vessel loaded until it has. */
    @Nullable
    private static String putBeside(ServerLevel level, ServerPlayer player, Wait wait, UUID vessel) {
        if (!wait.asked) {
            wait.asked = true;
            RejoinPlace.later(player, vessel, wait.place);
        }
        if (RejoinPlace.waiting(player.getUUID())) {
            if (wait.loading != null) {
                LoginLoad.hold(level, wait.loading, player.getUUID());
            }
            return null;
        }
        level.getChunkSource().move(player);
        return "back beside what they rode aboard " + vessel;
    }

    private static boolean movedOff(ServerPlayer player, Wait wait) {
        return player.position().distanceToSqr(wait.from) > Holds.MOST_MOVE * Holds.MOST_MOVE;
    }

    /**
     * Whether the vessel found at the seat's place is the one they sat on, pure. The crew ledger names it ({@code named}); it writes a line for
     * every logout aboard in deep space and ends it when the vessel goes for good, so one without a line there is theirs only where they left
     * it (a crash wrote no line), {@code apart} blocks or less from their saved place: Sable gives a removed vessel's plot to the next one.
     * Elsewhere no line is written, and the plot alone says it, as it did before.
     */
    static boolean theirs(boolean named, boolean deepSpace, double apart) {
        return named || !deepSpace || apart <= NEAR;
    }

    /**
     * The player's chunks go to the seat at once, and their client is told the place, as a held body's are ({@code Holds.tellResumedPlace}):
     * their client accepts the login's place only a second or so later, which would put them back there, and sends no move from a place it has
     * no chunk for, so the vessel would unload again once the login's ticket lapsed.
     */
    private static void tellPlace(ServerLevel level, ServerPlayer player) {
        level.getChunkSource().move(player);
        player.connection.teleport(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot(),
                EnumSet.of(RelativeMovement.Y_ROT, RelativeMovement.X_ROT));
    }

    /** Lets go of the wait's ticket at once (one whose player left lapses by itself) and gives {@code why} back. */
    private static String stop(ServerLevel level, Wait wait, @Nullable ServerPlayer player, String why) {
        if (wait.loading != null && player != null) {
            LoginLoad.release(level, wait.loading, player.getUUID());
        }
        return why;
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        WAITING.clear();
    }
}
