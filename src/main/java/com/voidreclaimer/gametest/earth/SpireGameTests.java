package com.voidreclaimer.gametest.earth;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.terraform.SpireBlockEntity;
import com.voidreclaimer.terraform.SpireTower;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Phase 12 slice: the Terraforming Spire and its Genesis Pulse. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SpireGameTests {
    private static final int RADIUS = 20;
    private static final int PULSE_TICKS = 40;
    /** The platform reaches this far, past the pulse, so the edge of the area can be told apart. */
    public static final int PLATFORM = 24;

    private SpireGameTests() {}

    public static ServerLevel earth(GameTestHelper helper) {
        ServerLevel level = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        if (level == null) {
            throw new AssertionError("ruined_earth is not loaded");
        }
        return level;
    }

    public static void forceChunks(ServerLevel level, BlockPos center, int reach, boolean forced) {
        for (int x = (center.getX() - reach) >> 4; x <= (center.getX() + reach) >> 4; x++) {
            for (int z = (center.getZ() - reach) >> 4; z <= (center.getZ() + reach) >> 4; z++) {
                level.setChunkForced(x, z, forced);
            }
        }
    }

    /**
     * Puts the ruined biome back over the test area. Deliberately not {@code Terraforming.rewriteBiomes}: the persistent
     * GameTest world keeps the plains of earlier runs, and the reset must not depend on the code under test.
     */
    public static void resetBiomes(ServerLevel level, BlockPos center, net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> ruined) {
        for (int x = (center.getX() - PLATFORM - 8) >> 4; x <= (center.getX() + PLATFORM + 8) >> 4; x++) {
            for (int z = (center.getZ() - PLATFORM - 8) >> 4; z <= (center.getZ() + PLATFORM + 8) >> 4; z++) {
                var chunk = level.getChunk(x, z);
                chunk.fillBiomesFromNoise((qx, qy, qz, sampler) -> ruined, level.getChunkSource().randomState().sampler());
                chunk.setUnsaved(true);
            }
        }
    }

    /** A floating patch of ruined ground: three layers of slag on three of stone, with the Spire on top. */
    public static void buildPlatform(ServerLevel level, BlockPos center) {
        for (int dx = -PLATFORM; dx <= PLATFORM; dx++) {
            for (int dz = -PLATFORM; dz <= PLATFORM; dz++) {
                for (int dy = -3; dy <= 2; dy++) {
                    Block block = dy < 0 ? Blocks.STONE : ModBlocks.ASHEN_SLAG.get();
                    level.setBlock(center.offset(dx, dy, dz), block.defaultBlockState(), 2);
                }
                level.setBlock(center.offset(dx, 3, dz), Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }

    public static void clearPlatform(ServerLevel level, BlockPos center) {
        for (int dx = -PLATFORM; dx <= PLATFORM; dx++) {
            for (int dz = -PLATFORM; dz <= PLATFORM; dz++) {
                for (int dy = -3; dy <= 3; dy++) {
                    level.setBlock(center.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
    }


    /** Checks once per tick until {@code done}, then runs {@code then}; fails the test (after {@code onTimeout}) when the budget runs out. */
    public static void until(GameTestHelper helper, int budget, BooleanSupplier done, Runnable then, Runnable onTimeout) {
        if (done.getAsBoolean()) {
            then.run();
        } else if (budget <= 0) {
            onTimeout.run();
            helper.fail("timed out waiting for the pulse");
        } else {
            helper.runAfterDelay(1, () -> until(helper, budget - 1, done, then, onTimeout));
        }
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aPulseSweepsOutAndRewritesBlocksAndBiomes(GameTestHelper helper) {
        ServerLevel earth = earth(helper);
        BlockPos center = new BlockPos(300, 120, 300);
        forceChunks(earth, center, PLATFORM + 4, true);
        helper.runAfterDelay(5, () -> {
            try {
                buildPlatform(earth, center);
                var ruined = earth.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(RuinedEarth.BIOME);
                resetBiomes(earth, center, ruined);
                BlockPos spirePos = center.above(3);
                earth.setBlock(spirePos, ModBlocks.TERRAFORMING_SPIRE.get().defaultBlockState(), 3);
                BlockEntity entity = earth.getBlockEntity(spirePos);
                helper.assertTrue(entity instanceof SpireBlockEntity, "no Spire block entity");
                SpireBlockEntity spire = (SpireBlockEntity) entity;
                int before = spire.pulses();
                helper.assertTrue(earth.getBlockState(center.offset(10, 2, 0)).is(ModBlocks.ASHEN_SLAG.get()), "platform is not slag");

                spire.start(RADIUS, PULSE_TICKS);
                Runnable cleanup = () -> {
                    earth.setBlock(spirePos, Blocks.AIR.defaultBlockState(), 2);
                    clearPlatform(earth, center);
                    forceChunks(earth, center, PLATFORM + 4, false);
                };
                // Wait on the pulse's own progress, not on fixed delays: a freshly forced chunk can take a while to start ticking.
                until(helper, 400, () -> spire.elapsed() >= 10 || !spire.running(), () -> {
                    try {
                        helper.assertTrue(spire.running() && spire.elapsed() < 16, "pulse was not caught part way: " + spire.elapsed());
                        // Part way: the wave has reached the near columns but not the far ones.
                        helper.assertTrue(earth.getBlockState(center.offset(2, 2, 0)).is(Blocks.GRASS_BLOCK), "near column not rewritten yet");
                        helper.assertTrue(earth.getBlockState(center.offset(RADIUS - 1, 2, 0)).is(ModBlocks.ASHEN_SLAG.get()), "far column rewritten too soon");
                    } catch (RuntimeException e) {
                        cleanup.run();
                        throw e;
                    }
                    until(helper, 400, () -> !spire.running(), () -> {
                        try {
                            helper.assertTrue(spire.pulses() == before + 1, "pulse not counted");
                            BlockPos probe = center.offset(10, 0, 0);
                            helper.assertTrue(earth.getBlockState(probe.above(2)).is(Blocks.GRASS_BLOCK), "no grass on the surface");
                            helper.assertTrue(earth.getBlockState(probe.above(1)).is(Blocks.DIRT), "no dirt under the grass");
                            helper.assertTrue(earth.getBlockState(probe).is(Blocks.DIRT), "slag layer 3 not rewritten");
                            helper.assertTrue(earth.getBlockState(probe.below()).is(Blocks.STONE), "stone below the slag was touched");
                            BlockPos edge = center.offset(RADIUS, 2, RADIUS);
                            helper.assertTrue(earth.getBlockState(edge).is(Blocks.GRASS_BLOCK), "the corner of the area was missed");
                            helper.assertTrue(earth.getBlockState(center.offset(RADIUS + 2, 2, 0)).is(ModBlocks.ASHEN_SLAG.get()), "slag outside the area changed");
                            helper.assertTrue(earth.getBiome(probe).is(Biomes.PLAINS), "biome inside not plains: " + earth.getBiome(probe));
                            helper.assertTrue(earth.getBiome(center.offset(RADIUS + 8, 0, 0)).is(RuinedEarth.BIOME), "biome outside changed");
                            helper.assertTrue(spire.lastChunksResent() > 0, "no chunks were resent");
                            helper.succeed();
                        } finally {
                            cleanup.run();
                        }
                    }, cleanup);
                }, cleanup);
            } catch (RuntimeException e) {
                clearPlatform(earth, center);
                forceChunks(earth, center, PLATFORM + 4, false);
                throw e;
            }
        });
    }

    /**
     * A tower's pulse sweeps out from the tower's centre, two blocks in front of the Spire: the far side of the area is
     * rewritten further from the Spire than a pulse from the block itself would reach, the near side stops short of it.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aTowersPulseSweepsOutFromItsCentre(GameTestHelper helper) {
        ServerLevel earth = earth(helper);
        BlockPos center = new BlockPos(300, 120, 408);
        forceChunks(earth, center, PLATFORM + 4, true);
        BlockPos spirePos = center.above(3).north(SpireTower.HALF);
        Runnable cleanup = () -> {
            SpireTowerGameTests.clear(earth, spirePos);
            clearPlatform(earth, center);
            forceChunks(earth, center, PLATFORM + 4, false);
        };
        helper.runAfterDelay(5, () -> {
            try {
                buildPlatform(earth, center);
                SpireTowerGameTests.clear(earth, spirePos);
                SpireBlockEntity spire = SpireTowerGameTests.build(helper, earth, spirePos);
                spire.start(RADIUS, PULSE_TICKS);
                helper.assertTrue(spire.pulseCentre().equals(center.above(3)), "pulse centre " + spire.pulseCentre());
                until(helper, 400, () -> !spire.running(), () -> {
                    try {
                        helper.assertTrue(earth.getBlockState(center.offset(0, 2, RADIUS)).is(Blocks.GRASS_BLOCK), "the far edge was not reached");
                        helper.assertTrue(earth.getBlockState(center.offset(0, 2, -RADIUS - 1)).is(ModBlocks.ASHEN_SLAG.get()), "swept out from the Spire, not the tower");
                        helper.succeed();
                    } finally {
                        cleanup.run();
                    }
                }, cleanup);
            } catch (RuntimeException e) {
                cleanup.run();
                throw e;
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aSpireOutsideRuinedEarthRefuses(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(13_400, 64, 0);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            try {
                space.setBlock(pos, ModBlocks.TERRAFORMING_SPIRE.get().defaultBlockState(), 3);
                SpireBlockEntity spire = (SpireBlockEntity) space.getBlockEntity(pos);
                helper.assertTrue(spire.tryStart() == SpireBlockEntity.Start.WRONG_WORLD, "a Spire started in deep space");
                helper.assertFalse(spire.running(), "running in deep space");
                helper.succeed();
            } finally {
                space.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, false);
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aPulseInProgressSurvivesASaveAndLoad(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(13_450, 64, 0);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            try {
                space.setBlock(pos, ModBlocks.TERRAFORMING_SPIRE.get().defaultBlockState(), 3);
                SpireBlockEntity spire = (SpireBlockEntity) space.getBlockEntity(pos);
                spire.start(RADIUS, PULSE_TICKS);
                var tag = spire.saveWithFullMetadata(space.registryAccess());
                BlockEntity loaded = BlockEntity.loadStatic(pos, space.getBlockState(pos), tag, space.registryAccess());
                helper.assertTrue(loaded instanceof SpireBlockEntity restored && restored.running(), "the pulse did not survive a reload");
                helper.succeed();
            } finally {
                space.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, false);
            }
        });
    }

    /**
     * A datapack's terraform profile drives a pulse. The pulse reads only {@code void_reclaimer:restored}, so the GameTest pack replaces
     * it, as a datapack would, with the built-in swap and one of its own: dried kelp to moss. A pulse rewrites both. The pack's copy has
     * to begin with the built-in profile, or every other pulse test would test the pack's copy instead of the game's.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aPacksProfileDrivesAPulse(GameTestHelper helper) {
        ServerLevel earth = earth(helper);
        var pack = earth.registryAccess().registryOrThrow(com.voidreclaimer.api.VoidReclaimerRegistries.TERRAFORM_PROFILE)
                .get(com.voidreclaimer.terraform.TerraformProfiles.RESTORED);
        var builtIn = com.voidreclaimer.terraform.TerraformProfiles.restored();
        helper.assertTrue(pack != null && pack.biome().equals(builtIn.biome()) && pack.swaps().size() > builtIn.swaps().size()
                        && pack.swaps().subList(0, builtIn.swaps().size()).equals(builtIn.swaps()),
                "the test pack's restored profile does not begin with the built-in one: update it in gametest_pack");
        BlockPos center = new BlockPos(-200, 120, -200);
        BlockPos spirePos = center.above(3);
        BlockPos kelp = center.offset(2, 0, 0);
        Runnable cleanup = () -> {
            earth.setBlock(spirePos, Blocks.AIR.defaultBlockState(), 2);
            clearPlatform(earth, center);
            forceChunks(earth, center, PLATFORM + 4, false);
        };
        forceChunks(earth, center, PLATFORM + 4, true);
        helper.runAfterDelay(5, () -> {
            try {
                buildPlatform(earth, center);
                for (int dy = 0; dy <= 2; dy++) {
                    earth.setBlock(kelp.above(dy), Blocks.DRIED_KELP_BLOCK.defaultBlockState(), 2);
                }
                earth.setBlock(spirePos, ModBlocks.TERRAFORMING_SPIRE.get().defaultBlockState(), 3);
                SpireBlockEntity spire = (SpireBlockEntity) earth.getBlockEntity(spirePos);
                spire.start(3, 6);
                until(helper, 300, () -> !spire.running(), () -> {
                    try {
                        helper.assertTrue(earth.getBlockState(kelp.above(2)).is(Blocks.MOSS_BLOCK), "the pack's swap left the kelp on top");
                        helper.assertTrue(earth.getBlockState(kelp).is(Blocks.MOSS_BLOCK), "the pack's swap left the kelp below");
                        helper.assertTrue(earth.getBlockState(center.offset(-2, 2, 0)).is(Blocks.GRASS_BLOCK), "the built-in swap was lost");
                        helper.assertTrue(earth.getBlockState(kelp.below()).is(Blocks.STONE), "stone below the kelp was touched");
                        helper.succeed();
                    } finally {
                        cleanup.run();
                    }
                }, cleanup);
            } catch (RuntimeException e) {
                cleanup.run();
                throw e;
            }
        });
    }

    /**
     * A terraform profile that names a biome this world doesn't have is not used: the pulse's end rewrote every column to it, and the
     * server crashed there, and again at each load while the pulse was saved as running.
     */
    @GameTest(template = "empty")
    public static void aProfileWithABiomeTheWorldLacksIsNotUsed(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var known = new com.voidreclaimer.api.terraform.TerraformProfile(java.util.List.of(), net.minecraft.world.level.biome.Biomes.PLAINS);
        var unknown = new com.voidreclaimer.api.terraform.TerraformProfile(java.util.List.of(),
                net.minecraft.resources.ResourceKey.create(Registries.BIOME, VoidReclaimer.id("no_such_biome")));
        helper.assertTrue(SpireBlockEntity.knowsBiome(level, known), "plains is not known");
        helper.assertFalse(SpireBlockEntity.knowsBiome(level, unknown), "a biome the world lacks was taken for one it has");
        helper.succeed();
    }
}
