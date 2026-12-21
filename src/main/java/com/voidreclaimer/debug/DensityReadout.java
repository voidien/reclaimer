package com.voidreclaimer.debug;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.voidreclaimer.Config;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.dust.DustTicker;
import java.util.List;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/**
 * {@code /void_reclaimer debug density}: the dust cloud where the command runs, its density there, and what that density gives a still
 * body, a flying one and a collecting helper drone, a minute (the 12-20 machine-rate pass had to work the density out from a lap of
 * {@code debug pace}). Run by a player, it samples at the middle of the player's box and counts the body's dust intake, as
 * {@code DustTicker} does (the first version sampled at the feet and left the intake out, so a tall Mech read 0.42 where it gathered at
 * 0.60, 2.53 a minute against 3.91 measured). Read only: it samples the field as {@code DustTicker} and {@code HelperDrone.gather} do,
 * and changes nothing.
 */
public final class DensityReadout {
    private DensityReadout() {}

    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("density").executes(ctx -> run(ctx.getSource()));
    }

    private static int run(CommandSourceStack source) {
        DustField field = DustField.of(source.getLevel());
        if (field == null) {
            source.sendFailure(Component.literal("No dust field in " + source.getLevel().dimension().location()));
            return 0;
        }
        Vec3 at = source.getPosition();
        double intake = 1.0;
        if (source.getEntity() instanceof net.minecraft.server.level.ServerPlayer player) {
            at = player.getBoundingBox().getCenter();
            intake = com.voidreclaimer.body.Bodies.stats(player).dustIntake();
        }
        DustField.Sample sample = field.sample(at);
        String kind = sample.inCloud() ? DustKinds.name(source.registryAccess(), sample.cloud().kind()).getString() : "";
        List<String> lines = lines(sample.inCloud(), kind, sample.density(), Config.DUST_TRICKLE.get(), Config.DUST_SCOOP.get(),
                Config.HELPER_COLLECT_RATE.get(), Config.HELPER_TANK.get(), intake);
        lines.forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return (int) Math.round(sample.density() * 100.0);
    }

    /**
     * The readout's lines, pure: {@code trickle} is dust a second at density 1 holding still, {@code scoop} dust a block flown at
     * density 1, {@code collectRate} a drone's share of a still body's gain, {@code tank} what a drone holds before it flies home,
     * {@code intake} the body's dust intake (1 when no player runs it), which a drone's gain does not have.
     */
    public static List<String> lines(boolean inCloud, String kind, double density, double trickle, double scoop, double collectRate, double tank,
            double intake) {
        if (!inCloud) {
            return List.of("No dust cloud here (`dust locate` finds the nearest).");
        }
        double bare = perMinute(density, 0.0, trickle, scoop);
        double still = bare * intake;
        double atTen = perMinute(density, 10.0, trickle, scoop) * intake;
        double drone = bare * collectRate;
        return List.of(
                kind + " cloud, density " + two(density) + " here.",
                "  still: " + two(still) + " a minute; flying at 10 b/s: " + two(atTen) + " a minute" + (intake == 1.0 ? "" : " (the body's intake x" + two(intake) + ")"),
                "  a collecting drone here: " + two(drone) + " a minute, a " + two(tank) + " tank every " + two(drone > 0.0 ? tank / drone : 0.0) + " min");
    }

    /** Dust a minute at {@code density} moving {@code blocksPerSecond}, as {@link DustTicker#gainPerTick} gives it each tick. */
    static double perMinute(double density, double blocksPerSecond, double trickle, double scoop) {
        return DustTicker.gainPerTick(density, blocksPerSecond / 20.0, trickle, scoop) * 20.0 * 60.0;
    }

    private static String two(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }
}
