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
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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

    /** Far enough apart to be two presses of the button. */
    private static final int NEXT_PRESS = 12;

    private interface Presses {
        void script(ServerPlayer player, GameTestSequence steps);
    }

    /** A body with nothing carried, for a test that has to let ticks pass between uses. */
    private static void presses(GameTestHelper helper, int x, Presses test) {
        BlockPos at = new BlockPos(x, 300, 8);
        NaniteGameTests.inLoadedArea(helper, at, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            player.getInventory().clearContent();
            GameTestSequence steps = helper.startSequence();
            test.script(player, steps);
            steps.thenExecute(() -> TestPlayers.remove(player)).thenSucceed();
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

    /** A mining tool's only use is the break, so that is what an unstable one fails, and a failed break costs nothing. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anUnstableMinerCanFailABreak(GameTestHelper helper) {
        body(helper, 208_000, player -> {
            var space = player.serverLevel();
            BlockPos target = player.blockPosition().above(2);
            space.setBlock(target, ModBlocks.ASTEROID_SILICATE.get().defaultBlockState(), 3);
            TestPlayers.installModule(player, ModuleKind.TOOL, 0, with(new ItemStack(ModItems.MECHANICAL_DRILL.get()), ArtifactRolls.WORN, ArtifactStat.MISFIRE, 2f));
            float energy = player.getData(ModAttachments.ENERGY).energy();
            player.gameMode.destroyBlock(target);
            helper.assertTrue(space.getBlockState(target).is(ModBlocks.ASTEROID_SILICATE.get()), "an unstable drill broke the block");
            helper.assertTrue(player.getData(ModAttachments.ENERGY).energy() == energy, "a failed break cost energy");
            TestPlayers.installModule(player, ModuleKind.TOOL, 0, new ItemStack(ModItems.MECHANICAL_DRILL.get()));
            player.gameMode.destroyBlock(target);
            helper.assertTrue(space.getBlockState(target).isAir(), "a sound drill left the block");
        });
    }

    /** A leak stops at the reserve, as the idle drain does, or a body in the dark could never wake. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aLeakStopsAtTheReserve(GameTestHelper helper) {
        body(helper, 208_400, player -> {
            TestPlayers.installModule(player, ModuleKind.SENSOR, 0, with(new ItemStack(ModItems.ORE_PROSPECTOR.get()), ArtifactRolls.WORN, ArtifactStat.DRAIN, 1.5f));
            var full = player.getData(ModAttachments.ENERGY);
            float reserve = full.capacity() * com.voidreclaimer.Config.ENERGY_RESERVE_FRACTION.get().floatValue();
            player.setData(ModAttachments.ENERGY, new com.voidreclaimer.energy.EnergyData(reserve, full.capacity(), false));
            ArtifactUse.second(player);
            helper.assertTrue(player.getData(ModAttachments.ENERGY).energy() == reserve, "at the reserve it drained to " + player.getData(ModAttachments.ENERGY).energy());
            player.setData(ModAttachments.ENERGY, new com.voidreclaimer.energy.EnergyData(reserve + 1f, full.capacity(), false));
            ArtifactUse.second(player);
            helper.assertTrue(player.getData(ModAttachments.ENERGY).energy() < reserve + 1f, "above the reserve it stopped draining");
        });
    }

    /** A section's own wear trait counts even on a section with no resistance, which is most of them. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBrittleSectionWearsFaster(GameTestHelper helper) {
        body(helper, 208_800, player -> {
            TestPlayers.installModule(player, ModuleKind.TOOL, 0, new ItemStack(ModItems.MECHANICAL_DRILL.get()));
            String socket = Bodies.view(player).activeToolMount().socket();
            ItemStack plain = Bodies.data(player).section(socket);
            helper.assertTrue(com.voidreclaimer.body.Parts.section(plain).wearResistance() == 0f, "this section has wear resistance");
            float wearPlain = sectionWear(player, socket);
            Bodies.store(player, Bodies.data(player).withSection(socket, with(plain.copy(), ArtifactRolls.WORN, ArtifactStat.WEAR, 3f)));
            float wearBrittle = sectionWear(player, socket);
            helper.assertTrue(wearPlain > 0f && Math.abs(wearBrittle / wearPlain - 3f) < 0.5f, "plain wore " + wearPlain + " and brittle " + wearBrittle);
        });
    }

    private static float sectionWear(ServerPlayer player, String socket) {
        float before = Wear.condition(Bodies.data(player).section(socket));
        for (int use = 0; use < 40; use++) {
            Wear.add(player, socket, 0.002f);
        }
        return before - Wear.condition(Bodies.data(player).section(socket));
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

    private static ItemStack ancientDrill() {
        return with(new ItemStack(ModItems.MECHANICAL_DRILL.get()), ArtifactRolls.ANCIENT, ArtifactStat.WORK_SPEED, 1.5f);
    }

    private static boolean holdsDrill(ServerPlayer player) {
        return player.getMainHandItem().is(ModItems.MECHANICAL_DRILL.get());
    }

    private static int alloy(ServerPlayer player) {
        return player.getInventory().countItem(ModMaterials.VOID_ALLOY.get());
    }

    private static void click(ServerPlayer player) {
        TestPlayers.use(player, InteractionHand.MAIN_HAND);
    }

    /** One use only asks. A second, as a new press, breaks it down, with Void Alloy from the higher tiers, and a plain part doesn't care. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSecondUseBreaksAnArtifactDown(GameTestHelper helper) {
        presses(helper, 207_200, (player, steps) -> {
            player.setItemInHand(InteractionHand.MAIN_HAND, ancientDrill());
            player.getInventory().setItem(8, new ItemStack(ModBlocks.SCAFFOLD.get()));
            click(player);
            steps.thenExecute(() -> helper.assertTrue(holdsDrill(player), "one use broke it down"))
                    .thenExecuteAfter(NEXT_PRESS, () -> click(player))
                    .thenExecute(() -> {
                        helper.assertFalse(holdsDrill(player), "two uses left it whole");
                        helper.assertTrue(alloy(player) == 3, "it gave " + alloy(player) + " alloy");
                        player.getInventory().clearContent();
                        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.MECHANICAL_DRILL.get()));
                        click(player);
                    })
                    .thenExecuteAfter(NEXT_PRESS, () -> click(player))
                    .thenExecute(() -> helper.assertTrue(holdsDrill(player), "a plain part was broken down"));
        });
    }

    /** The hand's own slot can be where the alloy lands, and vanilla must not clear it after: with nothing else carried, and with all else full. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theAlloyStaysWhenItLandsInTheHand(GameTestHelper helper) {
        presses(helper, 207_400, (player, steps) -> {
            player.setItemInHand(InteractionHand.MAIN_HAND, ancientDrill());
            click(player);
            steps.thenExecuteAfter(NEXT_PRESS, () -> click(player))
                    .thenExecute(() -> {
                        helper.assertTrue(alloy(player) == 3, "with an empty pack there are " + alloy(player) + " alloy");
                        player.getInventory().clearContent();
                        for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
                            player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
                        }
                        player.getInventory().selected = 3;
                        player.setItemInHand(InteractionHand.MAIN_HAND, ancientDrill());
                        click(player);
                    })
                    .thenExecuteAfter(NEXT_PRESS, () -> click(player))
                    .thenExecute(() -> {
                        helper.assertTrue(player.getMainHandItem().is(ModMaterials.VOID_ALLOY.get()) && player.getMainHandItem().getCount() == 3,
                                "with a full pack the hand holds " + player.getMainHandItem());
                        player.getInventory().selected = 0;
                    });
        });
    }

    /** A held button repeats every 4 ticks, and however long it is held that stays one press. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aHeldButtonNeverBreaksAnArtifact(GameTestHelper helper) {
        presses(helper, 207_600, (player, steps) -> {
            player.setItemInHand(InteractionHand.MAIN_HAND, ancientDrill());
            click(player);
            for (int repeat = 0; repeat < 20; repeat++) {
                steps.thenExecuteAfter(4, () -> click(player));
            }
            steps.thenExecute(() -> helper.assertTrue(holdsDrill(player), "holding the button broke it down"))
                    .thenExecuteAfter(NEXT_PRESS, () -> click(player))
                    .thenExecute(() -> helper.assertFalse(holdsDrill(player), "letting go and pressing again left it whole"));
        });
    }

    /** The ask is about one part: what comes to the hand next is asked about in turn. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anAskDoesNotCarryToTheNextPart(GameTestHelper helper) {
        presses(helper, 207_800, (player, steps) -> {
            player.setItemInHand(InteractionHand.MAIN_HAND, with(new ItemStack(ModItems.ORE_PROSPECTOR.get()), ArtifactRolls.WORN, ArtifactStat.MASS, 0.9f));
            click(player);
            steps.thenExecuteAfter(NEXT_PRESS, () -> {
                player.setItemInHand(InteractionHand.MAIN_HAND, ancientDrill());
                click(player);
            }).thenExecute(() -> helper.assertTrue(holdsDrill(player), "the ask carried to the next part"));
        });
    }
}
