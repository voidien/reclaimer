package com.voidreclaimer.station;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.HudLinks;
import com.voidreclaimer.debug.TickCost;
import com.voidreclaimer.flight.InteriorSpeedLimit;
import com.voidreclaimer.network.SensorContactsPayload;
import com.voidreclaimer.ship.Aboard;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.motion.ShipResume;
import com.voidreclaimer.ship.motion.ShipSpeeds;
import dev.ryanhcode.sable.api.SubLevelHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * A Vessel Sensor aboard widens the contacts of the HUD Link Mk II (docs/design/ui.md, "HUD Link Mk II: navigation"; the owner's answer
 * n1223c-q-sensor-contacts): once a second, for each vessel with a wearer aboard ({@link Aboard#shipOf}), one of its sensors makes one scan
 * at the usual price ({@link VesselSensorBlockEntity#spendScan}) and every wearer aboard is sent what it saw
 * ({@link SensorContactsPayload}). A vessel is every hull joined to it, by Sable's own chain ({@code SubLevelHelper.getConnectedChain}: a
 * turret on a swivel bearing, a hull on a docking connector). The sensor that holds the most energy pays, so a computer that reads another
 * one is not starved; with less than a scan's in that one, nothing is sent and the wearers see as far as the Mk II alone. With no wearer
 * aboard anything no sensor is looked for. It sees what {@link VesselContacts} does, vessels Sable has loaded, and those it has put away in
 * the same reach where they were last seen ({@link ShipResume#stored}, the owner's answer n1223d-q-sensor-loaded-only); it loads no
 * chunks. It names no CC class: it works without CC: Tweaked.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class SensorContacts {
    /** Ticks between two scans. */
    public static final int EVERY_TICKS = 20;
    /** The most vessels one wearer is sent, the nearest first. */
    static final int MOST = 64;
    /**
     * Past how many blocks from a wearer a vessel is sent though their client still has it. Sable drops one from a client at about 320, and
     * between that and the next scan it would be on neither side; the client shows it once ({@code FarContacts.rest}).
     */
    static final double HAND_OVER = 280.0;

    private SensorContacts() {}

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        long started = TickCost.start();
        if (event.getServer().getTickCount() % EVERY_TICKS == 0) {
            wearers(event.getServer()).forEach(SensorContacts::scan);
        }
        TickCost.end(TickCost.SENSOR_CONTACTS, started);
    }

    /** The vessels with a Mk II wearer aboard, each as every hull of it, with its wearers. */
    private static Map<Set<SubLevel>, List<ServerPlayer>> wearers(MinecraftServer server) {
        Map<Set<SubLevel>, List<ServerPlayer>> aboard = new HashMap<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!player.isSpectator() && player.isAlive() && HudLinks.drawsAr(player)
                    && Aboard.shipOf(player) instanceof ServerSubLevel ship && !ship.isRemoved()) {
                Set<SubLevel> vessel = aboard.keySet().stream().filter(hulls -> hulls.contains(ship)).findFirst().orElseGet(() -> hulls(ship));
                aboard.computeIfAbsent(vessel, hulls -> new ArrayList<>()).add(player);
            }
        }
        return aboard;
    }

    /** {@code ship} and every hull joined to it. Sable reads the block entities that join hulls, no other blocks. */
    private static Set<SubLevel> hulls(ServerSubLevel ship) {
        Set<SubLevel> hulls = new HashSet<>(SubLevelHelper.getConnectedChain(ship));
        hulls.add(ship);
        return hulls;
    }

    /** One second's scan for the vessel made of {@code hulls}, whose {@code wearers} are aboard. */
    private static void scan(Set<SubLevel> hulls, List<ServerPlayer> wearers) {
        ServerLevel level = wearers.getFirst().serverLevel();
        VesselSensorBlockEntity sensor = payer(level, hulls);
        Vec3 from = sensor == null ? null : Ships.worldCentre(level, sensor.getBlockPos());
        SubLevelContainer container = from == null ? null : SubLevelContainer.getContainer(level);
        if (container == null) {
            return;
        }
        List<Reading> seen = new ArrayList<>();
        for (VesselContacts.Contact contact : VesselContacts.inReach(level, sensor.getBlockPos(), from)) {
            if (container.getSubLevel(UUID.fromString(contact.id())) instanceof ServerSubLevel vessel) {
                seen.add(new Reading(contact(vessel, contact), vessel.getTrackingPlayers()::contains));
            }
        }
        for (ShipSpeeds.Stored away : ShipResume.stored(level, from, Config.VESSEL_SENSOR_RANGE.get())) {
            seen.add(new Reading(lastSeen(away), player -> false));
        }
        for (ServerPlayer wearer : wearers) {
            PacketDistributor.sendToPlayer(wearer, new SensorContactsPayload(Config.VESSEL_SENSOR_RANGE.get(),
                    unheard(seen, wearer.getUUID(), wearer.getEyePosition())));
        }
    }

    /** The fullest of the loaded sensors aboard {@code hulls}, the lowest place of two as full, once it has paid a scan; null when it can't. */
    @Nullable
    private static VesselSensorBlockEntity payer(ServerLevel level, Set<SubLevel> hulls) {
        return VesselSensorBlockEntity.loaded(level).stream().filter(sensor -> hulls.contains(Ships.shipAt(level, sensor.getBlockPos())))
                .min(Comparator.comparingInt((VesselSensorBlockEntity sensor) -> -sensor.storedEnergy()).thenComparing(VesselSensorBlockEntity::getBlockPos))
                .filter(VesselSensorBlockEntity::spendScan).orElse(null);
    }

    /** {@code contact} as a client marks one it sees itself: by the middle and the longest side of its box. */
    private static SensorContactsPayload.Far contact(ServerSubLevel vessel, VesselContacts.Contact contact) {
        var box = vessel.boundingBox();
        Vec3 middle = new Vec3((box.minX() + box.maxX()) / 2, (box.minY() + box.maxY()) / 2, (box.minZ() + box.maxZ()) / 2);
        Vec3 size = contact.size();
        return new SensorContactsPayload.Far(vessel.getUniqueId(), middle, contact.velocity(), (float) Math.max(size.x, Math.max(size.y, size.z)),
                InteriorSpeedLimit.isRock(contact.name()), false);
    }

    /** A vessel that is put away, standing where it was last seen. */
    private static SensorContactsPayload.Far lastSeen(ShipSpeeds.Stored away) {
        return new SensorContactsPayload.Far(away.ship(), new Vec3(away.x(), away.y(), away.z()), Vec3.ZERO, away.look().across(), away.look().rock(), true);
    }

    // ---- pure ------------------------------------------------------------------------------------------------

    /** A vessel the sensor saw, and whether a player's client hears of it anyway. */
    record Reading(SensorContactsPayload.Far far, Predicate<UUID> heardBy) {}

    /** What {@code player}'s client does not hear of itself, or may stop hearing of ({@link #HAND_OVER}), at most {@link #MOST}: the loaded ones first, then those last seen, each nearest {@code eyes} first. */
    static List<SensorContactsPayload.Far> unheard(List<Reading> seen, UUID player, Vec3 eyes) {
        return seen.stream().filter(reading -> !reading.heardBy().test(player) || reading.far().at().distanceTo(eyes) > HAND_OVER).map(Reading::far)
                .sorted(Comparator.comparing(SensorContactsPayload.Far::lastSeen).thenComparingDouble(far -> far.at().distanceToSqr(eyes))).limit(MOST).toList();
    }
}
