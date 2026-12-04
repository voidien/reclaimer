package com.voidreclaimer.gametest.machines;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.KeptHandlerChecks;
import com.voidreclaimer.gametest.KeptHandlerChecks.Slots;
import com.voidreclaimer.launch.LaunchControllerBlockEntity;
import com.voidreclaimer.monolith.MonolithBlockEntity;
import com.voidreclaimer.probe.ProbeLauncherBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.terraform.SpireBlockEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * n1201a-x-machine-unread, after the Station Anchor's chest: the Data Monolith, the Terraforming Spire, the Probe Launcher and the Launch
 * Controller keep a saved stack they can't read whole (a gone mod's item, or one with a gone mod's component) as saved, in each of their
 * item handlers, and their item carries it when they break ({@link KeptHandlerChecks#check}).
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class MachineKeptItemsGameTests {
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDataMonolithKeepsWhatItsSlotsCantRead(GameTestHelper helper) {
        KeptHandlerChecks.check(helper, new BlockPos(650_000, 80, 0), ModBlocks.DATA_MONOLITH.get().defaultBlockState(), false, List.of(
                new Slots("tributes", be -> ((MonolithBlockEntity) be).tributes()),
                new Slots("archive", be -> ((MonolithBlockEntity) be).archive())));
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aTerraformingSpireKeepsWhatItsCatalystSlotCantRead(GameTestHelper helper) {
        KeptHandlerChecks.check(helper, new BlockPos(651_000, 80, 0), ModBlocks.TERRAFORMING_SPIRE.get().defaultBlockState(), false, List.of(
                new Slots("catalyst", be -> ((SpireBlockEntity) be).catalyst())));
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aProbeLauncherKeepsWhatItsSlotsCantRead(GameTestHelper helper) {
        KeptHandlerChecks.check(helper, new BlockPos(652_000, 80, 0), ModBlocks.PROBE_LAUNCHER.get().defaultBlockState(), true, List.of(
                new Slots("payload", be -> ((ProbeLauncherBlockEntity) be).payload()),
                new Slots("casings", be -> ((ProbeLauncherBlockEntity) be).casings()),
                new Slots("coils", be -> ((ProbeLauncherBlockEntity) be).coils())));
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aLaunchControllerKeepsWhatItsPayloadsCantRead(GameTestHelper helper) {
        KeptHandlerChecks.check(helper, new BlockPos(653_000, 80, 0), ModBlocks.LAUNCH_CONTROLLER.get().defaultBlockState(), false, List.of(
                new Slots("inventory", be -> ((LaunchControllerBlockEntity) be).inventory())));
    }
}
