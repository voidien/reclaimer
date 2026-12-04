package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.debug.OrbitReadout;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/** {@code debug orbit catchup <seconds>}, the orbit catch-up's read-only dry run (black holes Phase 5, bh5-debug-catchup). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CatchUpReadoutGameTests {
    private CatchUpReadoutGameTests() {}

    /**
     * A deck at rest 5 edge radii out from the black hole nearest spawn would fall in: away a minute, the dry run says it is LOST (a free
     * fall from 5 r takes about 6 s round a medium one); away a second, it is still ON its way in, near where it is. Nothing moves.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "catchup_readout")
    public static void aDeckAtRestNearABlackHoleWouldBeLostIfAwayAMinuteAndNotIfASecond(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoles.nearest(space, new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5), 3);
        helper.assertTrue(hole != null, "no black hole within three regions of spawn");
        BlockPos pos = BlockPos.containing(hole.centre().add(0, 0, 5 * hole.edge()));
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {});
            boolean[] once = new boolean[1];
            helper.runAfterDelay(3, () -> {
                if (once[0]) {
                    return;
                }
                once[0] = true;
                try {
                    String name = deck.ship().getName();
                    Vec3 before = deck.world(deck.top());
                    List<String> minute = OrbitReadout.catchUp(space, Vec3.atCenterOf(pos), 60);
                    List<String> second = OrbitReadout.catchUp(space, Vec3.atCenterOf(pos), 1);
                    String away = minute.stream().filter(line -> line.startsWith(name + ":")).findFirst().orElse("no line for " + name + " in " + minute);
                    String soon = second.stream().filter(line -> line.startsWith(name + ":")).findFirst().orElse("no line for " + name + " in " + second);
                    VoidReclaimer.LOGGER.info("CATCHUP readout: {} | {}", away, soon);
                    helper.assertTrue(away.startsWith(name + ": LOST after "), "away a minute, a deck at rest 5 r out is not lost: " + away);
                    helper.assertTrue(soon.startsWith(name + ": ON after 1.0 s"), "away a second, it is not still on its way: " + soon);
                    helper.assertTrue(deck.world(deck.top()).distanceTo(before) < 1.0, "the dry run moved the deck");
                    helper.succeed();
                } finally {
                    deck.remove(space);
                }
            });
        });
    }
}
