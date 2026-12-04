package com.voidreclaimer.gametest.world;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.ProbeLostEvent;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.blackholes.BlackHoleKnownGameTests;
import com.voidreclaimer.probe.ProbeFlights;
import com.voidreclaimer.probe.ProbeLauncherBlockEntity;
import com.voidreclaimer.probe.ProbeMath;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A probe whose straight line crosses a black hole's edge is lost to it (black holes Phase 3, the owner's extra tick of 2026-11-14). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ProbeLostGameTests {
    private ProbeLostGameTests() {}

    /**
     * Fired across a black hole, a shot is paid for as any other (energy, a casing and the payload), but no flight starts; addons are told
     * once, with where its line met the edge, and the black hole is not found by it. Aimed beside it, the same launcher's shot flies.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShotAcrossABlackHoleIsLostToIt(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoleKnownGameTests.eastOfSpawn(space, 21);
        helper.assertTrue(hole != null, "no black hole twenty-one regions east of spawn");
        BlackHoles.forget(space, hole.spot());
        int out = (int) Math.ceil(hole.edge()) + 40;
        BlockPos at = BlockPos.containing(hole.centre().add(-out, 0, 0));
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            BlockPos across = BlockPos.containing(hole.centre().add(out, 0, 0));
            BlockPos beside = at.offset(0, 0, 2 * out);
            List<ProbeLostEvent> told = new ArrayList<>();
            Consumer<ProbeLostEvent> addon = event -> told.add(event);
            NeoForge.EVENT_BUS.addListener(addon);
            try {
                space.setBlock(at, ModBlocks.PROBE_LAUNCHER.get().defaultBlockState(), 3);
                ProbeLauncherBlockEntity launcher = (ProbeLauncherBlockEntity) space.getBlockEntity(at);
                for (int slot = 0; slot < launcher.coils().getSlots(); slot++) {
                    launcher.coils().setStackInSlot(slot, new ItemStack(ModItems.LAUNCHER_COIL.get()));
                }
                launcher.payload().setStackInSlot(0, new ItemStack(ModItems.RELAY.get(), 2));
                launcher.casings().setStackInSlot(0, new ItemStack(ModItems.PROBE_CASING.get(), 2));
                launcher.energy().receiveEnergy(Integer.MAX_VALUE, false);
                launcher.setTarget(across);
                launcher.setSpeed(Config.PROBE_MIN_RPM.get());
                Vec3 from = launcher.place();
                double distance = from.distanceTo(Vec3.atCenterOf(across));
                helper.assertTrue(distance <= launcher.range(), "the shot across is out of range: " + distance + " of " + launcher.range());
                int full = launcher.storedEnergy();
                UUID owner = UUID.randomUUID();
                String refused = launcher.fire(owner);
                helper.assertTrue(refused == null, "the shot across stayed on " + refused);
                int cost = ProbeMath.shotEnergy(distance, Config.PROBE_FE_BASE.get(), Config.PROBE_FE_PER_THOUSAND.get());
                helper.assertTrue(launcher.storedEnergy() == full - cost, "a lost shot cost " + (full - launcher.storedEnergy()) + " FE, not " + cost);
                helper.assertTrue(launcher.casings().getStackInSlot(0).getCount() == 1 && launcher.payload().getStackInSlot(0).getCount() == 1,
                        "a lost shot did not use a casing and its payload");
                helper.assertTrue(ProbeFlights.of(space).stream().noneMatch(flight -> flight.target().equals(across)), "a lost shot flies on");
                helper.assertTrue(told.size() == 1, "addons were told of " + told.size() + " lost shots");
                ProbeLostEvent lost = told.get(0);
                helper.assertTrue(lost.launcher().equals(at) && lost.target().equals(across) && lost.payload().is(ModItems.RELAY.get())
                        && owner.equals(lost.by()) && lost.blackHole().equals(hole.centre()), "addons were told of the wrong shot");
                double fromEdge = lost.lostAt().distanceTo(hole.centre());
                helper.assertTrue(Math.abs(fromEdge - hole.edge()) < 0.01 && lost.lostAt().distanceTo(from) < from.distanceTo(hole.centre()),
                        "it was lost " + fromEdge + " blocks from the middle, not at the near edge of " + hole.edge());
                helper.assertTrue(!BlackHoles.found(space, hole.spot()), "a lost shot found the black hole");

                launcher.setTarget(beside);
                launcher.setSpeed(Config.PROBE_MIN_RPM.get());
                refused = launcher.fire(owner);
                helper.assertTrue(refused == null, "the shot beside stayed on " + refused);
                helper.assertTrue(ProbeFlights.of(space).stream().anyMatch(flight -> flight.target().equals(beside)), "a shot beside it was lost");
                helper.assertTrue(told.size() == 1, "a shot beside it was told as lost");
                helper.succeed();
            } finally {
                NeoForge.EVENT_BUS.unregister(addon);
                ProbeFlights.forget(space, across);
                ProbeFlights.forget(space, beside);
                space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
            }
        });
    }
}
