package com.voidreclaimer.gametest.blackholes;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.blackhole.BlackHoleBodyTides;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.Wear;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.Map;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A black hole's inner band wears the bodies in it ({@code blackhole/BlackHoleBodyTides}, the owner's answer of 2026-11-14), through real
 * bodies by the black hole nearest spawn. The test players never tick, so the pull and the edge leave them where they are put.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlackHoleBodyTidesGameTests {
    private BlackHoleBodyTidesGameTests() {}

    /**
     * Through the server's own tick: a body deep in the band has every section and every module worn within a few seconds, and one just
     * past the band's outer side is not worn at all.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theInnerBandWearsEveryPartOfABodyInIt(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerPlayer in = at(helper, hole, 1.25, 0);
        ServerPlayer out = at(helper, hole, hole.innerBand() / hole.edge() + 0.05, 1);
        helper.assertTrue(!Bodies.data(in).sections().isEmpty() && !Bodies.data(in).modules().isEmpty(), "a test body has sections and modules");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(allWorn(in), "not every part of the body in the band wore"))
                .thenExecute(() -> {
                    helper.assertTrue(untouched(out), "a body outside the band wore");
                    TestPlayers.remove(in);
                    TestPlayers.remove(out);
                })
                .thenSucceed();
    }

    /**
     * Worn for long at the edge, every part a body has wears right out but its thruster modules, which keep 1%, and the last section that
     * can still move it, so a body that climbs out can still fly home; the body itself is not hurt. Deeper wears faster.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theBandWearsPartsRightOutButLeavesAWayHome(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerPlayer deep = at(helper, hole, 1.05, 2);
        ServerPlayer shallow = at(helper, hole, 1.75, 3);
        try {
            // A Drone's four rotors each carry a thruster and wear alike, so they would all reach nothing in the same pass but for the
            // last one's floor: what this pass has worn already must count.
            Bodies.store(deep, Bodies.preset(BuiltinBodies.DRONE));
            Bodies.store(shallow, Bodies.preset(BuiltinBodies.DRONE));
            helper.assertTrue(Bodies.data(deep).modules().keySet().stream().filter(mount -> mount.kind() == ModuleKind.THRUSTER)
                    .map(BodyData.Mount::socket).distinct().count() >= 2, "the Drone has under two thruster sections, so this proves nothing");
            BlackHoleBodyTides.wear(deep, 1.0);
            BlackHoleBodyTides.wear(shallow, 1.0);
            float deepLowest = lowest(deep);
            helper.assertTrue(deepLowest < 1f && deepLowest < lowest(shallow), "the deeper body did not wear faster: "
                    + deepLowest + " against " + lowest(shallow));
            for (int second = 0; second < 2_000; second++) {
                BlackHoleBodyTides.wear(deep, 1.0);
            }
            BodyData body = Bodies.data(deep);
            boolean wayHome = false;
            for (Map.Entry<BodyData.Mount, ItemStack> module : body.modules().entrySet()) {
                float condition = Wear.condition(module.getValue());
                if (module.getKey().kind() == ModuleKind.THRUSTER) {
                    helper.assertTrue(condition == Wear.FLOOR_FROM_USE, "a thruster module was not left 1%: " + condition);
                    wayHome |= Wear.condition(body.section(module.getKey().socket())) > 0f;
                } else {
                    helper.assertTrue(condition == 0f, "a module was not worn right out: " + module.getKey() + " at " + condition);
                }
            }
            helper.assertTrue(wayHome, "no section carrying a thruster was left any life");
            helper.assertTrue(deep.isAlive() && deep.getHealth() == deep.getMaxHealth(), "the band hurt the body");
            helper.succeed();
        } finally {
            TestPlayers.remove(deep);
            TestPlayers.remove(shallow);
        }
    }

    /** An addon that cancels {@code BodyWornByBlackHoleEvent} keeps a body whole, and one that doubles the amount wears it twice as fast. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void anAddonCanStopOrChangeTheWear(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerPlayer kept = at(helper, hole, 1.25, 4);
        ServerPlayer plain = at(helper, hole, 1.25, 5);
        ServerPlayer doubled = at(helper, hole, 1.25, 6);
        kept.addTag(TestEventListeners.NO_BODY_TIDES);
        doubled.addTag(TestEventListeners.DOUBLE_BODY_TIDES);
        try {
            for (int second = 0; second < 4; second++) {
                BlackHoleBodyTides.wear(kept, 1.0);
                BlackHoleBodyTides.wear(plain, 1.0);
                BlackHoleBodyTides.wear(doubled, 1.0);
            }
            helper.assertTrue(untouched(kept), "a body an addon kept wore");
            float lost = 1f - lowest(plain);
            float lostDoubled = 1f - lowest(doubled);
            helper.assertTrue(lost > 0f && lostDoubled > 1.5f * lost, "a doubled amount did not wear faster: " + lostDoubled + " against " + lost);
            helper.succeed();
        } finally {
            TestPlayers.remove(kept);
            TestPlayers.remove(plain);
            TestPlayers.remove(doubled);
        }
    }

    private static BlackHoles.Hole hole(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoles.nearest(space, new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5), 3);
        helper.assertTrue(hole != null, "no black hole within three regions of spawn");
        return hole;
    }

    /** A test body whose middle lies {@code radii} edge radii from the black hole's, on a bearing of its own ({@code index}). */
    private static ServerPlayer at(GameTestHelper helper, BlackHoles.Hole hole, double radii, int index) {
        double angle = index * (Math.PI / 4);
        Vec3 middle = hole.centre().add(Math.cos(angle) * radii * hole.edge(), 0, Math.sin(angle) * radii * hole.edge());
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, middle.x, middle.y, middle.z);
        player.setPos(middle.x, middle.y - player.getBbHeight() / 2.0, middle.z);
        return player;
    }

    private static float lowest(ServerPlayer player) {
        BodyData body = Bodies.data(player);
        float lowest = 1f;
        for (ItemStack section : body.sections().values()) {
            lowest = Math.min(lowest, Wear.condition(section));
        }
        for (ItemStack module : body.modules().values()) {
            lowest = Math.min(lowest, Wear.condition(module));
        }
        return lowest;
    }

    private static boolean allWorn(ServerPlayer player) {
        BodyData body = Bodies.data(player);
        return body.sections().values().stream().allMatch(part -> Wear.condition(part) < 1f)
                && body.modules().values().stream().allMatch(part -> Wear.condition(part) < 1f);
    }

    private static boolean untouched(ServerPlayer player) {
        BodyData body = Bodies.data(player);
        return body.sections().values().stream().allMatch(part -> Wear.condition(part) == 1f)
                && body.modules().values().stream().allMatch(part -> Wear.condition(part) == 1f);
    }
}
