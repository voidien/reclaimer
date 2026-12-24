package com.voidreclaimer.gametest.body;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.CarriedEntities;
import com.voidreclaimer.body.BodyHarm;
import com.voidreclaimer.flight.FlightTracker;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestBodies;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.space.hold.HoldRule;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** What a body takes no harm from (the owner's answer of 2026-11-12, i028): the damage types in {@code #void_reclaimer:harmless_to_bodies}. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class BodyHarmGameTests {
    /**
     * Melee, drowning and suffocation do nothing to a body, and the Danger list still hurts it: a crash hurts as {@code fly_into_wall}, and the void still
     * reaches it. Players' melee still hurts a mob (the rule is about bodies), and a body that is not stuck is not moved by any of it.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aBodyTakesNoMeleeOrDrowningOrSuffocationButStillTakesACrash(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 268_000.5, 80, 0.5);
        TestPlayers.endSpawnProtection(player);
        var server = helper.getLevel().getServer();
        boolean pvp = server.isPvpAllowed();
        server.setPvpAllowed(true); // the GameTest server has it off, and a player's blow is then refused before any damage rule is asked
        try {
            ServerLevel level = player.serverLevel();
            DamageSources sources = level.damageSources();
            Zombie zombie = EntityType.ZOMBIE.create(level);
            Vec3 at = player.position();
            float full = player.getHealth();
            for (DamageSource source : List.of(sources.drown(), sources.inWall(), sources.mobAttack(zombie), sources.playerAttack(player))) {
                boolean hurt = player.hurt(source, 5.0F);
                helper.assertTrue(!hurt && player.getHealth() == full, source.type().msgId() + " should do a body no harm: health " + player.getHealth() + " of " + full);
            }
            helper.assertTrue(zombie.hurt(sources.playerAttack(player), 4.0F) && zombie.getHealth() < zombie.getMaxHealth(), "a player's blow still hurts a mob: " + zombie.getHealth());
            player.invulnerableTime = 0;
            helper.assertTrue(player.hurt(sources.fellOutOfWorld(), 1.0F) && player.getHealth() < full, "the void still reaches a body: health " + player.getHealth() + " of " + full);
            float afterVoid = player.getHealth();
            player.invulnerableTime = 0;
            helper.assertTrue(player.hurt(sources.flyIntoWall(), 4.0F) && player.getHealth() < afterVoid, "a crash still hurts: health " + player.getHealth() + " of " + afterVoid);
            for (int tick = 0; tick < 2 * BodyHarm.RELIEF_TICKS + 5; tick++) {
                player.doTick();
            }
            helper.assertTrue(player.position().equals(at), "a body that is not stuck is not moved: " + at + " to " + player.position());
        } finally {
            server.setPvpAllowed(pvp);
            TestPlayers.remove(player);
        }
        helper.succeed();
    }

    /** A pack adds a damage type to the tag (the GameTest pack adds the cactus), and a body takes none of that either: the tag is the extension point. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aPackCanAddADamageTypeAbodyTakesNoHarmFrom(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 268_050.5, 80, 0.5);
        TestPlayers.endSpawnProtection(player);
        try {
            float full = player.getHealth();
            boolean hurt = player.hurt(player.serverLevel().damageSources().cactus(), 3.0F);
            helper.assertTrue(!hurt && player.getHealth() == full, "the cactus, which the GameTest pack adds to the tag, does nothing: health " + player.getHealth() + " of " + full);
            helper.assertTrue(player.hurt(player.serverLevel().damageSources().lava(), 3.0F) && player.getHealth() < full, "lava, which no tag names, still hurts: health " + player.getHealth());
        } finally {
            TestPlayers.remove(player);
        }
        helper.succeed();
    }

    /**
     * A body under water keeps its air while drowning can't hurt it ({@code BodyHarm.onBreathe}): the bubbles over the hotbar fill back up instead of
     * counting down to a drowning that does nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aBodyUnderWaterKeepsItsAir(GameTestHelper helper) {
        BlockPos pos = new BlockPos(268_450, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            TestPlayers.endSpawnProtection(player);
            Iterable<BlockPos> pool = BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 3, 1));
            try {
                pool.forEach(p -> level.setBlock(p, Blocks.WATER.defaultBlockState(), 3));
                int start = 100;
                player.setAirSupply(start);
                for (int tick = 0; tick < 20; tick++) {
                    player.doTick();
                }
                helper.assertTrue(player.isEyeInFluid(FluidTags.WATER), "the body's eyes are under water: it is at " + player.position());
                helper.assertTrue(player.getAirSupply() > start, "a second under water fills its air instead of using it: " + start + " to " + player.getAirSupply());
            } finally {
                pool.forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }

    /** A body stuck in blocks does not suffocate and is moved to the nearest free spot within a second or two, as the player's own tick comes round. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aBodyStuckInBlocksIsMovedOutInsteadOfSuffocating(GameTestHelper helper) {
        BlockPos pos = new BlockPos(268_100, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            TestPlayers.endSpawnProtection(player);
            Iterable<BlockPos> cube = BlockPos.betweenClosed(pos.offset(-2, -2, -2), pos.offset(2, 3, 2));
            try {
                cube.forEach(p -> level.setBlock(p, Blocks.STONE.defaultBlockState(), 3));
                helper.assertTrue(!level.noCollision(player) && player.isInWall(), "the body starts inside stone");
                float full = player.getHealth();
                boolean hurt = player.hurt(level.damageSources().inWall(), 1.0F);
                helper.assertTrue(!hurt && player.getHealth() == full, "suffocating does a body no harm: health " + player.getHealth() + " of " + full);
                for (int tick = 0; tick < 2 * BodyHarm.RELIEF_TICKS && !level.noCollision(player); tick++) {
                    player.doTick();
                }
                helper.assertTrue(level.noCollision(player), "the body was moved to where it fits: it is at " + player.position());
                helper.assertTrue(player.getHealth() == full, "and it took no harm on the way: health " + player.getHealth() + " of " + full);
                helper.assertTrue(player.position().distanceTo(Vec3.atBottomCenterOf(pos)) <= BodyHarm.NEAR_RADIUS * 1.8, "and not far: it is at " + player.position());
            } finally {
                cube.forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }

    /**
     * A guest carried back aboard by an orbit catch-up is left alone by relief while their frame coasts: their place is their client's,
     * which the server's own move in its tick can take into the deck, and relief moved such a guest into the Helm's chair on their client,
     * which shoved them out at rest and the tide flung them off the deck (rejoin-drift-cause). Once the coast is over, relief looks again.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aGuestStuckWhileTheirCarriedFrameCoastsIsLeftAloneByRelief(GameTestHelper helper) {
        BlockPos pos = new BlockPos(268_900, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            TestPlayers.endSpawnProtection(player);
            Iterable<BlockPos> cube = BlockPos.betweenClosed(pos.offset(-2, -2, -2), pos.offset(2, 3, 2));
            try {
                cube.forEach(p -> level.setBlock(p, Blocks.STONE.defaultBlockState(), 3));
                helper.assertTrue(!level.noCollision(player) && player.isInWall(), "the body starts inside stone");
                com.voidreclaimer.flight.ShipFrame.carried(player, java.util.UUID.randomUUID(), new Vec3(0.6, 0, -0.4));
                Vec3 at = player.position();
                BodyHarm.relieve(player);
                helper.assertTrue(player.position().equals(at), "relief moved a guest whose carried frame still coasts: to " + player.position());
                com.voidreclaimer.flight.ShipFrame.changedDimension(player);
                BodyHarm.relieve(player);
                helper.assertTrue(level.noCollision(player), "once the coast is over relief moves the body as ever: it is at " + player.position());
            } finally {
                cube.forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }

    /**
     * A Colossus (scale 5, nine blocks tall) stuck in a block put on it is moved out by its vanilla box, as a Mech is: only a body flown on
     * its own boxes (the test pack's freighter) is left to the flight rules ({@code BodyHarm.isBig}, 228fa3314). The known issue said it had no test.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aColossusStuckInBlocksIsMovedOutInsteadOfSuffocating(GameTestHelper helper) {
        BlockPos pos = new BlockPos(268_712, 80, 8);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            com.voidreclaimer.body.Bodies.store(player, com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.COLOSSUS));
            TestPlayers.endSpawnProtection(player);
            // The scale attribute is set, but the box only follows it on the body's next tick: refresh it now so the first look sees the Colossus.
            player.refreshDimensions();
            // A column of stone as wide as the Colossus and taller than it, so its eyes are in a block.
            Iterable<BlockPos> column = BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 10, 1));
            Vec3 start = player.position();
            int ticks = 0;
            boolean startedStuck;
            boolean free;
            float width = player.getBbWidth();
            float full = player.getHealth();
            double moved;
            float health;
            try {
                column.forEach(p -> level.setBlock(p, Blocks.STONE.defaultBlockState(), 3));
                startedStuck = !level.noCollision(player) && player.isInWall();
                // Long enough for the wide look too, which comes round every fifth second.
                while (ticks < 6 * BodyHarm.RELIEF_TICKS && !level.noCollision(player)) {
                    player.doTick();
                    ticks++;
                }
                free = level.noCollision(player);
                moved = player.position().distanceTo(start);
                health = player.getHealth();
            } finally {
                column.forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
                TestPlayers.remove(player);
            }
            String facts = String.format(java.util.Locale.ROOT, "width %.2f, started stuck %s, after %d ticks free %s, moved %.2f blocks, health %.1f of %.1f",
                    width, startedStuck, ticks, free, moved, health, full);
            helper.assertTrue(width > 2.5f, "the body is not a Colossus: " + facts);
            helper.assertTrue(startedStuck, "the Colossus should start inside the stone: " + facts);
            helper.assertTrue(free, "the Colossus was not moved out of the block it stands in: " + facts);
            helper.assertTrue(moved > 0.5 && moved <= BodyHarm.RELIEF_RADIUS * 1.8, "it should have been moved, and not far: " + facts);
            helper.assertTrue(health == full, "and it took no harm on the way: " + facts);
            helper.succeed();
        });
    }

    /**
     * A body inside a vessel's own blocks (a vessel assembled round it) is moved out of them, to the nearest spot clear of the vessel and the
     * world: vanilla's check reads only the world's blocks, so the move never started (i028's look, 2026-11-19).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBodyInsideAVesselsBlocksIsMovedOut(GameTestHelper helper) {
        BlockPos pos = new BlockPos(268_500, 80, 0);
        ServerLevel level = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, level, pos, 2, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-6, -6, -6), pos.offset(6, 7, 6))) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
            }
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-2, -2, -2), pos.offset(2, 3, 2))) {
                level.setBlock(at, Blocks.STONE.defaultBlockState(), 3);
            }
            var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(pos, level, 4000, null);
            ServerSubLevel vessel = SubLevelAssemblyHelper.assembleBlocks(level, pos, gathered.blocks(), gathered.boundingBox());
            vessel.setName("Stuck body " + pos.getX());
            helper.runAfterDelay(5, () -> {
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                TestPlayers.endSpawnProtection(player);
                try {
                    helper.assertTrue(level.noCollision(player) && !player.isInWall(), "the world's blocks were not taken into the vessel");
                    helper.assertTrue(BodyHarm.inVessel(level, player.getBoundingBox()), "the body does not start inside the vessel's blocks");
                    // The move itself, with no tick after it: a body the server puts inside a vessel's blocks is lifted onto them by its next
                    // ticks (seen with the spot check left out: it ended on the vessel's top), which would hide a spot chosen inside.
                    BodyHarm.relieve(player);
                    helper.assertTrue(!BodyHarm.inVessel(level, player.getBoundingBox()), "the body is still inside the vessel's blocks at " + player.position());
                    helper.assertTrue(level.noCollision(player) && !level.containsAnyLiquid(player.getBoundingBox()), "the body was moved into the world's blocks");
                    helper.assertTrue(player.position().distanceTo(Vec3.atBottomCenterOf(pos)) <= BodyHarm.NEAR_RADIUS * 1.8, "and not far: it is at " + player.position());
                } finally {
                    TestPlayers.remove(player);
                    SubLevelContainer.getContainer(level).removeSubLevel(vessel, SubLevelRemovalReason.REMOVED);
                }
                helper.succeed();
            });
        });
    }

    /**
     * Relief looks at a body where its client has it, before the server's own move of the tick: one stuck as that move ends, and only then, is
     * left alone (relief-before-fall). A real server puts the body back right after its tick, which a test player's has no part in.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aBodyIsLookedAtBeforeItsTickMovesItNotAfter(GameTestHelper helper) {
        BlockPos pos = new BlockPos(269_350, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            TestPlayers.endSpawnProtection(player);
            Iterable<BlockPos> cube = BlockPos.betweenClosed(pos.offset(-2, -2, -2), pos.offset(2, 3, 2));
            try {
                cube.forEach(p -> level.setBlock(p, Blocks.STONE.defaultBlockState(), 3));
                helper.assertTrue(!level.noCollision(player) && player.isInWall(), "the body starts inside stone");
                player.tickCount = BodyHarm.RELIEF_TICKS;
                Vec3 at = player.position();
                NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
                helper.assertTrue(player.position().equals(at), "relief moved a body after its tick, where the server's own move had it: to " + player.position());
                NeoForge.EVENT_BUS.post(new PlayerTickEvent.Pre(player));
                helper.assertTrue(level.noCollision(player), "relief did not move a stuck body before its tick: it is at " + player.position());
            } finally {
                cube.forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }

    /** A big body, which has hit boxes of its own, is left to the flight rules: those send a body deep in blocks back to where it was clear, and a second rule moving it would undo that. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aBigBodyStuckInBlocksIsLeftWhereItIs(GameTestHelper helper) {
        BlockPos pos = new BlockPos(268_200, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            TestBodies.wear(helper, player, TestBodies.FREIGHTER);
            TestPlayers.endSpawnProtection(player);
            Iterable<BlockPos> cube = BlockPos.betweenClosed(pos.offset(-6, -6, -6), pos.offset(6, 12, 6));
            try {
                cube.forEach(p -> level.setBlock(p, Blocks.STONE.defaultBlockState(), 3));
                helper.assertTrue(player.isInWall() && !level.noCollision(player), "the freighter starts inside stone");
                Vec3 at = player.position();
                for (int tick = 0; tick < 2 * BodyHarm.RELIEF_TICKS; tick++) {
                    BodyHarm.relieve(player);
                    player.tickCount++;
                }
                helper.assertTrue(player.position().distanceToSqr(at) < 1.0E-6, "a big body is not moved by this rule: " + at + " to " + player.position());
            } finally {
                cube.forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }

    /**
     * A block put on a big body that stood clear was a trap: the flight rules sent it back to where it was last clear, which is where it
     * stands, and left it as deep in the block as before. Now, with that spot deep in the block too, they send it to the nearest spot where its boxes
     * are clear, after the same two seconds (the owner's answer of 2026-11-23, row ship-stuck-in-blocks).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBigBodyWithABlockPlacedOnItIsMovedToTheNearestClearSpot(GameTestHelper helper) {
        BlockPos pos = new BlockPos(268_600, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            TestBodies.wear(helper, player, TestBodies.FREIGHTER);
            TestPlayers.endSpawnProtection(player);
            player.setYRot(0f);
            player.setXRot(0f);
            // In the open for a second, so the flight rules see it clear and keep that spot.
            for (int tick = 0; tick < 24; tick++) {
                player.tickCount++;
                player.doTick();
            }
            net.minecraft.world.phys.AABB extent = null;
            for (var box : com.voidreclaimer.body.BoxCollision.footprint(player)) {
                extent = extent == null ? box.bounds() : extent.minmax(box.bounds());
            }
            BlockPos middle = BlockPos.containing(extent.getCenter());
            double inTheOpen = com.voidreclaimer.body.BoxCollision.overlap(player);
            Iterable<BlockPos> cube = BlockPos.betweenClosed(middle.offset(-1, -1, -1), middle.offset(1, 1, 1));
            Vec3 start = player.position();
            int ticks = 0;
            double stuck;
            double after;
            double moved;
            try {
                cube.forEach(p -> level.setBlock(p, Blocks.STONE.defaultBlockState(), 3));
                stuck = com.voidreclaimer.body.BoxCollision.overlap(player);
                while (ticks < 160 && player.position().distanceToSqr(start) < 0.01) {
                    player.tickCount++;
                    player.doTick();
                    ticks++;
                }
                after = com.voidreclaimer.body.BoxCollision.overlap(player);
                moved = player.position().distanceTo(start);
            } finally {
                cube.forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
                TestPlayers.remove(player);
            }
            String facts = String.format(java.util.Locale.ROOT, "in the open %.3f deep, stuck %.3f deep, after %d ticks %.3f deep, moved %.2f blocks; the freighter's boxes span %.1f x %.1f x %.1f",
                    inTheOpen, stuck, ticks, after, moved, extent.getXsize(), extent.getYsize(), extent.getZsize());
            helper.assertTrue(inTheOpen < 1.0E-3, "the freighter should start clear: " + facts);
            helper.assertTrue(stuck >= 0.5, "the block should be deep in the freighter, or the flight rules leave it alone: " + facts);
            helper.assertTrue(moved > 0.5, "the freighter was not moved out of the block it stands in: " + facts);
            helper.assertTrue(ticks >= 30, "it was moved after only " + ticks + " ticks, before the two seconds were up: " + facts);
            helper.assertTrue(after < 1.0E-3, "the freighter is moved and is still in the block: " + facts);
            helper.assertTrue(moved <= 14.0, "the nearest clear spot is not that far: " + facts);
            helper.succeed();
        });
    }

    /**
     * A big body inside rock with no clear spot within {@link BodyHarm#RELIEF_RADIUS} blocks of it stays where it is, unharmed: the flight rules
     * look again every two seconds and find nothing to move it to (the known issue "stuck in rock", ship-stuck-in-blocks, 2026-11-23).
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aBigBodyInRockWithNoClearSpotNearStaysWhereItIsUnharmed(GameTestHelper helper) {
        BlockPos pos = new BlockPos(268_800, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            TestBodies.wear(helper, player, TestBodies.FREIGHTER);
            TestPlayers.endSpawnProtection(player);
            player.setYRot(0f);
            player.setXRot(0f);
            // In the open for a second, so the flight rules see it clear and keep that spot.
            for (int tick = 0; tick < 24; tick++) {
                player.tickCount++;
                player.doTick();
            }
            net.minecraft.world.phys.AABB extent = null;
            for (var box : com.voidreclaimer.body.BoxCollision.footprint(player)) {
                extent = extent == null ? box.bounds() : extent.minmax(box.bounds());
            }
            BlockPos middle = BlockPos.containing(extent.getCenter());
            // Stone to more than the body's reach from its boxes' middle, and the relief radius past that: no spot a whole number of blocks off is clear.
            int reach = (int) Math.ceil(Math.max(extent.getXsize(), Math.max(extent.getYsize(), extent.getZsize())) / 2.0) + BodyHarm.RELIEF_RADIUS + 2;
            Iterable<BlockPos> cube = BlockPos.betweenClosed(middle.offset(-reach, -reach, -reach), middle.offset(reach, reach, reach));
            Vec3 start = player.position();
            float health = player.getHealth();
            double deep;
            boolean nearest;
            long searchMs;
            long ticksMs;
            int ticks = 0;
            try {
                cube.forEach(p -> level.setBlock(p, Blocks.STONE.defaultBlockState(), 2));
                deep = com.voidreclaimer.body.BoxCollision.overlap(player);
                long searchStart = System.nanoTime();
                nearest = com.voidreclaimer.body.BoxCollision.nearestClear(player).isPresent();
                searchMs = (System.nanoTime() - searchStart) / 1_000_000;
                // Four checks of two seconds each (the flight rules look every OVERLAP_CHECK_TICKS and want the body deep for two seconds).
                long ticksStart = System.nanoTime();
                while (ticks < 200) {
                    player.tickCount++;
                    player.doTick();
                    ticks++;
                }
                ticksMs = (System.nanoTime() - ticksStart) / 1_000_000;
            } finally {
                cube.forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 2));
            }
            double moved = player.position().distanceTo(start);
            float after = player.getHealth();
            String facts = String.format(java.util.Locale.ROOT, "stone out to %d from %s, %.3f deep, a clear spot found: %s; after %d ticks it moved %.3f blocks, health %.1f of %.1f, alive %s; one search took %d ms and the %d ticks %d ms",
                    reach, middle.toShortString(), deep, nearest, ticks, moved, after, health, player.isAlive(), searchMs, ticks, ticksMs);
            TestPlayers.remove(player);
            helper.assertTrue(deep >= 0.5, "the freighter should be deep in the stone: " + facts);
            helper.assertTrue(!nearest, "there should be no clear spot within reach: " + facts);
            helper.assertTrue(moved < 0.01, "a body with no clear spot near was moved: " + facts);
            helper.assertTrue(after >= health, "a body stuck in rock was hurt: " + facts);
            // The search used to read every block for every spot: 16 seconds each, every two seconds, in this much stone (measured 2026-11-24).
            helper.assertTrue(searchMs < 5_000 && ticksMs < 10_000, "the search for room in thick rock was slow: " + facts);
            helper.succeed();
        });
    }

    /** A body that is seated is left where it is, stuck or not: something else is moving it. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aSeatedBodyIsNotMovedOut(GameTestHelper helper) {
        BlockPos pos = new BlockPos(268_150, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            TestPlayers.endSpawnProtection(player);
            Iterable<BlockPos> cube = BlockPos.betweenClosed(pos.offset(-2, -2, -2), pos.offset(2, 3, 2));
            var seat = EntityType.ARMOR_STAND.create(level);
            try {
                seat.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                level.addFreshEntity(seat);
                cube.forEach(p -> level.setBlock(p, Blocks.STONE.defaultBlockState(), 3));
                helper.assertTrue(player.startRiding(seat, true), "the body should sit on the stand");
                Vec3 at = player.position();
                for (int tick = 0; tick < 2 * BodyHarm.RELIEF_TICKS; tick++) {
                    BodyHarm.relieve(player);
                    player.tickCount++;
                }
                helper.assertTrue(player.isPassenger() && player.position().distanceToSqr(at) < 1.0E-6, "a seated body is not moved: " + at + " to " + player.position());
            } finally {
                cube.forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
                seat.discard();
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }

    /** A body another mod carries is left where it is, stuck or not: the carrier is moving it ({@link CarriedEntities}). */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aCarriedBodyIsNotMovedOut(GameTestHelper helper) {
        BlockPos pos = new BlockPos(268_250, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> leftWhereItIs(helper, pos, "a carried body",
                player -> player.getPersistentData().putBoolean(CarriedEntities.FLAG, true)));
    }

    /**
     * A body held in a frame is left where it is, stuck or not: the hold moves it, and lifts it clear of blocks itself ({@code Holds}). Held here in the world's
     * own frame, which needs no ship; a hold in a ship's frame answers {@code Holds.isHeld} the same way.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aHeldBodyIsNotMovedOut(GameTestHelper helper) {
        BlockPos pos = new BlockPos(268_400, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            TestPlayers.endSpawnProtection(player);
            Iterable<BlockPos> cube = BlockPos.betweenClosed(pos.offset(-2, -2, -2), pos.offset(2, 3, 2));
            try {
                cube.forEach(p -> level.setBlock(p, Blocks.STONE.defaultBlockState(), 3));
                Holds.holdInWorld(player, Direction.UP, 0.08, HoldRule.axis(Direction.UP));
                helper.assertTrue(Holds.isHeld(player), "the body is held in the world's frame");
                helper.assertTrue(player.isInWall() && !level.noCollision(player), "the held body starts inside stone");
                Vec3 at = player.position();
                for (int tick = 0; tick < 2 * BodyHarm.RELIEF_TICKS; tick++) {
                    BodyHarm.relieve(player);
                    player.tickCount++;
                }
                helper.assertTrue(player.position().distanceToSqr(at) < 1.0E-6, "a held body is not moved: " + at + " to " + player.position());
            } finally {
                cube.forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
                Holds.release(player);
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }

    /** A creative body is left where it is, stuck or not: it goes through blocks as it likes. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aCreativeBodyIsNotMovedOut(GameTestHelper helper) {
        BlockPos pos = new BlockPos(268_300, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> leftWhereItIs(helper, pos, "a creative body", player -> player.setGameMode(GameType.CREATIVE)));
    }

    /**
     * A body moved out of blocks starts its flight record again: kept, the speed check would read the move as flight, too fast, and pull the body back to
     * where it was stuck.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aBodyMovedOutStartsItsFlightRecordAgain(GameTestHelper helper) {
        BlockPos pos = new BlockPos(268_350, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            TestPlayers.endSpawnProtection(player);
            Iterable<BlockPos> cube = BlockPos.betweenClosed(pos.offset(-2, -2, -2), pos.offset(2, 3, 2));
            try {
                cube.forEach(p -> level.setBlock(p, Blocks.STONE.defaultBlockState(), 3));
                helper.assertTrue(player.isInWall() && !level.noCollision(player), "the body starts inside stone");
                FlightTracker tracker = player.getData(ModAttachments.FLIGHT_TRACKER);
                tracker.record(player.position(), 20);
                tracker.record(player.position(), 20);
                Vec3 at = player.position();
                BodyHarm.relieve(player);
                helper.assertTrue(level.noCollision(player) && player.position().distanceToSqr(at) > 0.25, "the body was moved out: it is at "
                        + player.position());
                helper.assertTrue(tracker.size() == 0, "and its flight record starts again: " + tracker.size() + " positions kept from inside the stone");
            } finally {
                cube.forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
                TestPlayers.remove(player);
            }
            helper.succeed();
        });
    }

    /** A body set up by {@code setUp} and stuck in stone at {@code pos} stays where it is for two seconds of looks. */
    private static void leftWhereItIs(GameTestHelper helper, BlockPos pos, String what, Consumer<ServerPlayer> setUp) {
        ServerLevel level = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        TestPlayers.endSpawnProtection(player);
        Iterable<BlockPos> cube = BlockPos.betweenClosed(pos.offset(-2, -2, -2), pos.offset(2, 3, 2));
        try {
            cube.forEach(p -> level.setBlock(p, Blocks.STONE.defaultBlockState(), 3));
            setUp.accept(player);
            helper.assertTrue(player.isInWall() && !level.noCollision(player), what + " starts inside stone");
            Vec3 at = player.position();
            for (int tick = 0; tick < 2 * BodyHarm.RELIEF_TICKS; tick++) {
                BodyHarm.relieve(player);
                player.tickCount++;
            }
            helper.assertTrue(player.position().distanceToSqr(at) < 1.0E-6, what + " is not moved: " + at + " to " + player.position());
        } finally {
            cube.forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
            TestPlayers.remove(player);
        }
        helper.succeed();
    }
}
