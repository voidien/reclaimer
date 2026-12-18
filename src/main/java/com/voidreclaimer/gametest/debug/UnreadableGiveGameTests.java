package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Blueprint;
import com.voidreclaimer.body.Blueprints;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.debug.DebugUnreadable;
import com.voidreclaimer.debug.UnreadableGive;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestCommands;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * {@code debug unreadable give} (debug/UnreadableGive): the item it gives is read by {@code debug unreadable hand} as one a removed mod left,
 * and used, it keeps what it carries as the real flows do.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class UnreadableGiveGameTests {
    private UnreadableGiveGameTests() {}

    private static List<String> command(ServerPlayer player, String command) {
        return TestCommands.run(player.createCommandSourceStack().withPermission(2), command);
    }

    private static List<ItemEntity> dropped(ServerLevel level, BlockPos pos) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3.0));
    }

    /** A Relic Locker's item given carrying a gone item under its own list: read as carrying it, set down it keeps it, broken its item carries it again. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aGivenBlockCarriesAGoneStackItKeepsWhenSetDown(GameTestHelper helper) {
        BlockPos pos = new BlockPos(631_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 3.5);
            try {
                // A hand that is not the first free slot, so the hand is chosen and not the inventory's first slot.
                player.getInventory().selected = 4;
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                List<String> said = command(player, "void_reclaimer debug unreadable give void_reclaimer:relic_locker");
                helper.assertTrue(said.size() == 1 && said.get(0).endsWith("under Items (one of its lists: set down, it keeps it)"), "the give said " + said);
                ItemStack held = player.getMainHandItem();
                helper.assertTrue(held.is(ModBlocks.RELIC_LOCKER.get().asItem()), "the hand holds " + held);
                List<String> read = command(player, "void_reclaimer debug unreadable hand");
                helper.assertTrue(read.equals(List.of("The held void_reclaimer:relic_locker: carries 1 its block could not read, in 1 list(s)",
                        "  Items: 1", "    gone_mod:item x1 in slot 0: item unknown")), "the readout read " + read);

                BlockState state = ModBlocks.RELIC_LOCKER.get().defaultBlockState();
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                dropped(level, pos).forEach(net.minecraft.world.entity.Entity::discard);
                level.setBlock(pos, state, 3);
                level.getBlockEntity(pos).applyComponentsFromItemStack(held);
                List<String> kept = DebugUnreadable.read(level, pos).stream()
                        .map(list -> list.key() + " " + list.entries().size() + " " + list.unreadable()).toList();
                helper.assertTrue(kept.equals(List.of("Items 1 1")), "set down, the locker keeps " + kept);
                helper.assertTrue(DebugUnreadable.untaken(level, pos).isEmpty(), "set down, the locker left untaken " + DebugUnreadable.untaken(level, pos));

                level.destroyBlock(pos, true);
                List<ItemStack> items = dropped(level, pos).stream().map(ItemEntity::getItem).filter(stack -> stack.is(state.getBlock().asItem())).toList();
                var again = items.size() == 1 ? items.get(0).get(ModDataComponents.KEPT_UNREAD.get()) : null;
                CompoundTag carried = again == null ? new CompoundTag() : again.copyTag();
                helper.assertTrue(carried.getAllKeys().equals(java.util.Set.of("Items")) && carried.getList("Items", Tag.TAG_COMPOUND).size() == 1
                                && carried.getList("Items", Tag.TAG_COMPOUND).getCompound(0).getString("id").equals("gone_mod:item"),
                        "broken, the locker dropped " + items.size() + " of its items, carrying " + carried);
                dropped(level, pos).forEach(net.minecraft.world.entity.Entity::discard);
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /** Given under a key no list of the block names, set down it leaves that untaken, and a block that keeps nothing is refused. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aGivenBlockUnderAKeyItHasNoListForLeavesItUntaken(GameTestHelper helper) {
        BlockPos pos = new BlockPos(632_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 3.5);
            try {
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                List<String> refused = command(player, "void_reclaimer debug unreadable give minecraft:stone");
                helper.assertTrue(refused.equals(List.of("minecraft:stone is not a block that keeps what it can't read")) && player.getMainHandItem().isEmpty(),
                        "for stone the give said " + refused + " and gave " + player.getMainHandItem());
                List<String> said = command(player, "void_reclaimer debug unreadable give void_reclaimer:relic_locker " + UnreadableGive.OTHER_KEY);
                helper.assertTrue(said.size() == 1 && said.get(0).endsWith("(a key no list of it names: set down, it leaves it untaken)"), "the give said " + said);
                ItemStack held = player.getMainHandItem();
                List<String> read = command(player, "void_reclaimer debug unreadable hand");
                helper.assertTrue(read.contains("  " + UnreadableGive.OTHER_KEY + ": 1"), "the readout read " + read);

                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(pos, ModBlocks.RELIC_LOCKER.get().defaultBlockState(), 3);
                level.getBlockEntity(pos).applyComponentsFromItemStack(held);
                List<String> kept = DebugUnreadable.read(level, pos).stream().map(list -> list.key() + " " + list.entries().size()).toList();
                List<String> untaken = DebugUnreadable.untaken(level, pos).stream().map(list -> list.key() + " " + list.entries().size()).toList();
                helper.assertTrue(kept.equals(List.of("Items 0")) && untaken.equals(List.of(UnreadableGive.OTHER_KEY + " 1")),
                        "set down, the locker keeps " + kept + " and left untaken " + untaken);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /**
     * The Blueprint given is the body's design with a gone section and a gone sensor: the readout names both, building passes over them and
     * says so, and the item keeps them through a save and a load.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aGivenBlueprintKeepsItsGonePartsAndBuildingPassesOverThem(GameTestHelper helper) {
        BlockPos pos = new BlockPos(633_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            try {
                Bodies.store(player, Bodies.preset(BuiltinBodies.MECH, true));
                String core = Bodies.data(player).coreSocket();
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                List<String> said = command(player, "void_reclaimer debug unreadable give blueprint");
                helper.assertTrue(said.size() == 1 && said.get(0).contains(" with 2 part(s) no loaded mod registers: socket ")
                        && said.get(0).endsWith("sensor 0 on " + core + " gone_mod:lidar"), "the give said " + said);
                ItemStack held = player.getMainHandItem();
                helper.assertTrue(held.is(ModItems.BODY_BLUEPRINT.get()), "the hand holds " + held);
                List<String> read = command(player, "void_reclaimer debug unreadable hand");
                helper.assertTrue(read.contains("  Its Body Blueprint keeps 2 part(s) no loaded mod registers; building passes over them:")
                                && read.contains("    sensor 0 on " + core + ": gone_mod:lidar: item unknown")
                                && read.stream().anyMatch(line -> line.startsWith("    socket ") && line.endsWith(": gone_mod:claw_arm: item unknown")),
                        "the readout read " + read);

                Blueprint design = held.get(ModDataComponents.BLUEPRINT.get());
                helper.assertTrue(design.goneParts().keySet().equals(java.util.Set.of(UnreadableGive.GONE_SECTION, UnreadableGive.GONE_SENSOR)),
                        "the design's gone parts are " + design.goneParts());
                String goneSocket = design.sections().entrySet().stream().filter(entry -> entry.getValue().equals(UnreadableGive.GONE_SECTION))
                        .map(java.util.Map.Entry::getKey).findFirst().orElse("");
                net.minecraft.world.item.Item before = Bodies.data(player).section(goneSocket).getItem();
                Blueprints.build(player, design);
                net.minecraft.world.item.Item after = Bodies.data(player).section(goneSocket).getItem();
                helper.assertTrue(!before.equals(net.minecraft.world.item.Items.AIR) && before.equals(after) && held.get(ModDataComponents.BLUEPRINT.get()).equals(design),
                        "built, socket " + goneSocket + " held " + before + " and holds " + after + "; the design is " + held.get(ModDataComponents.BLUEPRINT.get()));

                Tag saved = held.save(level.registryAccess());
                ItemStack loaded = ItemStack.parse(level.registryAccess(), saved).orElse(ItemStack.EMPTY);
                Blueprint again = loaded.get(ModDataComponents.BLUEPRINT.get());
                helper.assertTrue(again != null && again.equals(design), "saved and loaded, the Blueprint reads " + again);
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }
}
