package com.voidreclaimer.debug;

import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.GravityField;
import com.voidreclaimer.station.ArtificialMassBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import com.voidreclaimer.station.MassPull;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * {@code debug mass}: every loaded Artificial Mass block by the vessel it is on, with the gravity each stands in as the pull reads it
 * ({@link MassPull#felt}) and what pushed the vessel at its last physics step ({@link MassPull#pushed}). It answers "why does this
 * vessel not fall" without a test: a block that is dark, a block in no field, a mass set to nothing, or a block in the world, which
 * pulls nothing.
 */
public final class MassReadout {
    private MassReadout() {}

    /** The readout for {@code level}; one line saying so where no mass block is loaded. */
    public static List<String> lines(ServerLevel level) {
        List<String> lines = new ArrayList<>();
        Map<String, List<BlockEntity>> byVessel = new TreeMap<>();
        Map<String, ServerSubLevel> vessels = new TreeMap<>();
        List<BlockEntity> inWorld = new ArrayList<>();
        for (BlockEntity block : MassPull.loaded(level)) {
            ServerSubLevel ship = Ships.shipAt(level, block.getBlockPos());
            if (ship == null) {
                inWorld.add(block);
            } else {
                String key = (ship.getName() == null ? "unnamed" : ship.getName()) + " " + ship.getUniqueId().toString().substring(0, 8);
                byVessel.computeIfAbsent(key, name -> new ArrayList<>()).add(block);
                vessels.put(key, ship);
            }
        }
        if (byVessel.isEmpty() && inWorld.isEmpty()) {
            lines.add("No Artificial Mass block is loaded in this dimension");
            return lines;
        }
        byVessel.forEach((key, blocks) -> {
            ServerSubLevel ship = vessels.get(key);
            long running = blocks.stream().filter(MassReadout::running).count();
            double mass = ship.getMassTracker() == null ? 0.0 : ship.getMassTracker().getMass();
            lines.add(String.format(Locale.ROOT, "Vessel %s: %.0f kg, %d mass blocks (%d running), pushed by %s block-g at its last step",
                    key, mass, blocks.size(), running, vector(MassPull.pushed(ship))));
            blocks.stream().sorted(Comparator.comparing(BlockEntity::getBlockPos)).forEach(block -> lines.add(block(level, ship, block)));
        });
        if (!inWorld.isEmpty()) {
            lines.add(String.format(Locale.ROOT, "In the world, on no vessel (%d, pulling nothing):", inWorld.size()));
            inWorld.stream().sorted(Comparator.comparing(BlockEntity::getBlockPos)).forEach(block -> lines.add(block(level, null, block)));
        }
        return lines;
    }

    /** Our own block runs while it is lit, whatever its mass is set to; an addon's pulled mass while it has any. */
    private static boolean running(BlockEntity block) {
        return block instanceof ArtificialMassBlockEntity ours ? ours.isLit() : pulled(block) > 0.0;
    }

    private static double pulled(BlockEntity block) {
        return block instanceof com.voidreclaimer.api.gravity.PulledMass mass ? MassPull.held(mass.pulledMass()) : 0.0;
    }

    private static String block(ServerLevel level, ServerSubLevel ship, BlockEntity block) {
        BlockPos at = block.getBlockPos();
        Vec3 felt = MassPull.felt(level, ship, block).scale(1.0 / GravityField.NORMAL);
        return String.format(Locale.ROOT, "  %d %d %d: %s, mass %.2f, gravity %s g (%.2f)",
                at.getX(), at.getY(), at.getZ(), running(block) ? "running" : "dark", block instanceof ArtificialMassBlockEntity ours ? ours.mass() : pulled(block),
                vector(felt), felt.length());
    }

    private static String vector(Vec3 v) {
        return String.format(Locale.ROOT, "(%.2f, %.2f, %.2f)", v.x, v.y, v.z);
    }
}
