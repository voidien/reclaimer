package com.voidreclaimer.gametest.perf;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.gametest.debug.ShowcaseEarthGameTests;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.ship.Ships;
import dev.eriksonn.aeronautics.config.AeroConfig;
import dev.eriksonn.aeronautics.content.blocks.hot_air.BlockEntityLiftingGasProvider;
import dev.eriksonn.aeronautics.content.blocks.hot_air.balloon.ServerBalloon;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;

/**
 * How hard a full burner lifts the showcase's Earth airship at a few values of Aeronautics' {@code hotAirStrength} (i040: at the default a
 * full burner throws a light balloon to the ceiling). It only measures: it sets the strength in the running server's config, never
 * Aeronautics' code, and puts it back. Run it with {@code tools/gametest.sh aero anAirshipClimbBench}; it logs {@code BENCH hotair <strength>:} lines.
 *
 * <p>Each value gets a fresh airship, resting on its cradle as a player's does: the balloon fills with the strength at 0 (so it cannot
 * lift, however long the ship rests), then the value is set and the ship is watched for {@link #WATCH} ticks, its height logged every
 * second. A ship put back and reused remembered the last run (the same value climbed at half or double the rate), so none is.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class HotAirBench {
    private static final double[] STRENGTHS = {0.9, 1.0, 1.1, 1.2, 1.3, 1.4, 1.5};
    private static final int FILL_TICKS = 600;
    private static final int FROM = 40;
    private static final int WATCH = 200;

    private HotAirBench() {}

    @GameTest(template = "empty", timeoutTicks = 20000, batch = "hot_air_bench")
    public static void anAirshipClimbBench(GameTestHelper helper) {
        Exhibit exhibit = ShowcaseEarthGameTests.exhibit(helper, "earth_airship");
        Site site = ShowcaseEarthGameTests.site(helper, exhibit, Set.of());
        double was = AeroConfig.server().physics.hotAirStrength.get();
        // A level with no player and no forced chunk stops ticking (and Sable lets the ship go) after a while, as the village test found:
        // the chunks under the airship are held forced for the bench.
        int cx = site.anchor().getX() >> 4;
        int cz = site.anchor().getZ() >> 4;
        forceAround(site.level(), cx, cz, true);
        Runnable undo = () -> {
            forceAround(site.level(), cx, cz, false);
            AeroConfig.server().physics.hotAirStrength.set(was);
            removeShips(site);
        };
        next(helper, site, undo, 0);
    }

    private static void removeShips(Site site) {
        SubLevelContainer container = SubLevelContainer.getContainer(site.level());
        for (Object any : container == null ? new ArrayList<>() : new ArrayList<>(container.getAllSubLevels())) {
            if (any instanceof ServerSubLevel ship && !ship.isRemoved() && site.shipName(0).equals(ship.getName())) {
                container.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
            }
        }
    }

    /** Builds the airship fresh and runs the {@code index}th value on it, then the next. */
    private static void next(GameTestHelper helper, Site site, Runnable undo, int index) {
        if (index >= STRENGTHS.length) {
            undo.run();
            helper.succeed();
            return;
        }
        removeShips(site);
        ShowcaseEarthGameTests.build(helper, site, 900, undo, () -> {
            ServerSubLevel ship = null;
            SubLevelContainer container = SubLevelContainer.getContainer(site.level());
            for (Object any : container.getAllSubLevels()) {
                if (any instanceof ServerSubLevel found && !found.isRemoved() && site.shipName(0).equals(found.getName())) {
                    ship = found;
                }
            }
            helper.assertTrue(ship != null, "the airship was not built");
            ServerLevel level = site.level();
            BlockPos burner = null;
            for (BlockPos block : Ships.blocksOf(level, ship)) {
                if (level.getBlockEntity(block) instanceof BlockEntityLiftingGasProvider) {
                    burner = block;
                }
            }
            helper.assertTrue(burner != null, "no burner on the airship");
            ServerSubLevel boat = ship;
            BlockPos fire = burner;
            Supplier<String> gas = () -> gasOf(level, fire);
            BlockPos lever = burner.north();
            AeroConfig.server().physics.hotAirStrength.set(0.0);
            BlockState on = level.getBlockState(lever).setValue(LeverBlock.POWERED, true);
            level.setBlock(lever, on, 3);
            double mass = boat.getMassTracker() == null ? -1.0 : boat.getMassTracker().getMass();
            VoidReclaimer.LOGGER.info("BENCH hotair {}: a new airship weighing {}, burner at {}", STRENGTHS[index], mass, burner.toShortString());
            double start = boat.logicalPose().position().y();
            fill(helper, boat, undo, 0, () -> measure(helper, boat, STRENGTHS[index], start, undo, gas, () -> next(helper, site, undo, index + 1)));
        });
    }

    private static void forceAround(ServerLevel level, int cx, int cz, boolean forced) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                level.setChunkForced(cx + dx, cz + dz, forced);
            }
        }
    }

    /** The balloon's own numbers: the lift it gives (in kpg, against the ship's weight), the volume of hot air in it and the volume it can hold. */
    private static String gasOf(ServerLevel level, BlockPos burner) {
        if (level.getBlockEntity(burner) instanceof BlockEntityLiftingGasProvider provider && provider.getBalloon() instanceof ServerBalloon balloon) {
            return String.format(Locale.ROOT, "lift %.1f, hot air %.1f of %.1f (capacity %d)", balloon.getTotalLift(), balloon.getTotalFilledVolume(), balloon.getTotalTargetVolume(), balloon.getCapacity());
        }
        return "no balloon";
    }

    /** The balloon fills with no lift: the ship rests on its cradle meanwhile, and one that has gone says where and when. */
    private static void fill(GameTestHelper helper, ServerSubLevel ship, Runnable undo, int waited, Runnable then) {
        ShowcaseEarthGameTests.guarded(undo, () -> {
            helper.assertTrue(!ship.isRemoved(), "the airship was removed after " + waited + " ticks, last at y " + String.format(Locale.ROOT, "%.2f", ship.logicalPose().position().y()));
            if (waited >= FILL_TICKS) {
                then.run();
            } else {
                helper.runAfterDelay(1, () -> fill(helper, ship, undo, waited + 1, then));
            }
        });
    }

    /** Sets the value and watches the ship rise: its height each second, then the mean rate between ticks {@link #FROM} and {@link #WATCH}. */
    private static void measure(GameTestHelper helper, ServerSubLevel ship, double strength, double start, Runnable undo, Supplier<String> gas, Runnable then) {
        AeroConfig.server().physics.hotAirStrength.set(strength);
        double[] rises = new double[WATCH / 20 + 1];
        watch(helper, ship, strength, start, undo, gas, rises, 0, then);
    }

    private static void watch(GameTestHelper helper, ServerSubLevel ship, double strength, double start, Runnable undo, Supplier<String> gas, double[] rises, int ticks, Runnable then) {
        ShowcaseEarthGameTests.guarded(undo, () -> {
            helper.assertTrue(!ship.isRemoved(), "the airship was removed " + ticks + " ticks into strength " + strength);
            if (ticks % 20 == 0) {
                rises[ticks / 20] = ship.logicalPose().position().y() - start;
            }
            if (ticks < WATCH) {
                helper.runAfterDelay(1, () -> watch(helper, ship, strength, start, undo, gas, rises, ticks + 1, then));
                return;
            }
            double speed = RigidBodyHandle.of(ship).getLinearVelocity(new Vector3d()).y;
            double rose = rises[WATCH / 20] - rises[FROM / 20];
            StringBuilder heights = new StringBuilder();
            for (double rise : rises) {
                heights.append(String.format(Locale.ROOT, "%.1f ", rise));
            }
            VoidReclaimer.LOGGER.info("BENCH hotair {}: rose {} blocks between ticks {} and {} ({} blocks a second on average), {} blocks a second at the end; height each second: {}; {}",
                    strength, String.format(Locale.ROOT, "%.2f", rose), FROM, WATCH, String.format(Locale.ROOT, "%.2f", rose / ((WATCH - FROM) / 20.0)),
                    String.format(Locale.ROOT, "%.2f", speed), heights.toString().trim(), gas.get());
            AeroConfig.server().physics.hotAirStrength.set(0.0);
            then.run();
        });
    }
}
