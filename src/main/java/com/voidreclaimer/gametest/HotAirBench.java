package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.ShowcaseBuilder;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.ship.Ships;
import dev.eriksonn.aeronautics.config.AeroConfig;
import dev.eriksonn.aeronautics.content.blocks.hot_air.BlockEntityLiftingGasProvider;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * How hard a full burner lifts the showcase's Earth airship at a few values of Aeronautics' {@code hotAirStrength} (i040: at the default a
 * full burner throws a light balloon to the ceiling). It only measures: it sets the strength in the running server's config, never
 * Aeronautics' code, and puts it back. Run it with {@code tools/gametest.sh aero anAirshipClimbBench}; it logs {@code BENCH hotair <strength>:} lines.
 *
 * <p>The balloon fills with the strength at 0, so it cannot lift; then each value is set, the ship put back on the cradle's height with no
 * speed, and watched for {@link #WATCH} ticks. The climb is the rise between ticks {@link #FROM} and {@link #WATCH}: a ship that is still
 * accelerating shows a larger speed at the end than its mean, so both are logged.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class HotAirBench {
    private static final double[] STRENGTHS = {1.5, 1.0, 0.75, 0.6, 0.5, 0.4, 0.3, 0.2};
    private static final int FILL_TICKS = 200;
    private static final int FROM = 20;
    private static final int WATCH = 100;

    private HotAirBench() {}

    @GameTest(template = "empty", timeoutTicks = 4000, batch = "hot_air_bench")
    public static void anAirshipClimbBench(GameTestHelper helper) {
        Exhibit exhibit = ShowcaseEarthGameTests.exhibit(helper, "earth_airship");
        Site site = ShowcaseEarthGameTests.site(helper, exhibit, Set.of());
        double was = AeroConfig.server().physics.hotAirStrength.get();
        Runnable undo = () -> {
            AeroConfig.server().physics.hotAirStrength.set(was);
            SubLevelContainer container = SubLevelContainer.getContainer(site.level());
            for (Object any : container == null ? new ArrayList<>() : new ArrayList<>(container.getAllSubLevels())) {
                if (any instanceof ServerSubLevel ship && !ship.isRemoved() && site.shipName(0).equals(ship.getName())) {
                    container.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                }
            }
        };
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
            int capacity = -1;
            for (BlockPos block : Ships.blocksOf(level, ship)) {
                if (level.getBlockEntity(block) instanceof BlockEntityLiftingGasProvider provider) {
                    burner = block;
                    capacity = provider.getBalloon() == null ? -1 : (int) provider.getBalloon().getCapacity();
                }
            }
            helper.assertTrue(burner != null, "no burner on the airship");
            ServerSubLevel boat = ship;
            BlockPos lever = burner.north();
            AeroConfig.server().physics.hotAirStrength.set(0.0);
            BlockState on = level.getBlockState(lever).setValue(LeverBlock.POWERED, true);
            level.setBlock(lever, on, 3);
            Vector3d start = new Vector3d(boat.logicalPose().position());
            Quaterniond turn = new Quaterniond(boat.logicalPose().orientation());
            double mass = boat.getMassTracker() == null ? -1.0 : boat.getMassTracker().getMass();
            VoidReclaimer.LOGGER.info("BENCH hotair: the airship weighs {} and its balloon holds {} (burner at {}, lever {})", mass, capacity, burner.toShortString(), lever.toShortString());
            fill(helper, boat, start, turn, undo, 0);
        });
    }

    /** The balloon fills with no lift: the ship is watched every second, so a ship that has gone says where and when. */
    private static void fill(GameTestHelper helper, ServerSubLevel ship, Vector3d start, Quaterniond turn, Runnable undo, int waited) {
        helper.assertTrue(!ship.isRemoved(), "the airship was removed after " + waited + " ticks, last at y " + String.format(Locale.ROOT, "%.2f", ship.logicalPose().position().y()) + " (it started at " + start.y + ")");
        if (waited % 20 == 0) {
            VoidReclaimer.LOGGER.info("BENCH hotair: filling, tick {}: y {}, speed {}", waited, String.format(Locale.ROOT, "%.2f", ship.logicalPose().position().y()),
                    String.format(Locale.ROOT, "%.2f", RigidBodyHandle.of(ship).getLinearVelocity(new Vector3d()).length()));
        }
        if (waited >= FILL_TICKS) {
            measure(helper, ship, start, turn, 0, undo);
        } else {
            helper.runAfterDelay(1, () -> fill(helper, ship, start, turn, undo, waited + 1));
        }
    }

    private static void measure(GameTestHelper helper, ServerSubLevel ship, Vector3d start, Quaterniond turn, int index, Runnable undo) {
        if (index >= STRENGTHS.length) {
            undo.run();
            helper.succeed();
            return;
        }
        double strength = STRENGTHS[index];
        RigidBodyHandle body = RigidBodyHandle.of(ship);
        body.teleport(new Vector3d(start), turn);
        body.addLinearAndAngularVelocity(body.getLinearVelocity(new Vector3d()).negate(), body.getAngularVelocity(new Vector3d()).negate());
        AeroConfig.server().physics.hotAirStrength.set(strength);
        double[] at = new double[2];
        helper.runAfterDelay(FROM, () -> {
            at[0] = ship.logicalPose().position().y();
            helper.runAfterDelay(WATCH - FROM, () -> {
                at[1] = ship.logicalPose().position().y();
                double rise = at[1] - at[0];
                double speed = body.getLinearVelocity(new Vector3d()).y;
                VoidReclaimer.LOGGER.info("BENCH hotair {}: rose {} blocks between ticks {} and {} ({} blocks a second on average), {} blocks a second at the end, {} above where it started",
                        strength, String.format(Locale.ROOT, "%.2f", rise), FROM, WATCH, String.format(Locale.ROOT, "%.2f", rise / ((WATCH - FROM) / 20.0)),
                        String.format(Locale.ROOT, "%.2f", speed), String.format(Locale.ROOT, "%.2f", ship.logicalPose().position().y() - start.y));
                AeroConfig.server().physics.hotAirStrength.set(0.0);
                helper.runAfterDelay(60, () -> measure(helper, ship, start, turn, index + 1, undo));
            });
        });
    }
}
