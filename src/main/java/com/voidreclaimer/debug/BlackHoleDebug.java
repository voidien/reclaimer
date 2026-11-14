package com.voidreclaimer.debug;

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

    /** The nearest black hole: its kind, where it is, how far, its edge, mass, pull and reach. */
    public static int show(CommandSourceStack source) {
        BlackHoles.Hole hole = nearest(source);
        if (hole == null) {
            return 0;
        }
        source.sendSuccess(() -> Component.literal(describe(hole, source.getPosition())), false);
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
            String line = hole != null ? describe(hole, from) : spot.kind() + " (its saved kind is gone) in region " + spot.regionX() + " " + spot.regionZ();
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
