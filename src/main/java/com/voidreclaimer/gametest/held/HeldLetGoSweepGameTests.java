package com.voidreclaimer.gametest.held;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.body.BuiltinBodies;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The let-go sweep (the owner's answer of 2026-11-29, {@code n1128t-letgo-angle-sweep}): each built-in body that parks, on a deck turned
 * 0°, 20°, 45° and 90°, is parked, let go, and has both its box sets clear of the deck: its own boxes and its real box, which vanilla's move
 * and Sable's collision go by ({@code Holds.letGoBoxes}). The blocking finding of {@code held-big-lift}, a Titan's real box left in a deck
 * turned 20°, was one angle and one body; this asks each.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HeldLetGoSweepGameTests {
    private HeldLetGoSweepGameTests() {}

    private static final String SHIP = "held_letgo_sweep_ship";
    private static final String SHUTTLE = "held_letgo_sweep_shuttle";
    private static final String TITAN = "held_letgo_sweep_titan";

    @AfterBatch(batch = SHIP)
    public static void afterShip(ServerLevel level) {
        Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
    }

    @AfterBatch(batch = SHUTTLE)
    public static void afterShuttle(ServerLevel level) {
        Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
    }

    @AfterBatch(batch = TITAN)
    public static void afterTitan(ServerLevel level) {
        Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = SHIP)
    public static void aFrigateLetGoOffAFlatDeckIsClear(GameTestHelper helper) {
        frigate(helper, 624_000, 0.0);
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = SHIP)
    public static void aFrigateLetGoOffADeckTurned20IsClear(GameTestHelper helper) {
        frigate(helper, 624_200, 20.0);
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = SHIP)
    public static void aFrigateLetGoOffADeckTurned45IsClear(GameTestHelper helper) {
        frigate(helper, 624_400, 45.0);
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = SHIP)
    public static void aFrigateLetGoOffAWallIsClear(GameTestHelper helper) {
        frigate(helper, 624_600, 90.0);
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = SHUTTLE)
    public static void aShuttleLetGoOffAFlatDeckIsClear(GameTestHelper helper) {
        shuttle(helper, 626_000, 0.0);
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = SHUTTLE)
    public static void aShuttleLetGoOffADeckTurned20IsClear(GameTestHelper helper) {
        shuttle(helper, 626_200, 20.0);
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = SHUTTLE)
    public static void aShuttleLetGoOffADeckTurned45IsClear(GameTestHelper helper) {
        shuttle(helper, 626_400, 45.0);
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = SHUTTLE)
    public static void aShuttleLetGoOffAWallIsClear(GameTestHelper helper) {
        shuttle(helper, 626_600, 90.0);
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = TITAN)
    public static void aTitanLetGoOffAFlatDeckIsClear(GameTestHelper helper) {
        titan(helper, 628_000, 0.0);
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = TITAN)
    public static void aTitanLetGoOffADeckTurned20IsClear(GameTestHelper helper) {
        titan(helper, 628_300, 20.0);
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = TITAN)
    public static void aTitanLetGoOffADeckTurned45IsClear(GameTestHelper helper) {
        titan(helper, 628_600, 45.0);
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = TITAN)
    public static void aTitanLetGoOffAWallIsClear(GameTestHelper helper) {
        titan(helper, 628_900, 90.0);
    }

    private static void frigate(GameTestHelper helper, int x, double degrees) {
        sweep(helper, new BlockPos(x, 230, 3_400), BuiltinBodies.SHIP, degrees, 20, 12, new BlockPos(0, 0, -12), 40, new Vec3(-6.0, 1.0, -6.0));
    }

    /**
     * The field's Gravity Generator, a full block on the deck, stands further off than for the Frigate: at (0, 0, −12) a parked Shuttle's
     * nacelle came to rest on it, and it stood with its body 0.55 over the deck (shuttle-parks-on-generator, 2026-11-29).
     */
    private static void shuttle(GameTestHelper helper, int x, double degrees) {
        sweep(helper, new BlockPos(x, 230, 3_400), BuiltinBodies.SHUTTLE, degrees, 20, 12, new BlockPos(0, 0, -18), 40, new Vec3(-6.0, 1.0, -6.0));
    }

    /** A Titan stands 22 blocks along its up: a deck turned toward a wall swings it that far out, so more is cleared round it. */
    private static void titan(GameTestHelper helper, int x, double degrees) {
        sweep(helper, new BlockPos(x, 230, 3_800), BuiltinBodies.TITAN, degrees, 30, 26, new BlockPos(7, 0, -2), 56, new Vec3(0.0, 1.0, 0.0));
    }

    /** Parks {@code size} on the deck, lets it go, and asks that both its box sets are clear of the deck once it is let go. */
    private static void sweep(GameTestHelper helper, BlockPos pos, ResourceKey<Chassis> size, double degrees, int half, int clear, BlockPos generator,
                              int field, Vec3 spot) {
        HeldBigLetGoGameTests.letGo(helper, pos, size, degrees, half, clear, generator, field, spot, (facts, numbers) -> {
            String at = String.format(java.util.Locale.ROOT, "at %.0f°: %s", degrees, facts);
            VoidReclaimer.LOGGER.info("HOLD let-go sweep: {}", at);
            helper.assertTrue(numbers[2] >= -1.0E-3, "its own boxes were let go in the deck: " + at);
            helper.assertTrue(numbers[5] >= -1.0E-3, "its real box was let go in the deck: " + at);
        });
    }
}
