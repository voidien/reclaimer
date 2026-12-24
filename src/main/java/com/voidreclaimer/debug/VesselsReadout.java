package com.voidreclaimer.debug;

import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.identity.ShipRegistry;
import com.voidreclaimer.ship.identity.VesselBlock;
import com.voidreclaimer.ship.identity.VesselRegister;
import com.voidreclaimer.station.DockHolder;
import com.voidreclaimer.station.DockedShip;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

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
        lines.addAll(mismatches(server));
        return lines;
    }

    /**
     * A line for each Helm or Registry Plate that carries another number than its ship's (the owner's answer of 2026-12-24,
     * n1224a-idea-vessels-mismatch): right for up to a second after a dock, a break or a new block, a fault when it stays. Not one a clamp
     * or a pad holds, or one on a station: those keep their own on purpose.
     */
    public static List<String> mismatches(MinecraftServer server) {
        List<String> lines = new ArrayList<>();
        for (ServerLevel level : server.getAllLevels()) {
            SubLevelContainer ships = SubLevelContainer.getContainer(level);
            if (ships == null) {
                continue;
            }
            for (var each : ships.getAllSubLevels()) {
                if (!(each instanceof ServerSubLevel ship) || ship.isRemoved() || StationAssembly.isStation(ship)) {
                    continue;
                }
                VesselRegister.Entry entry = ShipRegistry.of(level, ship);
                int number = entry == null ? 0 : entry.number();
                for (BlockEntity entity : Ships.entitiesOf(level, ship)) {
                    if (entity instanceof VesselBlock block && block.carriedNumber() != number && DockHolder.holding(level, entity.getBlockPos()) == null
                            && !DockedShip.isLeaving(level, entity.getBlockPos())) {
                        Vec3 at = Ships.worldCentre(level, entity.getBlockPos());
                        lines.add(String.format(Locale.ROOT, "  %s at %.0f %.0f %.0f in %s carries %s, but its ship %s is %s", BuiltInRegistries.BLOCK.getKey(entity.getBlockState().getBlock()).getPath(),
                                at.x, at.y, at.z, level.dimension().location(), named(block.carriedNumber()), ship.getUniqueId().toString().substring(0, 8), named(number)));
                    }
                }
            }
        }
        if (!lines.isEmpty()) {
            lines.addFirst(lines.size() + " with another number than their ship's (right for a second after a dock or a break, a fault if it stays):");
        }
        return lines;
    }

    private static String named(int number) {
        return number == 0 ? "no number" : VesselRegister.registry(number);
    }
}
