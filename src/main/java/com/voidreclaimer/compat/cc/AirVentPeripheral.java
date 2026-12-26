package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.hull.air.AirVentBlockEntity;
import com.voidreclaimer.hull.air.AirVentMode;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.world.phys.Vec3;

/** The Air Vent: its room's air, and what it does with it. CC's own fluid functions reach the air too, on the side its pipe is on. */
public final class AirVentPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("air_vent").toString();
    }

    /** Its room's air. {@code room} is "closed", "open", "unloaded" or "looking"; {@code size} in blocks; {@code full}, {@code oxygen} and {@code carbonDioxide} in mB; {@code vents} that share it; {@code hole} {@code {x, y, z}}, if an open room has one hole. */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getAir(AirVentBlockEntity vent) {
        AirVentBlockEntity.Air air = vent.air();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("room", air.status());
        out.put("size", air.size());
        out.put("full", air.full());
        out.put("oxygen", air.oxygen());
        out.put("carbonDioxide", air.carbonDioxide());
        out.put("vents", air.vents());
        Vec3 hole = vent.holeInWorld();
        if (hole != null) {
            out.put("hole", Map.of("x", (int) Math.floor(hole.x), "y", (int) Math.floor(hole.y), "z", (int) Math.floor(hole.z)));
        }
        return out;
    }

    /** What it does. {@code "fill"}, {@code "drain"}, {@code "drain_oxygen"} or {@code "drain_carbon_dioxide"}. */
    @LuaFunction(mainThread = true)
    public final String getMode(AirVentBlockEntity vent) {
        return vent.mode().getSerializedName();
    }

    /** Sets it: fill, drain, drain_oxygen or drain_carbon_dioxide. */
    @LuaFunction(mainThread = true)
    public final void setMode(AirVentBlockEntity vent, String mode) throws LuaException {
        for (AirVentMode each : AirVentMode.values()) {
            if (each.getSerializedName().equals(mode)) {
                vent.setMode(each);
                return;
            }
        }
        throw new LuaException("unknown mode '" + mode + "': fill, drain, drain_oxygen or drain_carbon_dioxide");
    }
}
