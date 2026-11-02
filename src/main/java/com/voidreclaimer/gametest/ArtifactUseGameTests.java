package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.api.relic.ArtifactStat;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.Modules;
import com.voidreclaimer.body.Wear;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.registry.ModMaterials;
import com.voidreclaimer.relic.Artifact;
import com.voidreclaimer.relic.ArtifactRolls;
import com.voidreclaimer.relic.ArtifactUse;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** What an artifact does as it is used. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ArtifactUseGameTests {
    private ArtifactUseGameTests() {}

    private static ItemStack with(ItemStack stack, int tier, ArtifactStat stat, float multiplier) {
        stack.set(ModDataComponents.ARTIFACT.get(), new Artifact(tier, List.of(), List.of(), Map.of(stat, multiplier), false));
        return stack;
    }

    private interface Body {
        void test(ServerPlayer player);
    }

    private static void body(GameTestHelper helper, int x, Body test) {
        BlockPos at = new BlockPos(x, 300, 8);
        NaniteGameTests.inLoadedArea(helper, at, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            try {
                player.setData(ModAttachments.ENERGY, new com.voidreclaimer.energy.EnergyData(player.getData(ModAttachments.ENERGY).capacity(), player.getData(ModAttachments.ENERGY).capacity(), false));
                test.test(player);
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /** Its traits are unknown until it is fitted, and stay known after it comes off. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void fittingAPartShowsItsTraits(GameTestHelper helper) {
        body(helper, 205_200, player -> {
            ItemStack stack = with(new ItemStack(ModItems.MECHANICAL_DRILL.get()), ArtifactRolls.FINE, ArtifactStat.WORK_SPEED, 1.5f);
            helper.assertFalse(Artifact.of(stack).seen(), "known before it was fitted");
            TestPlayers.installModule(player, ModuleKind.TOOL, 0, stack);
            helper.assertTrue(Artifact.of(Bodies.activeTool(player)).seen(), "fitted, its traits are still unknown");
            helper.assertFalse(Artifact.of(stack).seen(), "the stack it came from changed");
        });
    }

    /** A tool's trait counts on the block it is breaking, and in what each use costs. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aToolsTraitsCountAsItWorks(GameTestHelper helper) {
        body(helper, 205_600, player -> {
            var rock = ModBlocks.ASTEROID_SILICATE.get().defaultBlockState();
            TestPlayers.installModule(player, ModuleKind.TOOL, 0, new ItemStack(ModItems.MECHANICAL_DRILL.get()));
            float plain = player.getDigSpeed(rock, null);
            TestPlayers.installModule(player, ModuleKind.TOOL, 0, with(new ItemStack(ModItems.MECHANICAL_DRILL.get()), ArtifactRolls.FINE, ArtifactStat.WORK_SPEED, 1.5f));
            helper.assertTrue(Math.abs(player.getDigSpeed(rock, null) - plain * 1.5f) < 0.01f, "dig speed went from " + plain + " to " + player.getDigSpeed(rock, null));

            TestPlayers.installModule(player, ModuleKind.TOOL, 0, with(new ItemStack(ModItems.MECHANICAL_DRILL.get()), ArtifactRolls.FINE, ArtifactStat.USE_ENERGY, 2f));
            float before = player.getData(ModAttachments.ENERGY).energy();
            Modules.spend(player, 4f);
            float spent = before - player.getData(ModAttachments.ENERGY).energy();
            helper.assertTrue(Math.abs(spent - 8f) < 0.01f, "a use cost " + spent);
        });
    }

    /** A brittle tool wears its section faster. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBrittleToolWearsFaster(GameTestHelper helper) {
        body(helper, 206_000, player -> {
            TestPlayers.installModule(player, ModuleKind.TOOL, 0, new ItemStack(ModItems.MECHANICAL_DRILL.get()));
            float plain = wearOf(player);
            TestPlayers.installModule(player, ModuleKind.TOOL, 0, with(new ItemStack(ModItems.MECHANICAL_DRILL.get()), ArtifactRolls.FINE, ArtifactStat.WEAR, 3f));
            float brittle = wearOf(player);
            helper.assertTrue(plain > 0f && Math.abs(brittle / plain - 3f) < 0.5f, "plain wore " + plain + " and brittle " + brittle);
        });
    }

    private static float wearOf(ServerPlayer player) {
        var mount = Bodies.view(player).activeToolMount();
        float before = Wear.condition(Bodies.data(player).section(mount.socket()));
        for (int use = 0; use < 40; use++) {
            Wear.onToolUse(player);
        }
        return before - Wear.condition(Bodies.data(player).section(mount.socket()));
    }

    /** A tool that always misfires does nothing. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anUnstableToolCanDoNothing(GameTestHelper helper) {
        body(helper, 206_400, player -> {
            var space = player.serverLevel();
            TestPlayers.installModule(player, ModuleKind.TOOL, 0, with(new ItemStack(ModItems.NANITE_SWARM.get()), ArtifactRolls.WORN, ArtifactStat.MISFIRE, 2f));
            player.getInventory().add(new ItemStack(ModItems.SCAFFOLD.get(), 8));
            BlockPos target = com.voidreclaimer.nanite.Nanites.target(player, Modules.naniteRange(player));
            Modules.use(player);
            helper.assertTrue(space.getBlockState(target).isAir(), "it built");
            TestPlayers.installModule(player, ModuleKind.TOOL, 0, new ItemStack(ModItems.NANITE_SWARM.get()));
            Modules.use(player);
            helper.assertTrue(space.getBlockState(target).is(ModBlocks.SCAFFOLD.get()), "a sound Swarm did nothing");
            space.setBlock(target, Blocks.AIR.defaultBlockState(), 3);
        });
    }

    /** A leaky part drains energy all the time it is fitted, and only then. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aLeakyPartDrains(GameTestHelper helper) {
        body(helper, 206_800, player -> {
            float before = player.getData(ModAttachments.ENERGY).energy();
            ArtifactUse.second(player);
            helper.assertTrue(player.getData(ModAttachments.ENERGY).energy() == before, "it drained with nothing fitted");
            TestPlayers.installModule(player, ModuleKind.SENSOR, 0, with(new ItemStack(ModItems.ORE_PROSPECTOR.get()), ArtifactRolls.WORN, ArtifactStat.DRAIN, 1.5f));
            ArtifactUse.second(player);
            float drained = before - player.getData(ModAttachments.ENERGY).energy();
            helper.assertTrue(Math.abs(drained - 0.5f) < 0.01f, "it drained " + drained);
        });
    }

    /** One use only asks. A second soon after breaks it down, with Void Alloy from the higher tiers, and a plain part doesn't care. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSecondUseBreaksAnArtifactDown(GameTestHelper helper) {
        body(helper, 207_200, player -> {
            player.getInventory().clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, with(new ItemStack(ModItems.MECHANICAL_DRILL.get()), ArtifactRolls.ANCIENT, ArtifactStat.MASS, 0.5f));
            ModItems.MECHANICAL_DRILL.get().use(player.serverLevel(), player, InteractionHand.MAIN_HAND);
            helper.assertTrue(player.getMainHandItem().is(ModItems.MECHANICAL_DRILL.get()), "one use broke it down");
            ModItems.MECHANICAL_DRILL.get().use(player.serverLevel(), player, InteractionHand.MAIN_HAND);
            helper.assertFalse(player.getMainHandItem().is(ModItems.MECHANICAL_DRILL.get()), "two uses left it whole");
            helper.assertTrue(player.getInventory().countItem(ModMaterials.VOID_ALLOY.get()) == 3, "it gave " + player.getInventory().countItem(ModMaterials.VOID_ALLOY.get()) + " alloy");

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.MECHANICAL_DRILL.get()));
            ModItems.MECHANICAL_DRILL.get().use(player.serverLevel(), player, InteractionHand.MAIN_HAND);
            ModItems.MECHANICAL_DRILL.get().use(player.serverLevel(), player, InteractionHand.MAIN_HAND);
            helper.assertFalse(player.getMainHandItem().isEmpty(), "a plain part was broken down");
        });
    }
}
