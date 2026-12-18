package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.DebugUnreadable;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestCommands;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * {@code debug unreadable plant} (debug/UnreadablePlant): a gone mod's stack planted into a placed keeping block is read by
 * {@code debug unreadable <pos>}, carried on the block's item when it breaks and kept again when that item is set down, for any such block.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class UnreadablePlantGameTests {
    private UnreadablePlantGameTests() {}

    private static List<String> command(ServerPlayer player, String command) {
        return TestCommands.run(player.createCommandSourceStack().withPermission(2), command);
    }

    private static List<ItemEntity> dropped(ServerLevel level, BlockPos pos) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3.0));
    }

    private static String at(BlockPos pos) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    /**
     * Planted, read, broken, set down: the block keeps the gone stack under {@code key}, its item carries it, and set down it keeps it
     * again. Returns what went wrong, or null.
     */
    private static String roundTrip(GameTestHelper helper, ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state, String kind,
                                    String key, String id, String readLine) {
        String name = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        dropped(level, pos).forEach(net.minecraft.world.entity.Entity::discard);
        level.setBlock(pos, state, 3);
        List<String> said = command(player, "void_reclaimer debug unreadable plant " + at(pos) + " " + kind);
        if (said.size() != 1 || !said.get(0).startsWith("Planted ")
                || !said.get(0).endsWith("under " + key + ": it keeps 1 there it can't read now")) {
            return name + ": the plant said " + said;
        }
        List<String> read = command(player, "void_reclaimer debug unreadable " + at(pos));
        if (!read.contains("    " + readLine)) {
            return name + ": the readout read " + read;
        }

        level.destroyBlock(pos, true);
        List<ItemStack> items = dropped(level, pos).stream().map(ItemEntity::getItem).filter(stack -> stack.is(state.getBlock().asItem())).toList();
        CustomData carried = items.size() == 1 ? items.get(0).get(ModDataComponents.KEPT_UNREAD.get()) : null;
        CompoundTag tag = carried == null ? new CompoundTag() : carried.copyTag();
        if (!tag.getAllKeys().equals(java.util.Set.of(key)) || tag.getList(key, Tag.TAG_COMPOUND).size() != 1
                || !tag.getList(key, Tag.TAG_COMPOUND).getCompound(0).getString("id").equals(id)) {
            return name + ": broken, it dropped " + items.size() + " of its items, carrying " + tag;
        }
        ItemStack item = items.get(0);
        dropped(level, pos).forEach(net.minecraft.world.entity.Entity::discard);

        level.setBlock(pos, state, 3);
        level.getBlockEntity(pos).applyComponentsFromItemStack(item);
        List<String> kept = DebugUnreadable.read(level, pos).stream().filter(list -> !list.entries().isEmpty())
                .map(list -> list.key() + " " + list.entries().size() + " " + list.unreadable()).toList();
        if (!kept.equals(List.of(key + " 1 1"))) {
            return name + ": set down, it keeps " + kept;
        }
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        return null;
    }

    /** A Relic Locker (an id no mod registers) and a Heater (a component no mod registers): planted, read, carried and kept again. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPlantedGoneStackIsReadCarriedAndKeptAgain(GameTestHelper helper) {
        BlockPos pos = new BlockPos(634_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 3.5);
            try {
                String locker = roundTrip(helper, level, player, pos, ModBlocks.RELIC_LOCKER.get().defaultBlockState(), "id", "Items",
                        "gone_mod:item", "gone_mod:item x1 in slot 0: item unknown");
                helper.assertTrue(locker == null, String.valueOf(locker));
                String heater = roundTrip(helper, level, player, pos, ModBlocks.HEATER.get().defaultBlockState(), "component", "fuel",
                        "minecraft:stick", "minecraft:stick x1 in slot 0: components gone_mod:mark");
                helper.assertTrue(heater == null, String.valueOf(heater));
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /** A second plant joins the first in its own slot; a block that keeps nothing, and a list the block has not, are refused. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPlantAddsToWhatIsKeptAndABlockThatKeepsNothingIsRefused(GameTestHelper helper) {
        BlockPos pos = new BlockPos(635_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 3.5);
            try {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
                List<String> stone = command(player, "void_reclaimer debug unreadable plant " + at(pos));
                helper.assertTrue(stone.equals(List.of("minecraft:stone at " + pos.toShortString() + " is not a block that keeps what it can't read")),
                        "for stone the plant said " + stone);

                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(pos, ModBlocks.RELIC_LOCKER.get().defaultBlockState(), 3);
                List<String> other = command(player, "void_reclaimer debug unreadable plant " + at(pos) + " id fuel");
                helper.assertTrue(other.size() == 1 && other.get(0).endsWith(" keeps no list fuel; its lists: Items"), "under fuel the plant said " + other);
                command(player, "void_reclaimer debug unreadable plant " + at(pos));
                List<String> twice = command(player, "void_reclaimer debug unreadable plant " + at(pos) + " id Items");
                helper.assertTrue(twice.size() == 1 && twice.get(0).endsWith("under Items: it keeps 2 there it can't read now"), "the second plant said " + twice);
                List<String> read = command(player, "void_reclaimer debug unreadable " + at(pos));
                helper.assertTrue(read.contains("    gone_mod:item x1 in slot 0: item unknown") && read.contains("    gone_mod:item x1 in slot 1: item unknown"),
                        "the readout read " + read);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }
}
