package com.voidreclaimer.gametest.held;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.ships.StationGameTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import com.voidreclaimer.space.hold.SavedHold;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * Held bodies saved with their hold (plan step 1.9): a body that saves while held comes back held where its feet were on its ship, wherever
 * the ship has gone meanwhile, and floats free if the ship is gone; across a real restart too.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HeldSaveGameTests {
    private static final BlockPos RESTART_SPOT = new BlockPos(314_000, 230, 21_000);
    private static final UUID RESTART_HOLDER = new UUID(19L, 19L);
    private static final String RESTART_TAG = "vr_held_restart";

    private HeldSaveGameTests() {}

    private static ServerLevel space(GameTestHelper helper) {
        return helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
    }

    private static Entity spawnPig(ServerLevel level, HeldDecks.Deck deck, Vec3 local) {
        Entity pig = EntityType.PIG.create(level);
        Vec3 world = deck.world(local);
        pig.moveTo(world.x, world.y, world.z, 0f, 0f);
        ((Mob) pig).goalSelector.removeAllGoals(goal -> true);
        level.addFreshEntity(pig);
        return pig;
    }

    /** {@code entity} as the disk would have it, loaded again as a new entity: what a chunk unloading and loading does to it. */
    private static Entity reload(ServerLevel level, Entity entity) {
        CompoundTag tag = new CompoundTag();
        if (!entity.save(tag)) {
            throw new IllegalStateException("the pig would not save");
        }
        entity.discard();
        Entity copy = EntityType.create(tag, level).orElseThrow();
        ((Mob) copy).goalSelector.removeAllGoals(goal -> true);
        return copy;
    }

    /**
     * A pig held on a 45° deck is saved and loaded again after the deck has moved 6 blocks and turned: it is held again by the deck's field
     * with its feet where they were on the deck, not where it was in the world, and keeps no saved hold once held.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_save_moved")
    public static void aSavedHeldPigComesBackToItsPlaceOnAMovedDeck(GameTestHelper helper) {
        BlockPos pos = new BlockPos(312_000, 230, 21_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(45)),
                    (level, top) -> HeldDecks.generatorOn(level, top, new BlockPos(-3, 0, -3), 8));
            helper.runAfterDelay(5, () -> {
                Entity pig = spawnPig(space, deck, deck.local(1.5, 1.0, 1.5));
                helper.runAfterDelay(60, () -> {
                    Hold before = Holds.of(pig);
                    helper.assertTrue(before != null && before.grounded, "the pig was not standing held on the deck before it saved");
                    Vec3 feet = before.feet;
                    Vec3 wasAt = pig.position();
                    Entity copy = reload(space, pig);
                    RigidBodyHandle.of(deck.ship()).teleport(new Vector3d(deck.ship().logicalPose().position()).add(6.0, 0.0, 0.0),
                            new Quaterniond().rotateX(Math.toRadians(30)));
                    helper.runAfterDelay(3, () -> {
                        space.addFreshEntity(copy);
                        helper.runAfterDelay(10, () -> {
                            Hold hold = Holds.of(copy);
                            Vec3 should = deck.world(feet);
                            String facts = String.format(Locale.ROOT, "held %s (up %s, by the rule %s), feet %s on the deck (saved %s), %.3f from its place in the world (%.3f from where it saved), saved hold left %s",
                                    hold != null, hold == null ? null : hold.up, hold != null && hold.byRule, hold == null ? null : hold.feet, feet,
                                    copy.position().distanceTo(should), copy.position().distanceTo(wasAt), copy.hasData(ModAttachments.SAVED_HOLD));
                            helper.assertTrue(hold != null && hold.byRule && hold.up == Direction.UP, "the loaded pig was not held again: " + facts);
                            helper.assertTrue(hold.feet.distanceTo(feet) < 0.1 && copy.position().distanceTo(should) < 0.1, "the loaded pig is not where it was on the deck: " + facts);
                            helper.assertTrue(!copy.hasData(ModAttachments.SAVED_HOLD), "the pig kept its saved hold once held: " + facts);
                            Holds.release(copy);
                            copy.discard();
                            deck.remove(space);
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /** A pig saved while held, whose deck is then removed, loads free: it doesn't wait for a ship that is gone, and keeps no hold. */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "held_save_gone")
    public static void aSavedHeldPigWhoseShipIsGoneFloatsFree(GameTestHelper helper) {
        BlockPos pos = new BlockPos(313_000, 230, 21_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(),
                    (level, top) -> HeldDecks.generatorOn(level, top, new BlockPos(-3, 0, -3), 8));
            helper.runAfterDelay(5, () -> {
                Entity pig = spawnPig(space, deck, deck.local(1.5, 1.0, 1.5));
                helper.runAfterDelay(40, () -> {
                    helper.assertTrue(Holds.isHeld(pig), "the pig was not held before it saved");
                    Entity copy = reload(space, pig);
                    helper.assertTrue(copy.hasData(ModAttachments.SAVED_HOLD), "the pig saved no hold");
                    deck.remove(space);
                    helper.runAfterDelay(2, () -> {
                        space.addFreshEntity(copy);
                        helper.runAfterDelay(5, () -> {
                            helper.assertTrue(!Holds.isHeld(copy) && !copy.hasData(ModAttachments.SAVED_HOLD),
                                    "the pig still waits for a removed ship: held " + Holds.isHeld(copy) + ", saved hold " + copy.hasData(ModAttachments.SAVED_HOLD));
                            copy.discard();
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /**
     * A pig saved while held on a deck, and a block built on the deck where its feet were before it is loaded again: it is held again
     * lifted out of the block, on top of it, not inside it where it would stay until it walked or was let go.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "held_save_block")
    public static void aSavedHeldPigIsLiftedOutOfABlockBuiltWhereItStood(GameTestHelper helper) {
        BlockPos pos = new BlockPos(317_000, 230, 21_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(),
                    (level, top) -> HeldDecks.generatorOn(level, top, new BlockPos(-3, 0, -3), 8));
            helper.runAfterDelay(5, () -> {
                Entity pig = spawnPig(space, deck, deck.local(1.5, 1.0, 1.5));
                helper.runAfterDelay(60, () -> {
                    Hold before = Holds.of(pig);
                    helper.assertTrue(before != null && before.grounded, "the pig was not standing held on the deck before it saved");
                    Vec3 feet = before.feet;
                    Entity copy = reload(space, pig);
                    BlockPos built = BlockPos.containing(feet.x, feet.y + 0.01, feet.z);
                    space.setBlock(built, Blocks.STONE.defaultBlockState(), 3);
                    helper.runAfterDelay(3, () -> {
                        space.addFreshEntity(copy);
                        helper.runAfterDelay(10, () -> {
                            Hold hold = Holds.of(copy);
                            String facts = String.format(Locale.ROOT, "held %s, feet %s (saved %s), the block built at %s",
                                    hold != null, hold == null ? null : hold.feet, feet, built);
                            helper.assertTrue(hold != null, "the loaded pig was not held again: " + facts);
                            helper.assertTrue(hold.feet.y >= built.getY() + 1.0 - 0.02, "the loaded pig was left inside the block built where it stood: " + facts);
                            Holds.release(copy);
                            copy.discard();
                            deck.remove(space);
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /**
     * Two pigs held by the rule on two decks: one deck unloads from under its pig, the other is removed. The first pig waits for its deck,
     * still, with its hold saved; the second is let go. Each posts its leaving once.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "held_save_lost")
    public static void aPigWhoseShipUnloadsWaitsAndOneWhoseShipIsRemovedIsLetGo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(315_000, 230, 21_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck unloads = HeldDecks.build(space, pos, 4, new Quaterniond(),
                    (level, top) -> HeldDecks.generatorOn(level, top, new BlockPos(-3, 0, -3), 8));
            HeldDecks.Deck removed = HeldDecks.build(space, pos.east(16), 4, new Quaterniond(),
                    (level, top) -> HeldDecks.generatorOn(level, top, new BlockPos(-3, 0, -3), 8));
            helper.runAfterDelay(5, () -> {
                Entity waits = spawnPig(space, unloads, unloads.local(1.5, 1.0, 1.5));
                Entity freed = spawnPig(space, removed, removed.local(1.5, 1.0, 1.5));
                waits.addTag(TestEventListeners.COUNT_HOLD);
                freed.addTag(TestEventListeners.COUNT_HOLD);
                helper.runAfterDelay(40, () -> {
                    helper.assertTrue(Holds.isHeld(waits) && Holds.isHeld(freed), "the pigs were not both held");
                    dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).removeSubLevel(unloads.ship(),
                            dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.UNLOADED);
                    removed.remove(space);
                    Vec3 parked = waits.position();
                    helper.runAfterDelay(20, () -> {
                        String facts = String.format(Locale.ROOT, "waiting pig: held %s, saved hold %s, moved %.3f, leaves %d; freed pig: held %s, saved hold %s, leaves %d",
                                Holds.isHeld(waits), waits.hasData(ModAttachments.SAVED_HOLD), waits.position().distanceTo(parked),
                                waits.getPersistentData().getInt(TestEventListeners.LEAVES), Holds.isHeld(freed), freed.hasData(ModAttachments.SAVED_HOLD),
                                freed.getPersistentData().getInt(TestEventListeners.LEAVES));
                        freed.discard();
                        helper.assertTrue(!Holds.isHeld(waits) && waits.hasData(ModAttachments.SAVED_HOLD) && waits.position().distanceTo(parked) < 0.05,
                                "the pig whose deck unloaded does not wait for it, still: " + facts);
                        helper.assertTrue(!Holds.isHeld(freed) && !freed.hasData(ModAttachments.SAVED_HOLD), "the pig whose deck was removed was not let go: " + facts);
                        helper.assertTrue(waits.getPersistentData().getInt(TestEventListeners.LEAVES) == 1 && freed.getPersistentData().getInt(TestEventListeners.LEAVES) == 1,
                                "each pig did not post its leaving once: " + facts);
                        // Pushed away from where it waits, it is no longer where its deck left it: it stops waiting, its leaving already posted.
                        waits.setPos(parked.add(0.0, 0.0, Holds.MOST_MOVE + 1.0));
                        helper.runAfterDelay(2, () -> {
                            boolean stillWaits = waits.hasData(ModAttachments.SAVED_HOLD);
                            int leaves = waits.getPersistentData().getInt(TestEventListeners.LEAVES);
                            waits.discard();
                            helper.assertTrue(!stillWaits, "the pig pushed 6 blocks away still waits for its deck");
                            helper.assertTrue(leaves == 1, "the pushed pig posted its leaving again: " + leaves + " leaves");
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /**
     * A pig saved while held loads after its deck has lost its generator: it is held again at once and kept a while for the field to come
     * back, then let go by the rule, posting its leaving once and no entering (it never left).
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "held_save_grace")
    public static void aSavedPigWhoseFieldIsGoneIsKeptAWhileThenLetGo(GameTestHelper helper) {
        BlockPos pos = new BlockPos(316_000, 230, 21_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(),
                    (level, top) -> HeldDecks.generatorOn(level, top, new BlockPos(-3, 0, -3), 8));
            helper.runAfterDelay(5, () -> {
                Entity pig = spawnPig(space, deck, deck.local(1.5, 1.0, 1.5));
                pig.addTag(TestEventListeners.COUNT_HOLD);
                helper.runAfterDelay(40, () -> {
                    helper.assertTrue(Holds.isHeld(pig), "the pig was not held before it saved");
                    Entity copy = reload(space, pig);
                    var generator = HeldDecks.generatorAboard(space, deck);
                    helper.assertTrue(generator != null, "no generator aboard");
                    space.setBlock(generator.getBlockPos(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                    copy.getPersistentData().remove(TestEventListeners.LEAVES);
                    copy.getPersistentData().remove(TestEventListeners.ENTERS);
                    space.addFreshEntity(copy);
                    helper.runAfterDelay(SavedHold.WAIT_FIELD / 2, () -> {
                        boolean keptAWhile = Holds.isHeld(copy);
                        helper.runAfterDelay(SavedHold.WAIT_FIELD, () -> {
                            boolean held = Holds.isHeld(copy);
                            int enters = copy.getPersistentData().getInt(TestEventListeners.ENTERS);
                            int leaves = copy.getPersistentData().getInt(TestEventListeners.LEAVES);
                            copy.discard();
                            deck.remove(space);
                            helper.assertTrue(keptAWhile, "the pig was not held again while its deck's field might come back");
                            helper.assertTrue(!held, "the pig is still held long after its deck lost its field");
                            helper.assertTrue(enters == 0 && leaves == 1, "the pig posted " + enters + " enters and " + leaves + " leaves, not 0 and 1");
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /** A pig standing on a ceiling deck, held, when the server stops: the deck is held loaded, and the chunk stays forced for the other half. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aHeldPigOutlivesARestartBeforeRestart(GameTestHelper helper) {
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, RESTART_SPOT, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, RESTART_SPOT, 4, new Quaterniond().rotateX(Math.toRadians(180)),
                    (level, top) -> HeldDecks.generatorOn(level, top, new BlockPos(-3, 0, -3), 8));
            helper.runAfterDelay(5, () -> {
                Entity pig = spawnPig(space, deck, deck.local(1.5, 1.0, 1.5));
                pig.addTag(RESTART_TAG);
                ((Mob) pig).setPersistenceRequired();
                helper.assertTrue(com.voidreclaimer.ship.ShipTickets.hold(space, deck.ship(), RESTART_HOLDER), "the ticket was refused");
                helper.runAfterDelay(80, () -> {
                    Hold hold = Holds.of(pig);
                    helper.assertTrue(hold != null && hold.grounded && Math.abs(deck.above(pig)) <= 0.02, "the pig was not standing held on the ceiling before the stop");
                    helper.succeed();
                });
            });
        });
    }

    /** After the restart the pig is held on its ceiling again, standing where it stood, unhurt; then the deck goes. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aHeldPigOutlivesARestartAfterRestart(GameTestHelper helper) {
        ServerLevel space = space(helper);
        String name = "Held deck " + RESTART_SPOT.getX();
        AABB around = new AABB(RESTART_SPOT).inflate(16.0);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(StationGameTests.shipNamed(space, name) != null, "the deck did not load"))
                .thenWaitUntil(() -> helper.assertTrue(!space.getEntitiesOfClass(Mob.class, around, mob -> mob.getTags().contains(RESTART_TAG)).isEmpty(), "the pig did not load"))
                .thenWaitUntil(() -> helper.assertTrue(space.getEntitiesOfClass(Mob.class, around, mob -> mob.getTags().contains(RESTART_TAG)).stream().anyMatch(Holds::isHeld), "the pig was not held again"))
                .thenIdle(20)
                .thenExecute(() -> {
                    var ship = StationGameTests.shipNamed(space, name);
                    Mob pig = space.getEntitiesOfClass(Mob.class, around, mob -> mob.getTags().contains(RESTART_TAG)).get(0);
                    Hold hold = Holds.of(pig);
                    Vec3 top = ship.logicalPose().transformPositionInverse(new Vec3(RESTART_SPOT.getX() + 0.5, RESTART_SPOT.getY() + 1.0, RESTART_SPOT.getZ() + 0.5));
                    String facts = String.format(Locale.ROOT, "held %s, up %s, standing %s, feet %s, health %.1f of %.1f", hold != null, hold == null ? null : hold.up,
                            hold != null && hold.grounded, hold == null ? null : hold.feet, pig.getHealth(), pig.getMaxHealth());
                    com.voidreclaimer.ship.ShipTickets.release(space, ship, RESTART_HOLDER);
                    Holds.release(pig);
                    pig.discard();
                    dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).removeSubLevel(ship, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
                    space.setChunkForced(RESTART_SPOT.getX() >> 4, RESTART_SPOT.getZ() >> 4, false);
                    helper.assertTrue(hold != null && hold.up == Direction.UP && hold.grounded, "the pig is not standing held on the ceiling: " + facts);
                    helper.assertTrue(((LivingEntity) pig).getHealth() == pig.getMaxHealth(), "the pig was hurt: " + facts);
                    helper.assertTrue(Math.abs(hold.feet.x - (top.x + 1.5)) < 0.3 && Math.abs(hold.feet.z - (top.z + 1.5)) < 0.3, "the pig is not where it stood (top " + top + "): " + facts);
                })
                .thenSucceed();
    }

    /**
     * A player whose saved hold is taken up again after its deck moved on (a login on a deck another player kept going) is told the place
     * the server put it at, as a teleport tells it: the server waits for its client to accept that place, not the one it waited at, and
     * the client's moves from the old place are not checked (join-on-moving-deck; 18 "moved too quickly" in a second on the orbit scene).
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "held_save_player")
    public static void aPlayerHeldAgainFromItsSaveIsToldItsPlaceOnTheMovedDeck(GameTestHelper helper) {
        BlockPos pos = new BlockPos(318_000, 230, 21_000);
        ServerLevel space = space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(), (level, top) -> { });
            helper.runAfterDelay(5, () -> {
                Vec3 at = deck.world(deck.local(0.5, 0.0, 0.5));
                net.minecraft.server.level.ServerPlayer player = com.voidreclaimer.gametest.TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
                HeldDecks.heldAt(space, deck, player, deck.local(0.5, 0.0, 0.5));
                Hold before = Holds.of(player);
                helper.assertTrue(before != null, "the player was not held on the deck");
                Vec3 feet = before.feet;
                SavedHold saved = SavedHold.of(before);
                // As a login leaves it: not held, a saved hold, standing where it saved, and its client told that place.
                Holds.release(player);
                player.setPos(at.x, at.y, at.z);
                player.setData(ModAttachments.SAVED_HOLD, saved);
                com.voidreclaimer.gametest.TestPlayers.acceptTeleports(player);
                RigidBodyHandle.of(deck.ship()).teleport(new Vector3d(deck.ship().logicalPose().position()).add(0.0, 0.0, 4.0), new Quaterniond());
                helper.runAfterDelay(3, () -> {
                    // Its hold is taken up again on the server's own pass, in the first tick (Holds.decide).
                    Vec3 waitedAt = at;
                    Hold hold = Holds.of(player);
                    Vec3 told = ((com.voidreclaimer.mixin.ServerGamePacketListenerImplAccessor) player.connection).void_reclaimer$awaitingPosition();
                    String facts = String.format(Locale.ROOT, "held %s, feet %s (saved %s), at %s (waited at %s), the place its client must accept %s",
                            hold != null, hold == null ? null : hold.feet, feet, player.position(), waitedAt, told);
                    try {
                        helper.assertTrue(hold != null && hold.feet.distanceTo(feet) < 0.1, "the player was not held again at its saved feet: " + facts);
                        helper.assertTrue(player.position().distanceTo(waitedAt) > 3.0, "the deck did not move the player on: " + facts);
                        helper.assertTrue(told != null && told.distanceTo(player.position()) < 1.0E-6,
                                "the player's client was not told the place on the moved deck: " + facts);
                    } finally {
                        Holds.release(player);
                        com.voidreclaimer.gametest.TestPlayers.remove(player);
                        deck.remove(space);
                    }
                    helper.succeed();
                });
            });
        });
    }
}
