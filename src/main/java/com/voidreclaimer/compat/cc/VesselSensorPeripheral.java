package com.voidreclaimer.compat.cc;

import com.voidreclaimer.Config;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.SensorRay;
import com.voidreclaimer.station.VesselContacts;
import com.voidreclaimer.station.VesselSensorBlockEntity;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IComputerAccess;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Vessel Sensor (CC: Tweaked, track item 10), attached through CC's block capability like the Sky Sensor. It runs on Forge Energy, a scan at a
 * time ({@link VesselSensorBlockEntity}; the owner's answer of 2026-11-14, "needs power"): a scan without the energy for it is refused. Read-only: the vessels of its dimension within {@link Config#VESSEL_SENSOR_RANGE} blocks, nearest first, each with its name,
 * place, speed, size and mass ({@link VesselReadings}). The vessel the sensor is built into is not one of them. Its rangefinder, {@link #range}, casts one ray for a block's distance. A vessel that is docked is part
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
        return from == null ? List.of() : VesselReadings.contacts(VesselContacts.inReach(server, pos, from), from, getRange());
    }

    /**
     * The rangefinder (the owner's answer of 2026-12-13): one ray from the sensor's centre along {@code (dx, dy, dz)}, a direction in world
     * coordinates (x east, y up, z south; the frame of the Helm's {@code getPosition}), of any length but not zero, up to {@code reach} blocks
     * (none: the config {@code vesselSensorRayRange}; never past it, nor past {@link #getRange()}). Nil when the path is clear that far, else
     * {@code distance} (blocks from the sensor's centre), the hit point {@code x}, {@code y}, {@code z} in world coordinates, {@code block}
     * (the block's id) and {@code vessel} (the name of the vessel or station the block belongs to, empty with none; nil for a world block, such as
     * a rock where the generator left it; a drifting rock is a vessel named {@code void_reclaimer:drifting_rock}). The ray meets blocks that something could bump into; it passes through the vessel the sensor is built into, and stops at chunks
     * that are not loaded. Each ray takes the config {@code vesselSensorFePerRay} Forge Energy; with less in the buffer it is refused with the
     * Lua error {@code Out of power: a ray takes N FE, M stored}, and takes nothing. A zero direction or a reach not above 0 is a Lua error.
     */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> range(double dx, double dy, double dz, Optional<Double> reach) throws LuaException {
        Vec3 dir = SensorRay.direction(dx, dy, dz);
        if (dir == null) {
            throw new LuaException("No direction: dx, dy and dz are all 0");
        }
        Double far = SensorRay.reach(reach.orElse(null), Config.VESSEL_SENSOR_RAY_RANGE.get(), getRange());
        if (far == null) {
            throw new LuaException("The reach must be above 0");
        }
        if (!(level instanceof ServerLevel server)) {
            return null;
        }
        VesselSensorBlockEntity block = sensor();
        if (block == null || !block.spendRay()) {
            throw new LuaException(String.format(Locale.ROOT, "Out of power: a ray takes %d FE, %d stored", Config.VESSEL_SENSOR_FE_PER_RAY.get(),
                    block == null ? 0 : block.storedEnergy()));
        }
        SensorRay.Hit hit = SensorRay.cast(server, pos, dir, far);
        if (hit == null) {
            return null;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("distance", hit.distance());
        out.put("x", hit.at().x);
        out.put("y", hit.at().y);
        out.put("z", hit.at().z);
        out.put("block", hit.block());
        if (hit.vessel() != null) {
            out.put("vessel", hit.vessel());
        }
        return out;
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
