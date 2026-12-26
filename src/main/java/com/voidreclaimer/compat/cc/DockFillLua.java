package com.voidreclaimer.compat.cc;

import com.voidreclaimer.dust.DustFluid;
import com.voidreclaimer.station.DockCharge;
import com.voidreclaimer.station.DockFill;
import com.voidreclaimer.station.DockHolder;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;

/** What goes across from a pipe or a cable at a Docking Clamp, Docking Collar or Hangar Cradle into the vessel it holds, as a Lua table. */
final class DockFillLua {
    private DockFillLua() {}

    /**
     * {state, name, dust, rate, amount, capacity, power}, or null when nothing is held: state is stopped, idle, filling, full or no_tank, or, set to unload, unloading or empty; name is the
     * last fluid pushed in while this vessel is held, with its kind in dust for dust, and both are left out before there was one; rate is in
     * millibuckets a second; amount and capacity are what the vessel has of it and the room of the tanks that hold it or would take it. power
     * is {state, rate, amount, capacity} of the Forge Energy a cable brings: state is stopped, idle, charging, full or no_battery, or unloading or empty.
     */
    @Nullable
    static Map<String, Object> reading(DockHolder holder) {
        DockFill.Reading reading = holder.filling();
        if (reading == null) {
            return null;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("state", reading.state().name().toLowerCase(Locale.ROOT));
        if (!reading.fluid().isEmpty()) {
            out.put("name", BuiltInRegistries.FLUID.getKey(reading.fluid().getFluid()).toString());
            DustFluid.kindOf(reading.fluid()).ifPresent(kind -> out.put("dust", kind.toString()));
        }
        out.put("rate", reading.rate());
        out.put("amount", reading.stored());
        out.put("capacity", reading.capacity());
        DockCharge.Reading power = reading.power();
        out.put("power", Map.of("state", power.state().name().toLowerCase(Locale.ROOT), "rate", power.rate(), "amount", power.stored(), "capacity", power.capacity()));
        return out;
    }
}
