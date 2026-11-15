package com.voidreclaimer.compat.cc;

import com.voidreclaimer.Config;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.DockingClampBlockEntity;
import com.voidreclaimer.station.VesselSensorBlockEntity;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IComputerAccess;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * Vessel Sensor (CC: Tweaked, track item 10), attached through CC's block capability like the Sky Sensor. It runs on Forge Energy, a scan at a
 * time ({@link VesselSensorBlockEntity}; the owner's answer of 2026-11-14, "needs power"): a scan without the energy for it is refused. Read-only: the vessels of its dimension within {@link Config#VESSEL_SENSOR_RANGE} blocks, nearest first, each with its name,
 * place, speed, size and mass ({@link VesselReadings}). The vessel the sensor is built into is not one of them. A vessel that is docked is part
 * of the station it docked with and is no longer a vessel of its own, so the sensor lists the station, flagged {@code docked} with the docked
 * vessels' names, as its Docking Clamps tell them (the owner's answer of 2026-11-14, "a docked flag from the clamp").
 */
public final class VesselSensorPeripheral extends SpawnTravelPeripherals.AtBlock {
    public VesselSensorPeripheral(Level level, BlockPos pos) {
        super(level, pos, "vessel_sensor");
    }

    /**
     * The vessels within {@link #getRange()} blocks of the sensor, nearest first: {@code id}, {@code name} (empty with none), {@code x},
     * {@code y}, {@code z} (blocks from the sensor to the vessel's position, x east, y up, z south), {@code vx}, {@code vy}, {@code vz} and
     * {@code speed} (blocks a second), {@code distance}, {@code sizeX}, {@code sizeY}, {@code sizeZ} (its bounding box in the world's axes) and
     * {@code mass}, {@code docked} (whether a vessel is docked at one of its loaded Docking Clamps) and {@code dockedNames} (those vessels'
     * names). On a vessel the sensor reads from the vessel's place in the world, and the vessel itself is left out; a sensor in a vessel's plot
     * with no vessel reads an empty list. Each scan takes {@link #getScanCost()} Forge Energy from the sensor's buffer; with less in it the scan
     * is refused with the Lua error {@code Out of power: a scan takes N FE, M stored}, and takes nothing.
     */
    @LuaFunction(mainThread = true)
    public final List<Map<String, Object>> scan() throws LuaException {
        if (!(level instanceof ServerLevel server)) {
            return List.of();
        }
        VesselSensorBlockEntity block = sensor();
        if (block == null || !block.spendScan()) {
            throw new LuaException(String.format(Locale.ROOT, "Out of power: a scan takes %d FE, %d stored", getScanCost(),
                    block == null ? 0 : block.storedEnergy()));
        }
        Vec3 from = Ships.worldCentre(level, pos);
        return from == null ? List.of() : VesselReadings.contacts(inReach(server, pos, from), from, getRange());
    }

    /**
     * The vessels of {@code server}'s dimension within {@link Config#VESSEL_SENSOR_RANGE} blocks of {@code from}, the world place of the
     * sensor at {@code pos}, less the vessel the sensor is built into; what {@link #scan()} lists, and what a listening sensor checks
     * ({@link VesselSensorWatch}). It takes no energy.
     */
    static List<VesselReadings.Contact> inReach(ServerLevel server, BlockPos pos, Vec3 from) {
        SubLevelContainer container = SubLevelContainer.getContainer(server);
        if (container == null) {
            return List.of();
        }
        int range = Config.VESSEL_SENSOR_RANGE.get();
        ServerSubLevel own = Ships.shipAt(server, pos);
        // What each vessel has docked, from the clamps aboard it: a clamp knows the name of the vessel it took in.
        Map<ServerSubLevel, List<String>> docked = new HashMap<>();
        for (DockingClampBlockEntity clamp : DockingClampBlockEntity.loaded(server)) {
            ServerSubLevel holder = clamp.isDocked() ? Ships.shipAt(server, clamp.getBlockPos()) : null;
            if (holder != null) {
                docked.computeIfAbsent(holder, ship -> new ArrayList<>()).add(clamp.dockedName());
            }
        }
        List<VesselReadings.Contact> contacts = new ArrayList<>();
        for (var sub : container.getAllSubLevels()) {
            if (sub instanceof ServerSubLevel ship && !ship.isRemoved() && ship != own) {
                var at = ship.logicalPose().position();
                Vec3 where = new Vec3(at.x(), at.y(), at.z());
                if (where.distanceTo(from) <= range) {
                    RigidBodyHandle body = RigidBodyHandle.of(ship);
                    Vector3d speed = body == null || !body.isValid() ? new Vector3d() : body.getLinearVelocity(new Vector3d());
                    var box = ship.boundingBox();
                    contacts.add(new VesselReadings.Contact(ship.getUniqueId().toString(), ship.getName() == null ? "" : ship.getName(), where,
                            new Vec3(speed.x, speed.y, speed.z), new Vec3(box.maxX() - box.minX(), box.maxY() - box.minY(), box.maxZ() - box.minZ()),
                            ship.getMassTracker() == null ? 0.0 : ship.getMassTracker().getMass(), docked.getOrDefault(ship, List.of())));
                }
            }
        }
        return contacts;
    }

    /**
     * Asks for this sensor's events on the calling computer (CC track, item 10, the owner's answer of 2026-11-14): {@code vr_vessel_entered}
     * (id, name, distance) when a vessel comes within {@link #getRange()} and {@code vr_vessel_left} (id, name) when one goes out of it or is
     * gone, from a check every {@code vesselSensorCheckTicks} ticks that takes a scan's energy, and {@code vr_vessel_sensor_unpowered} once
     * when a check is refused for want of it. The vessels already in reach are the ones it starts from: {@link #scan()} lists them. False if
     * the computer was listening already. Not kept over a restart.
     */
    @LuaFunction(mainThread = true)
    public final boolean listen(IComputerAccess computer) {
        return level instanceof ServerLevel server && VesselSensorWatch.listen(server, pos, computer);
    }

    /** Ends {@link #listen} for the calling computer; false if it was not listening. */
    @LuaFunction(mainThread = true)
    public final boolean stopListening(IComputerAccess computer) {
        return VesselSensorWatch.stop(level, pos, computer);
    }

    /** How far {@link #scan()} reaches, in blocks: the config {@code vesselSensorRange}. */
    @LuaFunction
    public final int getRange() {
        return Config.VESSEL_SENSOR_RANGE.get();
    }

    /** Forge Energy in the sensor's buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergy() {
        VesselSensorBlockEntity block = sensor();
        return block == null ? 0 : block.storedEnergy();
    }

    /** The size of the sensor's buffer: the config {@code vesselSensorFeBuffer}. */
    @LuaFunction
    public final int getEnergyCapacity() {
        return Config.VESSEL_SENSOR_FE_BUFFER.get();
    }

    /** Forge Energy each {@link #scan()} takes: the config {@code vesselSensorFePerScan}. */
    @LuaFunction
    public final int getScanCost() {
        return Config.VESSEL_SENSOR_FE_PER_SCAN.get();
    }

    private VesselSensorBlockEntity sensor() {
        return level.getBlockEntity(pos) instanceof VesselSensorBlockEntity block ? block : null;
    }
}
