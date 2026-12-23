package com.voidreclaimer.gametest.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.ShipMotion;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestBodies;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.held.HeldWorldGameTests;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.Climbs;
import com.voidreclaimer.link.Docks;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.network.HeldStatePayload;
import com.voidreclaimer.network.ToggleFlightSettingPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.space.GravityMode;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import com.voidreclaimer.station.GravityGeneratorBlockEntity;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * Known issue {@code shell-takeover-on-deck-2}: a body on a moving deck that a field on the world's blocks holds is held in the world's own
 * frame and rides the deck ({@code Holds.rideDeck}). Taken over, or left there by its player, it rides on where it stood, held in the
 * world's frame at once: before, it was put down at rest in the world while the deck went on, and slid along it. The player's rule and
 * moves are run here as its client would run them.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WorldHeldTakeoverGameTests {
    private WorldHeldTakeoverGameTests() {}

    /** The deck's drift, blocks a second: a quarter of a block a tick along, and rising. */
    private static final Vec3 DRIFT = new Vec3(5.0, 1.0, 0.0);
    /** Ticks a body rides before it is taken over or left: long enough to have landed and stand at rest over the deck. */
    private static final int RIDES = 12;
    /** Ticks each body is watched after: over a second. */
    private static final int WATCHED = 25;
    /** How far a body may stray on the deck: under it is a tick of the deck's travel, which a shell's place in the world can be behind. */
    private static final double MOST_OFF = 0.3;

    /** A deck in the field of a generator on a world block under its way. */
    private static final class Rig {
        final ServerLevel space;
        final BlockPos source;
        final HeldDecks.Deck deck;
        final GravityGeneratorBlockEntity generator;
        ServerPlayer player;

        Rig(ServerLevel space, BlockPos pos, int half, int radius) {
            this.space = space;
            deck = HeldDecks.build(space, pos, half, new Quaterniond(), (level, top) -> {});
            source = pos.offset(4, -half - 6, 0);
            generator = HeldWorldGameTests.generator(space, source, Direction.UP, GravityMode.PLANE, radius);
        }

        /** Where {@code at}, a place in the world, is on the deck now, from the middle of its top. */
        Vec3 spot(Vec3 at) {
            return deck.ship().logicalPose().transformPositionInverse(at).subtract(deck.top());
        }

        /** Whether {@code body} is held in the world's frame and rides this deck. */
        boolean rides(LivingEntity body) {
            Hold hold = Holds.of(body);
            return hold != null && Holds.isWorld(hold.ship) && Holds.vesselOf(body) == deck.ship();
        }

        /** Keeps the field on and runs the player's rule and move, which a test player's own tick posts neither of. */
        void step() {
            generator.energy().receiveEnergy(generator.energyCapacity(), false);
            Holds.decide(player);
            player.doTick();
            Holds.travel(player);
        }

        /** Sets the player, its thrusters off, on the deck at {@code local}, going with it. */
        void standPlayer(Vec3 local) {
            Vec3 at = deck.world(deck.top().add(local));
            player.teleportTo(at.x, at.y, at.z);
            player.setDeltaMovement(ShipMotion.speedAt(space, deck.ship(), at));
        }

        /** Keeps the player over the deck at {@code local}, as one keeping pace with the ship is, and runs its tick. */
        void keepsPace(Vec3 local) {
            generator.energy().receiveEnergy(generator.energyCapacity(), false);
            Vec3 at = deck.world(deck.top().add(local));
            player.setPos(at.x, at.y, at.z);
            player.setDeltaMovement(ShipMotion.speedAt(space, deck.ship(), at));
            Holds.decide(player);
            player.doTick();
            player.setPos(at.x, at.y, at.z);
        }

        /** A shell of the player's on the deck at {@code local}, going with it. */
        BodyHost shell(BodyData body, Vec3 local) {
            Vec3 at = deck.world(deck.top().add(local));
            BodyHost shell = BodyHost.spawn(space, at, HostRole.SHELL, body, player.getUUID());
            shell.setDeltaMovement(ShipMotion.speedAt(space, deck.ship(), at));
            shell.setOldPosAndRot();
            return shell;
        }

        /** The speed the first whole word of a hold gives the player's own client as {@code done} runs, or null: none was sent. */
        Vec3 told(Runnable done) {
            TestPlayers.Recorder sent = TestPlayers.record(player, HeldStatePayload.TYPE);
            done.run();
            Vec3 speed = sent.all(HeldStatePayload.class).stream().filter(word -> word.entity() == player.getId() && word.held() && !word.markOnly())
                    .map(HeldStatePayload::velocity).findFirst().orElse(null);
            TestPlayers.stopRecording(player);
            return speed;
        }

        /** The speed the last whole word of a hold on the body left gives those who watch it as {@code climb} runs, or null: none was sent. */
        Vec3 watchersTold(BodyHost taken, Runnable climb) {
            TestPlayers.Recorder sent = TestPlayers.record(player, HeldStatePayload.TYPE);
            climb.run();
            Vec3 speed = sent.all(HeldStatePayload.class).stream()
                    .filter(word -> word.entity() != player.getId() && word.entity() != taken.getId() && word.held() && !word.markOnly())
                    .map(HeldStatePayload::velocity).reduce((first, last) -> last).orElse(null);
            TestPlayers.stopRecording(player);
            return speed;
        }

        void tidy() {
            Holds.release(player);
            Vec3 middle = deck.world(deck.top());
            for (BodyHost host : space.getEntitiesOfClass(BodyHost.class, new net.minecraft.world.phys.AABB(middle, middle).inflate(48.0))) {
                host.discard();
            }
            deck.remove(space);
            space.setBlock(source, Blocks.AIR.defaultBlockState(), 3);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
        }
    }

    /** One body watched: the ticks it did not ride the deck, and how far it strayed from its spot at most. */
    private static final class Watch {
        Vec3 stood;
        int off;
        double worst;
        /** A body left in the air falls onto the deck: only its way along the deck counts. */
        boolean falls;

        void look(Rig rig, LivingEntity body) {
            if (body == null || body.isRemoved() || stood == null || !rig.rides(body)) {
                off++;
                return;
            }
            Vec3 strayed = rig.spot(body.position()).subtract(stood);
            worst = Math.max(worst, falls ? strayed.horizontalDistance() : strayed.length());
        }

        boolean stayed() {
            return stood != null && off <= (falls ? 10 : 0) && worst < MOST_OFF;
        }

        @Override
        public String toString() {
            return String.format(Locale.ROOT, "stood at %s, off the deck in %d ticks, strayed %.3f at most", stood, off, worst);
        }
    }

    private static final BlockPos LINKED = new BlockPos(1_812_000, 230, 8);

    /** A Mech shell that rides a moving deck in the world's frame, linked into and then woken out of: it rides on where it stood both times. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aShellRidingADeckInTheWorldsFrameRidesOnThroughALinkAndAWake(GameTestHelper helper) {
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, LINKED, 2, () -> {
            Rig rig = new Rig(space, LINKED.offset(-8, 0, 0), 3, 32);
            rig.player = TestPlayers.survivalInDeepSpace(helper, LINKED.getX() + 0.5, LINKED.getY() + 45, LINKED.getZ() + 0.5);
            BodyHost[] shell = {null};
            UUID[] id = {null};
            Watch taken = new Watch();
            Watch left = new Watch();
            String[] facts = {""};
            Vec3[] told = {null};
            helper.startSequence()
                    .thenIdle(5)
                    .thenExecute(() -> HeldDecks.setMoving(rig.deck, 0.0, DRIFT))
                    .thenIdle(10)
                    .thenExecute(() -> {
                        shell[0] = rig.shell(Bodies.preset(BuiltinBodies.MECH), new Vec3(1.0, 0.0, 1.0));
                        id[0] = shell[0].getUUID();
                    })
                    .thenIdle(RIDES)
                    .thenExecute(() -> {
                        boolean rode = rig.rides(shell[0]);
                        taken.stood = rode ? rig.spot(shell[0].position()) : null;
                        Links.Result[] result = {null};
                        told[0] = rig.told(() -> result[0] = Links.link(rig.player, shell[0]));
                        facts[0] = "the shell rode " + rode + ", the link " + result[0] + ", riding at once " + rig.rides(rig.player) + ", its client told " + told[0];
                    })
                    .thenExecuteFor(WATCHED, () -> {
                        rig.step();
                        taken.look(rig, rig.player);
                    })
                    .thenExecute(() -> {
                        left.stood = rig.spot(rig.player.position());
                        facts[0] += ", the wake " + Links.wake(rig.player);
                    })
                    .thenExecuteFor(WATCHED, () -> {
                        rig.generator.energy().receiveEnergy(rig.generator.energyCapacity(), false);
                        left.look(rig, space.getEntity(id[0]) instanceof BodyHost back ? back : null);
                    })
                    .thenExecute(() -> {
                        facts[0] += "; the body taken over " + taken + "; the body left " + left;
                        VoidReclaimer.LOGGER.info("World-held takeover, link and wake: {}", facts[0]);
                        rig.tidy();
                        helper.assertTrue(atDeckSpeed(told[0]), "its client was not told the deck's speed: " + facts[0]);
                        helper.assertTrue(taken.stayed(), "the body taken over did not ride on where the shell stood: " + facts[0]);
                        helper.assertTrue(left.stayed(), "the body left did not ride on where the player stood: " + facts[0]);
                    })
                    .thenSucceed();
        });
    }

    private static final BlockPos CLIMBED = new BlockPos(1_813_000, 230, 8);
    private static final BlockPos FLOWN = new BlockPos(1_814_000, 230, 8);

    /** A climb between two bodies that both ride a moving deck in the world's frame: each rides on where the other one's body stood. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aClimbOnADeckInTheWorldsFrameLeavesBothRidingIt(GameTestHelper helper) {
        climb(helper, CLIMBED, false);
    }

    /** The same by a Drone that flies over the deck, held by nothing: the Drone left falls onto the deck under it and rides it. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aClimbByAFlyerOverADeckInTheWorldsFrameLeavesItsBodyRidingIt(GameTestHelper helper) {
        climb(helper, FLOWN, true);
    }

    private static void climb(GameTestHelper helper, BlockPos pos, boolean flies) {
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            Rig rig = new Rig(space, pos.offset(-8, 0, 0), 3, 32);
            rig.player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 45, pos.getZ() + 0.5);
            Bodies.store(rig.player, Bodies.preset(BuiltinBodies.DRONE));
            if (!flies) {
                thrustersOff(rig.player);
            }
            Vec3 local = new Vec3(-0.5, flies ? 0.8 : 0.0, -0.5);
            BodyHost[] shell = {null};
            BodyHost[] put = {null};
            Watch entered = new Watch();
            Watch left = new Watch();
            left.falls = flies;
            String[] facts = {""};
            Vec3[] watchers = {null};
            helper.startSequence()
                    .thenIdle(5)
                    .thenExecute(() -> HeldDecks.setMoving(rig.deck, 0.0, DRIFT))
                    .thenIdle(10)
                    .thenExecute(() -> {
                        shell[0] = rig.shell(Bodies.preset(BuiltinBodies.MECH), new Vec3(1.0, 0.0, 1.0));
                        rig.standPlayer(local);
                    })
                    .thenExecuteFor(RIDES, () -> {
                        if (flies) {
                            rig.keepsPace(local);
                        } else {
                            rig.step();
                        }
                    })
                    .thenExecute(() -> {
                        boolean rode = rig.rides(shell[0]) && rig.rides(rig.player) != flies;
                        facts[0] = "both ride " + rode + ", the gate " + Climbs.gate(rig.player, shell[0]);
                        entered.stood = rode ? rig.spot(shell[0].position()) : null;
                        left.stood = rode ? rig.spot(rig.player.position()) : null;
                        Links.Result[] result = {null};
                        watchers[0] = rig.watchersTold(shell[0], () -> result[0] = Climbs.climb(rig.player, shell[0]));
                        put[0] = space.getEntitiesOfClass(BodyHost.class, rig.player.getBoundingBox().inflate(12.0), host -> host != shell[0] && !host.isRemoved())
                                .stream().findFirst().orElse(null);
                        facts[0] += ", the climb " + result[0] + ", watchers told " + watchers[0] + ", riding at once " + rig.rides(rig.player) + " and " + (put[0] != null && rig.rides(put[0]));
                    })
                    .thenExecuteFor(WATCHED, () -> {
                        rig.step();
                        entered.look(rig, rig.player);
                        left.look(rig, put[0]);
                    })
                    .thenExecute(() -> {
                        facts[0] += "; the body climbed into " + entered + "; the body left " + left;
                        VoidReclaimer.LOGGER.info("World-held takeover, climb{}: {}", flies ? " by a flyer" : "", facts[0]);
                        rig.tidy();
                        // Along the deck: a standing body keeps the tick of pull that presses it on (DeckRide.goOn).
                        helper.assertTrue(flies || watchers[0] != null && watchers[0].horizontalDistance() < 0.02,
                                "those who watch the body left were not told it rides at rest, so they add the deck's speed twice: " + facts[0]);
                        helper.assertTrue(entered.stayed(), "the body climbed into did not ride on where it stood: " + facts[0]);
                        helper.assertTrue(left.stayed(), "the body climbed out of did not ride on where it was left: " + facts[0]);
                    })
                    .thenSucceed();
        });
    }

    private static final BlockPos DOCKED = new BlockPos(1_815_000, 230, 8);

    /** A Mech docks into a skiff parked on a moving deck in the world's frame, and undocks: the two, then the skiff, ride on where it stood. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aDockAndAnUndockOnADeckInTheWorldsFrameRideOn(GameTestHelper helper) {
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, DOCKED, 3, () -> {
            Rig rig = new Rig(space, DOCKED.offset(-8, 0, 0), 14, 56);
            rig.player = TestPlayers.survivalInDeepSpace(helper, DOCKED.getX() + 0.5, DOCKED.getY() + 60, DOCKED.getZ() + 0.5);
            BodyData mech = Bodies.preset(BuiltinBodies.MECH, true);
            BodyData.Mount core = mech.modules().keySet().stream().filter(mount -> mount.kind() == ModuleKind.CORE).findFirst().orElseThrow();
            Bodies.store(rig.player, mech.withModule(core, new ItemStack(ModItems.CORE_MK3.get())));
            thrustersOff(rig.player);
            BodyHost[] skiff = {null};
            UUID[] id = {null};
            Watch two = new Watch();
            Watch left = new Watch();
            String[] facts = {""};
            Vec3[] told = {null};
            helper.startSequence()
                    .thenIdle(5)
                    .thenExecute(() -> HeldDecks.setMoving(rig.deck, 0.0, DRIFT))
                    .thenIdle(10)
                    .thenExecute(() -> {
                        skiff[0] = rig.shell(TestBodies.of(helper, TestBodies.SKIFF, true), Vec3.ZERO);
                        id[0] = skiff[0].getUUID();
                    })
                    .thenExecuteFor(RIDES, () -> rig.generator.energy().receiveEnergy(rig.generator.energyCapacity(), false))
                    .thenExecute(() -> {
                        boolean rode = rig.rides(skiff[0]) && Holds.of(skiff[0]).big();
                        two.stood = rode ? rig.spot(skiff[0].position()) : null;
                        // Beside it, and no speed between them: a real player's would be the deck's too (the speed check is not this test's).
                        rig.player.teleportTo(skiff[0].getX(), skiff[0].getY(), skiff[0].getZ());
                        skiff[0].setOldPosAndRot();
                        Links.Result[] result = {null};
                        told[0] = rig.told(() -> result[0] = Docks.dock(rig.player, skiff[0]));
                        facts[0] = "the skiff rode " + rode + ", the dock " + result[0] + ", riding at once " + rig.rides(rig.player) + ", its client told " + told[0];
                    })
                    .thenExecuteFor(WATCHED, () -> {
                        rig.step();
                        two.look(rig, rig.player);
                    })
                    .thenExecute(() -> {
                        left.stood = rig.spot(rig.player.position());
                        facts[0] += ", the undock " + Docks.undock(rig.player);
                    })
                    .thenExecuteFor(WATCHED, () -> {
                        rig.step();
                        left.look(rig, space.getEntity(id[0]) instanceof BodyHost back ? back : null);
                    })
                    .thenExecute(() -> {
                        facts[0] += "; the two " + two + "; the skiff left " + left;
                        VoidReclaimer.LOGGER.info("World-held takeover, dock and undock: {}", facts[0]);
                        rig.tidy();
                        helper.assertTrue(atDeckSpeed(told[0]), "its client was not told the deck's speed: " + facts[0]);
                        helper.assertTrue(two.stayed(), "the two did not ride on where the skiff stood: " + facts[0]);
                        helper.assertTrue(left.stayed(), "the skiff did not ride on where the two stood: " + facts[0]);
                    })
                    .thenSucceed();
        });
    }

    private static final BlockPos REFUSED = new BlockPos(1_816_000, 230, 8);

    /** An addon that refuses the hold ({@code BodyHoldEvent.Enter}): the body taken over is left free, going on at the deck's speed. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aTakeoverOnADeckInTheWorldsFrameThatIsRefusedGoesOnWithTheDeck(GameTestHelper helper) {
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, REFUSED, 2, () -> {
            Rig rig = new Rig(space, REFUSED.offset(-8, 0, 0), 3, 32);
            rig.player = TestPlayers.survivalInDeepSpace(helper, REFUSED.getX() + 0.5, REFUSED.getY() + 45, REFUSED.getZ() + 0.5);
            BodyHost[] shell = {null};
            helper.startSequence()
                    .thenIdle(5)
                    .thenExecute(() -> HeldDecks.setMoving(rig.deck, 0.0, DRIFT))
                    .thenIdle(10)
                    .thenExecute(() -> shell[0] = rig.shell(Bodies.preset(BuiltinBodies.MECH), new Vec3(1.0, 0.0, 1.0)))
                    .thenIdle(RIDES)
                    .thenExecute(() -> {
                        boolean rode = rig.rides(shell[0]);
                        rig.player.addTag(TestEventListeners.REFUSE_HOLD);
                        Links.Result result = Links.link(rig.player, shell[0]);
                        boolean held = Holds.isHeld(rig.player);
                        Vec3 speed = rig.player.getDeltaMovement();
                        rig.player.removeTag(TestEventListeners.REFUSE_HOLD);
                        rig.tidy();
                        String facts = "the shell rode " + rode + ", the link " + result + ", held " + held + ", going " + speed + " a tick";
                        helper.assertTrue(rode && result == Links.Result.LINKED && !held, "not a takeover with its hold refused: " + facts);
                        helper.assertTrue(atDeckSpeed(speed), "the body left free does not go on at the deck's speed: " + facts);
                    })
                    .thenSucceed();
        });
    }

    /** Whether {@code speed}, in blocks a tick, is the deck's. */
    private static boolean atDeckSpeed(Vec3 speed) {
        return speed != null && speed.distanceTo(DRIFT.scale(1.0 / 20.0)) < 0.02;
    }

    /** Thrusters off, as one standing on a deck has them: on, the rule lets the body go to fly. */
    private static void thrustersOff(ServerPlayer player) {
        ToggleFlightSettingPayload.toggle(player, new ToggleFlightSettingPayload(ToggleFlightSettingPayload.Setting.THRUSTERS));
    }

    private static ServerLevel space(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
    }
}
