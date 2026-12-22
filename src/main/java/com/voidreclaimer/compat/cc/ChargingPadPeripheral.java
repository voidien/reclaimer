package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.helper.ChargingPadBlockEntity;
import com.voidreclaimer.helper.DroneJobs;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperLinks;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IComputerAccess;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Lua functions of the Charging Pad (CC: Tweaked generic peripheral): what the pad holds, and the drones in its reach: a list of them, a job for each
 * (a ferry, a miner, a collector, a repairer round this pad, or a watch from this pad, as a player sets it with sneak-use on the drone's item)
 * and a way to take the job away ({@link DroneJobs}).
 */
public final class ChargingPadPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("charging_pad").toString();
    }

    /** How many drones it charged at its last look, about a second ago. */
    @LuaFunction(mainThread = true)
    public final int getDronesCharging(ChargingPadBlockEntity pad) {
        return pad.dronesCharging();
    }

    /** How many bodies standing on it it charged at its last look, about a second ago: players' and parked ones. */
    @LuaFunction(mainThread = true)
    public final int getBodiesCharging(ChargingPadBlockEntity pad) {
        return pad.bodiesCharging();
    }

    /** How far it reaches, in blocks. */
    @LuaFunction(mainThread = true)
    public final double getRange(ChargingPadBlockEntity pad) {
        return pad.range();
    }

    /** Forge Energy in the buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergy(ChargingPadBlockEntity pad) {
        return pad.storedEnergy();
    }

    /** The size of the buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergyCapacity(ChargingPadBlockEntity pad) {
        return pad.energyCapacity();
    }

    /** Forge Energy it uses each tick for each drone it charges. */
    @LuaFunction(mainThread = true)
    public final int getEnergyUse(ChargingPadBlockEntity pad) {
        return pad.energyPerTick();
    }

    /**
     * The redstone strength the pad gives now, 0 to 15: what a watch drone at it sees (5 forming, 10 warning, 15 here or rocks on course;
     * the watch drone, PR 3, 2026-11-19), 0 without one.
     */
    @LuaFunction(mainThread = true)
    public final int getWatchSignal(ChargingPadBlockEntity pad) {
        return pad.watchSignal();
    }

    /**
     * The drones in reach of the pad, the nearest first, each a table: {@code id} (give it to the functions below), {@code x}, {@code y}, {@code z},
     * {@code battery} (0 to 1), {@code status} (what its mark says: {@code working}, {@code waiting}, {@code charging}...), {@code job}
     * ({@code ferry}, {@code mine}, {@code collect}, {@code repair}, {@code watch} or {@code none}), {@code complete} (it has what it needs to work),
     * {@code carrying}, {@code yours} (this pad may give it a job: {@link DroneJobs#notYours}), and the links it has as {@code source},
     * {@code destination}, {@code mine}, {@code collect}, {@code repair} and {@code watch} (its pad), each a table of {@code x}, {@code y}, {@code z}. A repair drone that has no work its pad's
     * storage can pay for also has {@code wants}: what the nearest work lacks, {@code {item = "<id>"}} or {@code {dust = "<kind>"}}.
     */
    @LuaFunction(mainThread = true)
    public final List<Map<String, Object>> getDrones(ChargingPadBlockEntity pad) {
        List<Map<String, Object>> drones = new ArrayList<>();
        if (pad.getLevel() instanceof ServerLevel level) {
            for (HelperDrone drone : pad.dronesInReach(level)) {
                drones.add(describe(pad, drone));
            }
        }
        return drones;
    }

    /** Sets the drone to ferry: it takes from the inventory at the first position to the one at the second, or fluid between two tanks. */
    @LuaFunction(mainThread = true)
    public final void setFerry(ChargingPadBlockEntity pad, String id, int sourceX, int sourceY, int sourceZ, int destinationX, int destinationY, int destinationZ)
            throws LuaException {
        ServerLevel level = level(pad);
        refuse(DroneJobs.ferry(level, drone(level, pad, id), new BlockPos(sourceX, sourceY, sourceZ), new BlockPos(destinationX, destinationY, destinationZ)));
    }

    /** Sets the drone to mine: it digs the asteroid rock at the first position and brings what it digs to the inventory at the second. */
    @LuaFunction(mainThread = true)
    public final void setMine(ChargingPadBlockEntity pad, String id, int mineX, int mineY, int mineZ, int destinationX, int destinationY, int destinationZ)
            throws LuaException {
        ServerLevel level = level(pad);
        refuse(DroneJobs.mine(level, drone(level, pad, id), new BlockPos(mineX, mineY, mineZ), new BlockPos(destinationX, destinationY, destinationZ)));
    }

    /**
     * Sets the drone to collect cloud dust at the position and bring it to its owner, or, with a second position, to the Dust Tank there
     * (refused when no loaded Dust Tank is there, or only some of its three numbers are given).
     */
    @LuaFunction(mainThread = true)
    public final void setCollect(ChargingPadBlockEntity pad, String id, int x, int y, int z, Optional<Integer> tankX, Optional<Integer> tankY,
            Optional<Integer> tankZ) throws LuaException {
        ServerLevel level = level(pad);
        int given = (tankX.isPresent() ? 1 : 0) + (tankY.isPresent() ? 1 : 0) + (tankZ.isPresent() ? 1 : 0);
        if (given != 0 && given != 3) {
            throw new LuaException("a Dust Tank position needs all three numbers, x, y and z");
        }
        Optional<BlockPos> tank = given == 3 ? Optional.of(new BlockPos(tankX.get(), tankY.get(), tankZ.get())) : Optional.empty();
        refuse(DroneJobs.collect(level, drone(level, pad, id), new BlockPos(x, y, z), tank));
    }

    /**
     * Sets the drone to repair round this pad (block wear PR 7): it mends and refills the vessels within {@code helper.homeRange} of the pad,
     * paid from the pad's storage.
     */
    @LuaFunction(mainThread = true)
    public final void setRepair(ChargingPadBlockEntity pad, String id) throws LuaException {
        ServerLevel level = level(pad);
        refuse(DroneJobs.repair(level, drone(level, pad, id), pad.getBlockPos()));
    }

    /**
     * Asks for this pad's events on the calling computer: {@code vr_watch}, a watch drone's warning ({@link CCEventBridge#WATCH}). False if
     * it was listening already. Not kept over a restart of the computer or the server.
     */
    @LuaFunction
    public final boolean listen(ChargingPadBlockEntity pad, IComputerAccess computer) {
        return ListeningComputers.listen(pad, computer);
    }

    /** Ends {@link #listen} for the calling computer; false if it was not listening. */
    @LuaFunction
    public final boolean stopListening(ChargingPadBlockEntity pad, IComputerAccess computer) {
        return ListeningComputers.stop(pad, computer);
    }

    /** Sets the drone to watch from this pad (the watch drone, 2026-11-19): it flies to the pad and watches round it. */
    @LuaFunction(mainThread = true)
    public final void setWatch(ChargingPadBlockEntity pad, String id) throws LuaException {
        ServerLevel level = level(pad);
        refuse(DroneJobs.watch(level, drone(level, pad, id), pad.getBlockPos()));
    }

    /** Takes the drone's job away: it stays where it is, with what it carries. */
    @LuaFunction(mainThread = true)
    public final void clearJob(ChargingPadBlockEntity pad, String id) throws LuaException {
        ServerLevel level = level(pad);
        DroneJobs.clear(drone(level, pad, id));
    }

    private static ServerLevel level(ChargingPadBlockEntity pad) throws LuaException {
        if (pad.getLevel() instanceof ServerLevel level) {
            return level;
        }
        throw new LuaException("the pad is not in a loaded world");
    }

    /** The drone in reach with this id, if this pad may direct it. */
    private static HelperDrone drone(ServerLevel level, ChargingPadBlockEntity pad, String id) throws LuaException {
        HelperDrone drone = DroneJobs.find(level, pad, id).orElseThrow(() -> new LuaException("no drone with the id " + id + " in reach of the pad"));
        refuse(DroneJobs.notYours(pad, drone));
        return drone;
    }

    private static void refuse(Optional<String> reason) throws LuaException {
        if (reason.isPresent()) {
            throw new LuaException(reason.get());
        }
    }

    private static Map<String, Object> describe(ChargingPadBlockEntity pad, HelperDrone drone) {
        HelperLinks links = drone.links();
        Map<String, Object> table = new LinkedHashMap<>();
        table.put("id", drone.getUUID().toString());
        table.put("x", drone.getX());
        table.put("y", drone.getY());
        table.put("z", drone.getZ());
        table.put("battery", (double) drone.battery());
        table.put("status", drone.mark().name().toLowerCase(Locale.ROOT));
        table.put("job", DroneJobs.job(links));
        table.put("complete", links.complete());
        table.put("carrying", !drone.carried().isEmpty() || drone.unreadCargo().isPresent() || drone.tank().total() > 0f
                || drone.fluidTag() != null);
        // The fluid aboard (the owner's answer n1221g-cc-drone-fluid): its id as saved, so one from a missing mod still names itself.
        net.minecraft.nbt.CompoundTag fluid = drone.fluidTag();
        if (fluid != null) {
            table.put("fluid", fluid.getString("id"));
        }
        table.put("fluidAmount", fluid == null ? 0 : fluid.getInt("amount"));
        table.put("yours", DroneJobs.notYours(pad, drone).isEmpty());
        put(table, "source", links.source());
        put(table, "destination", links.destination());
        put(table, "mine", links.mine());
        put(table, "collect", links.collect());
        put(table, "repair", links.repair());
        put(table, "watch", links.watch());
        // What the pad's storage lacks for its nearest repair work (block wear PR 8c).
        drone.repairWants().ifPresent(lack -> table.put("wants", Map.of(lack.dust() ? "dust" : "item", lack.id().toString())));
        return table;
    }

    private static void put(Map<String, Object> table, String key, Optional<BlockPos> pos) {
        pos.ifPresent(at -> table.put(key, Map.of("x", at.getX(), "y", at.getY(), "z", at.getZ())));
    }
}
