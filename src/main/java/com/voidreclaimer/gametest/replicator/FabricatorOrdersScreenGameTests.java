package com.voidreclaimer.gametest.replicator;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.fabricator.Fabricator;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorMenu;
import com.voidreclaimer.fabricator.StockOrder;
import com.voidreclaimer.fabricator.StockOrders;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.network.FabricatorActionPayload;
import com.voidreclaimer.network.FabricatorOrdersPayload;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.replicator.Replicator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Standing orders given from a Fabricator's screen (the owner's approved item: "a way to give orders in the screen"): what the screen's
 * menu is sent of the orders (they are not in the block's updates, as the saved patterns are not), and the two actions, set and clear.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class FabricatorOrdersScreenGameTests {
    private static final ResourceLocation STICK = ResourceLocation.withDefaultNamespace("stick");
    private static final ResourceLocation CHEST = ResourceLocation.withDefaultNamespace("chest");
    private static final ResourceLocation BOWL = ResourceLocation.withDefaultNamespace("bowl");

    private static FabricatorBlockEntity fabricatorAt(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
        return (FabricatorBlockEntity) level.getBlockEntity(pos);
    }

    /** The orders of a payload, without how they stand; empty for none sent. */
    private static List<StockOrder> kept(FabricatorOrdersPayload payload) {
        return payload == null ? List.of() : payload.orders().stream().map(StockOrders.Standing::order).toList();
    }

    /**
     * Sent at once when the screen opens, then once for each order given, changed, taken away, what can't be read appearing and its being
     * let go, and not for what changes nothing (the same order again, taking away one that is not there). The client's menu takes what it
     * is sent, and only for its own block.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aScreenIsSentTheOrdersWhenItOpensAndWhenTheyChange(GameTestHelper helper) {
        BlockPos pos = new BlockPos(610_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var registries = level.registryAccess();
            FabricatorBlockEntity fabricator = fabricatorAt(level, pos);
            helper.assertTrue(fabricator.setOrder(new StockOrder(STICK, 8), 8) && fabricator.setOrder(new StockOrder(BOWL, 4), 8), "the orders were refused");
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            // Not opened with openMenu: opening broadcasts at once, and the orders are sent then, before this test asks (as to a real player).
            FabricatorMenu menu = new FabricatorMenu(1, player.getInventory(), fabricator);
            player.containerMenu = menu;
            FabricatorOrdersPayload first = menu.ordersUpdate();
            helper.assertTrue(first != null && first.pos().equals(pos) && kept(first).equals(List.of(new StockOrder(STICK, 8), new StockOrder(BOWL, 4)))
                    && first.unread() == 0, "the screen should be sent both orders as it opens: " + first);
            helper.assertTrue(menu.ordersUpdate() == null, "the same orders were sent twice");
            // An order given, once.
            helper.assertTrue(fabricator.setOrder(new StockOrder(CHEST, 2), 8), "the third order was refused");
            FabricatorOrdersPayload given = menu.ordersUpdate();
            helper.assertTrue(given != null && kept(given).equals(List.of(new StockOrder(STICK, 8), new StockOrder(BOWL, 4), new StockOrder(CHEST, 2))), "an order given should be sent: " + given);
            helper.assertTrue(menu.ordersUpdate() == null, "the order was sent twice");
            // What changes nothing is not sent.
            helper.assertTrue(fabricator.setOrder(new StockOrder(CHEST, 2), 8) && menu.ordersUpdate() == null, "the same order again was sent as a change");
            helper.assertTrue(!fabricator.clearOrder(ResourceLocation.withDefaultNamespace("furnace")) && menu.ordersUpdate() == null,
                    "taking away an order that is not there was sent as a change");
            helper.assertTrue(!fabricator.setOrder(new StockOrder(ResourceLocation.withDefaultNamespace("torch"), 1), 3) && menu.ordersUpdate() == null,
                    "an order refused for the most was sent as a change");
            // An order changed keeps its place, and is sent.
            helper.assertTrue(fabricator.setOrder(new StockOrder(STICK, 16), 8), "the order was not changed");
            FabricatorOrdersPayload changed = menu.ordersUpdate();
            helper.assertTrue(changed != null && kept(changed).equals(List.of(new StockOrder(STICK, 16), new StockOrder(BOWL, 4), new StockOrder(CHEST, 2))),
                    "an order changed should be sent in its place: " + changed);
            helper.assertTrue(menu.ordersUpdate() == null, "the change was sent twice");
            // Taken away, once.
            helper.assertTrue(fabricator.clearOrder(STICK), "the order was not taken away");
            FabricatorOrdersPayload taken = menu.ordersUpdate();
            helper.assertTrue(taken != null && kept(taken).equals(List.of(new StockOrder(BOWL, 4), new StockOrder(CHEST, 2))), "taking away should be sent: " + taken);
            helper.assertTrue(menu.ordersUpdate() == null, "taking away was sent twice");
            // What can't be read is counted, in what is sent, and then let go.
            CompoundTag edited = fabricator.saveWithFullMetadata(registries);
            ListTag list = edited.getList("stock", Tag.TAG_COMPOUND);
            CompoundTag odd = new CompoundTag();
            odd.putString("recipe", "Not An Id!");
            odd.putInt("keep", 3);
            list.add(odd);
            fabricator.loadCustomOnly(edited, registries);
            FabricatorOrdersPayload unread = menu.ordersUpdate();
            helper.assertTrue(unread != null && kept(unread).equals(List.of(new StockOrder(BOWL, 4), new StockOrder(CHEST, 2))) && unread.unread() == 1,
                    "one that can't be read should be counted: " + unread);
            helper.assertTrue(fabricator.clearUnreadOrders() == 1, "the one that can't be read was not let go");
            FabricatorOrdersPayload cleared = menu.ordersUpdate();
            helper.assertTrue(cleared != null && cleared.unread() == 0, "letting it go should be sent: " + cleared);
            helper.assertTrue(menu.ordersUpdate() == null, "letting it go was sent twice");
            // The client's menu takes what it is sent, and only for the block its screen is open on.
            helper.assertTrue(menu.orders().isEmpty() && menu.unreadOrders() == 0, "the menu held orders before it was told any");
            helper.assertTrue(!new FabricatorOrdersPayload(pos.east(), List.of(new StockOrders.Standing(new StockOrder(CHEST, 9), 0, StockOrders.State.SHORT,
                    com.voidreclaimer.fabricator.FabricatorRules.Result.MISSING_ITEMS)), 3).apply(player) && menu.orders().isEmpty(),
                    "orders for another block changed this menu");
            helper.assertTrue(unread.apply(player) && menu.orders().equals(unread.orders()) && menu.unreadOrders() == 1,
                    "the menu should hold what it was sent: " + menu.orders() + ", unread " + menu.unreadOrders());
            player.closeContainer();
            helper.assertTrue(!unread.apply(player), "orders were taken with no Fabricator screen open");
            level.removeBlock(pos, false);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /**
     * How the orders stand (what is held, as a computer's {@code getStock} counts it) is not in the order list: it moves with the storage, so
     * it is looked at once a second and sent when it differs, and not before, and an order given is sent at once with its own count.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aScreenIsSentHowTheOrdersStandAboutOnceASecond(GameTestHelper helper) {
        BlockPos pos = new BlockPos(610_400, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            FabricatorBlockEntity fabricator = fabricatorAt(level, pos);
            level.setBlock(pos.north(), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos.north(), Blocks.CHEST.defaultBlockState(), 3);
            helper.assertTrue(fabricator.setOrder(new StockOrder(STICK, 8), 8), "the order was refused");
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            FabricatorMenu menu = new FabricatorMenu(1, player.getInventory(), fabricator);
            player.containerMenu = menu;
            FabricatorOrdersPayload first = menu.ordersUpdate();
            helper.assertTrue(first != null && first.orders().size() == 1 && first.orders().get(0).held() == 0 && first.orders().get(0).state() == StockOrders.State.SHORT,
                    "the first look should say it holds none and is short: " + first);
            // The storage gains sticks: not sent until the second's look comes round, then sent once.
            ((net.minecraft.world.level.block.entity.ChestBlockEntity) level.getBlockEntity(pos.north())).setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STICK, 3));
            helper.assertTrue(menu.ordersUpdate() == null, "what the storage holds was looked at before its second was up");
            FabricatorOrdersPayload moved = null;
            for (int tick = 0; tick < FabricatorMenu.STORAGE_TICKS && moved == null; tick++) {
                moved = menu.ordersUpdate();
            }
            helper.assertTrue(moved != null && moved.orders().get(0).held() == 3 && moved.orders().get(0).order().equals(new StockOrder(STICK, 8)),
                    "the second's look should send that three are held: " + moved);
            for (int tick = 0; tick < 3 * FabricatorMenu.STORAGE_TICKS; tick++) {
                helper.assertTrue(menu.ordersUpdate() == null, "the same standing was sent again");
            }
            // Enough held: stocked, sent at the next look.
            ((net.minecraft.world.level.block.entity.ChestBlockEntity) level.getBlockEntity(pos.north())).setItem(1, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STICK, 9));
            FabricatorOrdersPayload stocked = null;
            for (int tick = 0; tick < FabricatorMenu.STORAGE_TICKS && stocked == null; tick++) {
                stocked = menu.ordersUpdate();
            }
            helper.assertTrue(stocked != null && stocked.orders().get(0).held() == 12 && stocked.orders().get(0).state() == StockOrders.State.STOCKED,
                    "twelve held of eight kept should say stocked: " + stocked);
            // An order given is sent at once, whatever is left of the second.
            helper.assertTrue(fabricator.setOrder(new StockOrder(BOWL, 2), 8), "the second order was refused");
            FabricatorOrdersPayload given = menu.ordersUpdate();
            helper.assertTrue(given != null && given.orders().size() == 2, "an order given should be sent at once: " + given);
            player.closeContainer();
            level.removeBlock(pos.north(), false);
            level.removeBlock(pos, false);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /**
     * The screen's actions act only for the open screen of that Fabricator, and give an order only for a recipe the player could queue now
     * (not one that is not there or that a furnace runs, not one of ours behind a milestone they have not reached, and in a world that
     * limits crafting not one they have not learned), for 1 to the most it may keep, and only up to the config's most orders (off at 0). An
     * order changed keeps its place; the same order again, or one taken away that is not there, says it changed nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "fabricator_orders_screen")
    public static void theScreenGivesAnOrderOnlyForARecipeThePlayerCouldQueue(GameTestHelper helper) {
        BlockPos pos = new BlockPos(610_200, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            FabricatorBlockEntity fabricator = fabricatorAt(level, pos);
            // Another Fabricator beside it, so an action aimed at it is a real check: without the menu's own position it would act.
            FabricatorBlockEntity other = fabricatorAt(level, pos.east());
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            int was = Config.FABRICATOR_STOCK_ORDERS.get();
            GameRules.BooleanValue limited = level.getGameRules().getRule(GameRules.RULE_LIMITED_CRAFTING);
            boolean limitedWas = limited.get();
            try {
                helper.assertTrue(!FabricatorActionPayload.setStock(pos, STICK, 4).apply(player) && fabricator.orders().isEmpty(), "an order was given with no screen open");
                player.openMenu(fabricator);
                helper.assertTrue(FabricatorActionPayload.setStock(pos, STICK, 4).apply(player) && fabricator.orders().equals(List.of(new StockOrder(STICK, 4))),
                        "an order for the stick was not given: " + fabricator.orders());
                helper.assertTrue(!FabricatorActionPayload.setStock(pos, STICK, 4).apply(player) && fabricator.orders().size() == 1, "the same order again said it changed something");
                helper.assertTrue(!FabricatorActionPayload.setStock(pos.east(), BOWL, 4).apply(player) && other.orders().isEmpty() && fabricator.orders().size() == 1,
                        "an order was given for another Fabricator's screen: the other holds " + other.orders() + ", this one " + fabricator.orders());
                helper.assertTrue(!FabricatorActionPayload.setStock(pos, ResourceLocation.withDefaultNamespace("no_such_recipe"), 4).apply(player), "a recipe that is not there was ordered");
                helper.assertTrue(!FabricatorActionPayload.setStock(pos, ResourceLocation.withDefaultNamespace("charcoal"), 4).apply(player), "a furnace's recipe was ordered");
                // The amount: 1 to the most.
                helper.assertTrue(!FabricatorActionPayload.setStock(pos, BOWL, 0).apply(player) && !FabricatorActionPayload.setStock(pos, BOWL, -3).apply(player)
                        && !FabricatorActionPayload.setStock(pos, BOWL, StockOrder.MAX_KEEP + 1).apply(player) && fabricator.orders().size() == 1,
                        "an amount out of range was taken: " + fabricator.orders());
                helper.assertTrue(FabricatorActionPayload.setStock(pos, BOWL, StockOrder.MAX_KEEP).apply(player) && fabricator.orders().get(1).keep() == StockOrder.MAX_KEEP,
                        "the most it may keep was refused: " + fabricator.orders());
                helper.assertTrue(FabricatorActionPayload.setStock(pos, BOWL, 1).apply(player) && fabricator.orders().get(1).keep() == 1, "one was refused: " + fabricator.orders());
                // One of ours behind a milestone: refused until the player has reached it.
                ResourceLocation gated = ResourceLocation.parse("void_reclaimer_test:fabricator/locked");
                RecipeHolder<com.voidreclaimer.fabricator.FabricatingRecipe> locked = Fabricator.fabricating(level, gated);
                helper.assertTrue(locked != null && locked.value().milestone().isPresent(), "the test pack's locked recipe is not there");
                helper.assertTrue(!FabricatorActionPayload.setStock(pos, gated, 2).apply(player) && fabricator.orders().stream().noneMatch(order -> order.recipe().equals(gated)),
                        "an order behind a milestone was given");
                Replicator.store(player, Replicator.data(player).withUnlocked(locked.value().milestone().get()));
                helper.assertTrue(FabricatorActionPayload.setStock(pos, gated, 2).apply(player) && fabricator.orders().size() == 3, "an order behind a milestone the player reached was refused");
                helper.assertTrue(FabricatorActionPayload.clearStock(pos, gated).apply(player) && fabricator.orders().size() == 2, "the order was not taken away");
                // In a world that limits crafting: refused until the recipe is learned.
                var chest = Fabricator.recipe(level, CHEST);
                helper.assertTrue(chest != null, "the chest recipe is not there");
                limited.set(true, level.getServer());
                player.resetRecipes(List.<RecipeHolder<?>>of(chest));
                boolean unlearned = FabricatorActionPayload.setStock(pos, CHEST, 3).apply(player);
                player.awardRecipes(List.<RecipeHolder<?>>of(chest));
                boolean learned = FabricatorActionPayload.setStock(pos, CHEST, 3).apply(player);
                limited.set(limitedWas, level.getServer());
                helper.assertTrue(!unlearned && learned && fabricator.orders().size() == 3, "limited crafting: unlearned " + unlearned + ", learned " + learned);
                // The most, and off. An order held may still be changed at the most.
                Config.FABRICATOR_STOCK_ORDERS.set(3);
                helper.assertTrue(!FabricatorActionPayload.setStock(pos, ResourceLocation.withDefaultNamespace("torch"), 1).apply(player) && fabricator.orders().size() == 3,
                        "an order was given past the most");
                helper.assertTrue(FabricatorActionPayload.setStock(pos, STICK, 9).apply(player) && fabricator.orders().get(0).equals(new StockOrder(STICK, 9)),
                        "an order held could not be changed with the list full: " + fabricator.orders());
                Config.FABRICATOR_STOCK_ORDERS.set(0);
                helper.assertTrue(!FabricatorActionPayload.setStock(pos, STICK, 10).apply(player) && fabricator.orders().get(0).keep() == 9, "an order was changed with orders off");
                Config.FABRICATOR_STOCK_ORDERS.set(was);
                // Taking away.
                helper.assertTrue(FabricatorActionPayload.clearStock(pos, STICK).apply(player) && fabricator.orders().size() == 2 && fabricator.orders().get(0).recipe().equals(BOWL),
                        "the order was not taken away: " + fabricator.orders());
                helper.assertTrue(!FabricatorActionPayload.clearStock(pos, STICK).apply(player), "taking away what was not there said it changed something");
                helper.assertTrue(other.setOrder(new StockOrder(BOWL, 7), 8), "the other Fabricator's order was refused");
                helper.assertTrue(!FabricatorActionPayload.clearStock(pos.east(), BOWL).apply(player) && other.orders().size() == 1 && fabricator.orders().size() == 2,
                        "an order was taken away through another Fabricator's screen: the other holds " + other.orders() + ", this one " + fabricator.orders());
            } finally {
                Config.FABRICATOR_STOCK_ORDERS.set(was);
                limited.set(limitedWas, level.getServer());
            }
            player.closeContainer();
            level.removeBlock(pos.east(), false);
            level.removeBlock(pos, false);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** The count in the "Standing orders" line of what the goggles and Jade show, or -1 without the line. */
    private static int ordersLine(FabricatorBlockEntity fabricator) {
        List<net.minecraft.network.chat.Component> lines = new java.util.ArrayList<>();
        fabricator.addMachineLines(lines);
        for (var line : lines) {
            if (line.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents said
                    && said.getKey().equals("goggles.void_reclaimer.fabricator.orders")) {
                return (Integer) said.getArgs()[0];
            }
        }
        return -1;
    }

    /**
     * The goggles and Jade say how many standing orders a Fabricator holds, on the server and on a client, which is sent the count alone and
     * none of the orders. A Fabricator with none says nothing of it, the count is never saved, and a client forgets it when the orders go.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theGogglesSayHowManyOrdersAFabricatorHolds(GameTestHelper helper) {
        BlockPos pos = new BlockPos(610_600, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            var registries = level.registryAccess();
            FabricatorBlockEntity fabricator = fabricatorAt(level, pos);
            helper.assertTrue(ordersLine(fabricator) == -1, "a Fabricator with no orders says " + ordersLine(fabricator));
            helper.assertTrue(!fabricator.getUpdateTag(registries).contains("orders_held"), "the client is sent a count of nothing");
            helper.assertTrue(fabricator.setOrder(new StockOrder(STICK, 8), 8) && fabricator.setOrder(new StockOrder(BOWL, 4), 8), "the orders were refused");
            helper.assertTrue(ordersLine(fabricator) == 2, "the server's line counts " + ordersLine(fabricator) + ", not 2");
            CompoundTag sent = fabricator.getUpdateTag(registries);
            helper.assertTrue(!sent.contains("stock"), "the client is sent the orders themselves");
            FabricatorBlockEntity client = new FabricatorBlockEntity(pos, fabricator.getBlockState());
            client.loadCustomOnly(sent, registries);
            helper.assertTrue(client.orders().isEmpty(), "the client holds " + client.orders().size() + " orders");
            helper.assertTrue(ordersLine(client) == 2, "the client's line counts " + ordersLine(client) + ", not 2");
            helper.assertTrue(!fabricator.saveCustomOnly(registries).contains("orders_held"), "the count is saved");
            helper.assertTrue(fabricator.clearOrder(STICK) && fabricator.clearOrder(BOWL), "the orders were not taken away");
            client.loadCustomOnly(fabricator.getUpdateTag(registries), registries);
            helper.assertTrue(ordersLine(client) == -1, "the client still counts " + ordersLine(client) + " after the orders went");
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }
}
