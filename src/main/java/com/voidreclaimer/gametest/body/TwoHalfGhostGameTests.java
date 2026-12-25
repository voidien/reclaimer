package com.voidreclaimer.gametest.body;

import com.simibubi.create.foundation.utility.BlockHelper;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blockwear.Ghosts;
import com.voidreclaimer.blockwear.SwarmRefill;
import com.voidreclaimer.blockwear.WearCensus;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.helper.RepairWork;
import com.voidreclaimer.nanite.SchematicPrint;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.station.BayShape;
import com.voidreclaimer.station.BayWork;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The ghosts of blocks of two halves ({@code blockwear/Ghosts}): doors, the Suit Rack, beds. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TwoHalfGhostGameTests {
    private TwoHalfGhostGameTests() {}

    /**
     * A Hull Door, a Suit Rack and a bed aboard a vessel, each struck on its second half (the top, the head) by a break that drops nothing:
     * - both halves go, no item falls, and the vessel's count of what is missing has one of each, not two;
     * - a repair counts and prices three blocks, and a Repair Bay whose box holds only one half of a block leaves both alone;
     * - one whose second half's place is built over is left out by the bay, and the bay is done without it;
     * - a repair another mod refuses takes both halves back and drops nothing;
     * - the second half is no work of its own; the first brings both back as they stood, for one item, and no ghost is left;
     * - with a block standing in the second half's place the first waits, and that block stays;
     * - nor does it go back on a body that is only where its second half goes;
     * - a second half's ghost whose first is no ghost and doesn't stand is dropped.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBlockOfTwoHalvesStruckOnItsSecondComesBackWholeForOneItem(GameTestHelper helper) {
        BlockPos at = new BlockPos(187_600, 80, 6_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, at, 4, () -> {
            ServerSubLevel ship = null;
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 2.5, at.getY(), at.getZ() + 4.5);
            List<Block> kinds = List.of(ModBlocks.HULL_DOOR.get(), ModBlocks.SUIT_RACK.get(), Blocks.RED_BED);
            helper.assertTrue(!Ghosts.leavesAGhost(ModBlocks.HELM_TOP.get().defaultBlockState()), "the Helm's top, which it grows back itself, leaves a ghost");
            try {
                for (int x = 0; x <= 4; x++) {
                    space.setBlock(at.offset(x, 0, 0), Blocks.IRON_BLOCK.defaultBlockState(), 2);
                    space.setBlock(at.offset(x, 0, 1), Blocks.IRON_BLOCK.defaultBlockState(), 2);
                }
                for (int i = 0; i < kinds.size(); i++) {
                    BlockPos stand = at.offset(2 * i, 1, 0);
                    BlockState first = kinds.get(i).defaultBlockState();
                    if (kinds.get(i) instanceof BedBlock) {
                        first = first.setValue(BedBlock.FACING, Direction.SOUTH);
                    }
                    space.setBlock(stand, first, 2 | 16);
                    kinds.get(i).setPlacedBy(space, stand, first, null, ItemStack.EMPTY);
                }
                var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(at, space, 100, null);
                ship = SubLevelAssemblyHelper.assembleBlocks(space, at, gathered.blocks(), gathered.boundingBox());
                helper.assertTrue(ship != null, "the vessel was not made");
                java.util.UUID vessel = ship.getUniqueId();
                Map<Block, BlockPos> firsts = new LinkedHashMap<>();
                Map<Block, BlockPos> seconds = new LinkedHashMap<>();
                Map<BlockPos, BlockState> built = new LinkedHashMap<>();
                for (BlockPos pos : StationAssembly.blocksOf(space, ship)) {
                    BlockState state = space.getBlockState(pos);
                    if (kinds.contains(state.getBlock())) {
                        (isSecond(state) ? seconds : firsts).put(state.getBlock(), pos.immutable());
                        built.put(pos.immutable(), state);
                    }
                }
                helper.assertTrue(firsts.size() == 3 && seconds.size() == 3, "the vessel lacks its blocks: " + built);

                for (Block kind : kinds) {
                    Ghosts.breakLeaving(space, seconds.get(kind), false, null);
                }
                helper.assertTrue(built.keySet().stream().allMatch(pos -> space.getBlockState(pos).isAir()), "a half still stands: "
                        + built.keySet().stream().map(space::getBlockState).toList());
                Map<?, Integer> missing = WearCensus.of(space, ship, 0).count().missing();
                for (Block kind : kinds) {
                    helper.assertTrue(Integer.valueOf(1).equals(missing.get(BuiltInRegistries.BLOCK.getKey(kind))), "the vessel misses " + missing);
                }

                int work = RepairWork.count(space, ship, 0).ghosts();
                RepairWork.Bill bill = RepairWork.bill(space, at.above(6), ship, place -> false);
                helper.assertTrue(work == 3 && bill.ghosts() == 3 && bill.items().values().stream().mapToLong(Long::longValue).sum() == 3,
                        "a repair counts " + work + " blocks and asks for " + bill.items());
                // A bay whose box ends under the door's and the rack's tops: each stays out whole, and the bed goes back.
                Predicate<BlockPos> low = BayWork.leftOut(space, new BayShape.Box(at.offset(-8, -8, -8), at.offset(8, 1, 8)), null, ship);
                Predicate<BlockPos> high = BayWork.leftOut(space, new BayShape.Box(at.offset(-8, -8, -8), at.offset(8, 8, 8)), null, ship);
                for (Block kind : kinds) {
                    boolean out = kind != Blocks.RED_BED;
                    helper.assertTrue(low.test(firsts.get(kind)) == out && low.test(seconds.get(kind)) == out, "a low bay leaves out " + kind + ": "
                            + low.test(firsts.get(kind)) + ", " + low.test(seconds.get(kind)));
                    helper.assertTrue(!high.test(firsts.get(kind)) && !high.test(seconds.get(kind)), "a high bay leaves out half of " + kind);
                }

                for (int i = 0; i < kinds.size(); i++) {
                    Block kind = kinds.get(i);
                    BlockPos first = firsts.get(kind);
                    BlockPos second = seconds.get(kind);
                    player.getInventory().items.set(5, new ItemStack(kind.asItem(), 3));
                    SwarmRefill.Result alone = SwarmRefill.fill(player, second, Direction.UP);
                    helper.assertTrue(alone == SwarmRefill.Result.NO_GHOST && space.getBlockState(second).isAir(), kind + ": its second half alone was " + alone);
                    space.setBlock(second, Blocks.GLASS.defaultBlockState(), 2);
                    SwarmRefill.Result blocked = SwarmRefill.fill(player, first, Direction.UP);
                    helper.assertTrue(blocked == SwarmRefill.Result.NO_GHOST && space.getBlockState(second).is(Blocks.GLASS), kind + ": over the glass it was " + blocked);
                    Predicate<BlockPos> over = BayWork.leftOut(space, new BayShape.Box(at.offset(-8, -8, -8), at.offset(8, 8, 8)), null, ship);
                    helper.assertTrue(over.test(first), "a bay waits for " + kind + " with glass in its second half's place");
                    space.setBlock(second, Blocks.AIR.defaultBlockState(), 2);
                    Ghosts.leave(space, vessel, second, built.get(second)); // the refused fill's look dropped it for the glass
                    BlockSnapshot before0 = BlockSnapshot.create(space.dimension(), space, first);
                    BlockHelper.placeSchematicBlock(space, built.get(first), first, new ItemStack(kind.asItem()), null);
                    helper.assertTrue(space.getBlockState(second).is(kind), kind + " was set down without its second half");
                    SchematicPrint.undo(space, first, before0);
                    helper.assertTrue(space.getBlockState(first).isAir() && space.getBlockState(second).isAir(), kind + " refused left " + space.getBlockState(first) + " and " + space.getBlockState(second));
                    if (kind instanceof BedBlock) {
                        // A body where only the head goes: the foot's cell is free, and the bed still waits.
                        Vec3 inHead = ship.logicalPose().transformPosition(Vec3.atBottomCenterOf(second));
                        Vec3 before = player.position();
                        player.teleportTo(inHead.x, inHead.y, inHead.z);
                        SwarmRefill.Result onBody = SwarmRefill.fill(player, first, Direction.UP);
                        helper.assertTrue(onBody == SwarmRefill.Result.BLOCKED && space.getBlockState(first).isAir(), "a bed whose head goes where a body is was " + onBody);
                        player.teleportTo(before.x, before.y, before.z);
                    }
                    SwarmRefill.Result back = SwarmRefill.fill(player, first, Direction.UP);
                    helper.assertTrue(back == SwarmRefill.Result.FILLED && space.getBlockState(first) == built.get(first) && space.getBlockState(second) == built.get(second)
                            && space.getBlockState(second.above()).isAir(), kind + " came back " + back + " as " + space.getBlockState(first) + " and " + space.getBlockState(second));
                    helper.assertTrue(player.getInventory().items.get(5).getCount() == 2, kind + " cost " + (3 - player.getInventory().items.get(5).getCount()));
                }
                helper.assertTrue(Ghosts.of(space, vessel).isEmpty(), "ghosts were left: " + Ghosts.of(space, vessel));
                List<ItemStack> fell = space.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(12)).stream().map(ItemEntity::getItem).toList();
                helper.assertTrue(fell.isEmpty(), "items fell: " + fell);

                BlockPos lone = firsts.get(ModBlocks.HULL_DOOR.get()).above(2);
                Ghosts.leave(space, vessel, lone, ModBlocks.HULL_DOOR.get().defaultBlockState().setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
                helper.assertTrue(Ghosts.verdicts(space, vessel).stream().allMatch(ghost -> ghost.verdict().equals(Ghosts.HALVED)), "a lone top was " + Ghosts.verdicts(space, vessel));
                helper.assertTrue(Ghosts.of(space, vessel).isEmpty() && Ghosts.raw(space, vessel).isEmpty(), "a lone top was kept: " + Ghosts.raw(space, vessel));
                helper.succeed();
            } finally {
                if (ship != null && !ship.isRemoved()) {
                    SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                }
                BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(5, 3, 2)).forEach(pos -> space.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16));
                space.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(16)).forEach(ItemEntity::discard);
                TestPlayers.remove(player);
            }
        });
    }

    private static boolean isSecond(BlockState state) {
        return state.getBlock() instanceof BedBlock ? state.getValue(BedBlock.PART) == BedPart.HEAD
                : state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER;
    }
}
