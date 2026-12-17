package com.voidreclaimer.client.render.ar;

import com.voidreclaimer.marks.ar.ArGroup;
import com.voidreclaimer.marks.ar.ArShape;
import com.voidreclaimer.ship.balance.ShipBalance;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.world.phys.Vec3;

/**
 * What the HUD Link Mk II's balance view draws for a ship (docs/design/ui.md, "The balance view"; the {@code balance-view} PR), as a layer
 * of the AR renderer in the ship's frame: the centre of mass as a marker, each thruster's push line from the point it pushes from, white,
 * or amber when it misses the centre on its own, and under them, for each way the ship is pushed, the combined line of every thruster
 * pushing that way ({@link ShipBalance#combined()}): red when it misses the centre, since the ship then turns as it pushes that way, and
 * green when it runs through it. Every shape is drawn over blocks, so a thruster inside the hull shows. Pure, so a unit test reads it.
 *
 * <p>The layer's place is the centre's block and its shapes lie round it: a ship's plot lies far out, where the floats a kept layer's
 * mesh is made of would keep only whole blocks, and the place is kept in doubles.
 */
public final class BalanceLayer {
    public static final int MARKER = 0x55FFFF;
    public static final int WHITE = ArShape.WHITE;
    public static final int AMBER = 0xFFAA00;
    public static final int RED = 0xFF4040;
    public static final int GREEN = 0x55FF55;
    /** The centre's marker's radius, in blocks. */
    static final double MARKER_RADIUS = 0.3;
    static final double THRUSTER_WIDTH = 0.06;
    static final double COMBINED_WIDTH = 0.12;
    static final float COMBINED_ALPHA = 0.5f;
    /** The shortest line drawn, in blocks, so a thruster pushing away from the centre still shows its way. */
    static final double SHORTEST = 2.0;
    /** How far a line runs on past the point nearest the centre, so its miss reads at a glance. */
    static final double PAST = 1.5;

    private BalanceLayer() {}

    /** The colour of one thruster's own line: amber when it misses the centre on its own, else white. */
    public static int colour(ShipBalance.Thruster thruster) {
        return thruster.offCentre() ? AMBER : WHITE;
    }

    /** The colour of a way's combined line: red when the ship turns as it pushes that way, else green. */
    public static int colour(ShipBalance.Combined combined) {
        return combined.offCentre() ? RED : GREEN;
    }

    /**
     * How far along a push line from {@code from} along the unit {@code way} it is drawn: past the point nearest {@code centre} by
     * {@link #PAST}, and never shorter than {@link #SHORTEST}.
     */
    public static double length(Vec3 centre, Vec3 from, Vec3 way) {
        return Math.max(SHORTEST, centre.subtract(from).dot(way) + PAST);
    }

    /** The layer for {@code balance}, in its ship's frame: the vessel id is the ship's. */
    public static ArGroup layer(ShipBalance balance) {
        Vec3 centre = balance.centreLocal();
        Vec3 origin = new Vec3(Math.floor(centre.x), Math.floor(centre.y), Math.floor(centre.z));
        Map<String, ArShape> shapes = new LinkedHashMap<>();
        // The wide combined lines first, so each thruster's own thin line draws over them.
        for (ShipBalance.Combined combined : balance.combined()) {
            Vec3 way = new Vec3(combined.way().getStepX(), combined.way().getStepY(), combined.way().getStepZ());
            // Through its point both ways, from behind it to past the centre: the line the ship's push acts along.
            double along = centre.subtract(combined.at()).dot(way);
            Vec3 from = combined.at().add(way.scale(Math.min(0.0, along) - 1.0)).subtract(origin);
            Vec3 to = combined.at().add(way.scale(Math.max(SHORTEST, along + PAST))).subtract(origin);
            shapes.put("combined_" + combined.way().getName(), new ArShape(
                    new ArShape.Line(from.x, from.y, from.z, to.x, to.y, to.z, COMBINED_WIDTH, true), colour(combined), COMBINED_ALPHA, true, false));
        }
        int i = 0;
        for (ShipBalance.Thruster thruster : balance.thrusters()) {
            Vec3 from = thruster.at().subtract(origin);
            Vec3 to = from.add(thruster.push().scale(length(centre, thruster.at(), thruster.push())));
            shapes.put("thruster_" + i++, new ArShape(
                    new ArShape.Line(from.x, from.y, from.z, to.x, to.y, to.z, THRUSTER_WIDTH, true), colour(thruster), 1f, true, false));
        }
        Vec3 mark = centre.subtract(origin);
        shapes.put("centre", new ArShape(new ArShape.Sphere(mark.x, mark.y, mark.z, MARKER_RADIUS), MARKER, 1f, true, false));
        return new ArGroup(ArGroup.Frame.VESSEL, ArGroup.Anchor.BODY, balance.ship().toString(), origin.x, origin.y, origin.z, 0, 0, 0, 1,
                true, shapes);
    }
}
