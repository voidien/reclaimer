package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.earth.ShipPortalTravel;
import com.voidreclaimer.network.HeldStatePayload;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.companion.math.Pose3d;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * A crew member the hold takes back before an arrived ship's exact turn (out in deep space, when the crossing's settle task is held up)
 * has its view carried through the turn by its hold (idea n1201f-reheld-crew-look, known issue tilted-crew-view): the turn is the
 * crossing's own ({@code ShipPortalTravel.turnCrew}), given here without a portal, and each held body's tick is run as its client runs
 * it ({@code Holds.travel}).
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ReheldCrewLookGameTests {
    private ReheldCrewLookGameTests() {}

    /**
     * On a level deck, one crew member held again before the turn and one body held there that is no crew each look off every axis; the
     * hull is turned 35° about its up, 20° bow down and 25° about its length. Without a mouse move, the crew member ends looking where it
     * looked in the ship's frame, its own client told that look in the ship's coordinates in one word; the other keeps its look in the
     * world, as every held body did before its mouse turned, and is told nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aReheldCrewMembersViewTurnsWithItsHold(GameTestHelper helper) {
        BlockPos pos = new BlockPos(627_000, 230, 0);
        ServerLevel space = TestPlayers.deepSpace(helper);
        NaniteGameTests.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 3, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Vec3 crewAt = deck.world(deck.local(-1.5, 0.0, -1.5));
                Vec3 otherAt = deck.world(deck.local(1.5, 0.0, 1.5));
                ServerPlayer crew = TestPlayers.survivalInDeepSpace(helper, crewAt.x, crewAt.y, crewAt.z);
                ServerPlayer other = TestPlayers.survivalInDeepSpace(helper, otherAt.x, otherAt.y, otherAt.z);
                String report;
                boolean wrong;
                try {
                    HeldDecks.heldAt(space, deck, crew, deck.local(-1.5, 0.0, -1.5));
                    HeldDecks.heldAt(space, deck, other, deck.local(1.5, 0.0, 1.5));
                    // Set down by the level hull, each looking somewhere off every axis of the turn; no mouse has turned either.
                    crew.setYRot(30f);
                    crew.setXRot(15f);
                    other.setYRot(-140f);
                    other.setXRot(-10f);
                    Hold crewHold = Holds.of(crew);
                    Hold otherHold = Holds.of(other);
                    helper.assertTrue(crewHold != null && otherHold != null && crewHold.look == null && otherHold.look == null,
                            "both should be held with no look of their own yet");
                    List<CustomPacketPayload> toCrew = TestPlayers.record(crew, HeldStatePayload.TYPE);
                    List<CustomPacketPayload> toOther = TestPlayers.record(other, HeldStatePayload.TYPE);
                    Pose3d before = new Pose3d(deck.ship().logicalPose());
                    Vec3 crewLook = before.transformNormalInverse(crew.getViewVector(1.0f));
                    Vec3 otherWorld = other.getViewVector(1.0f);
                    Quaterniond exact = new Quaterniond().rotateY(Math.toRadians(35)).rotateX(Math.toRadians(20)).rotateZ(Math.toRadians(25));
                    var middle = before.position();
                    RigidBodyHandle.of(deck.ship()).teleport(new Vector3d(middle.x(), middle.y(), middle.z()), exact);
                    ShipPortalTravel.turnCrew(space.getServer(), space, List.of(crew), deck.ship().getUniqueId(), before, exact);
                    // Each one's next tick, as its own client runs it.
                    Holds.travel(crew);
                    Holds.travel(other);
                    var after = deck.ship().logicalPose();
                    double hull = Math.toDegrees(angle(before.transformNormal(new Vec3(0, 0, 1)), after.transformNormal(new Vec3(0, 0, 1))));
                    double crewOff = Math.toDegrees(angle(crewLook, after.transformNormalInverse(crew.getViewVector(1.0f))));
                    double otherOff = Math.toDegrees(angle(otherWorld, other.getViewVector(1.0f)));
                    List<HeldStatePayload> crewWords = toCrew.stream().map(HeldStatePayload.class::cast).filter(word -> word.look() != null).toList();
                    double toldOff = crewWords.size() == 1 ? Math.toDegrees(angle(crewLook, crewWords.get(0).look())) : Double.NaN;
                    boolean toldMarkOnly = crewWords.size() == 1 && crewWords.get(0).markOnly() && crewWords.get(0).ship().equals(deck.ship().getUniqueId());
                    long otherWords = toOther.stream().map(HeldStatePayload.class::cast).filter(word -> word.look() != null).count();
                    Hold crewAfter = Holds.of(crew);
                    Hold otherAfter = Holds.of(other);
                    boolean crewHasLook = crewAfter != null && crewAfter.look != null;
                    boolean otherHasLook = otherAfter != null && otherAfter.look != null;
                    wrong = hull < 30.0 || crewOff > 0.5 || otherOff > 0.5 || !(toldOff <= 0.5) || !toldMarkOnly || otherWords != 0 || !crewHasLook
                            || otherHasLook;
                    report = String.format(Locale.ROOT,
                            "the hull turned %.1f°; in the ship's frame the crew member's look %.2f° off, its hold's look %b, told %d words with a"
                                    + " look (%.2f° off, marks only and its ship %b); the other's look in the world %.2f° off, its hold's look %b,"
                                    + " told %d words with a look",
                            hull, crewOff, crewHasLook, crewWords.size(), toldOff, toldMarkOnly, otherOff, otherHasLook, otherWords);
                } finally {
                    TestPlayers.remove(crew);
                    TestPlayers.remove(other);
                    deck.remove(space);
                }
                helper.assertTrue(!wrong, "a re-held crew member's view did not turn with its hull, or another's did: " + report);
                helper.succeed();
            });
        });
    }

    private static double angle(Vec3 a, Vec3 b) {
        // By atan2, not acos, which loses the small angles (space/hold's rule).
        return Math.atan2(a.cross(b).length(), a.dot(b));
    }
}
