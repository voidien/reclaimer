package com.voidreclaimer.gametest.ships;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.ShipSpeed;
import com.voidreclaimer.debug.SweepTrace;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.ship.motion.ShipSweeper;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * {@code debug sweep} says why a ship is swept at all (the owner's yes of 2026-11-22 on n1116z-debug-sweep-why): a beam spun in place is fast
 * by its turn alone, as a ring spun for gravity is, and a beam going straight is fast by its speed.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SweepWhyGameTests {
    private SweepWhyGameTests() {}

    private static final String BATCH = "sweep_why";
    private static final BlockPos SPINNER = new BlockPos(446_000, 200, 0);
    private static final BlockPos DART = new BlockPos(446_000, 200, 100);
    /** A beam 41 blocks long, so its tips are 20 out; spun at 600 degrees a second a tip goes about 209 blocks a second, 5 blocks a step. */
    private static final int HALF = 20;
    private static final double DEGREES = 600.0;
    /** 40 blocks a second is a block a step, past the 0.83 that is safe. */
    private static final double SPEED = 40.0;

    @AfterBatch(batch = BATCH)
    public static void after(ServerLevel level) {
        ShipSpeedLimitGameTests.sweepRestore();
    }

    /** A line of iron {@code 2 * half + 1} long through {@code pos}, along x, made a ship named {@code name}. */
    private static ServerSubLevel beam(ServerLevel space, BlockPos pos, int half, String name) {
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-half - 6, -3, -6), pos.offset(half + 6, 40, 6))) {
            if (!space.getBlockState(at).isAir()) {
                space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
            }
        }
        for (int dx = -half; dx <= half; dx++) {
            space.setBlock(pos.east(dx), Blocks.IRON_BLOCK.defaultBlockState(), 3);
        }
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(pos, space, 4000, null);
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(space, pos, gathered.blocks(), gathered.boundingBox());
        ship.setName(name);
        return ship;
    }

    /** What {@code debug sweep NAME} says, run as a game master. */
    private static List<String> said(ServerLevel space, String name) {
        List<String> lines = new ArrayList<>();
        CommandSource sink = new CommandSource() {
            @Override
            public void sendSystemMessage(Component message) {
                lines.add(message.getString());
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
        var source = space.getServer().createCommandSourceStack().withLevel(space).withPermission(Commands.LEVEL_GAMEMASTERS).withSource(sink);
        try {
            space.getServer().getCommands().getDispatcher().execute("void_reclaimer debug sweep " + name, source);
        } catch (CommandSyntaxException e) {
            throw new IllegalStateException("debug sweep " + name + " did not run: " + e.getMessage());
        }
        return lines;
    }

    private static String whyLine(List<String> lines) {
        return lines.stream().filter(line -> line.startsWith("  Why it is swept")).findFirst().orElse(null);
    }

    private static void remove(ServerLevel space, ServerSubLevel ship) {
        if (!ship.isRemoved()) {
            SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
        }
    }

    /**
     * A beam spinning in place with its middle still: every fast step it kept is fast by its turn alone, with the spin and the reach it has,
     * and {@code debug sweep} says so on the line after its head. A beam going 40 blocks a second in a straight line: every fast step it kept
     * is fast by its speed, and the command says that and not a turn.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    public static void debugSweepSaysWhyAShipIsSwept(GameTestHelper helper) {
        ShipSpeedLimitGameTests.sweepSetup();
        ServerLevel space = ShipSpeedLimitGameTests.space(helper);
        TestAreas.inEntityTickingArea(helper, space, SPINNER, 3, () -> TestAreas.inEntityTickingArea(helper, space, DART, 3, () -> {
            ServerSubLevel ring = beam(space, SPINNER, HALF, "vr_test_why_ring");
            ServerSubLevel dart = beam(space, DART, 2, "vr_test_why_dart");
            // Twenty ticks first, as the other sweep tests wait: a speed is an impulse by the ship's mass, which a new ship has not got yet.
            helper.runAfterDelay(20, () -> {
                ShipSpeed.spin(ring, new Vec3(0, DEGREES, 0));
                ShipSpeed.set(dart, new Vec3(0, SPEED, 0));
                helper.runAfterDelay(12, () -> {
                    StringBuilder wrong = new StringBuilder();
                    SweepTrace ringTrace = ShipSweeper.trace(ring);
                    List<SweepTrace.Step> turned = ringTrace == null ? List.of() : ringTrace.steps().stream().filter(SweepTrace.Step::explained).toList();
                    if (turned.size() < 8 || !turned.stream().allMatch(step -> step.byTurnAlone() && !step.bySpeed() && !step.afterAStop())) {
                        wrong.append(String.format(Locale.ROOT, " the spinner kept %d explained steps, %d of them by its turn alone;", turned.size(),
                                turned.stream().filter(SweepTrace.Step::byTurnAlone).count()));
                    }
                    for (SweepTrace.Step step : turned) {
                        double want = Math.toRadians(DEGREES);
                        if (Math.abs(step.spin - want) > 0.15 * want || step.reach < HALF - 1.0 || step.reach > HALF + 3.0 || !step.reachMeasured
                                || step.ownBoxes < 1 || step.pieces < 1) {
                            wrong.append(String.format(Locale.ROOT, " the spinner's step at tick %d.%d read spin %.2f (of %.2f), reach %.1f (%s), %d boxes, %d pieces;",
                                    step.tick, step.index, step.spin, want, step.reach, step.reachMeasured ? "measured" : "not measured", step.ownBoxes,
                                    step.pieces));
                            break;
                        }
                    }
                    List<String> ringSaid = said(space, "vr_test_why_ring");
                    String ringWhy = whyLine(ringSaid);
                    if (ringWhy == null || !ringWhy.contains("fast by its turn alone: its speed ") || ringWhy.contains("fast by its speed")
                            || !ringWhy.contains(" fast by speed, ") || !ringWhy.contains(" by turn alone, 0 only after a stop")
                            || ringSaid.indexOf(ringWhy) != 1) {
                        wrong.append(" the command said of the spinner: ").append(ringSaid).append(';');
                    }
                    SweepTrace dartTrace = ShipSweeper.trace(dart);
                    List<SweepTrace.Step> fast = dartTrace == null ? List.of() : dartTrace.steps().stream().filter(SweepTrace.Step::explained).toList();
                    if (fast.size() < 6 || !fast.stream().allMatch(step -> step.bySpeed() && !step.byTurnAlone())) {
                        wrong.append(String.format(Locale.ROOT, " the dart kept %d explained steps, %d of them by its speed;", fast.size(),
                                fast.stream().filter(SweepTrace.Step::bySpeed).count()));
                    }
                    List<String> dartSaid = said(space, "vr_test_why_dart");
                    String dartWhy = whyLine(dartSaid);
                    if (dartWhy == null || !dartWhy.contains("fast by its speed: ") || dartWhy.contains("by its turn alone:") || !dartWhy.contains(" by turn alone, 0 only")
                            || dartWhy.contains(" its spin ")) {
                        wrong.append(" the command said of the dart: ").append(dartSaid).append(';');
                    }
                    remove(space, ring);
                    remove(space, dart);
                    helper.assertTrue(wrong.isEmpty(), "debug sweep did not say why a ship is swept:" + wrong);
                    helper.succeed();
                });
            });
        }));
    }
}
