package com.voidreclaimer.gametest.blackholes;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.blackhole.BlackHoleKind;
import com.voidreclaimer.blackhole.BlackHoleField;
import com.voidreclaimer.blackhole.BlackHoleRing;
import com.voidreclaimer.blackhole.BlackHoleRings;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.relic.BuiltinRelics;
import com.voidreclaimer.relic.RelicCoreBlockEntity;
import com.voidreclaimer.relic.Relics;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The broken ring of the earlier minds round a black hole (blackhole-ring). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlackHoleRingGameTests {
    private BlackHoleRingGameTests() {}

    /**
     * The ring round the black hole nearest spawn, as its seed makes it at a share of 1 (the suite runs at 0, so its new chunks keep the
     * black hole tests' flight paths clear: the server-start overrides in {@code TestEventListeners}): 4 edge radii out, past the inner
     * band, a mind wreck's casing and arrays with one data core and one locker. Its core's piece, written into the test's own space as a
     * chunk writes it, holds a data core of the mind kind, whose logs it decodes, and a locker with a medium mind wreck's prize.
     */
    @GameTest(template = "empty")
    public static void aRingCirclesTheHoleWithAMindsCoreInIt(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoleField field = BlackHoles.fieldOf(space);
        helper.assertTrue(field != null, "deep space has no black holes");
        BlackHoleField.Spot spot = field.nearest(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Z.get() + 0.5, 3);
        helper.assertTrue(spot != null, "no black hole near spawn");
        BlackHoleKind kind = space.registryAccess().registryOrThrow(VoidReclaimerRegistries.BLACK_HOLE_KIND).get(spot.kind());
        helper.assertTrue(kind != null, "no kind " + spot.kind());
        helper.assertTrue(BlackHoleRings.near(space, spot.centre().x, spot.centre().z) == null, "the suite's new chunks would have a ring at a share of 0");
        BlackHoleRing.Ring ring = BlackHoleRing.of(space.getSeed(), spot.regionX(), spot.regionZ(), spot.centre().x, spot.centre().y, spot.centre().z,
                kind.radius(), 1.0);
        helper.assertTrue(ring != null, "no ring at a share of 1");
        helper.assertTrue(Math.abs(ring.radius() - 4 * kind.radius()) < 1e-9, "the ring lies " + ring.radius() + " out, not 4 edges of " + kind.radius());
        int reach = (int) ring.radius() + 4;
        int x = (int) Math.floor(spot.centre().x);
        int z = (int) Math.floor(spot.centre().z);
        List<Relics.Placed> blocks = BlackHoleRings.blocks(ring, x - reach, z - reach, x + reach, z + reach);
        long cores = blocks.stream().filter(block -> block.state().is(ModBlocks.RELIC_CORE.get())).count();
        long lockers = blocks.stream().filter(block -> block.state().is(ModBlocks.RELIC_LOCKER.get())).count();
        long arrays = blocks.stream().filter(block -> block.state().is(ModBlocks.RELIC_ARRAY.get())).count();
        long casing = blocks.stream().filter(block -> block.state().is(ModBlocks.RELIC_CASING.get())).count();
        helper.assertTrue(cores == 1 && lockers == 1, "the ring has " + cores + " cores and " + lockers + " lockers, not one of each");
        helper.assertTrue(arrays > 20 && casing > 2 * arrays && arrays + casing + 2 == blocks.size(),
                "the ring is " + arrays + " arrays and " + casing + " casing of " + blocks.size() + " blocks");
        double inner = kind.innerBand() * kind.radius();
        for (Relics.Placed block : blocks) {
            double out = Math.hypot(block.at().getX() + 0.5 - spot.centre().x, block.at().getZ() + 0.5 - spot.centre().z);
            helper.assertTrue(out > inner, block.at() + " lies inside the inner band, " + out + " out");
        }

        // The core's piece, moved into the test's space and written as a chunk writes its share.
        BlockPos core = blocks.stream().filter(block -> block.state().is(ModBlocks.RELIC_CORE.get())).findFirst().orElseThrow().at();
        BlockPos origin = helper.absolutePos(new BlockPos(1, 1, 1));
        List<Relics.Placed> piece = blocks.stream()
                .filter(block -> Math.abs(block.at().getX() - core.getX()) <= 1 && Math.abs(block.at().getZ() - core.getZ()) <= 1)
                .map(block -> new Relics.Placed(origin.offset(block.at().subtract(core)), block.state(), block.tag())).toList();
        Relics.write(helper.getLevel(), BlackHoleRings.RING, piece, at -> true);
        helper.assertTrue(helper.getLevel().getBlockEntity(origin) instanceof RelicCoreBlockEntity written && Relics.MIND.equals(written.kind()),
                "the ring's core does not hold the earlier minds' logs");
        helper.assertTrue(helper.getLevel().getBlockEntity(origin.above()) instanceof RandomizableContainerBlockEntity locker
                && BuiltinRelics.MIND_MEDIUM_PRIZE.equals(locker.getLootTable()), "the ring's locker does not hold a medium mind wreck's prize");
        helper.succeed();
    }
}
