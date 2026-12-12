package com.voidreclaimer.debug;

import com.voidreclaimer.api.event.BlackHoleFoundEvent;
import com.voidreclaimer.blackhole.BlackHoleField;
import com.voidreclaimer.blackhole.BlackHoles;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** {@code debug blackhole}: the black holes of the level you are in (`docs/design/plans.md`, "Black holes and the Matter Extractor", Phase 1). */
public final class BlackHoleDebug {
    /** How many rings of regions round yours the nearest is looked for in. */
    private static final int RINGS = 3;
    /** How far out {@code goto} puts you, in edge radii: past the reach of the pull to come, so it is safe once there is one. */
    private static final double GOTO_EDGES = 24.0;

    private BlackHoleDebug() {}

    @Nullable
    private static BlackHoles.Hole nearest(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        if (BlackHoles.fieldOf(level) == null) {
            source.sendFailure(Component.literal("No black holes in " + level.dimension().location() + ": only deep space has them (or config blackHoles.enabled is off)"));
            return null;
        }
        BlackHoles.Hole hole = BlackHoles.nearest(level, source.getPosition(), RINGS);
        if (hole == null) {
            source.sendFailure(Component.literal("No black hole within " + RINGS + " regions of you"));
        }
        return hole;
    }

    private static String describe(BlackHoles.Hole hole, Vec3 from) {
        Vec3 c = hole.centre();
        return String.format(Locale.ROOT, "%s at %.0f %.0f %.0f (region %d %d), %.0f blocks off: edge %.1f blocks (mass %.2f of its kind's), pull GM %.0f, reach %.0f blocks",
                hole.kindId(), c.x, c.y, c.z, hole.spot().regionX(), hole.spot().regionZ(), c.distanceTo(from), hole.edge(), hole.mass(), hole.strength(), hole.reach());
    }

    private static String describe(ServerLevel level, BlackHoles.Hole hole, Vec3 from) {
        return describe(hole, from) + (BlackHoles.found(level, hole.spot()) ? ", found" : ", not found")
                + "; " + ringLine(com.voidreclaimer.blackhole.BlackHoleRings.near(level, hole.centre().x, hole.centre().z));
    }

    /**
     * Whether a hole has a broken ring of the earlier minds (blackhole-ring), and where its core is, so a look or a test finds a ringed
     * hole without flying round them: "ring of 11 pieces 96 blocks out, its core at X Y Z" or "no ring". A ring is in the world only in
     * chunks made since rings came (2026-12-08); the line reads the seed and config {@code blackHoles.ringShare}, not the blocks.
     */
    public static String ringLine(@Nullable com.voidreclaimer.blackhole.BlackHoleRing.Ring ring) {
        if (ring == null) {
            return "no ring";
        }
        com.voidreclaimer.blackhole.BlackHoleRing.Cell core = com.voidreclaimer.blackhole.BlackHoleRing.core(ring);
        return String.format(Locale.ROOT, "ring of %d pieces %.0f blocks out", ring.pieces().size(), ring.radius())
                + (core == null ? ", no core" : ", its core at " + core.x() + " " + core.y() + " " + core.z());
    }

    /** Finds the nearest black hole for good, as coming within its pull does (Phase 3): it shows as a HUD mark from then on. */
    public static int find(CommandSourceStack source) {
        BlackHoles.Hole hole = nearest(source);
        if (hole == null) {
            return 0;
        }
        boolean now = BlackHoles.find(source.getLevel(), hole, BlackHoleFoundEvent.COMMAND, source.getEntity());
        source.sendSuccess(() -> Component.literal((now ? "Found " : "Already found: ") + describe(hole, source.getPosition())), true);
        return now ? 1 : 0;
    }

    /** Makes the nearest black hole not found again (its mark goes), keeping its kind and mass. */
    public static int forget(CommandSourceStack source) {
        BlackHoles.Hole hole = nearest(source);
        if (hole == null) {
            return 0;
        }
        boolean was = BlackHoles.unfind(source.getLevel(), hole.spot());
        source.sendSuccess(() -> Component.literal((was ? "Forgot " : "Was not found: ") + describe(hole, source.getPosition())), true);
        return was ? 1 : 0;
    }

    /** The nearest black hole: its kind, where it is, how far, its edge, mass, pull and reach. */
    public static int show(CommandSourceStack source) {
        BlackHoles.Hole hole = nearest(source);
        if (hole == null) {
            return 0;
        }
        source.sendSuccess(() -> Component.literal(describe(source.getLevel(), hole, source.getPosition())), false);
        // The inner band as it reads the body that ran it (n1201d-debug-blackhole-band): measured from the body's middle, as the wear is.
        String band;
        if (source.getEntity() instanceof ServerPlayer player) {
            band = com.voidreclaimer.blackhole.BlackHoleBodyTides.bandLine(player.getBoundingBox().getCenter().distanceTo(hole.centre()), hole.edge(), hole.innerBand(),
                    com.voidreclaimer.Config.BLACK_HOLE_BODY_WEAR.get(), com.voidreclaimer.blackhole.BlackHoleBodyTides.sparedBy(player));
        } else {
            band = com.voidreclaimer.blackhole.BlackHoleBodyTides.bandLine(source.getPosition().distanceTo(hole.centre()), hole.edge(), hole.innerBand(),
                    com.voidreclaimer.Config.BLACK_HOLE_BODY_WEAR.get(), "no body (not run by a player)");
        }
        source.sendSuccess(() -> Component.literal(band), false);
        return 1;
    }

    /** Every black hole within {@code range} blocks across the plane, nearest first. */
    public static int list(CommandSourceStack source, int range) {
        ServerLevel level = source.getLevel();
        BlackHoleField field = BlackHoles.fieldOf(level);
        if (field == null) {
            source.sendFailure(Component.literal("No black holes in " + level.dimension().location()));
            return 0;
        }
        Vec3 from = source.getPosition();
        var spots = field.near(from.x, from.z, range);
        source.sendSuccess(() -> Component.literal(spots.size() + " black holes within " + range + " blocks"), false);
        for (BlackHoleField.Spot spot : spots) {
            BlackHoles.Hole hole = BlackHoles.of(level, spot);
            String line = hole != null ? describe(level, hole, from) : spot.kind() + " (its saved kind is gone) in region " + spot.regionX() + " " + spot.regionZ();
            source.sendSuccess(() -> Component.literal(line), false);
        }
        return spots.size();
    }

    /** Takes you to the nearest black hole, {@value #GOTO_EDGES} edge radii from its middle on the side toward you. */
    public static int go(CommandSourceStack source, ServerPlayer player) {
        BlackHoles.Hole hole = nearest(source);
        if (hole == null) {
            return 0;
        }
        Vec3 toward = player.position().subtract(hole.centre());
        Vec3 way = toward.lengthSqr() < 1.0e-6 ? new Vec3(1, 0, 0) : toward.normalize();
        Vec3 to = hole.centre().add(way.scale(GOTO_EDGES * hole.edge()));
        player.teleportTo(source.getLevel(), to.x, to.y, to.z, player.getYRot(), player.getXRot());
        source.sendSuccess(() -> Component.literal("Took you to " + describe(hole, to)), false);
        return 1;
    }

    /** Sets the nearest black hole's mass, against its kind's; the level keeps it, and the hole's kind, from then on. */
    public static int mass(CommandSourceStack source, double mass) {
        BlackHoles.Hole hole = nearest(source);
        if (hole == null) {
            return 0;
        }
        BlackHoles.setMass(source.getLevel(), hole, mass);
        BlackHoles.Hole now = BlackHoles.of(source.getLevel(), hole.spot());
        source.sendSuccess(() -> Component.literal("Now " + (now == null ? "gone" : describe(now, source.getPosition()))), true);
        return 1;
    }
}
