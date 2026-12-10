package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.OrbitScene;
import com.voidreclaimer.debug.TestScenes;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestCommands;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Holds;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * {@code scene orbit aboard} says first which body it stood (n1201d-scene-body-check): {@code body get}'s line, so a hold that fails for
 * the body worn is explained by the first line. Read through {@link OrbitScene#standAboard} on a plain deck with no field, where the hold
 * fails and the player goes back to the view: the line comes first either way.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SceneBodyCheckGameTests {
    private static final BlockPos SPOT = new BlockPos(1_232_000, 100, 0);

    private SceneBodyCheckGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theAboardSceneSaysFirstWhichBodyItStood(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        TestAreas.inEntityTickingArea(helper, space, SPOT, 2, () -> {
            Vec3 above = Vec3.atCenterOf(SPOT).add(0, 6, 0);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, above.x, above.y, above.z);
            HeldDecks.Deck deck = HeldDecks.build(space, SPOT, 1, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                List<Component> said = OrbitScene.standAboard(space, deck.ship(), deck.local(0, 0, 0), 0f, player,
                        new TestScenes.View(above, 0f, 0f));
                List<String> bodyGet = TestCommands.run(helper.getLevel().getServer(), "void_reclaimer body get " + player.getScoreboardName());
                Holds.release(player);
                TestPlayers.remove(player);
                deck.remove(space);
                String first = said.isEmpty() ? "nothing" : said.get(0).getString();
                helper.assertTrue(!bodyGet.isEmpty() && bodyGet.get(0).startsWith(player.getScoreboardName() + ": "),
                        "body get said " + bodyGet);
                helper.assertTrue(first.equals("Standing aboard: " + bodyGet.get(0)),
                        "the scene's first line was \"" + first + "\", not body get's \"" + bodyGet.get(0) + "\"");
                helper.succeed();
            });
        });
    }
}
