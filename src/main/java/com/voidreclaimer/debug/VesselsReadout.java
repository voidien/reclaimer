package com.voidreclaimer.debug;

import com.voidreclaimer.ship.identity.ShipRegistry;
import com.voidreclaimer.ship.identity.VesselRegister;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.server.MinecraftServer;

/** {@code debug vessels}: the register of vessels ({@code ship/identity}), read only. */
public final class VesselsReadout {
    private VesselsReadout() {}

    public static List<String> lines(MinecraftServer server) {
        var all = ShipRegistry.of(server).all();
        if (all.isEmpty()) {
            return List.of("No vessels in the register");
        }
        List<String> lines = new ArrayList<>();
        lines.add(all.size() + (all.size() == 1 ? " vessel" : " vessels") + " in the register");
        for (VesselRegister.Entry entry : all) {
            lines.add("  " + entry.registry() + " " + (entry.name().isEmpty() ? "(no name)" : entry.name())
                    + String.format(Locale.ROOT, ": %.0f b, %d jumps, %d crashes, built on day %d", entry.distance(), entry.jumps(), entry.crashes(), entry.builtDay())
                    + (entry.quiet() ? ", transponder off" : "") + ", ship " + (entry.ship() == null ? "none" : entry.ship().toString().substring(0, 8)));
        }
        return lines;
    }
}
