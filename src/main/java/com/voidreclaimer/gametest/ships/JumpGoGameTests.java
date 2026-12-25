package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.flight.GForceMeter;
import com.voidreclaimer.flight.GForceTrack;
import com.voidreclaimer.flight.ShipFrame;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.cc.CCPeripheralGameTests;
import com.voidreclaimer.network.AddSpeedPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.jump.JumpClear;
import com.voidreclaimer.ship.jump.JumpDriveBlockEntity;
import com.voidreclaimer.ship.jump.JumpMarks;
import com.voidreclaimer.ship.jump.JumpPlaces;
import com.voidreclaimer.ship.jump.JumpRefusal;
import com.voidreclaimer.ship.jump.JumpRules;
import com.voidreclaimer.ship.jump.Jumps;
import com.voidreclaimer.space.ModDimensions;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * The jump itself (jump drive PR 4a; the Jump Drive page, rows {@code n1119l-jump-*}): a charged vessel spools, then arrives at the place
 * turned and moving as it was, with what floats loose inside its hull, its drives paying the way; the rules refuse it, before and while it
 * spools; a target that is not clear lands it beside, and an addon can refuse it. The spool is cut to a second here.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class JumpGoGameTests {
    private static final String BATCH = "jump_go";
    private static final int SPOOL = 20;
    private static final BlockPos GO = new BlockPos(559_000, 230, 0);
    private static final BlockPos RULES = new BlockPos(561_000, 230, 0);
    private static final BlockPos BLOCKED = new BlockPos(563_000, 230, 0);
    private static final BlockPos COMPUTER = new BlockPos(565_000, 230, 0);
    private static final BlockPos LIST = new BlockPos(567_000, 230, 0);
    private static final BlockPos DEBUG = new BlockPos(569_000, 230, 0);
    private static final BlockPos SHORT = new BlockPos(571_000, 230, 0);
    private static final BlockPos EDGE = new BlockPos(573_000, 230, 0);
    private static final BlockPos CREW = new BlockPos(575_000, 230, 0);

    private JumpGoGameTests() {}

    @AfterBatch(batch = BATCH)
    public static void afterJumps(ServerLevel level) {
        Config.JUMP_SPOOL_TICKS.set(Config.JUMP_SPOOL_TICKS.getDefault());
    }

    /**
     * The two-player run of 2026-12-24: a passenger floating aboard a ship that had jumped was left behind as soon as its pilot steered. Their
     * client is told the ship's frame, middle and speed with the jump, and the speed again when the pilot steers before that coast is over. One
     * who only floats by, in no ship's frame, goes along but is told nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 700, batch = BATCH)
    public static void aPassengerFloatingAboardKeepsTheShipsFrameThroughAJump(GameTestHelper helper) {
        Config.JUMP_SPOOL_TICKS.set(SPOOL);
        ServerLevel space = space(helper);
        BlockPos far = CREW.offset(0, 0, 900);
        TestAreas.inEntityTickingArea(helper, space, CREW, 3, () -> TestAreas.inEntityTickingArea(helper, space, far, 3, () -> {
            clear(space, far, 13);
            HeldDecks.Deck deck = HeldDecks.build(space, CREW, 2, new Quaterniond(), JumpGoGameTests::helmAndDrive);
            helper.runAfterDelay(5, () -> {
                UUID id = deck.ship().getUniqueId();
                JumpDriveBlockEntity drive = driveOn(space, deck);
                charge(space, drive, Config.JUMP_BUFFER.get());
                ServerPlayer pilot = seatedAt(helper, space, deck);
                Vec3 target = middle(deck).add(0, 0, 900);
                pilot.setData(ModAttachments.JUMP_PLACES, new JumpPlaces(List.of(), List.of(com.voidreclaimer.marks.Waypoint.mark("Far", space.dimension(), target)), List.of()));
                Vec3 inside = deck.world(deck.local(-1.0, 0.1, 1.0));
                ServerPlayer crew = TestPlayers.survivalInDeepSpace(helper, inside.x, inside.y, inside.z);
                Vec3 beside = deck.world(deck.local(1.0, 0.1, -1.0));
                ServerPlayer passer = TestPlayers.survivalInDeepSpace(helper, beside.x, beside.y, beside.z);
                ShipFrame.keep(crew, id);
                TestPlayers.Recorder toldCrew = TestPlayers.record(crew, AddSpeedPayload.TYPE);
                TestPlayers.Recorder toldPasser = TestPlayers.record(passer, AddSpeedPayload.TYPE);
                Vec3 passerBefore = passer.position();
                JumpRefusal refused = Jumps.startFor(pilot, "far");
                helper.assertTrue(refused == null && Jumps.spooling(id) != null, "the jump did not spool: " + refused);
                waitUntil(helper, 200, () -> Jumps.spooling(id) == null, () -> {
                    AddSpeedPayload first = toldCrew.lastSent(AddSpeedPayload.class);
                    int coasts = ShipFrame.coastLeft(crew);
                    Vec3 landed = middle(deck);
                    HeldDecks.setMoving(deck, 0.0, new Vec3(6.0, 0, 0));
                    helper.runAfterDelay(8, () -> {
                        AddSpeedPayload last = toldCrew.lastSent(AddSpeedPayload.class);
                        int words = toldCrew.count(AddSpeedPayload.class);
                        Vec3 coast = ShipFrame.coastFor(crew, id);
                        // Their client has not answered yet, as one loading the far end: its coast is still to come when the server's is over.
                        for (int tick = 0; tick < ShipFrame.SETTLE_TICKS; tick++) {
                            ShipFrame.tick(crew);
                        }
                        helper.runAfterDelay(ShipFrame.SETTLE_TICKS, () -> {
                            HeldDecks.setMoving(deck, 0.0, new Vec3(-6.0, 0, 0));
                            helper.runAfterDelay(8, () -> {
                                AddSpeedPayload braked = toldCrew.lastSent(AddSpeedPayload.class);
                                int passed = toldPasser.count(AddSpeedPayload.class);
                                double went = passer.position().subtract(passerBefore).z;
                                String seen = "with the jump " + first + ", the coast " + coasts + " ticks; as it flew off " + last + ", " + words + " in all, the coast "
                                        + coast + "; as it braked " + braked + "; the passer-by went " + went + " and was told " + passed;
                                VoidReclaimer.LOGGER.info("JUMPCREW: {}", seen);
                                TestPlayers.stopRecording(crew);
                                TestPlayers.stopRecording(passer);
                                TestPlayers.remove(crew);
                                TestPlayers.remove(passer);
                                tidy(space, deck, pilot);
                                helper.assertTrue(first != null && first.frame().isPresent() && first.frame().get().vessel().equals(id) && first.frame().get().coasts()
                                        && first.frame().get().middle().distanceTo(landed) < 1.0 && first.frame().get().hull().length() < 0.01 && Math.abs(first.frame().get().by().z - 900) < 9.0 && first.speed().length() == 0.0,
                                        "the jump did not tell the passenger the ship's frame: " + seen);
                                helper.assertTrue(coasts > 50, "the server's own frame of the passenger does not coast: " + seen);
                                helper.assertTrue(Math.abs(last.frame().get().hull().x - 0.3) < 0.01 && last.frame().get().finiteMiddle() == null && words == 2,
                                        "the passenger was not told, once, that the ship flew off: " + seen);
                                helper.assertTrue(coast != null && Math.abs(coast.x - 0.3) < 0.01, "the server's frame does not go with the ship: " + seen);
                                helper.assertTrue(braked != last && braked.frame().get().hull().length() < 0.01, "a passenger whose client was still loading was not told that the ship braked: " + seen);
                                helper.assertTrue(Math.abs(went - 900) < 2.0 && passed == 0, "a passer-by did not come along, or was given the ship's frame: " + seen);
                                helper.succeed();
                            });
                        });
                    });
                });
            });
        }));
    }

    /**
     * A drifting deck with a charged Jump Drive and its pilot at the Helm jumps 900 blocks to the pilot's mark: it arrives there, still
     * drifting, with the pilot still seated, and the item, the pig and the player floating loose inside its hull come with it, the player
     * facing as it did; the drive pays the cost and the addon event hears what it paid and what it carried. The far end was let go and
     * unloaded first, so only the spool's own hold on it loads it.
     */
    @GameTest(template = "empty", timeoutTicks = 700, batch = BATCH)
    public static void aChargedDeckJumpsToAMarkWithWhatFloatsInsideItAndPaysForIt(GameTestHelper helper) {
        Config.JUMP_SPOOL_TICKS.set(SPOOL);
        ServerLevel space = space(helper);
        BlockPos far = GO.offset(0, 0, 900);
        TestAreas.inEntityTickingArea(helper, space, GO, 3, () -> TestAreas.inEntityTickingArea(helper, space, far, 3, () -> {
            clear(space, far, 13);
            letGo(space, far);
            waitUntil(helper, 300, () -> space.getChunkSource().getChunkNow(far.getX() >> 4, far.getZ() >> 4) == null, () -> {
                HeldDecks.Deck deck = HeldDecks.build(space, GO, 2, new Quaterniond(), JumpGoGameTests::helmAndDrive);
                helper.runAfterDelay(5, () -> {
                    UUID id = deck.ship().getUniqueId();
                    TestEventListeners.JUMPS.remove(id);
                    JumpDriveBlockEntity drive = driveOn(space, deck);
                    long buffer = Config.JUMP_BUFFER.get();
                    charge(space, drive, buffer);
                    ServerPlayer pilot = seatedAt(helper, space, deck);
                    Vec3 start = middle(deck);
                    Vec3 target = start.add(0, 0, 900);
                    pilot.setData(ModAttachments.JUMP_PLACES, new JumpPlaces(java.util.List.of(), java.util.List.of(com.voidreclaimer.marks.Waypoint.mark("Far", space.dimension(), target)), java.util.List.of()));
                    ItemEntity item = loose(space, new ItemEntity(space, 0, 0, 0, new ItemStack(Items.DIAMOND)), deck.world(deck.local(1.0, 0.3, -1.0)));
                    item.setNeverPickUp();
                    Pig pig = loose(space, EntityType.PIG.create(space), deck.world(deck.local(0.5, 0.05, 1.0)));
                    pig.setNoAi(true);
                    Vec3 floating = deck.world(deck.local(-1.0, 0.1, 1.0));
                    ServerPlayer crew = TestPlayers.survivalInDeepSpace(helper, floating.x, floating.y, floating.z);
                    crew.setYRot(37.0f);
                    crew.setDeltaMovement(Vec3.ZERO);
                    Vec3 itemBefore = item.position();
                    Vec3 pigBefore = pig.position();
                    Vec3 crewBefore = crew.position();
                    Vec3 pilotBefore = pilot.position();
                    HeldDecks.setMoving(deck, 0.0, new Vec3(0.5, 0, 0));
                    helper.runAfterDelay(2, () -> {
                        Vec3 speedBefore = speed(deck);
                        JumpRules.Facts facts = Jumps.facts(space, deck.ship(), space.dimension(), target, false);
                        JumpRefusal refused = Jumps.startFor(pilot, "far");
                        helper.assertTrue(refused == null && Jumps.spooling(id) != null, "the jump did not spool: " + refused + ", " + facts);
                        waitUntil(helper, 200, () -> Jumps.spooling(id) == null, () -> {
                            Vec3 now = middle(deck);
                            Vec3 speedAfter = speed(deck);
                            List<String> heard = TestEventListeners.JUMPS.getOrDefault(id, List.of());
                            String seen = String.format(Locale.ROOT,
                                    "deck at %.2f from the mark, speed %.3f then %.3f, item moved %.2f, pig moved %.2f, player moved %.2f facing %.1f, "
                                            + "pilot moved %.2f riding %s, drive holds %d of %d, heard %s",
                                    now.distanceTo(target), speedBefore.length(), speedAfter.length(), item.position().subtract(itemBefore).z,
                                    pig.position().subtract(pigBefore).z, crew.position().subtract(crewBefore).z, crew.getYRot(),
                                    pilot.position().subtract(pilotBefore).z, pilot.getVehicle(), drive.stored(), buffer, heard);
                            VoidReclaimer.LOGGER.info("JUMPGO: {}", seen);
                            try {
                                helper.assertTrue(now.distanceTo(target) < 2.0, "the deck is not at the mark: " + seen);
                                helper.assertTrue(List.of(id).equals(TestEventListeners.JUMP_HULLS.get(id)), "the event of a vessel that jumped alone lists the hulls "
                                        + TestEventListeners.JUMP_HULLS.get(id));
                                helper.assertTrue(speedBefore.length() > 0.3 && Math.abs(speedAfter.length() - speedBefore.length()) < 0.05,
                                        "the jump changed the deck's drift: " + seen);
                                helper.assertTrue(pilot.getVehicle() instanceof HelmSeat && Math.abs(pilot.position().subtract(pilotBefore).z - 900) < 2.0,
                                        "the pilot was left behind: " + seen);
                                helper.assertTrue(item.isAlive() && Math.abs(item.position().subtract(itemBefore).z - 900) < 2.0,
                                        "the loose item did not come along: " + seen);
                                helper.assertTrue(pig.isAlive() && Math.abs(pig.position().subtract(pigBefore).z - 900) < 2.0,
                                        "the loose pig did not come along: " + seen);
                                helper.assertTrue(crew.position().distanceTo(crewBefore.add(0, 0, 900)) < 2.0 && Math.abs(crew.getYRot() - 37.0f) < 0.5f,
                                        "the loose player did not come along, or not facing as it did: " + seen);
                                long paid = buffer - drive.stored();
                                helper.assertTrue(paid >= 900 && heard.equals(List.of("paid " + paid + " riders 3")),
                                        "the drive did not pay, or the event did not hear it: " + seen);
                                helper.succeed();
                            } finally {
                                pilot.stopRiding();
                                item.discard();
                                pig.discard();
                                deck.remove(space);
                                TestPlayers.remove(pilot);
                                TestPlayers.remove(crew);
                            }
                        });
                    });
                });
            });
        }));
    }

    /**
     * What touches the vessel's outermost face comes along with a jump: a player standing on the top face of a flat deck and an item
     * floating flush against its side; an item two blocks off the side stays. The jump took its riders from the hull's own box, and
     * {@code AABB.intersects} is strict, so something whose box only touches the hull's from outside was left behind (found 2026-11-29).
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void whatTouchesTheHullsOuterFaceComesAlongWithAJump(GameTestHelper helper) {
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, EDGE, 3, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, EDGE, 2, new Quaterniond(), (level, at) -> {});
            helper.runAfterDelay(5, () -> {
                var hull = deck.ship().boundingBox();
                AABB box = new AABB(hull.minX(), hull.minY(), hull.minZ(), hull.maxX(), hull.maxY(), hull.maxZ());
                double midX = (box.minX + box.maxX) / 2;
                double midY = (box.minY + box.maxY) / 2;
                double midZ = (box.minZ + box.maxZ) / 2;
                ServerPlayer crew = TestPlayers.survivalInDeepSpace(helper, midX, box.maxY, midZ);
                crew.setDeltaMovement(Vec3.ZERO);
                ItemEntity item = loose(space, new ItemEntity(space, 0, 0, 0, new ItemStack(Items.DIAMOND)), new Vec3(box.maxX + 0.125, midY, midZ));
                item.setNeverPickUp();
                ItemEntity away = loose(space, new ItemEntity(space, 0, 0, 0, new ItemStack(Items.DIAMOND)), new Vec3(box.maxX + 2.5, midY, midZ));
                away.setNeverPickUp();
                Vec3 crewBefore = crew.position();
                Vec3 itemBefore = item.position();
                Vec3 awayBefore = away.position();
                int carried = Jumps.carryLoose(space, deck.ship(), Jumps.riders(box), new Vec3(0, 0, 50), () -> {});
                String seen = String.format(Locale.ROOT,
                        "hull box %s, player box %s, item box %s, carried %d, player moved %.2f, item moved %.2f, item 2 blocks off moved %.2f",
                        box, crew.getBoundingBox(), item.getBoundingBox(), carried, crew.position().subtract(crewBefore).z,
                        item.position().subtract(itemBefore).z, away.position().subtract(awayBefore).z);
                VoidReclaimer.LOGGER.info("JUMPEDGE: {}", seen);
                try {
                    helper.assertTrue(carried == 2 && Math.abs(crew.position().subtract(crewBefore).z - 50) < 0.5
                            && Math.abs(item.position().subtract(itemBefore).z - 50) < 0.5, "what touches the hull's outer face was left behind: " + seen);
                    helper.assertTrue(away.position().equals(awayBefore), "an item two blocks off the hull went with the jump: " + seen);
                    helper.succeed();
                } finally {
                    item.discard();
                    away.discard();
                    deck.remove(space);
                    TestPlayers.remove(crew);
                }
            });
        });
    }

    /**
     * The debug jump ({@code debug shipjump}) brings the pilot seated at the Helm along, as the drive's jump does, into a far end no
     * ticket held: a client session of 2026-11-20 saw the pilot left where the vessel had been, unseated.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = BATCH)
    public static void aDebugJumpBringsThePilotSeatedAtTheHelm(GameTestHelper helper) {
        ServerLevel space = space(helper);
        BlockPos far = DEBUG.offset(0, 0, 600);
        TestAreas.inEntityTickingArea(helper, space, DEBUG, 3, () -> TestAreas.inEntityTickingArea(helper, space, far, 3, () -> {
            clear(space, far, 13);
            letGo(space, far);
            waitUntil(helper, 300, () -> space.getChunkSource().getChunkNow(far.getX() >> 4, far.getZ() >> 4) == null, () -> {
                HeldDecks.Deck deck = HeldDecks.build(space, DEBUG, 2, new Quaterniond(), JumpGoGameTests::helmAndDrive);
                helper.runAfterDelay(5, () -> {
                    ServerPlayer pilot = seatedAt(helper, space, deck);
                    Vec3 pilotBefore = pilot.position();
                    com.voidreclaimer.debug.ShipJump.jumpBy(deck.ship(), new Vec3(0, 0, 600));
                    helper.runAfterDelay(20, () -> {
                        String seen = String.format(Locale.ROOT, "pilot moved %.2f %.2f %.2f riding %s", pilot.position().subtract(pilotBefore).x,
                                pilot.position().subtract(pilotBefore).y, pilot.position().subtract(pilotBefore).z, pilot.getVehicle());
                        VoidReclaimer.LOGGER.info("SHIPJUMP PILOT: {}", seen);
                        try {
                            helper.assertTrue(pilot.getVehicle() instanceof HelmSeat && Math.abs(pilot.position().subtract(pilotBefore).z - 600) < 2.0,
                                    "the pilot was left behind: " + seen);
                            helper.succeed();
                        } finally {
                            pilot.stopRiding();
                            deck.remove(space);
                            TestPlayers.remove(pilot);
                        }
                    });
                });
            });
        }));
    }

    /**
     * A jump of 10 blocks is no G-force for those aboard, by the drive or by {@code debug shipjump}: the pig floating loose in the hull
     * lives unhurt and neither its meter nor the seated pilot's reads the move. Under 16 blocks a tick a move read as flight before, 10
     * blocks as 125 g: the pig died of the drive's jump and the pilot's meter read both (row {@code n1127e-short-jump-g-force}).
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = BATCH)
    public static void aShortJumpIsNoGForceForThoseAboard(GameTestHelper helper) {
        Config.JUMP_SPOOL_TICKS.set(SPOOL);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, SHORT, 3, () -> {
            clear(space, SHORT.offset(0, 0, 20), 13);
            HeldDecks.Deck deck = HeldDecks.build(space, SHORT, 2, new Quaterniond(), JumpGoGameTests::helmAndDrive);
            helper.runAfterDelay(5, () -> {
                UUID id = deck.ship().getUniqueId();
                charge(space, driveOn(space, deck), Config.JUMP_BUFFER.get());
                ServerPlayer pilot = seatedAt(helper, space, deck);
                Vec3 start = middle(deck);
                pilot.setData(ModAttachments.JUMP_PLACES,
                        new JumpPlaces(java.util.List.of(), java.util.List.of(com.voidreclaimer.marks.Waypoint.mark("Near", space.dimension(), start.add(0, 0, 10))), java.util.List.of()));
                Pig pig = loose(space, EntityType.PIG.create(space), deck.world(deck.local(0.5, 0.05, 1.0)));
                pig.setNoAi(true);
                helper.runAfterDelay(20, () -> {
                    float health = pig.getHealth();
                    GForceTrack pigs = GForceMeter.track(pig);
                    GForceTrack pilots = GForceMeter.track(pilot);
                    JumpRefusal refused = Jumps.startFor(pilot, "near");
                    helper.assertTrue(refused == null && pigs.measured() && pilots.measured(), "the jump did not spool, or a meter is not read here: " + refused);
                    waitUntil(helper, 200, () -> Jumps.spooling(id) == null, () -> helper.runAfterDelay(20, () -> {
                        String drive = String.format(Locale.ROOT, "by the drive: deck moved %.2f, pig alive %s health %.1f of %.1f read %.1f g, pilot read %.1f g",
                                middle(deck).z - start.z, pig.isAlive(), pig.getHealth(), health, pigs.peak(), pilots.peak());
                        double pilotByDrive = pilots.peak();
                        boolean pigWell = pig.isAlive() && pig.getHealth() == health && pigs.peak() < 1.0;
                        boolean moved = Math.abs(middle(deck).z - start.z - 10) < 2.0;
                        com.voidreclaimer.debug.ShipJump.jumpBy(deck.ship(), new Vec3(0, 0, 10));
                        helper.runAfterDelay(20, () -> {
                            String seen = drive + String.format(Locale.ROOT, "; by the debug jump: deck moved %.2f, pilot read %.1f g", middle(deck).z - start.z,
                                    pilots.peak());
                            VoidReclaimer.LOGGER.info("SHORT JUMP: {}", seen);
                            try {
                                helper.assertTrue(moved && Math.abs(middle(deck).z - start.z - 20) < 2.0, "the deck did not jump twice: " + seen);
                                helper.assertTrue(pigWell, "the drive's short jump hurt the loose pig, or its meter read it: " + seen);
                                helper.assertTrue(pilotByDrive < 1.0, "the seated pilot's meter read the drive's short jump: " + seen);
                                helper.assertTrue(pilots.peak() < 1.0, "the seated pilot's meter read the debug jump: " + seen);
                                helper.succeed();
                            } finally {
                                pilot.stopRiding();
                                pig.discard();
                                deck.remove(space);
                                TestPlayers.remove(pilot);
                            }
                        });
                    }));
                });
            });
        });
    }

    /**
     * Each rule refuses on its own: at no Helm, a place not known, out of range, not charged, held from elsewhere, an addon's no,
     * spooling already; a spool can be cancelled, and a new one waits a spool's length after that (row {@code n1120v-jump-spool-loader});
     * one whose charge is drained is stopped at its next look, before it is due, goes nowhere and starts no wait. A black hole's middle is
     * seen as a target in its pull.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void aJumpIsRefusedUnlessItsRulesHoldBeforeAndWhileItSpools(GameTestHelper helper) {
        Config.JUMP_SPOOL_TICKS.set(SPOOL);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, RULES, 3, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, RULES, 2, new Quaterniond(), JumpGoGameTests::helmAndDrive);
            helper.runAfterDelay(5, () -> {
                UUID id = deck.ship().getUniqueId();
                JumpDriveBlockEntity drive = driveOn(space, deck);
                Vec3 start = middle(deck);
                ServerPlayer pilot = TestPlayers.survivalInDeepSpace(helper, start.x + 30, start.y, start.z);
                JumpPlaces places = new JumpPlaces(java.util.List.of(), java.util.List.of(com.voidreclaimer.marks.Waypoint.mark("Near", space.dimension(), start.add(0, 0, 600)), com.voidreclaimer.marks.Waypoint.mark("Beyond", space.dimension(), start.add(0, 0, 100_000_000))), java.util.List.of());
                pilot.setData(ModAttachments.JUMP_PLACES, places);
                try {
                    helper.assertTrue(Jumps.startFor(pilot, "Near") == JumpRefusal.NOT_SEATED, "a pilot at no Helm was not refused");
                    pilot.teleportTo(start.x, start.y + 2, start.z);
                    seat(helper, space, deck, pilot);
                    helper.assertTrue(Jumps.startFor(pilot, "Nowhere") == JumpRefusal.UNKNOWN_PLACE, "a place not known was not refused");
                    helper.assertTrue(Jumps.startFor(pilot, "Beyond") == JumpRefusal.TOO_FAR, "a place out of range was not refused");
                    helper.assertTrue(Jumps.startFor(pilot, "Near") == JumpRefusal.NOT_CHARGED, "an empty drive was not refused");
                    charge(space, drive, Config.JUMP_BUFFER.get());
                    com.voidreclaimer.asteroid.TowedRocks.keep(id, RULES);
                    try {
                        helper.assertTrue(Jumps.startFor(pilot, "Near") == JumpRefusal.HOLDING, "a vessel held from elsewhere, by a Docking Clamp, was not refused");
                    } finally {
                        com.voidreclaimer.asteroid.TowedRocks.unkeep(id, RULES);
                    }
                    pilot.addTag(TestEventListeners.REFUSE_JUMP);
                    helper.assertTrue(Jumps.startFor(pilot, "Near") == JumpRefusal.CANCELLED, "the addon's no was not heard");
                    pilot.removeTag(TestEventListeners.REFUSE_JUMP);
                    helper.assertTrue(Jumps.startFor(pilot, "Near") == null && Jumps.startFor(pilot, "Near") == JumpRefusal.SPOOLING,
                            "a second start while spooling was not refused");
                    helper.assertTrue(Jumps.cancel(space.getServer(), id) && Jumps.spooling(id) == null && !Jumps.cancel(space.getServer(), id),
                            "the spool was not cancelled once");
                    helper.assertTrue(Jumps.startFor(pilot, "Near") == JumpRefusal.RESTING, "a start straight after a cancel was not refused");

                    BlackHoles.Hole hole = BlackHoles.nearest(space, new Vec3(Config.SPAWN_X.get(), Config.SPAWN_Y.get(), Config.SPAWN_Z.get()), 3);
                    helper.assertTrue(hole != null, "no black hole near the spawn");
                    JumpRules.Facts toHole = Jumps.facts(space, deck.ship(), space.dimension(), hole.centre(), false);
                    helper.assertTrue(toHole.targetInPull() && !toHole.inPull(), "a black hole's middle is not a target in its pull: " + toHole);
                } catch (RuntimeException e) {
                    tidy(space, deck, pilot);
                    throw e;
                }
                // The wait after the cancel lasts a spool's length (row n1120v-jump-spool-loader), and no longer.
                helper.runAfterDelay(SPOOL - 3, () -> {
                    try {
                        helper.assertTrue(Jumps.startFor(pilot, "Near") == JumpRefusal.RESTING, "the wait after a cancel ended before a spool's length");
                    } catch (RuntimeException e) {
                        tidy(space, deck, pilot);
                        throw e;
                    }
                    helper.runAfterDelay(5, () -> {
                        try {
                            helper.assertTrue(Jumps.startFor(pilot, "Near") == null, "the charged deck did not spool a spool's length after the cancel");
                        } catch (RuntimeException e) {
                            tidy(space, deck, pilot);
                            throw e;
                        }
                        drive.spend(Long.MAX_VALUE);
                        helper.runAfterDelay(SPOOL / 2 + 2, () -> {
                            try {
                                helper.assertTrue(Jumps.spooling(id) == null, "a drained spool was not stopped at its next look, before it was due");
                                helper.assertTrue(Jumps.startFor(pilot, "Near") == JumpRefusal.NOT_CHARGED,
                                        "a spool stopped by a rule, not cancelled, started a wait");
                            } catch (RuntimeException e) {
                                tidy(space, deck, pilot);
                                throw e;
                            }
                            helper.runAfterDelay(SPOOL, () -> {
                                try {
                                    helper.assertTrue(middle(deck).distanceTo(start) < 5.0, "a drained spool jumped: the deck is at " + middle(deck));
                                    helper.succeed();
                                } finally {
                                    tidy(space, deck, pilot);
                                }
                            });
                        });
                    });
                });
            });
        });
    }

    /**
     * A target with a block on it lands the vessel beside it: at a spot within the reach where its hull, with the margin round it, meets
     * no block and no other vessel (one waits at the first spot tried after the target); nothing loose came along, and the addon event
     * hears that.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    public static void aBlockedTargetLandsTheVesselBesideTheBlock(GameTestHelper helper) {
        Config.JUMP_SPOOL_TICKS.set(SPOOL);
        ServerLevel space = space(helper);
        BlockPos far = BLOCKED.offset(0, 0, 600);
        TestAreas.inEntityTickingArea(helper, space, BLOCKED, 3, () -> TestAreas.inEntityTickingArea(helper, space, far, 3, () -> {
            clear(space, far, 13);
            HeldDecks.Deck deck = HeldDecks.build(space, BLOCKED, 2, new Quaterniond(), JumpGoGameTests::helmAndDrive);
            helper.runAfterDelay(5, () -> {
                UUID id = deck.ship().getUniqueId();
                TestEventListeners.JUMPS.remove(id);
                charge(space, driveOn(space, deck), Config.JUMP_BUFFER.get());
                Vec3 target = middle(deck).add(0, 0, 600);
                BlockPos rock = BlockPos.containing(target);
                space.setBlock(rock, Blocks.STONE.defaultBlockState(), 3);
                AABB own = hull(deck);
                double step = Math.max(8.0, Math.max(own.getXsize(), Math.max(own.getYsize(), own.getZsize())) + 2.0 * Config.JUMP_CLEAR_MARGIN.get());
                HeldDecks.Deck other = HeldDecks.build(space, BlockPos.containing(JumpClear.candidates(target, step, step).get(1)), 2,
                        new Quaterniond(), (level, top) -> {});
                JumpRefusal refused = Jumps.start(space, deck.ship(), space.dimension(), target, "Rock", null);
                helper.assertTrue(refused == null, "the jump did not spool: " + refused);
                waitUntil(helper, 200, () -> Jumps.spooling(id) == null, () -> {
                    Vec3 now = middle(deck);
                    AABB hull = hull(deck);
                    AABB otherHull = hull(other);
                    List<String> heard = TestEventListeners.JUMPS.getOrDefault(id, List.of());
                    String seen = String.format(Locale.ROOT, "deck %.2f from the target, hull %s, the other vessel %s, heard %s", now.distanceTo(target),
                            hull, otherHull, heard);
                    VoidReclaimer.LOGGER.info("JUMPGO blocked: {}", seen);
                    try {
                        helper.assertTrue(space.getBlockState(rock).is(Blocks.STONE), "the jump broke the block it met");
                        helper.assertTrue(heard.size() == 1 && heard.get(0).endsWith("riders 0"), "the deck did not jump, or the event did not hear it: " + seen);
                        helper.assertTrue(now.distanceTo(target) >= 8.0 && now.distanceTo(target) <= Config.JUMP_CLEAR_REACH.get() + 1.0,
                                "the deck did not land beside the block, within the reach: " + seen);
                        helper.assertTrue(!hull.inflate(Config.JUMP_CLEAR_MARGIN.get() - 1.0).contains(Vec3.atCenterOf(rock)),
                                "the deck landed on the block or within the margin of it: " + seen);
                        helper.assertTrue(!hull.inflate(Config.JUMP_CLEAR_MARGIN.get() - 1.0).intersects(otherHull),
                                "the deck landed on the other vessel beside the block, or within the margin of it: " + seen);
                        helper.succeed();
                    } finally {
                        space.removeBlock(rock, false);
                        other.remove(space);
                        deck.remove(space);
                    }
                });
            });
        }));
    }

    /**
     * A computer at a drive jumps to its owner's places (jump drive PR 4b): it lists them with their distance, cost and why not, asks
     * whether it can jump, starts, is refused a second start, cancels, is refused while the drives settle, starts again and jumps; it hears the spool, the stop and the jump.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = BATCH)
    public static void aComputerJumpsToItsOwnersPlaceAndHearsHowItWent(GameTestHelper helper) {
        Config.JUMP_SPOOL_TICKS.set(SPOOL);
        ServerLevel space = space(helper);
        BlockPos far = COMPUTER.offset(0, 0, 700);
        TestAreas.inEntityTickingArea(helper, space, COMPUTER, 3, () -> TestAreas.inEntityTickingArea(helper, space, far, 3, () -> {
            clear(space, far, 13);
            HeldDecks.Deck deck = HeldDecks.build(space, COMPUTER, 2, new Quaterniond(), JumpGoGameTests::helmAndDrive);
            helper.runAfterDelay(5, () -> {
                UUID id = deck.ship().getUniqueId();
                JumpDriveBlockEntity drive = driveOn(space, deck);
                charge(space, drive, Config.JUMP_BUFFER.get());
                Vec3 start = middle(deck);
                ServerPlayer owner = TestPlayers.survivalInDeepSpace(helper, start.x + 30, start.y, start.z);
                owner.setData(ModAttachments.JUMP_PLACES, new JumpPlaces(java.util.List.of(), java.util.List.of(com.voidreclaimer.marks.Waypoint.mark("Far", space.dimension(), start.add(0, 0, 700)), com.voidreclaimer.marks.Waypoint.mark("Beyond", space.dimension(), start.add(0, 0, 100_000_000))), java.util.List.of()));
                var lua = new com.voidreclaimer.compat.cc.JumpDrivePeripheral();
                var computer = new CCPeripheralGameTests.TestComputer("top");
                try {
                    helper.assertTrue(lua.getPlaces(drive).isEmpty() && "unknown_place".equals(asked(lua, drive, "Far", false)[1]),
                            "a drive with no owner knows places");
                    BlockPos drivePos = drive.getBlockPos();
                    space.getBlockState(drivePos).useWithoutItem(space, owner, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(drivePos),
                            net.minecraft.core.Direction.UP, drivePos, false));
                    helper.assertTrue(drive.owner().equals(java.util.Optional.of(owner.getUUID())), "a right-click did not claim a drive no one owned");
                    List<java.util.Map<String, Object>> places = lua.getPlaces(drive);
                    helper.assertTrue(places.size() == 2 && "Far".equals(places.get(0).get("name")) && "mark".equals(places.get(0).get("kind"))
                            && !places.get(0).containsKey("reason") && Math.abs((double) places.get(0).get("distance") - 700) < 0.01
                            && (long) places.get(0).get("cost") > 0 && "too_far".equals(places.get(1).get("reason")), "the places read " + places);
                    helper.assertTrue(Boolean.TRUE.equals(asked(lua, drive, "far", false)[0]), "a charged drive cannot jump to its owner's mark");
                    helper.assertTrue("too_far".equals(asked(lua, drive, "Beyond", false)[1]), "a place out of range was not refused");
                    helper.assertTrue(lua.listen(drive, computer), "the computer could not listen to the drive");
                    helper.assertTrue(Boolean.TRUE.equals(asked(lua, drive, "Far", true)[0]) && "spooling".equals(asked(lua, drive, "Far", true)[1]),
                            "the jump did not start, or started twice");
                    helper.assertTrue(lua.getSpool(drive) != null && "Far".equals(lua.getSpool(drive).get("place")), "the spool reads " + lua.getSpool(drive));
                    helper.assertTrue(lua.cancel(drive) && !lua.cancel(drive) && lua.getSpool(drive) == null, "the spool was not cancelled once");
                    Object[] resting = asked(lua, drive, "Far", true);
                    helper.assertTrue(Boolean.FALSE.equals(resting[0]) && "resting".equals(resting[1]),
                            "a jump straight after a cancel read " + java.util.Arrays.toString(resting));
                } catch (RuntimeException e) {
                    tidy(space, deck, owner);
                    throw e;
                }
                helper.runAfterDelay(SPOOL + 2, () -> {
                    try {
                        helper.assertTrue(Boolean.TRUE.equals(asked(lua, drive, "Far", true)[0]), "the jump did not start again after the wait");
                    } catch (RuntimeException e) {
                        tidy(space, deck, owner);
                        throw e;
                    }
                    waitUntil(helper, 200, () -> Jumps.spooling(id) == null, () -> {
                        try {
                            List<String> heard = computer.events.stream().map(event -> java.util.Arrays.toString(event)).toList();
                            helper.assertTrue(heard.size() == 4 && heard.get(0).startsWith("[vr_jump_spooling, top, Far, 1.0, ")
                                    && heard.get(1).equals("[vr_jump_stopped, top, Far, cancelled]") && heard.get(2).startsWith("[vr_jump_spooling, top, Far, ")
                                    && heard.get(3).startsWith("[vr_jumped, top, Far, ") && Math.abs(((Number) computer.events.get(3)[3]).doubleValue() - 700) < 0.5,
                                    "the computer heard " + heard);
                            helper.assertTrue(middle(deck).distanceTo(start.add(0, 0, 700)) < 2.0, "the deck is not at the mark: " + middle(deck));
                            helper.succeed();
                        } finally {
                            tidy(space, deck, owner);
                        }
                    });
                });
            });
        }));
    }

    /**
     * The pilot's list (jump drive PR 5): read aboard, each place with its distance, cost and why not, and the vessel's drives; a choice
     * from it spools and the list shows the spool; a cancel from it stops it, and the list shows the drives settling. Off the vessel and out of the drive's reach it reads no vessel.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void aPilotsListShowsEachPlaceWithItsDistanceCostAndWhyNot(GameTestHelper helper) {
        Config.JUMP_SPOOL_TICKS.set(SPOOL);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, LIST, 3, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, LIST, 2, new Quaterniond(), JumpGoGameTests::helmAndDrive);
            helper.runAfterDelay(5, () -> {
                UUID id = deck.ship().getUniqueId();
                JumpDriveBlockEntity drive = driveOn(space, deck);
                long buffer = Config.JUMP_BUFFER.get();
                charge(space, drive, buffer);
                ServerPlayer pilot = seatedAt(helper, space, deck);
                ServerPlayer away = TestPlayers.survivalInDeepSpace(helper, LIST.getX() + 40.5, LIST.getY(), LIST.getZ() + 0.5);
                Vec3 start = middle(deck);
                JumpPlaces places = new JumpPlaces(java.util.List.of(), java.util.List.of(com.voidreclaimer.marks.Waypoint.mark("Near", space.dimension(), start.add(0, 0, 600)), com.voidreclaimer.marks.Waypoint.mark("Beyond", space.dimension(), start.add(0, 0, 100_000_000))), java.util.List.of());
                pilot.setData(ModAttachments.JUMP_PLACES, places);
                away.setData(ModAttachments.JUMP_PLACES, places);
                try {
                    var list = com.voidreclaimer.ship.jump.JumpList.payloadFor(pilot, null);
                    helper.assertTrue(list.aboard() && list.pool().drives() == 1 && list.pool().stored() == buffer && list.spool().isEmpty(), "the list's vessel reads " + list);
                    helper.assertTrue(list.rows().size() == 2 && list.rows().get(0).name().equals("Near") && list.rows().get(0).ready()
                            && Math.abs(list.rows().get(0).distance() - 600) < 0.01 && list.rows().get(0).cost() > 0
                            && list.rows().get(1).reason().equals("too_far"), "the rows read " + list.rows());
                    var far = com.voidreclaimer.ship.jump.JumpList.payloadFor(away, drive.getBlockPos());
                    helper.assertTrue(!far.aboard() && far.rows().get(0).reason().equals("no_vessel"), "a player out of reach read the vessel: " + far);
                    Vec3 atDrive = com.voidreclaimer.ship.Ships.worldCentre(space, drive.getBlockPos());
                    away.teleportTo(atDrive.x, atDrive.y + 2, atDrive.z);
                    var beside = com.voidreclaimer.ship.jump.JumpList.payloadFor(away, drive.getBlockPos());
                    helper.assertTrue(beside.aboard() && beside.rows().get(0).reason().equals("not_seated") && beside.rows().get(1).reason().equals("too_far"),
                            "a player beside the drive, not at its Helm, read " + beside.rows());
                    com.voidreclaimer.ship.jump.JumpList.choose(pilot, "near", false);
                    var spooling = com.voidreclaimer.ship.jump.JumpList.payloadFor(pilot, null);
                    helper.assertTrue(Jumps.spooling(id) != null && spooling.spool().equals("Near") && spooling.spoolTicks() > 0
                            && spooling.rows().get(0).reason().equals("spooling"), "the choice did not spool: " + spooling);
                    com.voidreclaimer.ship.jump.JumpList.choose(pilot, "", true);
                    helper.assertTrue(Jumps.spooling(id) == null, "the cancel did not stop the spool");
                    var settling = com.voidreclaimer.ship.jump.JumpList.payloadFor(pilot, null);
                    helper.assertTrue(settling.rows().get(0).reason().equals("resting"), "the list after a cancel reads " + settling.rows());
                    TestPlayers.Recorder sent = TestPlayers.record(pilot,
                            com.voidreclaimer.network.JumpListPayload.TYPE);
                    try {
                        com.voidreclaimer.ship.jump.JumpList.mark(pilot, "  Here ", false, null);
                        helper.assertTrue(com.voidreclaimer.marks.PlayerWaypoints.of(pilot).named("Here").isPresent() && sent.count(com.voidreclaimer.network.JumpListPayload.class) == 1
                                && sent.all(com.voidreclaimer.network.JumpListPayload.class).get(0).rows().stream()
                                        .anyMatch(row -> row.name().equals("Here") && row.distance() < 0.01 && row.kind().equals("mark")),
                                "a mark made from the list is not there at the vessel's middle, or the list was not sent again: " + sent);
                        com.voidreclaimer.ship.jump.JumpList.mark(pilot, "here", true, null);
                        helper.assertTrue(com.voidreclaimer.marks.PlayerWaypoints.of(pilot).named("Here").isEmpty() && sent.count(com.voidreclaimer.network.JumpListPayload.class) == 2
                                && sent.all(com.voidreclaimer.network.JumpListPayload.class).get(1).rows().stream().noneMatch(row -> row.name().equals("Here")),
                                "the mark forgotten from the list is still there: " + com.voidreclaimer.marks.PlayerWaypoints.of(pilot).list());
                    } finally {
                        TestPlayers.stopRecording(pilot);
                    }
                    helper.succeed();
                } finally {
                    tidy(space, deck, pilot);
                    TestPlayers.remove(away);
                }
            });
        });
    }

    public static ServerLevel space(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
    }

    /** A Helm at one corner of the deck's top and a Jump Drive at the other, for {@link HeldDecks#build}'s {@code extra}. */
    public static void helmAndDrive(ServerLevel level, BlockPos top) {
        level.setBlock(top.offset(2, 0, 2), ModBlocks.HELM.get().defaultBlockState(), 3);
        level.setBlock(top.offset(-2, 0, -2), ModBlocks.JUMP_DRIVE.get().defaultBlockState(), 3);
    }

    public static JumpDriveBlockEntity driveOn(ServerLevel level, HeldDecks.Deck deck) {
        for (BlockPos pos : Ships.blocksOf(level, deck.ship())) {
            if (level.getBlockEntity(pos) instanceof JumpDriveBlockEntity drive) {
                return drive;
            }
        }
        throw new AssertionError("no Jump Drive aboard the deck");
    }

    private static HelmBlockEntity helmOn(ServerLevel level, HeldDecks.Deck deck) {
        for (BlockPos pos : Ships.blocksOf(level, deck.ship())) {
            if (level.getBlockEntity(pos) instanceof HelmBlockEntity helm) {
                return helm;
            }
        }
        throw new AssertionError("no Helm aboard the deck");
    }

    /** Fills {@code drive} to {@code fe} as a save would hold it, past its charge rate. */
    public static void charge(ServerLevel level, JumpDriveBlockEntity drive, long fe) {
        CompoundTag tag = new CompoundTag();
        tag.putLong("charge", fe);
        drive.loadCustomOnly(tag, level.registryAccess());
        drive.setChanged();
    }

    /** What a computer that gives no options is answered: by {@code jump(name)} with {@code go}, else by {@code canJump(name)}. */
    private static Object[] asked(com.voidreclaimer.compat.cc.JumpDrivePeripheral lua, JumpDriveBlockEntity drive, String name, boolean go) {
        try {
            return (go ? lua.jump(drive, name, java.util.Optional.empty()) : lua.canJump(drive, name, java.util.Optional.empty())).getResult();
        } catch (dan200.computercraft.api.lua.LuaException e) {
            throw new IllegalStateException(e);
        }
    }

    /** A test player seated at the deck's Helm. */
    public static ServerPlayer seatedAt(GameTestHelper helper, ServerLevel level, HeldDecks.Deck deck) {
        HelmBlockEntity helm = helmOn(level, deck);
        Vec3 seat = deck.ship().logicalPose().transformPosition(Vec3.atBottomCenterOf(helm.getBlockPos()));
        ServerPlayer pilot = TestPlayers.survivalInDeepSpace(helper, seat.x, seat.y + 1.0, seat.z);
        seat(helper, level, deck, pilot);
        return pilot;
    }

    private static void seat(GameTestHelper helper, ServerLevel level, HeldDecks.Deck deck, ServerPlayer pilot) {
        HelmBlockEntity helm = helmOn(level, deck);
        Vec3 seat = deck.ship().logicalPose().transformPosition(Vec3.atBottomCenterOf(helm.getBlockPos()));
        pilot.teleportTo(seat.x, seat.y + 1.0, seat.z);
        helper.assertTrue(helm.seat(pilot) && pilot.getVehicle() instanceof HelmSeat, "the pilot is not seated at the deck's Helm: " + pilot.getVehicle());
    }

    /** Adds {@code entity} at {@code at}, still and floating: a loose thing inside the hull. */
    public static <T extends net.minecraft.world.entity.Entity> T loose(ServerLevel level, T entity, Vec3 at) {
        entity.moveTo(at.x, at.y, at.z, 0f, 0f);
        entity.setNoGravity(true);
        entity.setDeltaMovement(Vec3.ZERO);
        level.addFreshEntity(entity);
        return entity;
    }

    /** Lets go of the chunks {@link TestAreas#inEntityTickingArea} forced round {@code at}, so they unload. */
    static void letGo(ServerLevel level, BlockPos at) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                level.setChunkForced((at.getX() >> 4) + dx, (at.getZ() >> 4) + dz, false);
            }
        }
    }

    public static void clear(ServerLevel level, BlockPos middle, int reach) {
        for (BlockPos at : BlockPos.betweenClosed(middle.offset(-reach, -reach, -reach), middle.offset(reach, reach, reach))) {
            if (!level.getBlockState(at).isAir()) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }

    public static Vec3 middle(HeldDecks.Deck deck) {
        Vector3dc at = deck.ship().logicalPose().position();
        return new Vec3(at.x(), at.y(), at.z());
    }

    public static AABB hull(HeldDecks.Deck deck) {
        var box = deck.ship().boundingBox();
        return new AABB(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ());
    }

    private static Vec3 speed(HeldDecks.Deck deck) {
        Vector3d speed = RigidBodyHandle.of(deck.ship()).getLinearVelocity(new Vector3d());
        return new Vec3(speed.x, speed.y, speed.z);
    }

    public static void tidy(ServerLevel level, HeldDecks.Deck deck, ServerPlayer pilot) {
        Jumps.cancel(level.getServer(), deck.ship().getUniqueId());
        pilot.stopRiding();
        deck.remove(level);
        TestPlayers.remove(pilot);
    }

    /** Runs {@code then} once {@code done} holds, looking each tick for at most {@code ticks}; fails the test past that. */
    static void waitUntil(GameTestHelper helper, int ticks, BooleanSupplier done, Runnable then) {
        if (done.getAsBoolean()) {
            then.run();
        } else if (ticks <= 0) {
            helper.fail("waited too long");
        } else {
            helper.runAfterDelay(1, () -> waitUntil(helper, ticks - 1, done, then));
        }
    }
}
