package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.InventoryLock;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.relic.RelicCoreBlockEntity;
import com.voidreclaimer.relic.RelicField;
import com.voidreclaimer.relic.Relics;
import com.voidreclaimer.salvage.Salvage;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** What you do at a wreck: cutting out its core, breaking its hull for dust, and scrap. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RelicSalvageGameTests {
    private static final ResourceLocation KIND = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "a_kind");

    private RelicSalvageGameTests() {}

    private static void core(ServerLevel space, BlockPos at) {
        space.setBlock(at, ModBlocks.RELIC_CORE.get().defaultBlockState(), 3);
        ((RelicCoreBlockEntity) space.getBlockEntity(at)).setKind(KIND);
    }

    private static void salvageTool(ServerPlayer player) {
        TestPlayers.installModule(player, ModuleKind.TOOL, 0, new ItemStack(ModItems.SALVAGE_TOOL.get()));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    /** The Salvage Tool takes a core out whole, with its kind. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theSalvageToolCutsOutACoreWhole(GameTestHelper helper) {
        BlockPos at = new BlockPos(198_800, 300, 8);
        TestAreas.inLoadedArea(helper, at, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 1.5, at.getY(), at.getZ() + 0.5);
            try {
                player.getInventory().clearContent();
                salvageTool(player);
                core(space, at);
                helper.assertTrue(player.gameMode.destroyBlock(at) || space.getBlockState(at).isAir(), "the core did not break");
                helper.assertTrue(space.getBlockState(at).isAir(), "the core is still there");
                ItemStack carried = player.getInventory().items.stream().filter(stack -> stack.is(ModItems.DATA_CORE.get())).findFirst().orElse(ItemStack.EMPTY);
                helper.assertTrue(KIND.equals(carried.get(ModDataComponents.RELIC_KIND.get())), "the Data Core came out as " + carried);
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /** Anything else breaks a core, and one shard of its kind survives. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anythingElseShattersACore(GameTestHelper helper) {
        BlockPos at = new BlockPos(199_200, 300, 8);
        TestAreas.inEntityTickingArea(helper, at, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 1.5, at.getY(), at.getZ() + 0.5);
            try {
                player.getInventory().clearContent();
                core(space, at);
                player.gameMode.destroyBlock(at);
                helper.assertTrue(space.getBlockState(at).isAir(), "the core is still there");
                List<ItemEntity> dropped = space.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(2.0));
                helper.assertTrue(dropped.size() == 1 && dropped.get(0).getItem().is(ModItems.DATA_SHARD.get())
                        && KIND.equals(dropped.get(0).getItem().get(ModDataComponents.RELIC_KIND.get())), "it left " + dropped);
                dropped.forEach(ItemEntity::discard);
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /**
     * An item given through NeoForge's player item handler, as {@code ItemHandlerHelper.giveItemToPlayer} and addons give one (i054), goes
     * where a picked-up item would: never into the empty hand that holds a tool while another slot is free, even when that slot is asked
     * for, and never into a locked slot, even one that holds the same item. With every other open slot full, the hand takes it; with the
     * hand full too, it is dropped.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aGivenItemKeepsOutOfTheToolHandAndLockedSlots(GameTestHelper helper) {
        BlockPos at = new BlockPos(219_600, 300, 8);
        // The dropped item is looked up as an entity, so the area must tick entities, not just be loaded.
        TestAreas.inEntityTickingArea(helper, at, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 1.5, at.getY(), at.getZ() + 0.5);
            try {
                Inventory inventory = player.getInventory();
                inventory.clearContent();
                salvageTool(player);
                helper.assertTrue(inventory.selected == 0 && InventoryLock.isLocked(player, 18) && !InventoryLock.isLocked(player, 17),
                        "the test expects hand slot 0 and the lock from slot 18");

                ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(Items.DIAMOND), 0);
                helper.assertTrue(inventory.items.get(0).isEmpty(), "a given item went into the tool's hand: " + inventory.items.get(0));
                helper.assertTrue(inventory.items.get(1).is(Items.DIAMOND), "a given item is not in the first free slot: " + inventory.items.get(1));

                for (int slot = 1; slot < 18; slot++) {
                    inventory.items.set(slot, new ItemStack(Items.STONE, 64));
                }
                ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(Items.EMERALD));
                helper.assertTrue(inventory.items.get(0).is(Items.EMERALD), "with every open slot full, a given item is not in the hand: "
                        + inventory.items.get(0));

                // A locked slot that already holds the same item (a body that shrank keeps what its locked rows held) takes no more of it.
                inventory.items.set(20, new ItemStack(Items.GOLD_INGOT, 5));
                ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(Items.GOLD_INGOT));
                helper.assertTrue(inventory.items.get(20).is(Items.GOLD_INGOT) && inventory.items.get(20).getCount() == 5,
                        "a locked slot holding gold took more: " + inventory.items.get(20));
                for (int slot = 18; slot < 36; slot++) {
                    helper.assertTrue(slot == 20 || inventory.items.get(slot).isEmpty(), "locked slot " + slot + " took " + inventory.items.get(slot));
                }
                List<ItemEntity> dropped = space.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(8), item -> item.getItem().is(Items.GOLD_INGOT));
                helper.assertTrue(dropped.size() == 1, "with no open slot, the given item was not dropped: " + dropped);
                dropped.forEach(ItemEntity::discard);
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /**
     * A core cut out whole goes where a picked-up item would: never into the empty hand that holds the Salvage Tool while another slot
     * is free, and never into a locked slot. With every other open slot full, the hand takes it, as it would a picked-up item.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCutOutCoreKeepsOutOfTheToolHandAndLockedSlots(GameTestHelper helper) {
        BlockPos at = new BlockPos(219_800, 300, 8);
        TestAreas.inLoadedArea(helper, at, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 1.5, at.getY(), at.getZ() + 0.5);
            try {
                Inventory inventory = player.getInventory();
                inventory.clearContent();
                salvageTool(player);
                helper.assertTrue(inventory.selected == 0 && InventoryLock.isLocked(player, 18) && !InventoryLock.isLocked(player, 17),
                        "the test expects hand slot 0 and the lock from slot 18");

                core(space, at);
                player.gameMode.destroyBlock(at);
                helper.assertTrue(inventory.items.get(0).isEmpty(), "the core went into the tool's hand: " + inventory.items.get(0));
                helper.assertTrue(inventory.items.get(1).is(ModItems.DATA_CORE.get()), "the core is not in the first free slot: " + inventory.items.get(1));

                for (int slot = 1; slot < 18; slot++) {
                    inventory.items.set(slot, new ItemStack(Items.STONE, 64));
                }
                core(space, at);
                player.gameMode.destroyBlock(at);
                for (int slot = 18; slot < 36; slot++) {
                    helper.assertTrue(inventory.items.get(slot).isEmpty(), "locked slot " + slot + " took " + inventory.items.get(slot));
                }
                helper.assertTrue(inventory.items.get(0).is(ModItems.DATA_CORE.get()), "with every open slot full, the core is not in the hand: "
                        + inventory.items.get(0));
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /** A drill or a blast is no gentler than a hand: a core broken with no player leaves its shard too. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCoreBrokenByNoOneLeavesAShard(GameTestHelper helper) {
        BlockPos at = new BlockPos(201_600, 300, 8);
        TestAreas.inEntityTickingArea(helper, at, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            core(space, at);
            space.destroyBlock(at, true);
            List<ItemEntity> dropped = space.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(2.0));
            helper.assertTrue(dropped.size() == 1 && KIND.equals(dropped.get(0).getItem().get(ModDataComponents.RELIC_KIND.get())), "it left " + dropped);
            dropped.forEach(ItemEntity::discard);
            helper.succeed();
        });
    }

    /** A hull plate has no recipe to refund, so its value comes from the data map, with no item left behind. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theHullBreaksDownForDust(GameTestHelper helper) {
        BlockPos at = new BlockPos(199_600, 300, 8);
        TestAreas.inEntityTickingArea(helper, at, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 1.5, at.getY(), at.getZ() + 0.5);
            try {
                salvageTool(player);
                player.setData(ModAttachments.DUST, new DustData(java.util.Map.of()));
                space.setBlock(at, ModBlocks.RELIC_HULL.get().defaultBlockState(), 3);
                player.gameMode.destroyBlock(at);
                float expected = Salvage.valueOf(ModItems.RELIC_HULL.get()).giveTo(new DustData(java.util.Map.of()), 1_000f).get(DustKinds.METALLIC);
                float got = player.getData(ModAttachments.DUST).get(DustKinds.METALLIC);
                helper.assertTrue(expected > 0f && got == expected, "gained " + got + ", worth " + expected);
                helper.assertTrue(space.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(2.0)).isEmpty(), "it left an item");
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /** Each story prop of a wreck salvages for its value, a scrap's worth, and leaves nothing behind; broken otherwise it drops a scrap. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void eachStoryPropSalvagesForAScrapsWorth(GameTestHelper helper) {
        BlockPos at = new BlockPos(199_640, 300, 8);
        TestAreas.inEntityTickingArea(helper, at, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 1.5, at.getY(), at.getZ() + 0.5);
            try {
                salvageTool(player);
                var props = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getTag(ModBlocks.RELIC_PROPS).orElseThrow();
                helper.assertTrue(props.size() == 4, "the props tag holds " + props.size());
                DustData scrap = Salvage.valueOf(ModItems.RELIC_SCRAP.get()).giveTo(new DustData(java.util.Map.of()), 1_000f);
                for (var prop : props) {
                    player.setData(ModAttachments.DUST, new DustData(java.util.Map.of()));
                    space.setBlock(at, prop.value().defaultBlockState(), 3);
                    player.gameMode.destroyBlock(at);
                    DustData got = player.getData(ModAttachments.DUST);
                    helper.assertTrue(got.get(DustKinds.METALLIC) > 0f && got.get(DustKinds.METALLIC) == scrap.get(DustKinds.METALLIC)
                            && got.get(DustKinds.CARBON) == scrap.get(DustKinds.CARBON), prop.getRegisteredName() + " gave " + got + ", a scrap is " + scrap);
                    helper.assertTrue(space.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(2.0)).isEmpty(), prop.getRegisteredName() + " left an item");
                }
                var drops = net.minecraft.world.level.block.Block.getDrops(ModBlocks.RELIC_CARGO_RACK.get().defaultBlockState(), space, at, null);
                helper.assertTrue(drops.size() == 1 && drops.get(0).is(ModItems.RELIC_SCRAP.get()), "a rack broken otherwise drops " + drops);
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /** A pack can price what it likes, and what isn't listed has no value. */
    @GameTest(template = "empty")
    public static void aPackSetsWhatSomethingIsWorth(GameTestHelper helper) {
        helper.assertTrue(Salvage.valueOf(Items.FLINT) != null, "the pack's value did not load");
        helper.assertTrue(Salvage.valueOf(Items.DIRT) == null, "dirt has a value");
        helper.succeed();
    }

    /** Whether the last line the player was sent is scrap's "no room" line, on the action bar, naming the dust {@code kind}. */
    private static boolean noRoomFor(List<net.minecraft.network.protocol.Packet<?>> said, ServerPlayer player, net.minecraft.resources.ResourceLocation kind) {
        return !said.isEmpty() && said.get(said.size() - 1) instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket packet && packet.overlay()
                && packet.content().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents line
                && line.getKey().equals("message.void_reclaimer.relic_scrap.no_room") && DustKinds.name(player.registryAccess(), kind).equals(line.getArgs()[0]);
    }

    /** Used, scrap breaks down into dust, and only as much as there is room for; with no room for a piece it says for which dust. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void scrapBreaksDownUntilThereIsNoRoom(GameTestHelper helper) {
        BlockPos at = new BlockPos(200_000, 300, 8);
        TestAreas.inLoadedArea(helper, at, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            try {
                float capacity = DustData.capacity(player);
                float each = Salvage.valueOf(ModItems.RELIC_SCRAP.get()).giveTo(new DustData(java.util.Map.of()), 1_000f).get(DustKinds.METALLIC);
                player.setData(ModAttachments.DUST, new DustData(java.util.Map.of()).add(DustKinds.METALLIC, capacity - each * 2.5f, capacity));
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.RELIC_SCRAP.get(), 10));
                ModItems.RELIC_SCRAP.get().use(player.serverLevel(), player, InteractionHand.MAIN_HAND);
                helper.assertTrue(player.getMainHandItem().getCount() == 8, "two fit whole, and the stack is now " + player.getMainHandItem().getCount());
                var said = TestPlayers.recordPackets(player, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
                ModItems.RELIC_SCRAP.get().use(player.serverLevel(), player, InteractionHand.MAIN_HAND);
                helper.assertTrue(player.getMainHandItem().getCount() == 8, "scrap went with no room for it");
                helper.assertTrue(noRoomFor(said, player, DustKinds.METALLIC), "with Metallic dust full it said " + said);
                // Carbon alone full: the piece is worth some of it, so it stays whole, and that is the dust named.
                player.setData(ModAttachments.DUST, new DustData(java.util.Map.of()).add(DustKinds.CARBON, capacity, capacity));
                ModItems.RELIC_SCRAP.get().use(player.serverLevel(), player, InteractionHand.MAIN_HAND);
                helper.assertTrue(player.getMainHandItem().getCount() == 8 && noRoomFor(said, player, DustKinds.CARBON), "with Carbon dust full it said " + said);
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /** One locker of a wreck holds its prize, and the rest its stores. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void oneLockerHoldsTheWrecksPrize(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        Relics.Entry entry = Relics.designs(space).stream().filter(known -> known.id().getPath().equals("stone_wreck")).findFirst().orElseThrow();
        BlockPos at = new BlockPos(200_400, 300, 8);
        TestAreas.inLoadedArea(helper, at, 3, () -> {
            for (long seed = 0; seed < 40; seed++) {
                RelicField.Spot spot = new RelicField.Spot(0, 0, at, seed, 0);
                List<Relics.Placed> blocks = Relics.build(helper.getLevel().getServer(), spot, entry);
                List<BlockPos> lockers = blocks.stream().filter(block -> block.state().is(ModBlocks.RELIC_LOCKER.get())).map(Relics.Placed::at).distinct().toList();
                Relics.write(space, entry, blocks, pos -> true);
                long prizes = lockers.stream().filter(pos -> entry.design().prize().equals(java.util.Optional.ofNullable(((RandomizableContainerBlockEntity) space.getBlockEntity(pos)).getLootTable()))).count();
                helper.assertTrue(prizes == 1, prizes + " of " + lockers.size() + " lockers hold the prize at seed " + seed);
                blocks.forEach(block -> space.setBlock(block.at(), Blocks.AIR.defaultBlockState(), 2));
            }
            helper.succeed();
        });
    }
}
