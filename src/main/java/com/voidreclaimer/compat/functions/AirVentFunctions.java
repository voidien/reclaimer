package com.voidreclaimer.compat.functions;

import com.voidreclaimer.hull.air.AirVentBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.world.phys.Vec3;

/** The Air Vent: its room's air, and what it does with it. CC's own fluid functions reach the air too, on the side its pipe is on. */
public class AirVentFunctions {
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
}
