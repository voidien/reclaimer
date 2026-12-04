package com.voidreclaimer.gametest.blackholes;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.api.event.BlackHoleFoundEvent;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.blackhole.Gravimeter;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.network.GravimeterPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * What a Gravimeter reads (black holes Phase 3 PR 3). Each test stands {@link #OFF} blocks plus the black hole's reach from one black hole,
 * fifteen or seventeen regions east of spawn: outside its pull, so coming near does not find it, and nearer it than to any other, since
 * black holes lie at least a tenth of a region (2,000 blocks) inside their own.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlackHoleGravimeterGameTests {
    /** How far past its reach the body stands. */
    private static final double OFF = 200.0;

    private BlackHoleGravimeterGameTests() {}

    /** Where a body stands for these tests: {@link #OFF} past the hole's reach, east of it. */
    private static Vec3 beside(BlackHoles.Hole hole) {
        return hole.centre().add(hole.reach() + OFF, 0.0, 0.0);
    }

    /**
     * Unfitted, a body reads nothing and pays nothing; fitted, it pays its drain each second and reads the nearest black hole as a full
     * mark with its middle, edge and kind, which finds it for good, told to addons once as {@link BlackHoleFoundEvent#SENSED} with the
     * player; with no power it reads nothing.
     */
    @GameTest(template = "empty")
    public static void aGravimeterReadsAndFindsOnlyWhileFitted(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoleKnownGameTests.eastOfSpawn(space, 15);
        helper.assertTrue(hole != null, "no black hole fifteen regions east of spawn");
        helper.assertTrue(hole.reach() + OFF < Config.BLACK_HOLE_REGION.get() / 10.0, "the test's spot is not nearer this black hole than any other");
        BlackHoles.forget(space, hole.spot());
        Vec3 at = beside(hole);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
        List<BlackHoleFoundEvent> told = new ArrayList<>();
        Consumer<BlackHoleFoundEvent> addon = event -> told.add(event);
        NeoForge.EVENT_BUS.addListener(addon);
        try {
            float before = player.getData(ModAttachments.ENERGY).energy();
            helper.assertTrue(!Gravimeter.has(player) && Gravimeter.second(player).equals(GravimeterPayload.NONE),
                    "a body with no Gravimeter read " + Gravimeter.second(player));
            helper.assertTrue(player.getData(ModAttachments.ENERGY).energy() == before && !BlackHoles.found(space, hole.spot()),
                    "a body with no Gravimeter paid for it, or found the black hole");

            TestPlayers.installModule(player, ModuleKind.SENSOR, 0, new ItemStack(ModItems.GRAVIMETER.get()));
            helper.assertTrue(Gravimeter.has(player), "the module did not count");
            before = player.getData(ModAttachments.ENERGY).energy();
            GravimeterPayload read = Gravimeter.second(player);
            float drained = before - player.getData(ModAttachments.ENERGY).energy();
            helper.assertTrue(Math.abs(drained - Config.GRAVIMETER_ENERGY.get().floatValue()) < 0.01f, "a second drained " + drained);
            GravimeterPayload.Reading reading = read.reading().orElse(null);
            helper.assertTrue(reading != null && reading.full() && reading.centre().equals(hole.centre()) && reading.edge() == hole.edge()
                    && reading.kind().equals(hole.kindId()), "it read " + read + " beside " + hole.kindId() + " at " + hole.centre());
            helper.assertTrue(BlackHoles.found(space, hole.spot()), "a full reading did not find the black hole");
            helper.assertTrue(told.size() == 1 && BlackHoleFoundEvent.SENSED.equals(told.get(0).getHow()) && told.get(0).getFinder() == player,
                    "addons were told " + told.size() + " times, the first as found by " + (told.isEmpty() ? "nothing" : told.get(0).getHow()));
            Gravimeter.second(player);
            helper.assertTrue(told.size() == 1, "a black hole found already was found again");

            EnergyData energy = player.getData(ModAttachments.ENERGY);
            player.setData(ModAttachments.ENERGY, new EnergyData(0f, energy.capacity(), true));
            GravimeterPayload dark = Gravimeter.second(player);
            player.setData(ModAttachments.ENERGY, energy);
            helper.assertTrue(dark.equals(GravimeterPayload.NONE), "a Gravimeter with no power read " + dark);
            helper.succeed();
        } finally {
            NeoForge.EVENT_BUS.unregister(addon);
            BlackHoles.forget(space, hole.spot());
            TestPlayers.remove(player);
        }
    }

    /** The ranges, by the true distance: past the range nothing, between the two a bearing (not full, so not found), within the mark's range a full mark; none on Earth. */
    @GameTest(template = "empty")
    public static void aGravimeterReadsABearingFarOffAndNothingPastItsRange(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoleKnownGameTests.eastOfSpawn(space, 17);
        helper.assertTrue(hole != null, "no black hole seventeen regions east of spawn");
        helper.assertTrue(hole.reach() + OFF < Config.BLACK_HOLE_REGION.get() / 10.0, "the test's spot is not nearer this black hole than any other");
        Vec3 at = beside(hole);
        double distance = at.distanceTo(hole.centre());
        Optional<Gravimeter.Reading> far = Gravimeter.reading(space, at, distance + 1.0, distance - 1.0);
        helper.assertTrue(far.isPresent() && !far.get().full() && far.get().hole().spot().equals(hole.spot()), "past the mark's range it read " + far);
        Optional<Gravimeter.Reading> near = Gravimeter.reading(space, at, distance + 1.0, distance + 1.0);
        helper.assertTrue(near.isPresent() && near.get().full(), "within the mark's range it read " + near);
        helper.assertTrue(Gravimeter.reading(space, at, distance - 1.0, distance - 1.0).isEmpty(), "past its range it read a black hole");
        helper.assertTrue(Gravimeter.reading(space, at, 0.0, 0.0).isEmpty(), "with no range it read a black hole");
        // Straight above it the plane's distance is nothing, so the range is by the true distance, height and all.
        Vec3 above = hole.centre().add(0.0, distance, 0.0);
        helper.assertTrue(Gravimeter.reading(space, above, distance - 1.0, distance - 1.0).isEmpty(),
                "straight above it, past its range by height alone, it read a black hole");
        helper.assertTrue(Gravimeter.reading(space, above, distance + 1.0, distance + 1.0).isPresent(), "straight above it, within its range, it read nothing");
        helper.assertTrue(Gravimeter.reading(helper.getLevel().getServer().overworld(), at, distance + 1.0, distance + 1.0).isEmpty(),
                "the overworld has black holes to read");
        helper.succeed();
    }
}
