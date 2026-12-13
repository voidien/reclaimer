package com.voidreclaimer.debug;

import com.voidreclaimer.Config;
import com.voidreclaimer.debug.ClampsReadout.Row;
import com.voidreclaimer.ship.DockingApproach;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.DockingClampBlockEntity;
import com.voidreclaimer.station.DockingClampBlockEntity.Status;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * {@code /void_reclaimer debug dock} (idea i169): the way in for the ship a player sits in, read as a script's {@code getApproach()} reads it, and a way to
 * make the nearest clamp take or let go without wiring redstone to it: {@code debug dock on} docks what sits in front of the nearest clamp now, as a
 * script's dock call does, and {@code debug dock off} lets its ship go. The test client cannot reach a clamp's lever from a Helm's seat, so "docked: the
 * block goes" (UI 5.3b) was never seen there; this is the way to it.
 */
public final class DockDebug {
    private DockDebug() {}

    /** {@code debug dock}: the approach of the Helm {@code player} sits at. */
    public static int approach(CommandSourceStack source, ServerPlayer player) {
        if (!(player.getVehicle() instanceof HelmSeat seat) || !(player.level().getBlockEntity(seat.helmPos()) instanceof HelmBlockEntity helm)) {
            source.sendFailure(Component.literal(player.getScoreboardName() + " is not at a Helm"));
            return 0;
        }
        DockingApproach approach = helm.readout().approach();
        List<String> lines = approach == null ? List.of(noClamp(Config.DOCKING_RANGE.get())) : approachLines(approach);
        lines.forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return 1;
    }

    /** {@code debug dock on} and {@code debug dock off}: the nearest clamp to the command's place takes or lets go. */
    public static int take(CommandSourceStack source, boolean on) {
        List<String> lines = take(source.getLevel(), source.getPosition(), on);
        lines.forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return 1;
    }

    /** What the nearest clamp to {@code from} answered when told to dock ({@code on}) or to let go, or why there is none. */
    public static List<String> take(ServerLevel level, Vec3 from, boolean on) {
        DockingClampBlockEntity nearest = null;
        double best = Double.MAX_VALUE;
        for (DockingClampBlockEntity clamp : DockingClampBlockEntity.loaded(level)) {
            double distance = Ships.worldCentre(level, clamp.getBlockPos()).distanceTo(from);
            if (distance < best) {
                best = distance;
                nearest = clamp;
            }
        }
        if (nearest == null) {
            return List.of("No Docking Clamp is loaded in this level");
        }
        Status answer = on ? nearest.dock() : nearest.release();
        return List.of("The clamp at " + nearest.getBlockPos().toShortString() + ", " + ClampsReadout.number(best) + " blocks away, was told to "
                + (on ? "dock" : "let go") + ": " + ClampsReadout.words(answer));
    }

    /**
     * What a Helm with no clamp to dock to says. The finder (the Helm's own, which a script's {@code getApproach()} uses too) wants a free clamp on another
     * vessel within the configured range, so a clamp on no ship or one that already holds something is left out; {@code debug clamp} says which.
     */
    static String noClamp(double range) {
        return "No free Docking Clamp on another vessel within " + (int) range + " blocks of this Helm's ship (config ship.dockingRange); debug clamp says why a clamp is left out";
    }

    /** The lines for an approach. */
    static List<String> approachLines(DockingApproach a) {
        List<String> lines = new ArrayList<>();
        lines.add("Approach to " + (a.station().isBlank() ? "an unnamed station" : "\"" + a.station() + "\"") + ": " + ClampsReadout.number(a.distance())
                + " blocks from the clamp's face, closing at " + ClampsReadout.number(a.closing()) + " b/s");
        lines.add("  drift (forward, right, up): " + ClampsReadout.number(a.drift()[0]) + ", " + ClampsReadout.number(a.drift()[1]) + ", "
                + ClampsReadout.number(a.drift()[2]) + " b/s");
        lines.add("  heading " + ClampsReadout.number(a.yaw()) + " degrees off a quarter turn, up " + ClampsReadout.number(a.level())
                + " degrees off level; the clamp takes up to " + ClampsReadout.number(a.tolerance()));
        lines.add("  clamp " + (a.powered() ? "powered" : "unpowered") + (a.heldOff() ? ", held off since a release by hand" : "") + ", face " + (a.faceClear() ? "clear" : "taken")
                + (a.ready() ? ": ready, it takes the ship if it touches" : ": not ready"));
        if (a.refused() != Status.IDLE) {
            lines.add("  it turned this ship away just now: " + (a.refused() == Status.MISALIGNED ? "not lined up"
                    : a.refused() == Status.BLOCKED ? "its face or a landing cell is taken" : ClampsReadout.words(a.refused())));
        }
        return lines;
    }
}
