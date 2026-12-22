package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.debug.BodyNames;
import com.voidreclaimer.gametest.TestCommands;
import com.voidreclaimer.gametest.TestPlayers;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The commands that take a body's name take every one of {@link BodyNames}. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BodyNamesGameTests {
    private BodyNamesGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void bodyPresetAndTheShowcaseKitGiveEveryBodyByItsName(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_673_000.5, 80, 0.5);
        try {
            CommandSourceStack op = player.createCommandSourceStack().withPermission(2);
            BodyNames.all().forEach((name, chassis) -> {
                TestCommands.run(op, "void_reclaimer body preset @s " + name);
                helper.assertTrue(Bodies.data(player).equals(Bodies.preset(chassis)), "body preset " + name + " gave " + Bodies.data(player).coreSocket());
                TestCommands.run(op, "void_reclaimer body preset @s " + name + " full");
                helper.assertTrue(Bodies.data(player).equals(Bodies.preset(chassis, true)), "body preset " + name + " full gave " + Bodies.data(player));
            });
            TestCommands.run(op, "void_reclaimer showcase kit colossus");
            helper.assertTrue(Bodies.data(player).equals(Bodies.preset(BodyNames.all().get("colossus"), true)), "showcase kit colossus gave " + Bodies.data(player).coreSocket());
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }
}
