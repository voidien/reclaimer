package com.voidreclaimer.gametest.held;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.earth.ShipPortalTravel;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.network.HeldStatePayload;
import com.voidreclaimer.space.hold.FrameLook;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.companion.math.Pose3d;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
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
 * has its view carried through the turn by its hold (idea n1201f-reheld-crew-look, known issue tilted-crew-view). The turn is the
 * crossing's own ({@code ShipPortalTravel.turnCrew}), given here without a portal. A test's player has no client, so the word the server
 * sends it is heard as its own client hears it ({@code Holds.hearAsOwn}, by {@code Holds.applySync}'s own code), its server copy of the
 * hold standing in for the client's, and each held body's next tick is run as its client runs it ({@code Holds.travel}).
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ReheldCrewLookGameTests {
    private ReheldCrewLookGameTests() {}

    private static final String BIG_BATCH = "reheld_crew_look_big";

    /** The hull's turn: 35° about its up, 20° bow down and 25° about its length, off every axis a look could hide on. */
    private static Quaterniond exact() {
        return new Quaterniond().rotateY(Math.toRadians(35)).rotateX(Math.toRadians(20)).rotateZ(Math.toRadians(25));
    }

    /**
     * On a level deck: a crew member held again before the turn, with no look of its own; a crew member whose mouse turned a look into its
     * hold already; a crew member held on another ship's deck; and a crew member with no look whose mouse moves (by nothing) after its
     * client has the hull's exact pose but before its next tick. Each looks off every axis. Without a mouse move, the first ends looking
     * where it looked in the ship's frame; the second keeps its own look in the frame exactly; the third keeps its look in the world, as
     * every held body did before its mouse turned, gets no look and is told nothing. The fourth's mouse turn measures its view by the
     * turn's start the word carries, not by the hull's pose now ({@code Holds.turnLook}), so it too ends where it looked in the ship's
     * frame. Only those held in this ship's frame are told the turn's start, once each. Who is crew at all is the crossing's
     * ({@code ShipPortalTravel.crewOf}: every body held on the deck is), not this change's.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aReheldCrewMembersViewTurnsWithItsHold(GameTestHelper helper) {
        BlockPos pos = new BlockPos(627_000, 230, 0);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 3, new Quaterniond(), (level, top) -> {});
            HeldDecks.Deck elsewhere = HeldDecks.build(space, pos.offset(0, 0, 14), 1, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Vec3 crewAt = deck.world(deck.local(-1.5, 0.0, -1.5));
                Vec3 turnedAt = deck.world(deck.local(1.5, 0.0, -1.5));
                Vec3 mouseAt = deck.world(deck.local(1.5, 0.0, 1.5));
                Vec3 awayAt = elsewhere.world(elsewhere.local(0.5, 0.0, 0.5));
                ServerPlayer crew = TestPlayers.survivalInDeepSpace(helper, crewAt.x, crewAt.y, crewAt.z);
                ServerPlayer turned = TestPlayers.survivalInDeepSpace(helper, turnedAt.x, turnedAt.y, turnedAt.z);
                ServerPlayer mouse = TestPlayers.survivalInDeepSpace(helper, mouseAt.x, mouseAt.y, mouseAt.z);
                ServerPlayer away = TestPlayers.survivalInDeepSpace(helper, awayAt.x, awayAt.y, awayAt.z);
                String report;
                boolean wrong;
                try {
                    // Thrusters off, so each walks in its frame, as the mouse's turn of a look asks (Holds.walksInFrame): a test's player
                    // has a body that flies, and a flyer's look stays its own (CrewLook.take).
                    for (ServerPlayer player : List.of(crew, turned, mouse, away)) {
                        com.voidreclaimer.network.ToggleFlightSettingPayload.toggle(player, new com.voidreclaimer.network.ToggleFlightSettingPayload(
                                com.voidreclaimer.network.ToggleFlightSettingPayload.Setting.THRUSTERS));
                    }
                    HeldDecks.heldAt(space, deck, crew, deck.local(-1.5, 0.0, -1.5));
                    HeldDecks.heldAt(space, deck, turned, deck.local(1.5, 0.0, -1.5));
                    HeldDecks.heldAt(space, deck, mouse, deck.local(1.5, 0.0, 1.5));
                    HeldDecks.heldAt(space, elsewhere, away, elsewhere.local(0.5, 0.0, 0.5));
                    // Set down by the level hull, each looking somewhere off every axis of the turn; no mouse has turned these.
                    crew.setYRot(30f);
                    crew.setXRot(15f);
                    mouse.setYRot(-140f);
                    mouse.setXRot(-10f);
                    away.setYRot(75f);
                    away.setXRot(-25f);
                    Hold turnedHold = Holds.of(turned);
                    helper.assertTrue(Holds.walksInFrame(crew), "the crew member should walk in its frame with its thrusters off");
                    helper.assertTrue(Holds.of(crew) != null && turnedHold != null && Holds.of(mouse) != null && Holds.of(away) != null
                            && Holds.of(crew).look == null && Holds.of(mouse).look == null && Holds.of(away).look == null,
                            "all four should be held, three with no look of their own yet");
                    // Its mouse turned a look into its hold already (as Holds.turnLook leaves one).
                    turnedHold.look = new FrameLook.Angles(-62.5f, 28.0f);
                    Vec3 turnedOwn = frameLook(turnedHold);
                    List<CustomPacketPayload> toCrew = TestPlayers.record(crew, HeldStatePayload.TYPE);
                    List<CustomPacketPayload> toTurned = TestPlayers.record(turned, HeldStatePayload.TYPE);
                    List<CustomPacketPayload> toMouse = TestPlayers.record(mouse, HeldStatePayload.TYPE);
                    List<CustomPacketPayload> toAway = TestPlayers.record(away, HeldStatePayload.TYPE);
                    Pose3d before = new Pose3d(deck.ship().logicalPose());
                    Vec3 crewLook = before.transformNormalInverse(crew.getViewVector(1.0f));
                    Vec3 mouseLook = before.transformNormalInverse(mouse.getViewVector(1.0f));
                    Vec3 awayWorld = away.getViewVector(1.0f);
                    var middle = before.position();
                    RigidBodyHandle.of(deck.ship()).teleport(new Vector3d(middle.x(), middle.y(), middle.z()), exact());
                    ShipPortalTravel.turnCrew(space.getServer(), space, List.of(crew, turned, mouse, away), deck.ship().getUniqueId(), before, exact());
                    // Each word as its own client hears it, then each one's next tick as its client runs it.
                    List<HeldStatePayload> crewWords = told(toCrew);
                    List<HeldStatePayload> turnedWords = told(toTurned);
                    List<HeldStatePayload> mouseWords = told(toMouse);
                    crewWords.forEach(word -> Holds.hearAsOwn(crew, word));
                    turnedWords.forEach(word -> Holds.hearAsOwn(turned, word));
                    mouseWords.forEach(word -> Holds.hearAsOwn(mouse, word));
                    // Its mouse moves before its next tick, with the hull already at its exact pose: only the word's start measures it right.
                    boolean mouseTurned = Holds.turnLook(mouse, 0.0, 0.0);
                    Holds.travel(crew);
                    Holds.travel(turned);
                    Holds.travel(mouse);
                    Holds.travel(away);
                    var after = deck.ship().logicalPose();
                    double hull = Math.toDegrees(angle(before.transformNormal(new Vec3(0, 0, 1)), after.transformNormal(new Vec3(0, 0, 1))));
                    double crewOff = Math.toDegrees(angle(crewLook, after.transformNormalInverse(crew.getViewVector(1.0f))));
                    Hold turnedAfter = Holds.of(turned);
                    double turnedOff = turnedAfter == null || turnedAfter.look == null ? Double.NaN
                            : Math.toDegrees(angle(turnedOwn, frameLook(turnedAfter)));
                    double turnedWorldOff = turnedAfter == null || turnedAfter.look == null ? Double.NaN
                            : Math.toDegrees(angle(after.transformNormal(turnedOwn), turned.getViewVector(1.0f)));
                    double mouseOff = Math.toDegrees(angle(mouseLook, after.transformNormalInverse(mouse.getViewVector(1.0f))));
                    double awayOff = Math.toDegrees(angle(awayWorld, away.getViewVector(1.0f)));
                    boolean toldRight = crewWords.size() == 1 && crewWords.get(0).markOnly() && crewWords.get(0).ship().equals(deck.ship().getUniqueId())
                            && new Quaterniond(crewWords.get(0).lookFrom()).equals(before.orientation(), 1.0E-12);
                    int awayWords = told(toAway).size();
                    Hold crewAfter = Holds.of(crew);
                    boolean crewHasLook = crewAfter != null && crewAfter.look != null;
                    boolean awayHasLook = Holds.of(away) == null || Holds.of(away).look != null;
                    wrong = hull < 30.0 || crewOff > 0.5 || !(turnedOff <= 1.0E-4) || !(turnedWorldOff <= 0.5) || !mouseTurned || mouseOff > 0.5
                            || mouseWords.size() != 1 || awayOff > 0.5 || !toldRight || turnedWords.size() != 1 || awayWords != 0 || !crewHasLook
                            || awayHasLook;
                    report = String.format(Locale.ROOT,
                            "the hull turned %.1f°; in the ship's frame the re-held crew member's look %.2f° off, its hold's look %b, told %d words"
                                    + " with the turn's start (marks only, its ship and the start right %b); the one whose mouse turned its look:"
                                    + " %.5f° off its own in the frame, %.2f° off it in the world, told %d; the one whose mouse moved before its"
                                    + " tick (turned by its hold %b) %.2f° off where it looked in the ship's frame, told %d; the one on another"
                                    + " deck %.2f° off its look in the world, has a look %b, told %d words with a turn's start",
                            hull, crewOff, crewHasLook, crewWords.size(), toldRight, turnedOff, turnedWorldOff, turnedWords.size(), mouseTurned,
                            mouseOff, mouseWords.size(), awayOff, awayHasLook, awayWords);
                } finally {
                    TestPlayers.remove(crew);
                    TestPlayers.remove(turned);
                    TestPlayers.remove(mouse);
                    TestPlayers.remove(away);
                    deck.remove(space);
                    elsewhere.remove(space);
                }
                helper.assertTrue(!wrong, "a re-held crew member's view did not turn with its hull, or another's did: " + report);
                helper.succeed();
            });
        });
    }

    @AfterBatch(batch = BIG_BATCH)
    public static void afterBigBatch(ServerLevel level) {
        Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
    }

    /**
     * A big body parked by its boxes (a switched-off Frigate on a deck's field), held again before the turn: its mouse turns its look as
     * any held player's ({@code Holds.turnLook}), so the crossing's word gives it its look too, and it ends looking where it looked in the
     * ship's frame (the reviewer of reheld-crew-look: refused before, it ended off by the hull's turn).
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = BIG_BATCH)
    public static void aParkedBigCrewMembersViewTurnsWithItsHold(GameTestHelper helper) {
        BlockPos pos = new BlockPos(627_000, 230, 800);
        ServerLevel space = TestPlayers.deepSpace(helper);
        Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 20, HeldDecks.CLEAR, new Quaterniond(),
                    (level, top) -> HeldDecks.generatorOn(level, top, new BlockPos(0, 0, -12), 40));
            helper.runAfterDelay(5, () -> {
                Vec3 at = deck.world(deck.local(-6.0, 1.0, -6.0));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
                Bodies.store(player, Bodies.preset(BuiltinBodies.SHIP, true));
                com.voidreclaimer.network.ToggleFlightSettingPayload.toggle(player,
                        new com.voidreclaimer.network.ToggleFlightSettingPayload(com.voidreclaimer.network.ToggleFlightSettingPayload.Setting.THRUSTERS));
                Holds.decide(player);
                tick(helper, 0, 50, () -> {
                    if (Holds.isHeld(player)) {
                        Holds.decide(player);
                        Holds.travel(player);
                    }
                }, () -> {
                    String report;
                    boolean wrong;
                    try {
                        Hold hold = Holds.of(player);
                        helper.assertTrue(hold != null && hold.big() && hold.grounded && hold.look == null,
                                "the body was not parked at rest on the deck with no look of its own: " + hold);
                        player.setYRot(40f);
                        player.setXRot(12f);
                        List<CustomPacketPayload> words = TestPlayers.record(player, HeldStatePayload.TYPE);
                        Pose3d before = new Pose3d(deck.ship().logicalPose());
                        Vec3 look = before.transformNormalInverse(player.getViewVector(1.0f));
                        var middle = before.position();
                        RigidBodyHandle.of(deck.ship()).teleport(new Vector3d(middle.x(), middle.y(), middle.z()), exact());
                        ShipPortalTravel.turnCrew(space.getServer(), space, List.of(player), deck.ship().getUniqueId(), before, exact());
                        List<HeldStatePayload> told = told(words);
                        told.forEach(word -> Holds.hearAsOwn(player, word));
                        Holds.travel(player);
                        var after = deck.ship().logicalPose();
                        double hull = Math.toDegrees(angle(before.transformNormal(new Vec3(0, 0, 1)), after.transformNormal(new Vec3(0, 0, 1))));
                        double off = Math.toDegrees(angle(look, after.transformNormalInverse(player.getViewVector(1.0f))));
                        Hold held = Holds.of(player);
                        boolean big = held != null && held.big();
                        wrong = hull < 30.0 || off > 0.5 || told.size() != 1 || !big;
                        report = String.format(Locale.ROOT, "the hull turned %.1f°; the parked Frigate (still parked %b) looks %.2f° off where it"
                                + " looked in the ship's frame, told %d words with the turn's start", hull, big, off, told.size());
                    } finally {
                        Holds.release(player);
                        TestPlayers.remove(player);
                        deck.remove(space);
                    }
                    helper.assertTrue(!wrong, "a parked big crew member's view did not turn with its hull: " + report);
                    helper.succeed();
                });
            });
        });
    }

    /** The words in {@code recorded} that carry a crossing's turn start. */
    private static List<HeldStatePayload> told(List<CustomPacketPayload> recorded) {
        List<HeldStatePayload> words = new ArrayList<>();
        for (CustomPacketPayload payload : recorded) {
            if (payload instanceof HeldStatePayload word && word.lookFrom() != null) {
                words.add(word);
            }
        }
        return words;
    }

    /** Where {@code hold}'s look points in the ship's coordinates. */
    private static Vec3 frameLook(Hold hold) {
        return FrameLook.look(Holds.lookBasis(hold), hold.look.yaw(), hold.look.pitch());
    }

    private static void tick(GameTestHelper helper, int at, int ticks, Runnable each, Runnable done) {
        if (at >= ticks) {
            done.run();
            return;
        }
        each.run();
        helper.runAfterDelay(1, () -> tick(helper, at + 1, ticks, each, done));
    }

    private static double angle(Vec3 a, Vec3 b) {
        // By atan2, not acos, which loses the small angles (space/hold's rule).
        return Math.atan2(a.cross(b).length(), a.dot(b));
    }
}
