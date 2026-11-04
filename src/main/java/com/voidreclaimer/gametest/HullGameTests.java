package com.voidreclaimer.gametest;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.CrashRules;
import com.voidreclaimer.hull.HullGrade;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.weather.DebrisRock;
import dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertyHelper;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Hull plating: our blocks to build ships and stations from, in three grades (the owner's answers of 2026-11-04). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class HullGameTests {
    private static double mass(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, 3);
        return PhysicsBlockPropertyHelper.getMass(level, pos, level.getBlockState(pos));
    }

    /**
     * Each grade weighs and breaks as designed. Sable reads our masses: every grade lighter than stone, light alloy the lightest; a slab
     * half its block and a double slab the whole. Hardness against the crash rules: light alloy goes to fast debris, armored stands up to
     * the fastest debris even flown into, and a heavy ship's hard crash still breaks it, as nothing is crash-proof.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void hullGradesWeighAndBreakAsDesigned(GameTestHelper helper) {
        BlockPos pos = new BlockPos(275_800, 80, 0);
        NaniteGameTests.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            double stone = mass(level, pos, Blocks.STONE.defaultBlockState());
            double safe = Config.CRASH_SAFE_SPEED.get();
            double fastDebris = CrashRules.hardness(DebrisRock.FASTEST, DebrisRock.MASS, safe);
            double debrisFlownInto = CrashRules.hardness(DebrisRock.FASTEST + 10.0, DebrisRock.MASS, safe);
            double heavyCrash = CrashRules.hardness(30.0, 1000.0, safe);
            List<String> seen = new ArrayList<>();
            double lastMass = 0.0;
            float lastHardness = 0f;
            for (HullGrade grade : HullGrade.ALL) {
                var set = ModBlocks.HULL.get(grade.name());
                double block = mass(level, pos, set.block().get().defaultBlockState());
                float hardness = level.getBlockState(pos).getDestroySpeed(level, pos);
                double slab = mass(level, pos, set.slab().get().defaultBlockState());
                double doubled = mass(level, pos, set.slab().get().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.DOUBLE));
                double stairs = mass(level, pos, set.stairs().get().defaultBlockState());
                seen.add(grade.name() + ": mass " + block + " (slab " + slab + ", double " + doubled + ", stairs " + stairs + "), hardness " + hardness);
                helper.assertTrue(block < stone && block > lastMass, "masses against stone " + stone + ": " + seen);
                helper.assertTrue(Math.abs(slab - block / 2) < 1e-6 && Math.abs(doubled - block) < 1e-6 && Math.abs(stairs - block) < 1e-6, "shapes' masses: " + seen);
                helper.assertTrue(hardness > lastHardness && hardness < heavyCrash && !level.getBlockState(pos).is(ModBlocks.CRASH_PROOF),
                        "hardness against a heavy crash's " + heavyCrash + ": " + seen);
                lastMass = block;
                lastHardness = hardness;
            }
            float light = ModBlocks.HULL.get(HullGrade.LIGHT_ALLOY.name()).block().get().defaultBlockState().getDestroySpeed(level, pos);
            helper.assertTrue(light < fastDebris, "light alloy (" + light + ") should go to fast debris (" + fastDebris + ")");
            helper.assertTrue(lastHardness > debrisFlownInto, "armored (" + lastHardness + ") should stand up to debris flown into (" + debrisFlownInto + ")");
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /** Where the grades come from: basic plating from the Replicator at First Structure, the better ones from the Fabricator at Expansion. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void hullPlatingRecipesOpenAsPlanned(GameTestHelper helper) {
        ServerLevel level = TestPlayers.deepSpace(helper);
        var replicated = level.getRecipeManager().byKey(VoidReclaimer.id("replicator/hull_plating")).orElse(null);
        helper.assertTrue(replicated != null && replicated.value() instanceof com.voidreclaimer.replicator.ReplicatorRecipe recipe
                && recipe.milestone().equals(com.voidreclaimer.replicator.Milestones.FIRST_STRUCTURE), "no Replicator plating at First Structure: " + replicated);
        for (String name : List.of("light_alloy_plating", "armored_plating")) {
            var holder = com.voidreclaimer.fabricator.Fabricator.fabricating(level, VoidReclaimer.id("fabricator/" + name));
            helper.assertTrue(holder != null && holder.value().milestone().equals(java.util.Optional.of(com.voidreclaimer.replicator.Milestones.EXPANSION)),
                    "no Fabricator " + name + " at Expansion");
        }
        helper.assertTrue(level.getRecipeManager().byKey(VoidReclaimer.id("hull/hull_plating_slab")).isPresent()
                && level.getRecipeManager().byKey(VoidReclaimer.id("hull/armored_plating_stairs_cut")).isPresent(), "no slab or stairs recipes");
        helper.succeed();
    }
}
