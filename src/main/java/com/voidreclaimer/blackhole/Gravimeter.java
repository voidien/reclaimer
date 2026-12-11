package com.voidreclaimer.blackhole;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.network.PlayerCache;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.api.event.BlackHoleFoundEvent;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.network.GravimeterPayload;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.ship.HelmSeat;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * A Gravimeter: the sensor module that feels mass, and the one that finds black holes (black holes Phase 3, the owner's answers of
 * 2026-11-14). Always on while fitted, it drains a little energy each second and reads the nearest black hole: its bearing out to
 * {@code gravimeterRange} blocks, and within {@code gravimeterMarkRange} a full mark with its kind and distance, which finds it for good
 * ({@link BlackHoles#find}, {@link BlackHoleFoundEvent#SENSED}). Deep space only, and nothing in low power. Each player is told the
 * reading ({@link GravimeterPayload}) when it changes; an ion storm blinds the HUD's side of it, as it does any sensor.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class Gravimeter {
    private static final int EVERY_TICKS = 20;
    /** What each player was last told. Server thread only. */
    private static final PlayerCache<GravimeterPayload> TOLD = PlayerCache.create("gravimeter");

    private Gravimeter() {}

    /** Whether a sensor slot holds an item tagged {@code #void_reclaimer:modules/gravimeter} (both sides). */
    public static boolean has(Player player) {
        return Bodies.data(player).hasInstalled(ModuleKind.SENSOR, stack -> stack.is(ModTags.GRAVIMETER_MODULES));
    }

    /** Whether a black hole {@code distance} blocks off reads at all: within {@code range}. */
    public static boolean reads(double distance, double range) {
        return distance <= range;
    }

    /** Whether it reads as a full mark: within {@code markRange}, and within {@code range}, so a mark range past the range reads as the range. */
    public static boolean full(double distance, double range, double markRange) {
        return distance <= Math.min(range, markRange);
    }

    /**
     * What a Gravimeter at {@code at} in {@code level} reads: the black hole nearest it within {@code range} blocks, by its true distance,
     * with {@code full} within {@code markRange}; none where the level has no black holes, or none so near.
     */
    public static Optional<Reading> reading(ServerLevel level, Vec3 at, double range, double markRange) {
        BlackHoleField field = BlackHoles.fieldOf(level);
        if (field == null || range <= 0) {
            return Optional.empty();
        }
        BlackHoles.Hole best = null;
        double bestDistance = Double.MAX_VALUE;
        for (BlackHoleField.Spot spot : field.near(at.x, at.z, range)) {
            double distance = spot.centre().distanceTo(at);
            if (distance < bestDistance) {
                BlackHoles.Hole hole = BlackHoles.of(level, spot);
                if (hole != null) {
                    best = hole;
                    bestDistance = distance;
                }
            }
        }
        return best == null || !reads(bestDistance, range) ? Optional.empty() : Optional.of(new Reading(best, full(bestDistance, range, markRange)));
    }

    /** One reading: the black hole, and whether it is near enough for a full mark. */
    public record Reading(BlackHoles.Hole hole, boolean full) {
        GravimeterPayload.Reading sent() {
            return new GravimeterPayload.Reading(hole.centre(), hole.edge(), hole.kindId(), full);
        }
    }

    /**
     * One second of {@code player}'s Gravimeter and Orbital Computer: nothing unless one is fitted; else the Gravimeter's drain, and, with
     * power for it, its reading in deep space, a full one finding its black hole. With the Orbital Computer fitted (on any module,
     * {@link OrbitalComputer#fitted}), the orbit of the vessel the player is aboard ({@link OrbitalComputer#vessel}), and, while its readout
     * shows (that vessel's orbit is known, or, away from a Helm's seat, {@link OrbitalComputer#readoutShows} at the body's centre: a black
     * hole's reach, else a big rock's natural gravity), {@code orbitalComputerEnergy} more drained. Returns what the player is told.
     */
    public static GravimeterPayload second(ServerPlayer player) {
        boolean meter = has(player);
        boolean computer = OrbitalComputer.fitted(player);
        if (!meter && !computer) {
            return GravimeterPayload.NONE;
        }
        if (meter) {
            Energy.consume(player, Config.GRAVIMETER_ENERGY.get().floatValue());
        }
        if (!Energy.canPowerSystems(player)) {
            return GravimeterPayload.NONE;
        }
        ServerLevel level = player.serverLevel();
        Optional<Reading> reading = meter
                ? reading(level, player.position(), Config.GRAVIMETER_RANGE.get(), Config.GRAVIMETER_MARK_RANGE.get())
                : Optional.empty();
        reading.filter(Reading::full).ifPresent(full -> BlackHoles.find(level, full.hole(), BlackHoleFoundEvent.SENSED, player));
        Optional<GravimeterPayload.Vessel> vessel = computer ? OrbitalComputer.vessel(player) : Optional.empty();
        // At a Helm the client shows the vessel's readout only, never the body's: a pilot pays for the vessel's orbit when it is sent, and
        // for nothing else, so both sides agree.
        if (computer && (vessel.isPresent()
                || !(player.getVehicle() instanceof HelmSeat) && OrbitalComputer.readoutShows(level, player.getBoundingBox().getCenter()))) {
            Energy.consume(player, Config.ORBITAL_COMPUTER_ENERGY.get().floatValue());
        }
        return reading.isEmpty() && vessel.isEmpty() ? GravimeterPayload.NONE
                : new GravimeterPayload(reading.map(Reading::sent), vessel);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        long started = com.voidreclaimer.debug.TickCost.start();
        serverTick(event);
        com.voidreclaimer.debug.TickCost.end(com.voidreclaimer.debug.TickCost.GRAVIMETER, started);
    }

    private static void serverTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % EVERY_TICKS != 0) {
            return;
        }
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            GravimeterPayload now = second(player);
            GravimeterPayload was = TOLD.get(player.getUUID());
            // Nothing is sent to a player who has never had a reading: their client starts with none.
            if (!now.equals(was) && (was != null || !now.equals(GravimeterPayload.NONE))) {
                TOLD.put(player.getUUID(), now);
                PacketDistributor.sendToPlayer(player, now);
            }
        }
    }
}
