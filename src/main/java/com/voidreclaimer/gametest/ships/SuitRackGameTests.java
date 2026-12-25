package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.body.BodyView;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.ModuleSet;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hull.SuitRackBlock;
import com.voidreclaimer.hull.SuitRackBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Suit Rack: a whole set of modules for another in one step, nothing lost and nothing worn that does not fit. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class SuitRackGameTests {
    private static void use(ServerPlayer player, BlockPos at, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.gameMode.useItemOn(player, player.serverLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at).add(0, 0, -0.3), Direction.NORTH, at, false));
    }

    private static void clear(ServerLevel level, BlockPos at) {
        BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 2, 1)).forEach(each -> level.setBlock(each, Blocks.AIR.defaultBlockState(), 2 | 16));
        level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(4)).forEach(ItemEntity::discard);
    }

    private static List<ItemStack> takenOff(ServerPlayer player) {
        BodyView view = Bodies.view(player);
        return view.mounts().stream().filter(mount -> BodyRules.canRemoveModule(view, mount) == BodyRules.Check.OK).map(mount -> view.data().module(mount)).toList();
    }

    /** How many of each item there are, on the body and on the rack or anywhere else. */
    private static Map<String, Integer> count(List<ItemStack> worn, List<ItemStack> elsewhere) {
        Map<String, Integer> counts = new TreeMap<>();
        for (List<ItemStack> list : List.of(worn, elsewhere)) {
            list.forEach(stack -> counts.merge(stack.getItem().toString(), stack.getCount(), Integer::sum));
        }
        return counts;
    }

    private static List<ItemStack> on(SuitRackBlockEntity rack) {
        return rack.set().stream().map(ModuleSet.Piece::item).toList();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aSuitRackChangesAWholeSetForAnother(GameTestHelper helper) {
        BlockPos at = new BlockPos(1_691_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            clear(level, at);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY() + 0.5, at.getZ() - 1.5);
            try {
                level.setBlock(at, ModBlocks.SUIT_RACK.get().defaultBlockState(), 2 | 16);
                level.setBlock(at.above(), ModBlocks.SUIT_RACK.get().defaultBlockState().setValue(SuitRackBlock.HALF, DoubleBlockHalf.UPPER), 2 | 16);
                SuitRackBlockEntity rack = (SuitRackBlockEntity) level.getBlockEntity(at);
                helper.assertTrue(level.getBlockEntity(at.above()) == null, "the upper half has a set of its own");
                Bodies.store(player, Bodies.preset(BuiltinBodies.MECH, true));
                BodyData mech = Bodies.data(player);
                List<ItemStack> suit = takenOff(player);
                helper.assertTrue(suit.size() > 6, "a full Mech has only " + suit);

                use(player, at.above(), new ItemStack(Items.STICK));
                helper.assertTrue(rack.set().isEmpty() && Bodies.data(player).equals(mech), "a stick in hand changed the set");
                use(player, at.above(), ItemStack.EMPTY);
                helper.assertTrue(takenOff(player).isEmpty() && rack.set().size() == suit.size(), "hung up, " + takenOff(player).size() + " are still on and " + rack.set().size() + " of " + suit.size() + " hang there");
                BodyData bare = Bodies.data(player);
                helper.assertTrue(!bare.modules().isEmpty(), "the core module came off with the set");

                // Saved and read again, and what a client is told, it is the same set; then back on, each where it was.
                SuitRackBlockEntity read = new SuitRackBlockEntity(at, level.getBlockState(at));
                read.loadCustomOnly(rack.saveCustomOnly(level.registryAccess()), level.registryAccess());
                helper.assertTrue(same(read.set(), rack.set()), "read again it has " + read.set());
                SuitRackBlockEntity told = new SuitRackBlockEntity(at, level.getBlockState(at));
                told.loadCustomOnly(rack.getUpdateTag(level.registryAccess()), level.registryAccess());
                helper.assertTrue(same(told.set(), rack.set()), "a client is told of " + told.set());
                use(player, at, ItemStack.EMPTY);
                helper.assertTrue(Bodies.data(player).equals(mech) && rack.set().isEmpty(), "put on again the body is " + Bodies.data(player).modules() + ", not " + mech.modules());

                // A Drone takes of the Mech's set what fits it, hangs up its own, and nothing is lost.
                use(player, at, ItemStack.EMPTY);
                Bodies.store(player, Bodies.preset(BuiltinBodies.DRONE, true));
                List<ItemStack> small = takenOff(player);
                Map<String, Integer> before = count(small, on(rack));
                use(player, at, ItemStack.EMPTY);
                List<ItemStack> worn = takenOff(player);
                helper.assertTrue(!small.isEmpty() && !worn.isEmpty() && worn.size() < suit.size(), "a Drone of " + small + " wears " + worn + " of a Mech's " + suit.size());
                helper.assertTrue(count(worn, on(rack)).equals(before), "there were " + before + " and are " + count(worn, on(rack)));
                BodyView drone = Bodies.view(player);
                for (BodyData.Mount mount : drone.mounts()) {
                    ItemStack module = drone.data().module(mount);
                    if (!module.isEmpty()) {
                        BodyView without = Bodies.preview(drone.data().withModule(mount, ItemStack.EMPTY), level.registryAccess());
                        helper.assertTrue(BodyRules.canInstallModule(without, mount, module) == BodyRules.Check.OK, "a Drone wears " + module + " on " + mount);
                    }
                }

                // Nothing of what hangs there fits: the body keeps its own.
                rack.hang(List.of(new ModuleSet.Piece(drone.mounts().get(0), new ItemStack(Items.STONE))));
                BodyData own = Bodies.data(player);
                use(player, at, ItemStack.EMPTY);
                helper.assertTrue(Bodies.data(player).equals(own) && rack.set().size() == 1, "for a stone it wears " + Bodies.data(player).modules());

                // Broken, it drops all of the set and itself, once.
                rack.hang(List.of());
                use(player, at, ItemStack.EMPTY);
                Map<String, Integer> hung = count(on(rack), List.of(new ItemStack(ModBlocks.SUIT_RACK.get())));
                level.destroyBlock(at.above(), true, player);
                List<ItemStack> dropped = new ArrayList<>();
                level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(4)).forEach(drop -> dropped.add(drop.getItem()));
                helper.assertTrue(level.getBlockState(at).isAir() && count(dropped, List.of()).equals(hung), "broken it dropped " + count(dropped, List.of()) + ", not " + hung);
            } finally {
                TestPlayers.remove(player);
                clear(level, at);
            }
            helper.succeed();
        });
    }

    /** Set down one half after the other, as Create's contraptions do, it stands; set down with one half only it breaks a tick later and drops its set. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aSuitRackSetDownByHalvesStandsOnlyWhole(GameTestHelper helper) {
        BlockPos whole = new BlockPos(1_691_100, 80, 0), half = whole.east(4);
        TestAreas.inEntityTickingArea(helper, whole, 5, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockState lower = ModBlocks.SUIT_RACK.get().defaultBlockState();
            for (BlockPos at : List.of(whole, half)) {
                clear(level, at);
                BlockState asked = lower.updateShape(Direction.UP, level.getBlockState(at.above()), level, at, at.above());
                helper.assertTrue(asked == lower, "about to stand, the lower half is " + asked);
                level.setBlock(at, asked, 2 | 16);
                ((SuitRackBlockEntity) level.getBlockEntity(at)).hang(List.of(new ModuleSet.Piece(new BodyData.Mount("hull", ModuleKind.STORAGE, 0), new ItemStack(Items.STONE))));
            }
            level.setBlock(whole.above(), lower.setValue(SuitRackBlock.HALF, DoubleBlockHalf.UPPER), 2 | 16);
            helper.runAfterDelay(5, () -> {
                boolean stands = level.getBlockState(whole).is(ModBlocks.SUIT_RACK.get()) && level.getBlockEntity(whole) instanceof SuitRackBlockEntity rack && rack.set().size() == 1;
                BlockState alone = level.getBlockState(half);
                List<ItemStack> fell = level.getEntitiesOfClass(ItemEntity.class, new AABB(half).inflate(3)).stream().map(ItemEntity::getItem).toList();
                clear(level, whole);
                clear(level, half);
                helper.assertTrue(stands, "whole, it does not stand with its set");
                helper.assertTrue(alone.isAir() && fell.size() == 2 && fell.stream().anyMatch(stack -> stack.is(Items.STONE)), "one half alone is " + alone + " and dropped " + fell);
                helper.succeed();
            });
        });
    }

    private static boolean same(List<ModuleSet.Piece> a, List<ModuleSet.Piece> b) {
        boolean same = a.size() == b.size();
        for (int i = 0; same && i < a.size(); i++) {
            same = a.get(i).mount().equals(b.get(i).mount()) && ItemStack.matches(a.get(i).item(), b.get(i).item());
        }
        return same;
    }
}
