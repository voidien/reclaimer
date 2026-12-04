package com.voidreclaimer.gametest.held;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.network.HeldStatePayload;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Holds;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * What a player who sees a held body is told of it (Phase 1.8), so its client can carry it on a moving ship's wall between the server's
 * position updates: its frame when the hold starts, again every few ticks while it lasts, and that it was let go.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HeldSyncGameTests {
    private HeldSyncGameTests() {}

    private static List<HeldStatePayload> about(List<CustomPacketPayload> told, Entity entity) {
        return told.stream().map(HeldStatePayload.class::cast).filter(payload -> payload.entity() == entity.getId()).toList();
    }

    /** A pig held to a wall: a player beside it is told its frame, kept up to date, and told when it is let go. */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_sync")
    public static void whoSeesAHeldBodyIsToldItsFrame(GameTestHelper helper) {
        BlockPos pos = new BlockPos(313_200, 230, 3_000);
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(90)), (level, top) -> {});
            ServerPlayer near = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 6.0, pos.getZ() - 8.5);
            List<CustomPacketPayload> told = TestPlayers.record(near, HeldStatePayload.TYPE);
            helper.runAfterDelay(5, () -> {
                Entity pig = HeldDecks.heldAt(space, deck, EntityType.PIG.create(space), deck.local(1, 0.5, 0));
                helper.runAfterDelay(20, () -> {
                    List<HeldStatePayload> held = about(told, pig);
                    Vec3 feet = Holds.of(pig).feet;
                    HeldStatePayload last = held.isEmpty() ? null : held.get(held.size() - 1);
                    String facts = String.format(Locale.ROOT, "%d told in 20 ticks; last %s; the server has the feet at %s", held.size(), last, feet);
                    helper.assertTrue(held.size() >= 4, "the player was not kept up to date: " + facts);
                    helper.assertTrue(held.stream().allMatch(payload -> payload.held() && payload.ship().equals(deck.ship().getUniqueId())
                            && payload.up() == Direction.UP), "a payload had the wrong frame: " + facts);
                    helper.assertTrue(last.feet().distanceTo(feet) <= 0.05, "the last word was far from where the server has it: " + facts);
                    Holds.release(pig);
                    helper.runAfterDelay(2, () -> {
                        List<HeldStatePayload> after = about(told, pig);
                        HeldStatePayload end = after.get(after.size() - 1);
                        helper.assertTrue(!end.held(), "the player was not told the pig was let go: last " + end);
                        TestPlayers.remove(near);
                        pig.discard();
                        deck.remove(space);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /**
     * A pig standing on a wall has its light read at its eyes out from the wall, along the wall's up, as a client draws it. Its
     * world-upright eye height runs along the wall, and on a ship's wall that can fall inside the wall's blocks: the pig was drawn black.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_sync")
    public static void aHeldBodysLightIsReadAtItsEyesOffTheWall(GameTestHelper helper) {
        BlockPos pos = new BlockPos(313_400, 230, 3_000);
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(90)), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Entity pig = HeldDecks.heldAt(space, deck, EntityType.PIG.create(space), deck.local(1, 0.5, 0));
                helper.runAfterDelay(20, () -> {
                    Vec3 probe = deck.ship().logicalPose().transformPositionInverse(pig.getLightProbePosition(1.0f));
                    double out = probe.y - deck.top().y;
                    String facts = String.format(Locale.ROOT, "the light is read %.3f out from the wall; the eyes are %.3f up", out, pig.getEyeHeight());
                    helper.assertTrue(Math.abs(out - pig.getEyeHeight()) <= 0.02, "the light is not read at the eyes: " + facts);
                    Holds.release(pig);
                    pig.discard();
                    deck.remove(space);
                    helper.succeed();
                });
            });
        });
    }
}
