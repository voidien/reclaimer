package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.api.dust.DustSource;
import com.voidreclaimer.api.dust.DustSources;
import com.voidreclaimer.blockwear.Ghosts;
import com.voidreclaimer.compat.cc.RepairBayPeripheral;
import com.voidreclaimer.debug.BaysReadout;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.BayHolds;
import com.voidreclaimer.station.RepairBayBlockEntity;
import com.voidreclaimer.station.RepairBayMenu;
import com.voidreclaimer.station.RepairBayBlockEntity.Status;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * A Repair Bay's work on the vessel it holds (crash plan PR 8, bay-work): its ghosts put back and its cracks mended at 8 blocks a second,
 * paid from the chest and Dust Tank beside the bay block and with the bay's Forge Energy; short of a block, dust or energy it says which;
 * a place a player stands in or a mod refuses is left a while and the work goes on round it; and it lets the vessel go only when nothing
 * is left and every place of it was looked at. Each box is 7 blocks a side round a 3 x 3 iron deck, the bay at its lowest corner, the chest
 * west of the bay and the Dust Tank north of it, outside the box.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BayWorkGameTests {
    private BayWorkGameTests() {}

    static BlockPos min(BlockPos pos) {
        return pos.offset(-3, -2, -3);
    }

    static BlockPos max(BlockPos pos) {
        return pos.offset(3, 4, 3);
    }

    static Block plating() {
        return ModBlocks.HULL.values().stream().filter(each -> each.grade().name().equals("hull_plating")).findFirst().orElseThrow().block().get();
    }

    /** The place in the deck's plot of the block set {@code dx, dz} from the middle of its top layer (the deck is not turned). */
    static BlockPos plot(HeldDecks.Deck deck, int dx, int dz) {
        return BlockPos.containing(deck.top().add(dx, 0.5, dz));
    }

    /** The bay, with an empty chest west of it and an empty Dust Tank north of it. */
    static RepairBayBlockEntity bay(ServerLevel space, BlockPos pos) {
        BlockPos bay = min(pos);
        for (BlockPos at : new BlockPos[] {bay.west(), bay.north()}) {
            space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
        }
        space.setBlock(bay.west(), Blocks.CHEST.defaultBlockState(), 3);
        space.setBlock(bay.north(), ModBlocks.DUST_TANK.get().defaultBlockState(), 3);
        return RepairBayGameTests.build(space, min(pos), max(pos), bay);
    }

    static ChestBlockEntity chest(ServerLevel space, BlockPos pos) {
        return (ChestBlockEntity) space.getBlockEntity(min(pos).west());
    }

    static DustSource tank(ServerLevel space, BlockPos pos) {
        return space.getCapability(DustSources.BLOCK, min(pos).north(), null);
    }

    static void tidy(ServerLevel space, BlockPos pos, HeldDecks.Deck deck) {
        if (!deck.ship().isRemoved()) {
            Ghosts.forget(space, deck.ship().getUniqueId());
        }
        deck.remove(space);
        RepairBayGameTests.clear(space, min(pos), max(pos));
        space.setBlock(min(pos).west(), Blocks.AIR.defaultBlockState(), 3);
        space.setBlock(min(pos).north(), Blocks.AIR.defaultBlockState(), 3);
    }

    /**
     * What the bay's screen reads it lacks (bay-look): the lack its update tag sends a client, read back as a client's copy reads it, and the
     * FE a block needs from the menu's numbers.
     */
    private static String screen(ServerLevel space, RepairBayBlockEntity bay) {
        String sent = bay.getUpdateTag(space.registryAccess()).getString(RepairBayBlockEntity.LACK);
        String lack = com.voidreclaimer.helper.RepairWork.Lack.read(sent).map(com.voidreclaimer.helper.RepairWork.Lack::synced).orElse("");
        return lack + ", " + RepairBayMenu.sent(bay).work().feShort() + " FE";
    }

    private static String key(net.minecraft.network.chat.Component line) {
        return line.getContents() instanceof TranslatableContents contents ? contents.getKey() : line.getString();
    }

    /**
     * A held deck with a failing hull plating and the ghost of a broken one: the bay puts the ghost back with the plating in its chest,
     * mends the crack to whole a stage at a time for a fifth of its worth each from the Dust Tank (0.45 Metallic and 0.15 Silicate in all),
     * as the cause {@code void_reclaimer:repair_bay}, spends 200 FE on each of the four, says it is done and lets the deck go.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aHeldVesselsGhostIsPutBackAndItsCrackMendedPaidFromStorage(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_520_008, 120, 8);
        ServerLevel space = TestPlayers.deepSpace(helper);
        Block plating = plating();
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> {
                level.setBlock(top, plating.defaultBlockState().setValue(BlockWearStage.STAGE, BlockWearStage.FAILING), 3);
                level.setBlock(top.east(), plating.defaultBlockState(), 3);
            });
            helper.runAfterDelay(5, () -> {
                BlockPos crack = plot(deck, 0, 0);
                BlockPos ghost = plot(deck, 1, 0);
                helper.assertTrue(BlockWearStage.of(space.getBlockState(crack)) == BlockWearStage.FAILING && space.getBlockState(ghost).is(plating),
                        "the deck lacks its hulls: " + space.getBlockState(crack) + ", " + space.getBlockState(ghost));
                Ghosts.breakLeaving(space, ghost, false, null);
                TestEventListeners.MEND_CAUSES.put(crack, VoidReclaimer.id("none"));
                RepairBayBlockEntity bay = bay(space, pos);
                chest(space, pos).setItem(0, new ItemStack(plating, 1));
                DustSource dust = tank(space, pos);
                boolean given = dust != null && dust.give(Map.of(DustKinds.METALLIC, 10f, DustKinds.SILICATE, 10f), false);
                int fed = bay.energy().receiveEnergy(1_000, false);
                UUID vessel = deck.ship().getUniqueId();
                String[] working = {"nothing"};
                helper.startSequence()
                        .thenWaitUntil(() -> {
                            if (bay.status() == Status.WORKING) {
                                working[0] = key(bay.statusLine());
                            }
                            helper.assertTrue(bay.status() == Status.DONE, "the bay is not done: " + bay.status()
                                    + ", " + BaysReadout.lines(space, Vec3.atCenterOf(pos)));
                        })
                        .thenExecute(() -> {
                            BlockState mended = space.getBlockState(crack);
                            BlockState put = space.getBlockState(ghost);
                            int left = chest(space, pos).getItem(0).getCount();
                            float metallic = dust == null ? -1f : dust.held().get(DustKinds.METALLIC);
                            float silicate = dust == null ? -1f : dust.held().get(DustKinds.SILICATE);
                            int stored = bay.energy().stored();
                            boolean stepHolds = BayHolds.isHeld(space, vessel);
                            Object cause = TestEventListeners.MEND_CAUSES.remove(crack);
                            String line = key(bay.statusLine());
                            String said = String.format(Locale.ROOT, "%d put back, %d mended", bay.filled(), bay.mended());
                            // Its screen (bay-look) reads the same counts.
                            com.voidreclaimer.station.RepairBayView.Work shown = RepairBayMenu.sent(bay).work();
                            String screen = String.format(Locale.ROOT, "%d put back, %d mended", shown.filled(), shown.mended());
                            tidy(space, pos, deck);
                            helper.assertTrue(given && fed == 1_000, "the tank or the bay took nothing: " + given + ", " + fed + " FE");
                            helper.assertTrue(BlockWearStage.of(mended) == BlockWearStage.WHOLE, "the crack was left " + mended);
                            helper.assertTrue(put.is(plating) && left == 0, "the ghost holds " + put + ", the chest " + left + " plating");
                            helper.assertTrue(Math.abs(metallic - 9.55f) < 1e-3f && Math.abs(silicate - 9.85f) < 1e-3f,
                                    "three stages took " + (10f - metallic) + " Metallic and " + (10f - silicate) + " Silicate, not 0.45 and 0.15");
                            helper.assertTrue(stored == 200, "four blocks' work left " + stored + " FE of 1,000, not 200");
                            helper.assertTrue(BlockWearStage.BAY.equals(cause), "the mend's cause was " + cause);
                            helper.assertTrue(!stepHolds, "the bay done still holds the deck");
                            helper.assertTrue(said.equals("1 put back, 3 mended"), "the bay counts " + said);
                            helper.assertTrue(screen.equals(said), "the bay's screen counts " + screen);
                            helper.assertTrue(line.equals("message.void_reclaimer.repair_bay.done"), "the bay says " + line);
                            helper.assertTrue(working[0].equals("message.void_reclaimer.repair_bay.working_no_helm"),
                                    "working on a deck with no Helm, the bay says " + working[0]);
                        })
                        .thenSucceed();
            });
        });
    }

    /**
     * A held deck whose arm lost three platings: the bay puts back the one inside its box, leaves the one whose cell in the world holds a
     * block (stone set there) and the one past its box, and is done without them, the two still ghosts and two platings still in its chest
     * (bay-ghost-box).
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theBayLeavesGhostsOutsideItsBoxOrInABlock(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_526_008, 120, 8);
        ServerLevel space = TestPlayers.deepSpace(helper);
        Block plating = plating();
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> {
                for (int dx = 1; dx <= 4; dx++) {
                    level.setBlock(top.east(dx), plating.defaultBlockState(), 3);
                }
            });
            helper.runAfterDelay(5, () -> {
                BlockPos inside = plot(deck, 1, 0);
                BlockPos blocked = plot(deck, 3, 0);
                BlockPos past = plot(deck, 4, 0);
                for (BlockPos ghost : new BlockPos[] {past, blocked, inside}) {
                    Ghosts.breakLeaving(space, ghost, false, null);
                }
                BlockPos stone = BlockPos.containing(deck.world(Vec3.atCenterOf(blocked)));
                space.setBlock(stone, Blocks.STONE.defaultBlockState(), 3);
                RepairBayBlockEntity bay = bay(space, pos);
                chest(space, pos).setItem(0, new ItemStack(plating, 3));
                bay.energy().receiveEnergy(1_000, false);
                UUID vessel = deck.ship().getUniqueId();
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.DONE, "the bay is not done: " + bay.status()
                                + ", " + BaysReadout.lines(space, Vec3.atCenterOf(pos))))
                        .thenExecute(() -> {
                            BlockState put = space.getBlockState(inside);
                            java.util.Set<BlockPos> ghosts = Ghosts.of(space, vessel).keySet();
                            int kept = chest(space, pos).getItem(0).getCount();
                            int filled = bay.filled();
                            space.setBlock(stone, Blocks.AIR.defaultBlockState(), 3);
                            tidy(space, pos, deck);
                            helper.assertTrue(put.is(plating) && filled == 1, "the bay put back " + filled + ", the inside place holds " + put);
                            helper.assertTrue(ghosts.equals(java.util.Set.of(blocked, past)), "the ghosts left are " + ghosts + ", not the blocked "
                                    + blocked + " and the one past the box " + past);
                            helper.assertTrue(kept == 2, "the chest kept " + kept + " plating, not 2");
                        })
                        .thenSucceed();
            });
        });
    }

    /**
     * A held deck's arm lost three platings, the middle one's ghost now one Create can't place (an end gateway's): the bay puts back the
     * plating beside the hull, is done without the two past it, and does not read working for ever (bay-unfillable-ghost). The one it can't
     * place lies beside the one it puts back, so the hanging one is reached only by stepping through it.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theBayIsDoneWithoutGhostsItCanNotReach(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_527_008, 120, 8);
        ServerLevel space = TestPlayers.deepSpace(helper);
        Block plating = plating();
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> {
                for (int dx = 1; dx <= 3; dx++) {
                    level.setBlock(top.east(dx), plating.defaultBlockState(), 3);
                }
            });
            helper.runAfterDelay(5, () -> {
                BlockPos reachable = plot(deck, 1, 0);
                BlockPos unplaceable = plot(deck, 2, 0);
                BlockPos hanging = plot(deck, 3, 0);
                UUID vessel = deck.ship().getUniqueId();
                for (BlockPos ghost : new BlockPos[] {hanging, unplaceable, reachable}) {
                    Ghosts.breakLeaving(space, ghost, false, null);
                }
                Ghosts.leave(space, vessel, unplaceable, Blocks.END_GATEWAY.defaultBlockState());
                RepairBayBlockEntity bay = bay(space, pos);
                chest(space, pos).setItem(0, new ItemStack(plating, 3));
                bay.energy().receiveEnergy(1_000, false);
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.DONE, "the bay is not done: " + bay.status()
                                + ", " + BaysReadout.lines(space, Vec3.atCenterOf(pos))))
                        .thenExecute(() -> {
                            boolean put = space.getBlockState(reachable).is(plating);
                            java.util.Set<BlockPos> ghosts = Ghosts.of(space, vessel).keySet();
                            int filled = bay.filled();
                            tidy(space, pos, deck);
                            helper.assertTrue(put && filled == 1, "the bay put back " + filled + ", the reachable place filled: " + put);
                            helper.assertTrue(ghosts.equals(java.util.Set.of(unplaceable, hanging)), "the ghosts left are " + ghosts);
                        })
                        .thenSucceed();
            });
        });
    }

    /**
     * A whole deck held with nothing to repair is counted once in 150 ticks, not every second (bay-idle-census); a plating broken off it then
     * is still found and put back, and the bay is done.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void anIdleHoldIsCountedRarelyAndStillFindsNewWork(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_528_008, 120, 8);
        ServerLevel space = TestPlayers.deepSpace(helper);
        Block plating = plating();
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> level.setBlock(top.east(), plating.defaultBlockState(), 3));
            helper.runAfterDelay(5, () -> {
                BlockPos ghost = plot(deck, 1, 0);
                RepairBayBlockEntity bay = bay(space, pos);
                chest(space, pos).setItem(0, new ItemStack(plating, 1));
                bay.energy().receiveEnergy(1_000, false);
                int[] idle = {-1};
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.HOLDING, "the bay does not hold the deck: " + bay.status()))
                        .thenIdle(150)
                        .thenExecute(() -> {
                            idle[0] = bay.doneLooks();
                            Ghosts.breakLeaving(space, ghost, false, null);
                        })
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.DONE, "the bay is not done: " + bay.status()
                                + ", " + BaysReadout.lines(space, Vec3.atCenterOf(pos))))
                        .thenExecute(() -> {
                            boolean put = space.getBlockState(ghost).is(plating);
                            tidy(space, pos, deck);
                            helper.assertTrue(idle[0] == 1, "the idle hold was counted " + idle[0] + " times in 150 ticks, not once");
                            helper.assertTrue(put, "the plating broken off during the hold was not put back");
                        })
                        .thenSucceed();
            });
        });
    }

    /**
     * Short of what the work takes, the bay says what, on use and to a computer: with nothing to hand the nearest work, a ghost, wants hull
     * plating; given that, it wants the 200 FE a block costs and takes nothing; given 200 FE it puts the ghost back and then wants Metallic
     * dust for the crack; given dust and energy it mends it and is done.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aBayShortOfABlockDustOrEnergySaysWhich(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_521_008, 120, 8);
        ServerLevel space = TestPlayers.deepSpace(helper);
        Block plating = plating();
        String platingId = BuiltInRegistries.ITEM.getKey(plating.asItem()).toString();
        RepairBayPeripheral lua = new RepairBayPeripheral();
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> {
                // The ghost nearest the bay (its lowest north-west corner), the crack furthest.
                level.setBlock(top.west().north(), plating.defaultBlockState(), 3);
                level.setBlock(top.east().south(), plating.defaultBlockState().setValue(BlockWearStage.STAGE, BlockWearStage.FAILING), 3);
            });
            helper.runAfterDelay(5, () -> {
                BlockPos ghost = plot(deck, -1, -1);
                BlockPos crack = plot(deck, 1, 1);
                Ghosts.breakLeaving(space, ghost, false, null);
                RepairBayBlockEntity bay = bay(space, pos);
                Object[] seen = new Object[6];
                // What its screen (bay-look) reads each time: what it lacks, as the update tag sends it, and a block's FE while it waits for power.
                String[] screen = new String[3];
                Runnable done = () -> tidy(space, pos, deck);
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.SHORT, "with nothing to hand the bay is " + bay.status()))
                        .thenExecute(() -> {
                            seen[0] = lua.getStatus(bay).get("lack");
                            seen[1] = key(bay.statusLine());
                            screen[0] = screen(space, bay);
                            chest(space, pos).setItem(0, new ItemStack(plating, 1));
                        })
                        .thenWaitUntil(() -> helper.assertTrue(bay.energyShort() > 0, "given the plating the bay is " + bay.status() + ", short of " + bay.lack()))
                        .thenIdle(5)
                        .thenExecute(() -> {
                            seen[2] = lua.getStatus(bay).get("lack");
                            seen[3] = chest(space, pos).getItem(0).getCount();
                            screen[1] = screen(space, bay);
                            bay.energy().receiveEnergy(200, false);
                        })
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.SHORT && bay.lack().isPresent() && bay.lack().get().dust(),
                                "given 200 FE the bay is " + bay.status() + ", short of " + bay.lack() + " and " + bay.energyShort() + " FE"))
                        .thenExecute(() -> {
                            seen[4] = lua.getStatus(bay).get("lack");
                            seen[5] = space.getBlockState(ghost).is(plating) + ", " + bay.energy().stored() + " FE";
                            screen[2] = screen(space, bay);
                            tank(space, pos).give(Map.of(DustKinds.METALLIC, 10f, DustKinds.SILICATE, 10f), false);
                            bay.energy().receiveEnergy(600, false);
                        })
                        .thenWaitUntil(() -> {
                            if (bay.status() != Status.DONE) {
                                helper.fail("given dust and energy the bay is " + bay.status() + ", short of " + bay.lack() + " and " + bay.energyShort() + " FE");
                            }
                        })
                        .thenExecute(() -> {
                            int crackStage = BlockWearStage.of(space.getBlockState(crack));
                            done.run();
                            helper.assertTrue(Map.of("item", platingId).equals(seen[0]) && "message.void_reclaimer.repair_bay.short_item".equals(seen[1]),
                                    "with nothing to hand the bay lacks " + seen[0] + " and says " + seen[1]);
                            helper.assertTrue(Map.of("energy", 200).equals(seen[2]) && Integer.valueOf(1).equals(seen[3]),
                                    "short of energy the bay lacks " + seen[2] + ", the chest holds " + seen[3]);
                            helper.assertTrue(Map.of("dust", DustKinds.METALLIC.toString()).equals(seen[4]), "short of dust the bay lacks " + seen[4]);
                            helper.assertTrue("true, 0 FE".equals(seen[5]), "given 200 FE the ghost was put back, and FE left: " + seen[5]);
                            helper.assertTrue(crackStage == BlockWearStage.WHOLE, "the crack was left at stage " + crackStage);
                            helper.assertTrue(java.util.Arrays.asList(screen).equals(List.of("item:" + platingId + ", 0 FE", ", 200 FE",
                                    "dust:" + DustKinds.METALLIC + ", 0 FE")), "the bay's screen read it lacks " + java.util.Arrays.toString(screen));
                        })
                        .thenSucceed();
            });
        });
    }

    /**
     * Nine ghosts, everything to hand: the bay puts back one block at a time, never two in a tick, and the ninth about 20 ticks after the
     * first (8 a second).
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theBayWorksEightBlocksASecond(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_522_008, 120, 8);
        ServerLevel space = TestPlayers.deepSpace(helper);
        Block plating = plating();
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> {
                for (BlockPos at : BlockPos.betweenClosed(top.offset(-1, 0, -1), top.offset(1, 0, 1))) {
                    level.setBlock(at, plating.defaultBlockState(), 3);
                }
            });
            helper.runAfterDelay(5, () -> {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        Ghosts.breakLeaving(space, plot(deck, dx, dz), false, null);
                    }
                }
                RepairBayBlockEntity bay = bay(space, pos);
                chest(space, pos).setItem(0, new ItemStack(plating, 9));
                bay.energy().receiveEnergy(4_000, false);
                long[] first = {-1};
                long[] ninth = {-1};
                int[] last = {0};
                int[] most = {0};
                helper.startSequence()
                        .thenWaitUntil(() -> {
                            int filled = bay.filled();
                            long now = space.getGameTime();
                            most[0] = Math.max(most[0], filled - last[0]);
                            last[0] = filled;
                            if (filled >= 1 && first[0] < 0) {
                                first[0] = now;
                            }
                            if (filled >= 9 && ninth[0] < 0) {
                                ninth[0] = now;
                            }
                            helper.assertTrue(filled >= 9, "the bay has put back " + filled + " of 9");
                        })
                        .thenExecute(() -> {
                            long span = ninth[0] - first[0];
                            tidy(space, pos, deck);
                            helper.assertTrue(most[0] == 1, "the bay put back " + most[0] + " blocks in one tick");
                            helper.assertTrue(span >= 19 && span <= 21, "the ninth block came " + span + " ticks after the first, not about 20");
                        })
                        .thenSucceed();
            });
        });
    }

    /**
     * The bay works round what it can't do and lets go only when nothing is left and every place was looked at:
     * - a ghost a player stands in is left while they stay, and a crack whose mend a mod refuses is left, its dust and energy given back,
     *   while the other ghost is put back (200 FE in all); both count as left;
     * - the player gone and the refusal lifted, both are done; but a ghost then kept where its place is not loaded (a plot chunk with no
     *   block near it, which Sable never makes) holds it;
     * - that ghost dropped, the bay is done and lets the deck go.
     */
    @GameTest(template = "empty", timeoutTicks = 800)
    public static void theBayLetsGoOnlyWhenNothingIsLeft(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_523_008, 120, 8);
        ServerLevel space = TestPlayers.deepSpace(helper);
        Block plating = plating();
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> {
                level.setBlock(top.west(), plating.defaultBlockState(), 3);
                level.setBlock(top.east(), plating.defaultBlockState(), 3);
                level.setBlock(top.south(), plating.defaultBlockState().setValue(BlockWearStage.STAGE, BlockWearStage.FAILING), 3);
            });
            helper.runAfterDelay(5, () -> {
                BlockPos stoodIn = plot(deck, -1, 0);
                BlockPos other = plot(deck, 1, 0);
                BlockPos refused = plot(deck, 0, 1);
                UUID vessel = deck.ship().getUniqueId();
                Ghosts.breakLeaving(space, stoodIn, false, null);
                Ghosts.breakLeaving(space, other, false, null);
                // A ghost's place 16 blocks on in the plot: a plot chunk Sable never made (no block within two of it), so never loaded;
                // the plot's own chunks are all loaded, so only the ghosts' places keep the deck held here. Left only once the first part
                // is over, so there every place is loaded and only what is left keeps the deck held.
                BlockPos unloaded = other.offset(0, 0, 16);
                boolean[] loadedBefore = new boolean[1];
                TestEventListeners.MEND_REFUSED.add(refused);
                Vec3 at = Ships.worldCentre(space, stoodIn);
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.x, at.y - 0.5, at.z);
                RepairBayBlockEntity bay = bay(space, pos);
                chest(space, pos).setItem(0, new ItemStack(plating, 2));
                DustSource dust = tank(space, pos);
                dust.give(Map.of(DustKinds.METALLIC, 10f, DustKinds.SILICATE, 10f), false);
                bay.energy().receiveEnergy(10_000, false);
                Runnable end = () -> {
                    TestEventListeners.MEND_REFUSED.remove(refused);
                    TestPlayers.remove(player);
                    tidy(space, pos, deck);
                };
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(space.getBlockState(other).is(plating) && bay.skipped() >= 1,
                                "the other ghost is not put back, or the refused crack not left: " + BaysReadout.lines(space, Vec3.atCenterOf(pos))))
                        .thenIdle(20)
                        .thenExecute(() -> {
                            String facts = String.format(Locale.ROOT, "stood in %s, refused at stage %d, %s, %d left, %d FE, %.3f Metallic, held %s",
                                    space.getBlockState(stoodIn), BlockWearStage.of(space.getBlockState(refused)), bay.status(), bay.left(),
                                    bay.energy().stored(), dust.held().get(DustKinds.METALLIC), BayHolds.isHeld(space, vessel));
                            boolean ok = space.getBlockState(stoodIn).isAir() && BlockWearStage.of(space.getBlockState(refused)) == BlockWearStage.FAILING
                                    && bay.status() == Status.WORKING && bay.left() == 2 && bay.energy().stored() == 9_800
                                    && Math.abs(dust.held().get(DustKinds.METALLIC) - 10f) < 1e-4f && BayHolds.isHeld(space, vessel);
                            if (!ok) {
                                end.run();
                                helper.fail("working round a player and a refusal: " + facts);
                            }
                            loadedBefore[0] = space.getChunkSource().getChunkNow(unloaded.getX() >> 4, unloaded.getZ() >> 4) != null;
                            Ghosts.leave(space, vessel, unloaded, plating.defaultBlockState());
                            TestPlayers.remove(player);
                            TestEventListeners.MEND_REFUSED.remove(refused);
                        })
                        .thenWaitUntil(() -> helper.assertTrue(space.getBlockState(stoodIn).is(plating)
                                && BlockWearStage.of(space.getBlockState(refused)) == BlockWearStage.WHOLE, "the player gone and the refusal lifted, "
                                + space.getBlockState(stoodIn) + " and stage " + BlockWearStage.of(space.getBlockState(refused))))
                        .thenIdle(45)
                        .thenExecute(() -> {
                            if (bay.status() == Status.DONE || !BayHolds.isHeld(space, vessel)) {
                                end.run();
                                helper.fail("with a ghost kept in a plot chunk not loaded the bay let go: " + bay.status());
                            }
                            Ghosts.fill(space, vessel, unloaded);
                        })
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.DONE, "with nothing left the bay is " + bay.status()))
                        .thenExecute(() -> {
                            boolean stepHolds = BayHolds.isHeld(space, vessel);
                            int stored = bay.energy().stored();
                            boolean loadedAfter = space.getChunkSource().getChunkNow(unloaded.getX() >> 4, unloaded.getZ() >> 4) != null;
                            end.run();
                            helper.assertTrue(!stepHolds, "the bay done still holds the deck");
                            helper.assertTrue(stored == 9_000, "two ghosts and three stages left " + stored + " FE of 10,000, not 9,000");
                            helper.assertTrue(!loadedBefore[0] && !loadedAfter, "the far ghost's chunk was loaded: before " + loadedBefore[0] + ", after " + loadedAfter);
                        })
                        .thenSucceed();
            });
        });
    }

    /**
     * An L-shaped deck wider than a chunk (two one-block arms 20 long, east and south, built onto a 3 x 3 deck after it was assembled) in a
     * bay round it: Sable makes a plot chunk at assembly for the whole box but later only within two blocks of a placed block, so the plot's
     * box now holds a corner chunk that does not exist and is never loaded. The bay puts back the deck's ghost and lets it go: only the
     * plot's own chunks, and its ghosts' places, must be loaded (review, 2026-12-19; it held such a vessel for good).
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void anLShapedVesselWithAnEmptyCornerChunkIsLetGoOnceRepaired(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_524_008, 120, 8);
        BlockPos min = pos.offset(-3, -2, -3);
        BlockPos max = pos.offset(23, 4, 23);
        ServerLevel space = TestPlayers.deepSpace(helper);
        Block plating = plating();
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            RepairBayGameTests.clear(space, min.offset(-1, 0, -1), max);
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> level.setBlock(top.west(), plating.defaultBlockState(), 3));
            helper.runAfterDelay(5, () -> {
                for (int i = 1; i <= 20; i++) {
                    space.setBlock(plot(deck, i, 0), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                    space.setBlock(plot(deck, 0, i), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                }
                BlockPos ghost = plot(deck, -1, 0);
                UUID vessel = deck.ship().getUniqueId();
                Ghosts.breakLeaving(space, ghost, false, null);
                BlockPos bayPos = min;
                space.setBlock(bayPos.west(), Blocks.AIR.defaultBlockState(), 3);
                space.setBlock(bayPos.west(), Blocks.CHEST.defaultBlockState(), 3);
                RepairBayBlockEntity bay = RepairBayGameTests.build(space, min, max, bayPos);
                ((ChestBlockEntity) space.getBlockEntity(bayPos.west())).setItem(0, new ItemStack(plating, 1));
                bay.energy().receiveEnergy(10_000, false);
                String[] corner = {null};
                Runnable end = () -> {
                    Ghosts.forget(space, vessel);
                    deck.remove(space);
                    RepairBayGameTests.clear(space, min.offset(-1, 0, -1), max);
                };
                helper.startSequence()
                        .thenIdle(1)
                        .thenExecute(() -> {
                            // A chunk of the plot's box with no chunk of the plot: what the old rule waited on for ever.
                            BoundingBox3ic box = deck.ship().getPlot().getBoundingBox();
                            StringBuilder seen = new StringBuilder("box " + box + ":");
                            for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
                                for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
                                    seen.append(' ').append(x).append(',').append(z).append(space.hasChunk(x, z) ? '+' : '-');
                                    if (!space.hasChunk(x, z)) {
                                        corner[0] = x + ", " + z;
                                    }
                                }
                            }
                            if (corner[0] == null) {
                                end.run();
                                helper.fail("the deck's plot box has no chunk that is not loaded, so the test proves nothing: " + seen);
                            }
                        })
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.DONE, "the L-shaped deck (its box's chunk " + corner[0]
                                + " never loaded) is not let go: " + bay.status() + ", " + BaysReadout.lines(space, Vec3.atCenterOf(pos))))
                        .thenExecute(() -> {
                            boolean put = space.getBlockState(ghost).is(plating);
                            boolean stepHolds = BayHolds.isHeld(space, vessel);
                            end.run();
                            helper.assertTrue(put, "the ghost was not put back");
                            helper.assertTrue(!stepHolds, "the bay done still holds the deck");
                        })
                        .thenSucceed();
            });
        });
    }

    /**
     * A deck repaired and let go leaves the box and comes back with nothing to repair: the bay holds it again and keeps it (status
     * {@code holding}), as it holds any undamaged vessel until it thrusts; the work done on the last hold does not count for this one.
     */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aRepairedVesselThatComesBackUndamagedIsHeldAgain(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_525_008, 120, 8);
        ServerLevel space = TestPlayers.deepSpace(helper);
        Block plating = plating();
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> level.setBlock(top.east(), plating.defaultBlockState(), 3));
            helper.runAfterDelay(5, () -> {
                Ghosts.breakLeaving(space, plot(deck, 1, 0), false, null);
                RepairBayBlockEntity bay = bay(space, pos);
                chest(space, pos).setItem(0, new ItemStack(plating, 1));
                bay.energy().receiveEnergy(1_000, false);
                UUID vessel = deck.ship().getUniqueId();
                Vector3d home = new Vector3d();
                Runnable end = () -> tidy(space, pos, deck);
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.DONE, "the deck was not repaired and let go: " + bay.status()))
                        .thenExecute(() -> {
                            home.set(deck.ship().logicalPose().position());
                            RigidBodyHandle.of(deck.ship()).teleport(new Vector3d(home).add(0, 9, 0), new Quaterniond());
                        })
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.FORMED, "the deck moved out, the bay reads " + bay.status()))
                        .thenExecute(() -> RigidBodyHandle.of(deck.ship()).teleport(new Vector3d(home), new Quaterniond()))
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.HOLDING, "the deck back, the bay reads " + bay.status()))
                        .thenIdle(60)
                        .thenExecute(() -> {
                            Status after = bay.status();
                            boolean stepHolds = BayHolds.isHeld(space, vessel);
                            end.run();
                            helper.assertTrue(after == Status.HOLDING && stepHolds, "three seconds on the bay reads " + after + ", holds " + stepHolds);
                        })
                        .thenSucceed();
            });
        });
    }
}
