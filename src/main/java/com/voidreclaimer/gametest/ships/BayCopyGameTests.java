package com.voidreclaimer.gametest.ships;

import com.simibubi.create.content.contraptions.piston.MechanicalPistonBlock;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.blockwear.Ghosts;
import com.voidreclaimer.debug.BaysReadout;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.station.BayCopies;
import com.voidreclaimer.station.BayCopy;
import com.voidreclaimer.station.DockingClampBlockEntity;
import com.voidreclaimer.station.RepairBayBlockEntity;
import com.voidreclaimer.station.StationAssembly;
import com.voidreclaimer.station.RepairBayBlockEntity.Status;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * A Repair Bay's copy of the vessel it holds (crash plan PR 9, bay-copy): taken when the bay takes hold of an undamaged vessel, taken again
 * after its builder changed it, dropped with the vessel; a piece that broke off comes back as ghosts on the next hold; a place already a
 * ghost keeps its own; and the copy outlives a restart. Each box stands well inside one chunk of the test's forced area.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BayCopyGameTests {
    private BayCopyGameTests() {}

    /** The deck's middle block, in its plot. */
    private static BlockPos middle(HeldDecks.Deck deck) {
        return BlockPos.containing(deck.top().x, deck.top().y - 0.5, deck.top().z);
    }

    /** A new Repair Bay at {@code min}: the old one's block goes first, so the hold is taken afresh, as a vessel flying in again. */
    private static RepairBayBlockEntity bay(ServerLevel space, BlockPos min, BlockPos max) {
        return RepairBayGameTests.build(space, min, max, min);
    }

    private static int count(ServerLevel space, ServerSubLevel ship) {
        return StationAssembly.blocksOf(space, ship).size();
    }

    /** The copy line the holding bay's use adds: its key and block count, or "none". */
    private static String copyPart(RepairBayBlockEntity bay) {
        for (Component part : bay.statusLine().getSiblings()) {
            if (part.getContents() instanceof TranslatableContents text && text.getKey().equals("message.void_reclaimer.repair_bay.copy")) {
                return "copy " + text.getArgs()[0];
            }
        }
        return "none";
    }

    /**
     * A deck with a chest of iron and a pane of glass on it, held clean: its copy is taken, every block, the chest without what it held; the
     * use line says so, and {@code debug bay}. A block its builder adds before the next hold is in the copy taken then. The deck removed for
     * good, its copy goes. A crack is damage: the copy is not taken again, and a block lost meanwhile comes back as a ghost.
     */
    @GameTest(template = "empty", timeoutTicks = 700)
    public static void aCleanHoldSavesTheVesselsCopyAndAChangedOneSavesItAgain(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_540_008, 120, 8);
        BlockPos min = pos.offset(-3, -2, -3);
        BlockPos max = pos.offset(3, 4, 3);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> {
                level.setBlock(top, Blocks.CHEST.defaultBlockState(), 3);
                ((ChestBlockEntity) level.getBlockEntity(top)).setItem(0, new ItemStack(Items.IRON_INGOT, 5));
                level.setBlock(top.east(), Blocks.GLASS.defaultBlockState(), 3);
                level.setBlock(top.south(), ModBlocks.GONDOLA_HULL.get().defaultBlockState(), 3);
            });
            UUID id = deck.ship().getUniqueId();
            BayCopies.forget(space, id);
            Ghosts.forget(space, id);
            BlockPos added = middle(deck).above().west();
            BlockPos hull = middle(deck).above().south();
            helper.runAfterDelay(5, () -> {
                RepairBayBlockEntity first = bay(space, min, max);
                long[] savedAt = new long[1];
                RepairBayBlockEntity[] second = new RepairBayBlockEntity[1];
                RepairBayBlockEntity[] third = new RepairBayBlockEntity[1];
                Runnable tidy = () -> {
                    Ghosts.forget(space, id);
                    if (!deck.ship().isRemoved()) {
                        deck.remove(space);
                    }
                    RepairBayGameTests.clear(space, min, max);
                };
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(first.status() == Status.HOLDING, "the bay does not hold the deck: " + first.status()))
                        .thenExecute(() -> {
                            Optional<BayCopy> copy = BayCopies.of(space, id);
                            int blocks = count(space, deck.ship());
                            List<String> lines = BaysReadout.lines(space, Vec3.atCenterOf(pos));
                            String use = copyPart(first);
                            // Its screen (bay-look) reads the same count.
                            String screen = "copy " + com.voidreclaimer.station.RepairBayMenu.sent(first).work().copy();
                            List<String> extra = new ArrayList<>();
                            copy.ifPresent(kept -> kept.palette().forEach(state -> state.getAllKeys().stream()
                                    .filter(key -> !key.equals("Name") && !key.equals("Properties")).forEach(extra::add)));
                            boolean chest = copy.isPresent() && copy.get().palette().stream().anyMatch(state -> state.getString("Name").equals("minecraft:chest"));
                            String facts = "copy " + copy + ", the deck's blocks " + blocks + ", did " + first.copied() + ", use " + use + ", screen " + screen + ", debug " + lines;
                            if (copy.isEmpty() || copy.get().size() != 12 || blocks != 12 || !chest || !extra.isEmpty()
                                    || first.copied() == null || first.copied().kind() != BayCopies.Kind.SAVED || !use.equals("copy 12") || !screen.equals("copy 12")
                                    || lines.stream().noneMatch(line -> line.contains("Copy: 12 blocks"))) {
                                tidy.run();
                                helper.fail("a clean hold did not keep the whole deck, its chest bare (" + extra + "): " + facts);
                            }
                            savedAt[0] = copy.get().savedAt();
                            // The builder adds a block before the deck flies in again.
                            space.setBlock(added, Blocks.GLASS.defaultBlockState(), 3);
                        })
                        .thenIdle(2)
                        .thenExecute(() -> second[0] = bay(space, min, max))
                        .thenWaitUntil(() -> helper.assertTrue(second[0].status() == Status.HOLDING, "the new bay does not hold the deck: " + second[0].status()))
                        .thenExecute(() -> {
                            Optional<BayCopy> copy = BayCopies.of(space, id);
                            if (copy.isEmpty() || copy.get().size() != 13 || copy.get().savedAt() <= savedAt[0]) {
                                tidy.run();
                                helper.fail("a changed deck held clean again did not save its copy again: " + copy + " (first saved at " + savedAt[0] + ")");
                            }
                            savedAt[0] = copy.get().savedAt();
                            // Then a crack in the hull, and the added glass gone with no ghost of its own: the crack is damage, so the
                            // copy is not taken again over the loss, and the glass comes back as a ghost.
                            space.setBlock(hull, space.getBlockState(hull).setValue(BlockWearStage.STAGE, BlockWearStage.WORN), 3);
                            space.setBlock(added, Blocks.AIR.defaultBlockState(), 3);
                        })
                        .thenIdle(2)
                        .thenExecute(() -> third[0] = bay(space, min, max))
                        .thenWaitUntil(() -> helper.assertTrue(third[0].status() == Status.HOLDING, "the third bay does not hold the deck: " + third[0].status()))
                        .thenExecute(() -> {
                            Optional<BayCopy> copy = BayCopies.of(space, id);
                            Map<BlockPos, CompoundTag> ghosts = Ghosts.raw(space, id);
                            if (copy.isEmpty() || copy.get().size() != 13 || copy.get().savedAt() != savedAt[0] || ghosts.size() != 1
                                    || !ghosts.containsKey(added) || !ghosts.get(added).getString("Name").equals("minecraft:glass")) {
                                tidy.run();
                                helper.fail("a cracked deck's lost glass did not come back as a ghost from the copy kept: copy " + copy + ", ghosts " + ghosts
                                        + ", did " + third[0].copied());
                            }
                            deck.remove(space);
                        })
                        .thenIdle(2)
                        .thenExecute(() -> {
                            Optional<BayCopy> copy = BayCopies.of(space, id);
                            tidy.run();
                            helper.assertTrue(copy.isEmpty(), "the copy of a deck removed for good is kept: " + copy);
                        })
                        .thenSucceed();
            });
        });
    }

    /**
     * A deck with an arm held clean, then the arm's end cut off as a vessel of its own and its root broken (a ghost); the end is taken away
     * (the default of n1218k-q-bay-copy-pieces leaves it be; here it would crowd the bay). The next hold marks the end's two blocks from the
     * copy as ghosts beside the root's, all three standing, and the copy is kept as it was.
     */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aPieceBrokenOffComesBackAsGhostsOnTheNextHold(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_541_008, 120, 8);
        BlockPos min = pos.offset(-4, -2, -3);
        BlockPos max = pos.offset(4, 4, 3);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> {
                BlockPos root = top.below().east(2);
                level.setBlock(root, Blocks.IRON_BLOCK.defaultBlockState(), 3);
                level.setBlock(root.east(), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                level.setBlock(root.east().above(), Blocks.IRON_BLOCK.defaultBlockState(), 3);
            });
            UUID id = deck.ship().getUniqueId();
            BayCopies.forget(space, id);
            Ghosts.forget(space, id);
            BlockPos root = middle(deck).east(2);
            List<BlockPos> end = List.of(root.east(), root.east().above());
            helper.runAfterDelay(5, () -> {
                RepairBayBlockEntity first = bay(space, min, max);
                long[] savedAt = new long[1];
                RepairBayBlockEntity[] second = new RepairBayBlockEntity[1];
                Runnable tidy = () -> {
                    Ghosts.forget(space, id);
                    HeldDecks.removeShipsNear(space, pos, 12);
                    RepairBayGameTests.clear(space, min, max);
                };
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(first.status() == Status.HOLDING, "the bay does not hold the deck: " + first.status()))
                        .thenExecute(() -> {
                            Optional<BayCopy> copy = BayCopies.of(space, id);
                            if (copy.isEmpty() || copy.get().size() != 12) {
                                tidy.run();
                                helper.fail("the clean deck's copy is " + copy);
                            }
                            savedAt[0] = copy.get().savedAt();
                            // The end is cut out as a vessel of its own first, then the root is broken: breaking the root first would
                            // have Sable split the arm off by itself, and Sable keeps the id on whichever part it likes (measured
                            // 2026-11-19), so the deck might be the piece. Cut this way the deck keeps it every run.
                            SubLevelAssemblyHelper.assembleBlocks(space, end.get(0), end, new BoundingBox3i(end.get(0), end.get(1)));
                            Ghosts.breakLeaving(space, root, false, null);
                        })
                        .thenIdle(3)
                        .thenExecute(() -> {
                            for (ServerSubLevel ship : HeldDecks.shipsNear(space, pos, 12)) {
                                if (!ship.getUniqueId().equals(id)) {
                                    SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                                }
                            }
                            boolean gone = end.stream().allMatch(at -> space.getBlockState(at).isAir());
                            Map<BlockPos, CompoundTag> ghosts = Ghosts.raw(space, id);
                            if (deck.ship().isRemoved() || !gone || !ghosts.keySet().equals(java.util.Set.of(root))) {
                                tidy.run();
                                helper.fail("the arm did not break off as set up: deck removed " + deck.ship().isRemoved() + ", end gone " + gone + ", ghosts " + ghosts);
                            }
                            second[0] = bay(space, min, max);
                        })
                        .thenWaitUntil(() -> helper.assertTrue(second[0].status() == Status.HOLDING, "the new bay does not hold the deck: " + second[0].status()))
                        .thenExecute(() -> {
                            Map<BlockPos, CompoundTag> ghosts = new LinkedHashMap<>(Ghosts.raw(space, id));
                            Map<BlockPos, ?> standing = Ghosts.of(space, id);
                            Optional<BayCopy> copy = BayCopies.of(space, id);
                            BayCopies.Outcome did = second[0].copied();
                            tidy.run();
                            String facts = "ghosts " + ghosts + ", standing " + standing.keySet() + ", copy " + copy + ", did " + did;
                            helper.assertTrue(ghosts.size() == 3 && ghosts.keySet().containsAll(end) && ghosts.containsKey(root),
                                    "the end that broke off did not come back as ghosts: " + facts);
                            helper.assertTrue(end.stream().allMatch(at -> ghosts.get(at).getString("Name").equals("minecraft:iron_block")),
                                    "the end's ghosts are not its blocks: " + facts);
                            helper.assertTrue(standing.size() == 3, "the end's ghosts do not all stand: " + facts);
                            helper.assertTrue(did != null && did.kind() == BayCopies.Kind.MARKED && did.blocks() == 2, "the hold did not say it marked two: " + facts);
                            helper.assertTrue(copy.isPresent() && copy.get().size() == 12 && copy.get().savedAt() == savedAt[0] && !copy.get().owed(),
                                    "a damaged hold changed the copy: " + facts);
                        })
                        .thenSucceed();
            });
        });
    }

    /**
     * A deck with a sign that reads "VR" (its block given an id, an attachment) and a chest holding a diamond: the clean hold copies the
     * sign's data, with no attachments, and nothing of the chest's. Both are taken off with no ghost and a corner broken; the next look marks
     * them from the copy, the sign's ghost carrying its data and the chest's none, and the sign put back in its ghost reads "VR" again
     * while the chest put back is empty (bay-copy-saved).
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aCopyPutsBackWhatABlockHeldButNoItems(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_550_008, 120, 8);
        BlockPos min = pos.offset(-4, -2, -3);
        BlockPos max = pos.offset(4, 4, 3);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> {
                level.setBlock(top, Blocks.OAK_SIGN.defaultBlockState(), 3);
                level.setBlock(top.north(), Blocks.CHEST.defaultBlockState(), 3);
                level.setBlock(top.south(), Blocks.LECTERN.defaultBlockState(), 3);
                level.setBlock(top.west(), com.voidreclaimer.registry.ModBlocks.COVER_FRAMES.get("cover_frame").block().get().defaultBlockState(), 3);
            });
            UUID id = deck.ship().getUniqueId();
            BayCopies.forget(space, id);
            Ghosts.forget(space, id);
            BlockPos sign = middle(deck).above();
            BlockPos chest = sign.north();
            // A lectern holds its book outside any Container and is not in Create's safe data, so only the safe-data rule keeps the book out.
            BlockPos lectern = sign.south();
            BlockPos corner = middle(deck).south().east();
            // A Cover Frame keeps its look as the safe part of its data, which it writes with no id.
            BlockPos frame = sign.west();
            helper.runAfterDelay(5, () -> {
                Runnable tidy = () -> {
                    Ghosts.forget(space, id);
                    BayCopies.forget(space, id);
                    HeldDecks.removeShipsNear(space, pos, 12);
                    RepairBayGameTests.clear(space, min, max);
                };
                CoverFrameGameTests.at(space, frame).cover(Blocks.GLASS.defaultBlockState(), new ItemStack(Items.GLASS));
                if (!(space.getBlockEntity(sign) instanceof net.minecraft.world.level.block.entity.SignBlockEntity signs)
                        || !(space.getBlockEntity(chest) instanceof ChestBlockEntity chests)) {
                    tidy.run();
                    helper.fail("the deck has no sign or chest at " + sign + ", " + chest);
                    return;
                }
                signs.setText(new net.minecraft.world.level.block.entity.SignText().setMessage(0, Component.literal("VR")), true);
                signs.setData(com.voidreclaimer.registry.ModAttachments.BLOCK_ID, new UUID(0xB10CL, 0x1DL));
                chests.setItem(0, new ItemStack(Items.DIAMOND));
                net.minecraft.world.level.block.LecternBlock.tryPlaceBook(null, space, lectern, space.getBlockState(lectern), new ItemStack(Items.WRITABLE_BOOK));
                RepairBayBlockEntity bay = bay(space, min, max);
                Object[] seen = new Object[6];
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.HOLDING, "the bay does not hold the deck: " + bay.status()))
                        .thenExecute(() -> {
                            BayCopy copy = BayCopies.of(space, id).orElse(null);
                            seen[0] = copy == null ? null : copy.data().get(sign.asLong());
                            seen[1] = copy == null ? "no copy" : copy.data().containsKey(chest.asLong());
                            seen[4] = copy == null ? "no copy" : (space.getBlockEntity(lectern) instanceof net.minecraft.world.level.block.entity.LecternBlockEntity
                                    books && books.hasBook()) + " " + copy.data().containsKey(lectern.asLong());
                            BlockState signState = space.getBlockState(sign);
                            BlockState chestState = space.getBlockState(chest);
                            chests.clearContent();
                            space.setBlock(sign, Blocks.AIR.defaultBlockState(), 3);
                            space.setBlock(chest, Blocks.AIR.defaultBlockState(), 3);
                            CoverFrameGameTests.at(space, frame).clearContent();
                            space.setBlock(frame, Blocks.AIR.defaultBlockState(), 3);
                            Ghosts.breakLeaving(space, corner, false, null);
                            BayCopies.taken(space, deck.ship());
                            Map<BlockPos, CompoundTag> ghosts = Ghosts.raw(space, id);
                            seen[2] = (ghosts.containsKey(sign) && ghosts.get(sign).contains(Ghosts.BLOCK_DATA)) + " "
                                    + (ghosts.containsKey(chest) && !ghosts.get(chest).contains(Ghosts.BLOCK_DATA));
                            // Put back as a repair puts a ghost back, paid from a supply chest beside a pad in the world.
                            BlockPos pad = min.offset(-3, 0, 0);
                            space.setBlock(pad, Blocks.STONE.defaultBlockState(), 3);
                            space.setBlock(pad.above(), Blocks.CHEST.defaultBlockState(), 3);
                            if (space.getBlockEntity(pad.above()) instanceof ChestBlockEntity supply) {
                                supply.setItem(0, new ItemStack(signState.getBlock().asItem()));
                                supply.setItem(1, new ItemStack(chestState.getBlock().asItem()));
                                supply.setItem(2, new ItemStack(com.voidreclaimer.registry.ModBlocks.COVER_FRAMES.get("cover_frame").block().get()));
                                supply.setItem(3, new ItemStack(Items.GLASS));
                            }
                            // Refused by another mod first: the frame and its glass go back to the storage, and none is made of nothing.
                            com.voidreclaimer.gametest.TestEventListeners.REFUSED_PLACES.add(frame);
                            boolean refused = !com.voidreclaimer.helper.RepairWork.fill(space, pad, frame, null);
                            com.voidreclaimer.gametest.TestEventListeners.REFUSED_PLACES.remove(frame);
                            int glass = space.getBlockEntity(pad.above()) instanceof ChestBlockEntity supply ? supply.countItem(Items.GLASS) : -1;
                            int loose = space.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(12),
                                    e -> e.getItem().is(Items.GLASS)).size();
                            com.voidreclaimer.helper.RepairWork.fill(space, pad, frame, null);
                            seen[5] = refused + " " + glass + " " + loose + " " + com.voidreclaimer.hull.CoverFrame.coverAt(space, frame);
                            if (space.getBlockEntity(frame) instanceof com.voidreclaimer.hull.CoverFrameBlockEntity back) {
                                back.clearContent();
                            }
                            boolean filled = com.voidreclaimer.helper.RepairWork.fill(space, pad, sign, null)
                                    && com.voidreclaimer.helper.RepairWork.fill(space, pad, chest, null);
                            space.setBlock(pad.above(), Blocks.AIR.defaultBlockState(), 3);
                            space.setBlock(pad, Blocks.AIR.defaultBlockState(), 3);
                            seen[2] = seen[2] + " " + filled;
                            String text = space.getBlockEntity(sign) instanceof net.minecraft.world.level.block.entity.SignBlockEntity back
                                    ? back.getFrontText().getMessage(0, false).getString() : "no sign";
                            String items = space.getBlockEntity(chest) instanceof ChestBlockEntity back ? String.valueOf(back.isEmpty()) : "no chest";
                            seen[3] = text + " / chest empty " + items;
                        })
                        .thenExecute(() -> {
                            tidy.run();
                            CompoundTag signData = (CompoundTag) seen[0];
                            String facts = "sign data " + signData + ", chest copied " + seen[1] + ", ghosts " + seen[2] + ", put back " + seen[3] + ", lectern (has a book, copied) " + seen[4];
                            helper.assertTrue(signData != null && signData.toString().contains("VR"), "the copy kept nothing of the sign: " + facts);
                            helper.assertTrue(!signData.contains("neoforge:attachments"), "the copy kept the sign's attachments: " + facts);
                            helper.assertTrue(Boolean.FALSE.equals(seen[1]), "the copy kept data of a chest: " + facts);
                            helper.assertTrue("true false".equals(seen[4]), "the copy kept a lectern's data, its book: " + facts);
                            helper.assertTrue("true true true".equals(seen[2]), "the ghosts (sign with data, chest without, both filled) read: " + facts);
                            helper.assertTrue("VR / chest empty true".equals(seen[3]), "put back, the sign and chest read: " + facts);
                            helper.assertTrue(("true 1 0 " + Blocks.GLASS.defaultBlockState()).equals(seen[5]),
                                    "the covered frame (refused, glass back in the storage, glass loose, put back in) reads: " + seen[5]);
                        })
                        .thenSucceed();
            });
        });
    }

    /**
     * A deck with a bearing and an iron block on it. Held damaged while the bearing turns the block, the hold marks no ghost where the block
     * was: a repair would build a second one there. Held clean while it turns, the copy keeps the block; and once the bearing has set it
     * down and it is lost, the next damaged hold does mark it.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBlockABearingTurnsIsNeitherLostNorForgotten(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_552_008, 120, 8);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> {
                level.setBlock(top, com.simibubi.create.AllBlocks.MECHANICAL_BEARING.getDefaultState()
                        .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, net.minecraft.core.Direction.UP), 3);
                level.setBlock(top.above(), Blocks.IRON_BLOCK.defaultBlockState(), 3);
            });
            UUID id = deck.ship().getUniqueId();
            BayCopies.forget(space, id);
            Ghosts.forget(space, id);
            BlockPos bearing = middle(deck).above();
            BlockPos turned = bearing.above();
            BlockPos corner = middle(deck).south().east();
            BlockState whole = space.getBlockState(corner);
            helper.runAfterDelay(5, () -> {
                List<String> seen = new ArrayList<>();
                try {
                    var machine = (com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity) space.getBlockEntity(bearing);
                    seen.add("clean " + BayCopies.taken(space, deck.ship()));
                    machine.assemble();
                    seen.add("turning " + space.getBlockState(turned).isAir());
                    Ghosts.breakLeaving(space, corner, false, null);
                    seen.add("hurt " + BayCopies.taken(space, deck.ship()) + " " + Ghosts.raw(space, id).keySet().equals(java.util.Set.of(corner)));
                    seen.add("moving " + BayCopies.diff(space, deck.ship()).map(BayCopies.Diff::moving).orElse(-1));
                    Ghosts.forget(space, id);
                    space.setBlock(corner, whole, 3);
                    seen.add("mended " + BayCopies.taken(space, deck.ship()));
                    machine.disassemble();
                    seen.add("down " + space.getBlockState(turned).is(Blocks.IRON_BLOCK));
                    space.setBlock(turned, Blocks.AIR.defaultBlockState(), 3);
                    Ghosts.breakLeaving(space, corner, false, null);
                    seen.add("lost " + BayCopies.taken(space, deck.ship()) + " " + Ghosts.raw(space, id).containsKey(turned));
                } finally {
                    Ghosts.forget(space, id);
                    BayCopies.forget(space, id);
                    deck.remove(space);
                }
                List<String> wanted = List.of("clean " + new BayCopies.Outcome(BayCopies.Kind.SAVED, 11), "turning true",
                        "hurt " + new BayCopies.Outcome(BayCopies.Kind.MARKED, 0) + " true", "moving 1",
                        "mended " + new BayCopies.Outcome(BayCopies.Kind.SAVED, 11), "down true",
                        "lost " + new BayCopies.Outcome(BayCopies.Kind.MARKED, 1) + " true");
                helper.assertTrue(seen.equals(wanted), "the turning block's holds read " + seen + ", not " + wanted);
                helper.succeed();
            });
        });
    }

    /**
     * The same of a piston that is taken up a block out, which names its blocks as if it were in: held damaged as it starts to pull them back,
     * the hold marks no ghost where its head and its load were, and once they are down again and the load is lost, it does.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void whatAPistonTakenUpOutMovesIsNeitherLostNorForgotten(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_552_208, 120, 8);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            // It lies along the deck: its pole needs the cell behind it free to be pulled in.
            var facing = net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> {
                level.setBlock(top, com.simibubi.create.AllBlocks.STICKY_MECHANICAL_PISTON.getDefaultState().setValue(facing, net.minecraft.core.Direction.EAST)
                        .setValue(MechanicalPistonBlock.STATE, MechanicalPistonBlock.PistonState.EXTENDED), 3);
                level.setBlock(top.east(), com.simibubi.create.AllBlocks.MECHANICAL_PISTON_HEAD.getDefaultState().setValue(facing, net.minecraft.core.Direction.EAST)
                        .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.PISTON_TYPE,
                                net.minecraft.world.level.block.state.properties.PistonType.STICKY), 3);
                level.setBlock(top.east(2), Blocks.IRON_BLOCK.defaultBlockState(), 3);
            });
            UUID id = deck.ship().getUniqueId();
            BayCopies.forget(space, id);
            Ghosts.forget(space, id);
            BlockPos piston = middle(deck).above();
            BlockPos load = piston.east(2);
            BlockPos corner = middle(deck).south().east();
            BlockState whole = space.getBlockState(corner);
            helper.runAfterDelay(5, () -> {
                List<String> seen = new ArrayList<>();
                try {
                    var machine = (com.simibubi.create.content.contraptions.piston.MechanicalPistonBlockEntity) space.getBlockEntity(piston);
                    seen.add("clean " + BayCopies.taken(space, deck.ship()));
                    // Set down by hand it does not know it stands a block out, and would not be pulled in.
                    machine.offset = 1;
                    machine.setSpeed(32);
                    machine.assemble();
                    machine.setSpeed(0);
                    seen.add("pulling " + space.getBlockState(load).isAir());
                    Ghosts.breakLeaving(space, corner, false, null);
                    seen.add("hurt " + BayCopies.taken(space, deck.ship()) + " " + Ghosts.raw(space, id).keySet().equals(java.util.Set.of(corner)));
                    seen.add("moving " + BayCopies.diff(space, deck.ship()).map(BayCopies.Diff::moving).orElse(-1));
                    Ghosts.forget(space, id);
                    space.setBlock(corner, whole, 3);
                    seen.add("mended " + BayCopies.taken(space, deck.ship()));
                    machine.disassemble();
                    seen.add("down " + space.getBlockState(load).is(Blocks.IRON_BLOCK));
                    space.setBlock(load, Blocks.AIR.defaultBlockState(), 3);
                    Ghosts.breakLeaving(space, corner, false, null);
                    seen.add("lost " + BayCopies.taken(space, deck.ship()) + " " + Ghosts.raw(space, id).containsKey(load));
                } catch (com.simibubi.create.content.contraptions.AssemblyException e) {
                    seen.add("can't start: " + e.component.getString());
                } finally {
                    Ghosts.forget(space, id);
                    BayCopies.forget(space, id);
                    deck.remove(space);
                }
                List<String> wanted = List.of("clean " + new BayCopies.Outcome(BayCopies.Kind.SAVED, 12), "pulling true",
                        "hurt " + new BayCopies.Outcome(BayCopies.Kind.MARKED, 0) + " true", "moving 2",
                        "mended " + new BayCopies.Outcome(BayCopies.Kind.SAVED, 12), "down true",
                        "lost " + new BayCopies.Outcome(BayCopies.Kind.MARKED, 1) + " true");
                helper.assertTrue(seen.equals(wanted), "the pulled load's holds read " + seen + ", not " + wanted);
                helper.succeed();
            });
        });
    }

    /**
     * A deck with a piston's door aboard is held clean, the door goes the other way and is set down there, and a corner breaks: the next hold
     * marks nothing more, as the copy went with the door, block for block and state for state ({@code stale}: the copy's places that the vessel
     * holds something else in). Then the door's last block is lost, and is marked where it stood last. With {@code blocked} that block finds
     * its cell taken and is lost as the door is set down.
     *
     * @param out whether the door starts pulled in and goes out, or starts out and is pulled in
     */
    private static void aDoorThatMovedBetweenHolds(GameTestHelper helper, BlockPos pos, boolean out, boolean blocked) {
        var facing = net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;
        var east = net.minecraft.core.Direction.EAST;
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> {
                level.setBlock(top, com.simibubi.create.AllBlocks.STICKY_MECHANICAL_PISTON.getDefaultState().setValue(facing, east)
                        .setValue(MechanicalPistonBlock.STATE, out ? MechanicalPistonBlock.PistonState.RETRACTED : MechanicalPistonBlock.PistonState.EXTENDED), 3);
                if (out) {
                    // Two blocks in a row, so the second lands beyond the cell the first one takes from it.
                    level.setBlock(top.west(), com.simibubi.create.AllBlocks.PISTON_EXTENSION_POLE.getDefaultState().setValue(facing, east), 3);
                    level.setBlock(top.east(), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                    level.setBlock(top.east(2), Blocks.GLASS.defaultBlockState(), 3);
                } else {
                    level.setBlock(top.east(), com.simibubi.create.AllBlocks.MECHANICAL_PISTON_HEAD.getDefaultState().setValue(facing, east)
                            .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.PISTON_TYPE,
                                    net.minecraft.world.level.block.state.properties.PistonType.STICKY), 3);
                    level.setBlock(top.east(2), Blocks.GLASS.defaultBlockState(), 3);
                }
            });
            UUID id = deck.ship().getUniqueId();
            BayCopies.forget(space, id);
            Ghosts.forget(space, id);
            BlockPos piston = middle(deck).above();
            BlockPos last = out ? piston.east(3) : piston.east();
            BlockPos corner = middle(deck).south().east();
            helper.runAfterDelay(5, () -> {
                List<String> seen = new ArrayList<>();
                try {
                    var machine = (com.simibubi.create.content.contraptions.piston.MechanicalPistonBlockEntity) space.getBlockEntity(piston);
                    seen.add("clean " + BayCopies.taken(space, deck.ship()));
                    machine.offset = out ? 0 : 1;
                    machine.setSpeed(out ? -32 : 32);
                    machine.assemble();
                    machine.setSpeed(0);
                    seen.add("moving " + BayCopies.diff(space, deck.ship()).map(BayCopies.Diff::moving).orElse(-1));
                    if (blocked) {
                        space.setBlock(last, Blocks.BEDROCK.defaultBlockState(), 3);
                    }
                    machine.offset = out ? 1 : 0;
                    machine.disassemble();
                    if (blocked) {
                        space.setBlock(last, Blocks.AIR.defaultBlockState(), 3);
                    }
                    seen.add("down " + space.getBlockState(last).is(Blocks.GLASS));
                    seen.add("stale " + stale(space, id).stream().map(cell -> cell.subtract(last).toShortString()).toList());
                    Ghosts.breakLeaving(space, corner, false, null);
                    if (!blocked) {
                        seen.add("hurt " + BayCopies.taken(space, deck.ship()) + " " + Ghosts.raw(space, id).keySet().equals(java.util.Set.of(corner)));
                        space.setBlock(last, Blocks.AIR.defaultBlockState(), 3);
                    }
                    seen.add("lost " + BayCopies.taken(space, deck.ship()) + " " + Ghosts.raw(space, id).keySet().equals(java.util.Set.of(corner, last)));
                } catch (com.simibubi.create.content.contraptions.AssemblyException e) {
                    seen.add("can't start: " + e.component.getString());
                } finally {
                    Ghosts.forget(space, id);
                    BayCopies.forget(space, id);
                    deck.remove(space);
                }
                List<String> wanted = new ArrayList<>(List.of("clean " + new BayCopies.Outcome(BayCopies.Kind.SAVED, out ? 13 : 12), "moving " + (out ? 3 : 2),
                        "down " + !blocked, "stale " + (blocked ? "[0, 0, 0]" : "[]")));
                if (!blocked) {
                    wanted.add("hurt " + new BayCopies.Outcome(BayCopies.Kind.MARKED, 0) + " true");
                }
                wanted.add("lost " + new BayCopies.Outcome(BayCopies.Kind.MARKED, 1) + " true");
                helper.assertTrue(seen.equals(wanted), "the door's holds read " + seen + ", not " + wanted);
                helper.succeed();
            });
        });
    }

    /** Moves the piston's door at {@code piston} out or in by one block, at once. */
    private static void slide(ServerLevel space, BlockPos piston, boolean out) throws com.simibubi.create.content.contraptions.AssemblyException {
        var machine = (com.simibubi.create.content.contraptions.piston.MechanicalPistonBlockEntity) space.getBlockEntity(piston);
        machine.offset = out ? 0 : 1;
        machine.setSpeed(out ? -32 : 32);
        machine.assemble();
        machine.setSpeed(0);
        machine.offset = out ? 1 : 0;
        machine.disassemble();
    }

    /**
     * A sticky piston holds its door, one glass block, closed as the deck is held clean. The hull block beside the doorway is lost, the door
     * opens, its glass is lost there, and the piston comes back without it: the next hold marks the glass in the doorway where it belongs and
     * the hull block where it was, and nothing where the glass was lost. With the ghosts filled the ship is whole again: one glass, not two.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDoorsBlockLostWhileItIsOpenComesHomeWithTheDoor(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_932_000, 120, 8);
        var facing = net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;
        var east = net.minecraft.core.Direction.EAST;
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> {
                level.setBlock(top, com.simibubi.create.AllBlocks.STICKY_MECHANICAL_PISTON.getDefaultState().setValue(facing, east)
                        .setValue(MechanicalPistonBlock.STATE, MechanicalPistonBlock.PistonState.EXTENDED), 3);
                level.setBlock(top.east(), com.simibubi.create.AllBlocks.MECHANICAL_PISTON_HEAD.getDefaultState().setValue(facing, east)
                        .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.PISTON_TYPE,
                                net.minecraft.world.level.block.state.properties.PistonType.STICKY), 3);
                level.setBlock(top.east(2), Blocks.GLASS.defaultBlockState(), 3);
                level.setBlock(top.east(2).south().below(), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                level.setBlock(top.east(2).south(), Blocks.IRON_BLOCK.defaultBlockState(), 3);
            });
            UUID id = deck.ship().getUniqueId();
            BayCopies.forget(space, id);
            Ghosts.forget(space, id);
            BlockPos piston = middle(deck).above();
            BlockPos open = piston.east();
            BlockPos closed = piston.east(2);
            BlockPos frame = closed.south();
            BlockPos corner = middle(deck).north().west();
            helper.runAfterDelay(5, () -> {
                List<String> seen = new ArrayList<>();
                try {
                    seen.add("clean " + BayCopies.taken(space, deck.ship()));
                    space.setBlock(frame, Blocks.AIR.defaultBlockState(), 3);
                    slide(space, piston, false);
                    // Asked now: a hole that went along with the door would be back by the time it closes.
                    seen.add("open " + space.getBlockState(open).is(Blocks.GLASS) + " " + stale(space, id).equals(List.of(frame)));
                    space.setBlock(open, Blocks.AIR.defaultBlockState(), 3);
                    slide(space, piston, true);
                    Ghosts.breakLeaving(space, corner, false, null);
                    seen.add("hurt " + BayCopies.taken(space, deck.ship()));
                    var ghosts = Ghosts.raw(space, id);
                    seen.add("marked " + ghosts.keySet().equals(java.util.Set.of(corner, closed, frame)) + " "
                            + (ghosts.containsKey(closed) ? ghosts.get(closed).getString("Name") : "no door"));
                    List.copyOf(ghosts.keySet()).forEach(at -> Ghosts.fillable(space, at).ifPresent(state -> {
                        space.setBlock(at, state, 3);
                        Ghosts.fill(space, id, at);
                    }));
                    seen.add("whole " + space.getBlockState(closed).is(Blocks.GLASS) + " " + stale(space, id).size());
                    seen.add("again " + BayCopies.taken(space, deck.ship()));
                } catch (com.simibubi.create.content.contraptions.AssemblyException e) {
                    seen.add("can't start: " + e.component.getString());
                } finally {
                    Ghosts.forget(space, id);
                    BayCopies.forget(space, id);
                    deck.remove(space);
                }
                List<String> wanted = List.of("clean " + new BayCopies.Outcome(BayCopies.Kind.SAVED, 14), "open true true",
                        "hurt " + new BayCopies.Outcome(BayCopies.Kind.MARKED, 2), "marked true minecraft:glass", "whole true 0",
                        "again " + new BayCopies.Outcome(BayCopies.Kind.SAVED, 14));
                helper.assertTrue(seen.equals(wanted), "the door's holds read " + seen + ", not " + wanted);
                helper.succeed();
            });
        });
    }

    /**
     * Two blocks a sticky piston pushed out are lost out there, and it goes back in: the one at its head would have come back with it, and is in the
     * copy at home; the one beyond comes back only when the two were {@code glued}, and else stays where it would have been left.
     */
    private static void whatAPistonPushedOutAndLost(GameTestHelper helper, BlockPos pos, boolean glued) {
        var facing = net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;
        var east = net.minecraft.core.Direction.EAST;
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> {
                level.setBlock(top, com.simibubi.create.AllBlocks.STICKY_MECHANICAL_PISTON.getDefaultState().setValue(facing, east), 3);
                level.setBlock(top.west(), com.simibubi.create.AllBlocks.PISTON_EXTENSION_POLE.getDefaultState().setValue(facing, east), 3);
                level.setBlock(top.east(), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                level.setBlock(top.east(2), Blocks.GLASS.defaultBlockState(), 3);
            });
            UUID id = deck.ship().getUniqueId();
            BayCopies.forget(space, id);
            BlockPos piston = middle(deck).above();
            helper.runAfterDelay(5, () -> {
                List<String> seen = new ArrayList<>();
                try {
                    if (glued) {
                        space.addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(space,
                                new net.minecraft.world.phys.AABB(piston.east()).minmax(new net.minecraft.world.phys.AABB(piston.east(2)))));
                    }
                    seen.add("clean " + BayCopies.taken(space, deck.ship()));
                    slide(space, piston, true);
                    seen.add("out " + space.getBlockState(piston.east(3)).is(Blocks.GLASS));
                    space.setBlock(piston.east(3), Blocks.AIR.defaultBlockState(), 3);
                    space.setBlock(piston.east(2), Blocks.AIR.defaultBlockState(), 3);
                    slide(space, piston, false);
                    seen.add("missing " + stale(space, id).stream().map(cell -> cell.getX() - piston.getX()).sorted().toList());
                } catch (com.simibubi.create.content.contraptions.AssemblyException e) {
                    seen.add("can't start: " + e.component.getString());
                } finally {
                    BayCopies.forget(space, id);
                    deck.remove(space);
                }
                List<String> wanted = List.of("clean " + new BayCopies.Outcome(BayCopies.Kind.SAVED, 13), "out true", "missing " + (glued ? "[1, 2]" : "[1, 3]"));
                helper.assertTrue(seen.equals(wanted), "the piston's copy reads " + seen + ", not " + wanted);
                helper.succeed();
            });
        });
    }

    /** Unglued, only the block at the sticky head comes home in the copy. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBlockThePistonWouldHaveLeftOutStaysOutInTheCopy(GameTestHelper helper) {
        whatAPistonPushedOutAndLost(helper, new BlockPos(1_933_000, 120, 8), false);
    }

    /** Glued to it, the block beyond comes home too. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBlockGluedToTheDoorComesHomeInTheCopy(GameTestHelper helper) {
        whatAPistonPushedOutAndLost(helper, new BlockPos(1_934_000, 120, 8), true);
    }

    /** The places of vessel {@code id}'s copy that hold another state now than the copy has. */
    private static List<BlockPos> stale(ServerLevel space, UUID id) {
        BayCopy copy = BayCopies.of(space, id).orElseThrow();
        var blocks = space.holderLookup(net.minecraft.core.registries.Registries.BLOCK);
        return java.util.stream.IntStream.range(0, copy.size())
                .filter(i -> space.getBlockState(copy.place(i)) != net.minecraft.nbt.NbtUtils.readBlockState(blocks, copy.state(i))).mapToObj(copy::place).toList();
    }

    /** Held clean pulled in, held damaged pushed out: the head has come out of the piston, and the pole behind went into it. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDoorPushedOutSinceTheCopyIsNotBuiltTwice(GameTestHelper helper) {
        aDoorThatMovedBetweenHolds(helper, new BlockPos(1_747_000, 120, 8), true, false);
    }

    /** Held clean pushed out, held damaged pulled in: the head is inside the piston and is not marked, and a pole stands behind it. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDoorPulledInSinceTheCopyIsNotBuiltTwice(GameTestHelper helper) {
        aDoorThatMovedBetweenHolds(helper, new BlockPos(1_908_000, 120, 8), false, false);
    }

    /** A door's block that was lost as the door was set down is marked where it would stand, beside the rest of the door. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDoorsBlockLostOnTheWayIsMarkedWhereTheDoorIs(GameTestHelper helper) {
        aDoorThatMovedBetweenHolds(helper, new BlockPos(1_909_000, 120, 8), true, true);
    }

    /**
     * A deck held clean, then two corners gone: one with a ghost of glass (its own, left by whatever broke it), one with none. The next
     * hold leaves a ghost of iron at the bare corner from the copy, and the glass ghost stays glass and the oldest: not left again.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aPlaceAlreadyAGhostKeepsItsOwn(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_542_008, 120, 8);
        BlockPos min = pos.offset(-3, -2, -3);
        BlockPos max = pos.offset(3, 4, 3);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> {});
            UUID id = deck.ship().getUniqueId();
            BayCopies.forget(space, id);
            Ghosts.forget(space, id);
            BlockPos glassCorner = middle(deck).north().west();
            BlockPos bareCorner = middle(deck).south().east();
            helper.runAfterDelay(5, () -> {
                RepairBayBlockEntity first = bay(space, min, max);
                RepairBayBlockEntity[] second = new RepairBayBlockEntity[1];
                Runnable tidy = () -> {
                    Ghosts.forget(space, id);
                    deck.remove(space);
                    RepairBayGameTests.clear(space, min, max);
                };
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(first.status() == Status.HOLDING, "the bay does not hold the deck: " + first.status()))
                        .thenExecute(() -> {
                            if (BayCopies.of(space, id).map(BayCopy::size).orElse(0) != 9) {
                                tidy.run();
                                helper.fail("the clean deck's copy is " + BayCopies.of(space, id));
                            }
                            space.setBlock(glassCorner, Blocks.AIR.defaultBlockState(), 3);
                            Ghosts.leave(space, id, glassCorner, Blocks.GLASS.defaultBlockState());
                            space.setBlock(bareCorner, Blocks.AIR.defaultBlockState(), 3);
                        })
                        .thenIdle(2)
                        .thenExecute(() -> second[0] = bay(space, min, max))
                        .thenWaitUntil(() -> helper.assertTrue(second[0].status() == Status.HOLDING, "the new bay does not hold the deck: " + second[0].status()))
                        .thenExecute(() -> {
                            Map<BlockPos, CompoundTag> ghosts = new LinkedHashMap<>(Ghosts.raw(space, id));
                            tidy.run();
                            List<BlockPos> order = List.copyOf(ghosts.keySet());
                            helper.assertTrue(order.equals(List.of(glassCorner, bareCorner)), "the ghosts are not the two corners, the glass one first: " + ghosts);
                            helper.assertTrue(ghosts.get(glassCorner).getString("Name").equals("minecraft:glass"),
                                    "the ghost already there was left again from the copy: " + ghosts);
                            helper.assertTrue(ghosts.get(bareCorner).getString("Name").equals("minecraft:iron_block"), "the bare corner's ghost is not its block: " + ghosts);
                        })
                        .thenSucceed();
            });
        });
    }

    /**
     * A deck with a long arm held clean, then the deck cut out as a vessel of its own, so the arm keeps the id, as Sable may leave it in a
     * real split: the arm lacks more of the copy than it holds, so the next hold marks none of the deck's blocks on it, says why, and keeps
     * the copy as it was (n1218k-da-bay-copy-split).
     */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aScrapPieceThatKeptTheIdIsNotMarkedWithTheWholeShip(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_543_008, 120, 8);
        BlockPos min = pos.offset(-4, -2, -3);
        BlockPos max = pos.offset(4, 4, 3);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> {
                for (int x = 2; x <= 3; x++) {
                    level.setBlock(top.below().east(x), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                }
            });
            UUID id = deck.ship().getUniqueId();
            BayCopies.forget(space, id);
            Ghosts.forget(space, id);
            BlockPos middle = middle(deck);
            BlockPos root = middle.east(2);
            List<BlockPos> plate = new ArrayList<>();
            for (BlockPos at : BlockPos.betweenClosed(middle.offset(-1, 0, -1), middle.offset(1, 0, 1))) {
                plate.add(at.immutable());
            }
            helper.runAfterDelay(5, () -> {
                RepairBayBlockEntity first = bay(space, min, max);
                long[] savedAt = new long[1];
                RepairBayBlockEntity[] second = new RepairBayBlockEntity[1];
                Runnable tidy = () -> {
                    Ghosts.forget(space, id);
                    HeldDecks.removeShipsNear(space, pos, 12);
                    RepairBayGameTests.clear(space, min, max);
                };
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(first.status() == Status.HOLDING, "the bay does not hold the deck: " + first.status()))
                        .thenExecute(() -> {
                            Optional<BayCopy> copy = BayCopies.of(space, id);
                            if (copy.isEmpty() || copy.get().size() != 11) {
                                tidy.run();
                                helper.fail("the clean deck's copy is " + copy);
                            }
                            savedAt[0] = copy.get().savedAt();
                            // The deck goes off as its own vessel; the arm, the original, keeps the id. Its root is broken off the deck
                            // side, leaving a ghost, so the arm reads as damaged.
                            SubLevelAssemblyHelper.assembleBlocks(space, plate.get(0), plate, new BoundingBox3i(plate.get(0), plate.get(plate.size() - 1)));
                            Ghosts.leave(space, id, middle.east(), Blocks.IRON_BLOCK.defaultBlockState());
                        })
                        .thenIdle(3)
                        .thenExecute(() -> {
                            for (ServerSubLevel ship : HeldDecks.shipsNear(space, pos, 12)) {
                                if (!ship.getUniqueId().equals(id)) {
                                    SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                                }
                            }
                            boolean armHere = !space.getBlockState(root).isAir() && plate.stream().allMatch(at -> space.getBlockState(at).isAir());
                            if (deck.ship().isRemoved() || !armHere) {
                                tidy.run();
                                helper.fail("the deck did not go off as set up: the arm removed " + deck.ship().isRemoved() + ", only the arm left " + armHere);
                            }
                            second[0] = bay(space, min, max);
                        })
                        .thenWaitUntil(() -> helper.assertTrue(second[0].status() == Status.HOLDING, "the new bay does not hold the arm: " + second[0].status()))
                        .thenExecute(() -> {
                            Map<BlockPos, CompoundTag> ghosts = new LinkedHashMap<>(Ghosts.raw(space, id));
                            Optional<BayCopy> copy = BayCopies.of(space, id);
                            BayCopies.Outcome did = second[0].copied();
                            List<String> lines = BaysReadout.lines(space, Vec3.atCenterOf(pos));
                            tidy.run();
                            String facts = "ghosts " + ghosts + ", copy " + copy + ", did " + did + ", debug " + lines;
                            helper.assertTrue(ghosts.size() <= 1, "the arm that kept the id was marked with the deck's blocks: " + facts);
                            helper.assertTrue(did != null && did.kind() == BayCopies.Kind.SPLIT, "the hold did not say the arm looks split off: " + facts);
                            helper.assertTrue(copy.isPresent() && copy.get().size() == 11 && copy.get().savedAt() == savedAt[0], "the copy changed: " + facts);
                            helper.assertTrue(lines.stream().anyMatch(line -> line.contains("so marked nothing")), "debug bay does not say why: " + facts);
                        })
                        .thenSucceed();
            });
        });
    }

    /**
     * A deck with a Docking Clamp holding two blocks of a docked visitor (they lie in the deck's plot, as a dock moves them): a clean hold
     * copies the deck and the clamp, not the visitor's blocks, so they are never marked as ghosts once it has undocked.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aDockedVisitorsBlocksAreNotCopied(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_544_008, 120, 8);
        BlockPos min = pos.offset(-3, -2, -3);
        BlockPos max = pos.offset(3, 4, 3);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> {
                level.setBlock(top, ModBlocks.DOCKING_CLAMP.get().defaultBlockState(), 3);
                level.setBlock(top.north(), Blocks.GLASS.defaultBlockState(), 3);
                level.setBlock(top.north().above(), Blocks.GLASS.defaultBlockState(), 3);
            });
            UUID id = deck.ship().getUniqueId();
            BayCopies.forget(space, id);
            BlockPos clampAt = middle(deck).above();
            List<BlockPos> visitor = List.of(clampAt.north(), clampAt.north().above());
            DockingClampBlockEntity clamp = (DockingClampBlockEntity) space.getBlockEntity(clampAt);
            CompoundTag saved = clamp.saveWithFullMetadata(space.registryAccess());
            saved.putLongArray("docked", visitor.stream().mapToLong(BlockPos::asLong).toArray());
            saved.putString("docked_name", "Visitor");
            clamp.loadWithComponents(saved, space.registryAccess());
            helper.runAfterDelay(5, () -> {
                RepairBayBlockEntity bay = bay(space, min, max);
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(bay.status() == Status.HOLDING, "the bay does not hold the deck: " + bay.status()))
                        .thenExecute(() -> {
                            Optional<BayCopy> copy = BayCopies.of(space, id);
                            boolean docked = clamp.isDocked();
                            List<Long> places = new ArrayList<>();
                            copy.ifPresent(kept -> {
                                for (long place : kept.places()) {
                                    places.add(place);
                                }
                            });
                            deck.remove(space);
                            RepairBayGameTests.clear(space, min, max);
                            helper.assertTrue(docked, "the clamp does not hold its visitor's cells as set up");
                            helper.assertTrue(copy.isPresent() && copy.get().size() == 10 && visitor.stream().noneMatch(at -> places.contains(at.asLong())),
                                    "the copy holds the docked visitor's blocks: " + copy + ", visitor " + visitor);
                        })
                        .thenSucceed();
            });
        });
    }

    private static final UUID RESTART_VESSEL = new UUID(0xBAC0L, 0x9E57L);

    /** The copy the restart pair keeps: a block of glass, and two of a mod that is gone, kept whole. */
    private static BayCopy restartCopy() {
        Map<Long, CompoundTag> blocks = new LinkedHashMap<>();
        CompoundTag glass = new CompoundTag();
        glass.putString("Name", "minecraft:glass");
        CompoundTag gone = new CompoundTag();
        gone.putString("Name", "gone_mod:hull");
        CompoundTag properties = new CompoundTag();
        properties.putString("facing", "north");
        gone.put("Properties", properties);
        blocks.put(new BlockPos(20_000_000, 70, 20_000_000).asLong(), glass);
        blocks.put(new BlockPos(20_000_001, 70, 20_000_000).asLong(), gone);
        blocks.put(new BlockPos(20_000_002, 70, 20_000_000).asLong(), gone);
        return BayCopy.of(blocks, 4242).owing(true);
    }

    /** The copies are the level's saved data: one kept before a real stop is there after it, a block no mod here knows included. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBayCopyOutlivesARestartBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BayCopies.put(space, RESTART_VESSEL, restartCopy());
        helper.assertTrue(BayCopies.of(space, RESTART_VESSEL).isPresent(), "the copy was not kept");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBayCopyOutlivesARestartAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        Optional<BayCopy> kept = BayCopies.of(space, RESTART_VESSEL);
        BayCopies.forget(space, RESTART_VESSEL);
        helper.assertTrue(kept.equals(Optional.of(restartCopy())), "after the restart the copy is " + kept + ", not " + restartCopy());
        helper.succeed();
    }
}
