package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.relic.RelicShape;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.relic.RelicField;
import com.voidreclaimer.relic.Relics;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The graveyard (relic-graveyard): a lost fleet, one relic, only where the config lets one lie. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GraveyardGameTests {
    private static final int SEEDS = 4_000;

    private GraveyardGameTests() {}

    private static Relics.Entry graveyard(List<Relics.Entry> designs, GameTestHelper helper) {
        Relics.Entry entry = designs.stream().filter(design -> design.id().equals(VoidReclaimer.id("graveyard"))).findFirst().orElse(null);
        helper.assertTrue(entry != null && Relics.isGraveyard(entry), "no graveyard design built from the graveyard shape");
        return entry;
    }

    /** The registered graveyard builds the same twice, across more than one chunk, with one core and a locker in every hull. */
    @GameTest(template = "empty")
    public static void theGraveyardIsOneRelicOfManyHulls(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        Relics.Entry entry = graveyard(Relics.designs(space), helper);
        RelicField.Spot spot = new RelicField.Spot(30, 30, new BlockPos(60_000, 100, 60_000), 0x5EEDL, 1);
        List<Relics.Placed> blocks = Relics.build(space.getServer(), spot, entry);
        helper.assertTrue(blocks.equals(Relics.build(space.getServer(), spot, entry)), "the graveyard built differently twice");
        BlockState core = entry.design().palette().get(RelicShape.CORE);
        BlockState locker = entry.design().palette().get(RelicShape.LOCKER);
        long cores = blocks.stream().filter(block -> block.state().is(core.getBlock())).count();
        long lockers = blocks.stream().filter(block -> block.state().is(locker.getBlock())).count();
        Set<ChunkPos> chunks = blocks.stream().map(block -> new ChunkPos(block.at())).collect(Collectors.toSet());
        helper.assertTrue(cores == 1, cores + " cores in one graveyard");
        helper.assertTrue(lockers >= 6, "only " + lockers + " lockers in six or more hulls");
        helper.assertTrue(chunks.size() > 9, "the graveyard lies in only " + chunks.size() + " chunks");
        helper.succeed();
    }

    /** Far out about one region in forty holds the graveyard and the rest never do; nearer than the config's distance none does. */
    @GameTest(template = "empty")
    public static void aGraveyardLiesOnlyWhereTheConfigSays(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        List<Relics.Entry> designs = Relics.designs(space).stream().filter(entry -> entry.id().getNamespace().equals(VoidReclaimer.MOD_ID)).toList();
        graveyard(designs, helper);
        int far = 0;
        for (long i = 0; i < SEEDS; i++) {
            long seed = i * 0x9E3779B97F4A7C15L;
            Relics.Entry near = Relics.designOf(seed, 19_000.0, designs, 0.025, 20_000.0);
            helper.assertTrue(near != null && !Relics.isGraveyard(near), "a graveyard nearer than its distance: " + (near == null ? null : near.id()));
            Relics.Entry every = Relics.designOf(seed, 30_000.0, designs, 1.0, 20_000.0);
            helper.assertTrue(every != null && Relics.isGraveyard(every), "share 1 gave " + (every == null ? null : every.id()));
            Relics.Entry none = Relics.designOf(seed, 30_000.0, designs, 0.0, 20_000.0);
            helper.assertTrue(none != null && !Relics.isGraveyard(none), "share 0 gave a graveyard");
            far += Relics.isGraveyard(Relics.designOf(seed, 30_000.0, designs, 0.025, 20_000.0)) ? 1 : 0;
        }
        helper.assertTrue(far > SEEDS / 40 * 0.7 && far < SEEDS / 40 * 1.3, far + " graveyards in " + SEEDS + " far regions");
        helper.succeed();
    }
}
