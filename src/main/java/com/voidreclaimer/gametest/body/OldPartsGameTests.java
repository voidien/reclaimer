package com.voidreclaimer.gametest.body;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.api.body.ToolModuleType;
import com.voidreclaimer.body.Parts;
import com.voidreclaimer.body.ToolModules;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.earth.SpireGameTests;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.relic.MindsEye;
import com.voidreclaimer.relic.SeedVault;
import com.voidreclaimer.replicator.ReplicatorRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The old parts: each only from a schematic, and each with its price. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OldPartsGameTests {
    private OldPartsGameTests() {}

    /** Every old part is made in the Replicator, and only after its schematic. */
    @GameTest(template = "empty")
    public static void everyOldPartNeedsItsSchematic(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        for (String part : java.util.List.of("runaway_thruster", "ark_cell", "cargo_hold", "cutting_torch", "minds_eye", "seed_vault")) {
            var recipe = space.getRecipeManager().byKey(VoidReclaimer.id("replicator/" + part));
            helper.assertTrue(recipe.isPresent() && recipe.get().value() instanceof ReplicatorRecipe, "no recipe for " + part);
            ReplicatorRecipe replicator = (ReplicatorRecipe) recipe.get().value();
            helper.assertTrue(replicator.milestone().location().getPath().equals("schematic_" + part), part + " is unlocked by " + replicator.milestone().location());
        }
        helper.succeed();
    }

    /** A Mind's Eye costs energy all the time it is fitted, and gives a Prospector's marks. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aMindsEyeAlwaysDrains(GameTestHelper helper) {
        BlockPos at = new BlockPos(203_200, 300, 8);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            try {
                helper.assertFalse(MindsEye.has(player), "an eye before it was fitted");
                TestPlayers.installModule(player, ModuleKind.SENSOR, 0, new ItemStack(ModItems.MINDS_EYE.get()));
                helper.assertTrue(MindsEye.has(player) && com.voidreclaimer.asteroid.OreProspector.has(player), "the eye is not a Prospector");
                float before = player.getData(ModAttachments.ENERGY).energy();
                MindsEye.second(player, 1);
                float drained = before - player.getData(ModAttachments.ENERGY).energy();
                helper.assertTrue(Math.abs(drained - Config.RELIC_EYE_ENERGY.get().floatValue()) < 0.01f, "it drained " + drained);
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /** A Cutting Torch outruns every other tool through rock, and three times the wear pays for it. */
    @GameTest(template = "empty")
    public static void aCuttingTorchIsFastAndHard(GameTestHelper helper) {
        ToolModuleType torch = ToolModules.CUTTING_TORCH.get();
        ToolModuleType drill = ToolModules.DRILL.get();
        var rock = com.voidreclaimer.registry.ModBlocks.ASTEROID_SILICATE.get().defaultBlockState();
        ItemStack module = new ItemStack(ModItems.CUTTING_TORCH.get());
        helper.assertTrue(Parts.toolType(module) == torch, "the item is not the tool");
        helper.assertTrue(torch.breakSpeed(null, module, rock, 1f) > drill.breakSpeed(null, module, rock, 1f), "a drill keeps up");
        helper.assertTrue(torch.wear() == 3f && drill.wear() == 1f, "wear " + torch.wear() + " and " + drill.wear());
        helper.succeed();
    }

    /** Use by use, a Cutting Torch wears the section that holds it three times as fast as a drill does. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCuttingTorchWearsItsSection(GameTestHelper helper) {
        BlockPos at = new BlockPos(204_000, 300, 8);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            try {
                TestPlayers.installModule(player, ModuleKind.TOOL, 0, new ItemStack(ModItems.MECHANICAL_DRILL.get()));
                float drill = wearOf(player);
                TestPlayers.installModule(player, ModuleKind.TOOL, 0, new ItemStack(ModItems.CUTTING_TORCH.get()));
                float torch = wearOf(player);
                helper.assertTrue(drill > 0f && Math.abs(torch / drill - 3f) < 0.5f, "a drill wore " + drill + " and a torch " + torch);
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    private static float wearOf(ServerPlayer player) {
        var mount = com.voidreclaimer.body.Bodies.view(player).activeToolMount();
        float before = com.voidreclaimer.body.Wear.condition(com.voidreclaimer.body.Bodies.data(player).section(mount.socket()));
        for (int use = 0; use < 40; use++) {
            com.voidreclaimer.body.Wear.onToolUse(player);
        }
        return before - com.voidreclaimer.body.Wear.condition(com.voidreclaimer.body.Bodies.data(player).section(mount.socket()));
    }

    /** With a Mind's Eye a Prospector reaches twice as far. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aMindsEyeSeesTwiceAsFar(GameTestHelper helper) {
        BlockPos at = new BlockPos(204_400, 300, 8);
        int range = Config.PROSPECTOR_RANGE.get();
        BlockPos ore = at.east(range + 40);
        ServerLevel space = TestPlayers.deepSpace(helper);
        space.setChunkForced(ore.getX() >> 4, ore.getZ() >> 4, true);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            try {
                space.setBlock(ore, net.minecraft.world.level.block.Blocks.TUFF_BRICKS.defaultBlockState(), 3);
                TestPlayers.installModule(player, ModuleKind.SENSOR, 0, new ItemStack(ModItems.ORE_PROSPECTOR.get()));
                helper.assertFalse(com.voidreclaimer.asteroid.OreProspector.marks(player).stream().anyMatch(mark -> mark.at().equals(ore)), "a Prospector reached past its range");
                TestPlayers.installModule(player, ModuleKind.SENSOR, 0, new ItemStack(ModItems.MINDS_EYE.get()));
                helper.assertTrue(com.voidreclaimer.asteroid.OreProspector.marks(player).stream().anyMatch(mark -> mark.at().equals(ore)), "the eye did not reach it");
                helper.succeed();
            } finally {
                space.setBlock(ore, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                space.setChunkForced(ore.getX() >> 4, ore.getZ() >> 4, false);
                TestPlayers.remove(player);
            }
        });
    }

    /** A Spire works faster with a Seed Vault near it, and no faster with one far off. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "seed_vault")
    public static void aSeedVaultCountsNearASpire(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        BlockPos spire = new BlockPos(64, 100, 200);
        SpireGameTests.forceChunks(earth, spire, 1, true);
        helper.runAfterDelay(5, () -> {
            double range = Config.SEED_VAULT_RANGE.get();
            ServerPlayer player = TestPlayers.survivalOnRuinedEarth(helper, spire.getX() + 0.5, spire.getY(), spire.getZ() + 0.5);
            try {
                helper.assertFalse(SeedVault.near(earth, spire), "a body with no vault counted");
                TestPlayers.installModule(player, ModuleKind.UTILITY, 0, new ItemStack(ModItems.SEED_VAULT.get()));
                helper.assertTrue(SeedVault.near(earth, spire), "the vault did not count");
                helper.assertFalse(SeedVault.near(earth, spire.offset((int) range + 2, 0, 0)), "it reached too far");

                earth.setBlock(spire, com.voidreclaimer.registry.ModBlocks.TERRAFORMING_SPIRE.get().defaultBlockState(), 3);
                var tower = (com.voidreclaimer.terraform.SpireBlockEntity) earth.getBlockEntity(spire);
                tower.start(2, 1_000);
                int start = tower.elapsed();
                for (int tick = 0; tick < 5; tick++) {
                    tower.tick();
                }
                helper.assertTrue(tower.elapsed() - start == 10, "five ticks by a vault moved the pulse " + (tower.elapsed() - start));
                player.teleportTo(spire.getX() + range + 8.0, spire.getY(), spire.getZ());
                start = tower.elapsed();
                for (int tick = 0; tick < 5; tick++) {
                    tower.tick();
                }
                helper.assertTrue(tower.elapsed() - start == 5, "five ticks away from a vault moved the pulse " + (tower.elapsed() - start));
                helper.succeed();
            } finally {
                earth.setBlock(spire, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                TestPlayers.remove(player);
                SpireGameTests.forceChunks(earth, spire, 1, false);
            }
        });
    }
}
