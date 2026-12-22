package com.voidreclaimer.gametest.perf;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.debug.TickCost;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestBodies;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.HoldRule;
import com.voidreclaimer.space.hold.Holds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/** {@code /void_reclaimer debug tickcost}: a short measurement names every covered handler, and nothing is timed once it has ended. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TickCostGameTests {
    private static final int TICKS = 10;
    /** Where the test's Helm stands, two blocks west of the player. */
    private static final BlockPos HELM = new BlockPos(693_498, 80, 0);
    /** The stone the test's held pig stands on, two blocks south of the player. */
    private static final BlockPos FLOOR = new BlockPos(693_500, 79, 2);
    /** Ticks watched after the report, in which nothing may be timed. */
    private static final int AFTER = 5;

    private TickCostGameTests() {}

    /**
     * A player ticks (the body's energy) in an entity-ticking chunk of deep space beside a loose item (the field's pull), a Helm on no
     * ship (its own tick) and a pig held in the world's frame on a stone (its held travel), and the server and level ticks run the rest
     * (the jump spools' tick runs with none spooling), so every covered handler runs in the measurement and has a line of its own.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aMeasurementNamesEveryCoveredHandlerAndNothingIsTimedAfter(GameTestHelper helper) {
        BlockPos origin = new BlockPos(693_500, 80, 0);
        TestAreas.inEntityTickingArea(helper, origin, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ItemEntity item = new ItemEntity(space, origin.getX() + 1.5, origin.getY(), origin.getZ() + 0.5, new ItemStack(Items.STONE));
            item.setNeverPickUp();
            space.addFreshEntity(item);
            space.setBlock(HELM, ModBlocks.HELM.get().defaultBlockState(), 3);
            space.setBlock(FLOOR, Blocks.STONE.defaultBlockState(), 3);
            Pig pig = EntityType.PIG.create(space);
            pig.moveTo(FLOOR.getX() + 0.5, FLOOR.getY() + 1.0, FLOOR.getZ() + 0.5, 0f, 0f);
            pig.goalSelector.removeAllGoals(goal -> true);
            space.addFreshEntity(pig);
            Holds.holdInWorld(pig, Direction.UP, 0.08, HoldRule.axis(Direction.UP));
            List<Entity> things = List.of(item, pig);
            MinecraftServer server = space.getServer();
            List<List<String>> reports = new ArrayList<>();
            String refused = TickCost.begin(server, TICKS, reports::add);
            if (refused != null) {
                done(player, things);
                helper.fail("the measurement didn't start: " + refused);
                return;
            }
            String second = TickCost.begin(server, TICKS, lines -> {});
            if (second == null) {
                done(player, things);
                helper.fail("a second measurement started beside the first");
                return;
            }
            untilReported(helper, player, things, reports, 0);
        });
    }

    /** The batch of the rows by type: nothing else runs beside it, so its measurement is the only one. */
    private static final String TYPES_BATCH = "tickcost_types";
    /** Where the rows-by-type test's Solar Panel stands, on a stone; its loose item floats two blocks east. */
    private static final BlockPos TYPES_PANEL = new BlockPos(696_500, 80, 0);
    /**
     * A vanilla furnace two blocks west of the panel: its server ticker is never null, so a block entity not ours ticks in the measurement
     * and the check that no {@code block entity minecraft:} row is printed has a real ticker to refuse.
     */
    private static final BlockPos TYPES_FURNACE = TYPES_PANEL.west(2);

    /**
     * The rows by type (rows n1201d-tickcost-per-blockentity and n1201f-entity-tick-cost): a Solar Panel of ours ticking in deep space
     * and a loose item beside it each get a row of their type in a measurement, in the blocks under the handlers, a vanilla furnace ticking
     * beside them gets none, and once the report is in, ticking them on times nothing and gives neither a row.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = TYPES_BATCH)
    public static void ourBlockEntitiesAndEveryEntityGetARowOfTheirTypeDuringAMeasurementOnly(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, TYPES_PANEL, 2, () -> {
            space.setBlock(TYPES_PANEL.below(), Blocks.STONE.defaultBlockState(), 3);
            space.setBlock(TYPES_PANEL, Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(TYPES_PANEL, ModBlocks.SOLAR_PANEL.get().defaultBlockState(), 3);
            space.setBlock(TYPES_FURNACE, Blocks.FURNACE.defaultBlockState(), 3);
            if (!(space.getBlockEntity(TYPES_FURNACE) instanceof AbstractFurnaceBlockEntity)) {
                typesDone(space, null);
                helper.fail("no furnace block entity at " + TYPES_FURNACE.toShortString());
                return;
            }
            ItemEntity item = new ItemEntity(space, TYPES_PANEL.getX() + 2.5, TYPES_PANEL.getY() + 0.5, TYPES_PANEL.getZ() + 0.5,
                    new ItemStack(Items.STONE), 0.0, 0.0, 0.0);
            item.setNeverPickUp();
            item.setUnlimitedLifetime();
            space.addFreshEntity(item);
            List<List<String>> reports = new ArrayList<>();
            String refused = TickCost.begin(space.getServer(), TICKS, reports::add);
            if (refused != null) {
                typesDone(space, item);
                helper.fail("the measurement didn't start: " + refused);
                return;
            }
            untilTypesReported(helper, space, item, reports, 0);
        });
    }

    /** Waits for the report, reads its rows by type, then watches a few ticks in which nothing may be timed. */
    private static void untilTypesReported(GameTestHelper helper, ServerLevel space, ItemEntity item, List<List<String>> reports, int waited) {
        if (reports.isEmpty()) {
            if (waited > TICKS + 20) {
                typesDone(space, item);
                helper.fail("no report after " + waited + " ticks");
                return;
            }
            helper.runAfterDelay(1, () -> untilTypesReported(helper, space, item, reports, waited + 1));
            return;
        }
        List<String> lines = reports.get(0);
        String all = String.join("\n", lines);
        int blockEntities = -1;
        int entities = -1;
        for (int i = 0; i < lines.size(); i++) {
            blockEntities = lines.get(i).startsWith("Our block entities by type, ") ? i : blockEntities;
            entities = lines.get(i).startsWith("Entities by type, ") ? i : entities;
        }
        String panel = "  " + TickCost.BLOCK_ENTITY_ROW + "void_reclaimer:solar_panel: ";
        String loose = "  " + TickCost.ENTITY_ROW + "minecraft:item: ";
        int panelAt = indexOf(lines, panel);
        int looseAt = indexOf(lines, loose);
        if (blockEntities < 0 || panelAt <= blockEntities || entities <= panelAt || looseAt <= entities) {
            typesDone(space, item);
            helper.fail("no Solar Panel row in the block entities' block and loose item row in the entities' block:\n" + all);
            return;
        }
        if (lines.stream().anyMatch(line -> line.startsWith("  " + TickCost.BLOCK_ENTITY_ROW + "minecraft:"))) {
            typesDone(space, item);
            helper.fail("a block entity type not ours (the furnace) has a row:\n" + all);
            return;
        }
        VoidReclaimer.LOGGER.info("tickcost by type: {} / {}", lines.get(panelAt).strip(), lines.get(looseAt).strip());
        long timed = TickCost.timed();
        helper.runAfterDelay(1, () -> afterTypesReport(helper, space, item, reports, timed, 1));
    }

    /** With no measurement running, the panel and the item tick on and nothing is timed, and neither has a row to be timed under. */
    private static void afterTypesReport(GameTestHelper helper, ServerLevel space, ItemEntity item, List<List<String>> reports, long timed, int tick) {
        if (TickCost.timed() != timed || TickCost.running() || reports.size() != 1 || TickCost.entityRow(item) != null) {
            typesDone(space, item);
            helper.fail("timing went on after the report: " + (TickCost.timed() - timed) + " more calls timed, " + reports.size() + " reports");
            return;
        }
        if (tick < AFTER) {
            helper.runAfterDelay(1, () -> afterTypesReport(helper, space, item, reports, timed, tick + 1));
            return;
        }
        typesDone(space, item);
        helper.succeed();
    }

    private static int indexOf(List<String> lines, String start) {
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).startsWith(start)) {
                return i;
            }
        }
        return -1;
    }

    private static void typesDone(ServerLevel space, ItemEntity item) {
        if (item != null) {
            item.discard();
        }
        space.setBlock(TYPES_FURNACE, Blocks.AIR.defaultBlockState(), 3);
        space.setBlock(TYPES_PANEL, Blocks.AIR.defaultBlockState(), 3);
        space.setBlock(TYPES_PANEL.below(), Blocks.AIR.defaultBlockState(), 3);
    }

    /** The batch of the held-bodies count: nothing else runs beside it, so no other test's held bodies are in the count. */
    private static final String HELD_BATCH = "tickcost_held";
    /** The middle of the held-bodies count's deck. */
    private static final BlockPos HELD_DECK = new BlockPos(697_500, 230, 0);

    @AfterBatch(batch = HELD_BATCH)
    public static void afterHeldBatch(ServerLevel level) {
        ServerLevel space = level.getServer().getLevel(ModDimensions.DEEP_SPACE);
        if (space != null) {
            HeldDecks.removeShipsNear(space, HELD_DECK, 60);
        }
    }

    /**
     * The held-bodies line beside the held travel row (row n1201g-tickcost-row-counts): on one deck, two skiff shells parked as big
     * bodies, three pigs held as bodies of one box, a player held and a loose item held, so a measurement says 5.0 mobs and shells a
     * tick, 2.0 of them parked big bodies, and 1.0 players, none parked big, over whatever an earlier batch left held (counted first):
     * the item is held but is no body, so it is not counted.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = HELD_BATCH)
    public static void theHeldLineCountsTheParkedBigBodiesBesideTheHeldTravel(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        TestAreas.inEntityTickingArea(helper, space, HELD_DECK, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, HELD_DECK, 14, new Quaterniond(), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                int[] before = heldNow(space.getServer());
                List<Entity> things = new ArrayList<>();
                for (int side : new int[] {-8, 8}) {
                    Vec3 at = deck.world(deck.local(side, 0.0, -6.0));
                    BodyHost shell = BodyHost.spawn(space, at, HostRole.SHELL, TestBodies.of(helper, TestBodies.SKIFF), null);
                    things.add(shell);
                    Holds.holdParked(shell, deck.ship(), Direction.UP, HeldDecks.PULL);
                }
                for (int x : new int[] {-4, 0, 4}) {
                    things.add(HeldDecks.heldAt(space, deck, EntityType.PIG.create(space), deck.local(x, 0.0, 10.0)));
                }
                // A loose item held on the same deck: held, but no body, so the line must leave it out.
                net.minecraft.world.entity.item.ItemEntity item = new net.minecraft.world.entity.item.ItemEntity(space, 0.0, 0.0, 0.0,
                        new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COBBLESTONE), 0.0, 0.0, 0.0);
                item.setNeverPickUp();
                item.setUnlimitedLifetime();
                things.add(HeldDecks.heldAt(space, deck, item, deck.local(8.0, 0.0, 10.0)));
                Vec3 standing = deck.world(deck.local(0.0, 0.0, 6.0));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, standing.x, standing.y, standing.z);
                Holds.hold(player, deck.ship(), Direction.UP, HeldDecks.PULL);
                int big = (int) things.stream().filter(thing -> Holds.of(thing) != null && Holds.of(thing).big()).count();
                if (big != 2 || !Holds.isHeld(player) || !Holds.isHeld(item)) {
                    heldDone(space, deck, player, things);
                    helper.fail("the test's bodies weren't held as meant: " + big + " parked big, the player held " + Holds.isHeld(player)
                            + ", the item held " + Holds.isHeld(item));
                    return;
                }
                List<List<String>> reports = new ArrayList<>();
                String refused = TickCost.begin(space.getServer(), TICKS, reports::add);
                if (refused != null) {
                    heldDone(space, deck, player, things);
                    helper.fail("the measurement didn't start: " + refused);
                    return;
                }
                untilHeldReported(helper, space, deck, player, things, reports, before, 0);
            });
        });
    }

    /** Waits for the report, then reads its held line, which must stand right under the held travel row. */
    private static void untilHeldReported(GameTestHelper helper, ServerLevel space, HeldDecks.Deck deck, ServerPlayer player, List<Entity> things,
            List<List<String>> reports, int[] before, int waited) {
        if (reports.isEmpty()) {
            if (waited > TICKS + 20) {
                heldDone(space, deck, player, things);
                helper.fail("no report after " + waited + " ticks");
                return;
            }
            helper.runAfterDelay(1, () -> untilHeldReported(helper, space, deck, player, things, reports, before, waited + 1));
            return;
        }
        int[] after = heldNow(space.getServer());
        heldDone(space, deck, player, things);
        List<String> lines = reports.get(0);
        String all = String.join("\n", lines);
        VoidReclaimer.LOGGER.info("tickcost held count: held before the test {}, at the report {}", java.util.Arrays.toString(before),
                java.util.Arrays.toString(after));
        String expected = String.format(java.util.Locale.ROOT,
                "    held bodies: %.1f mobs and shells a tick, %.1f of them parked big bodies; %.1f players a tick, %.1f of them parked big bodies",
                before[0] + 5.0, before[1] + 2.0, before[2] + 1.0, (double) before[3]);
        int travel = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).startsWith("  " + TickCost.HELD_TRAVEL + ": ")) {
                travel = i;
            }
        }
        if (travel < 0 || travel + 1 >= lines.size() || !lines.get(travel + 1).equals(expected)) {
            helper.fail("no held line as meant under the held travel row; meant:\n" + expected + "\nthe report:\n" + all);
            return;
        }
        VoidReclaimer.LOGGER.info("tickcost held count: {}", lines.get(travel + 1).strip());
        helper.succeed();
    }

    /**
     * The bodies held now across the server's levels, counted here on their own: {mobs and shells, parked big; players, parked big}. A
     * held loose item or XP orb is no body.
     */
    private static int[] heldNow(MinecraftServer server) {
        int[] counts = new int[4];
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity body : Holds.held(level)) {
                var hold = Holds.of(body);
                if (hold != null && body instanceof net.minecraft.world.entity.LivingEntity) {
                    int at = body instanceof net.minecraft.world.entity.player.Player ? 2 : 0;
                    counts[at]++;
                    counts[at + 1] += hold.big() ? 1 : 0;
                }
            }
        }
        return counts;
    }

    private static void heldDone(ServerLevel space, HeldDecks.Deck deck, ServerPlayer player, List<Entity> things) {
        for (Entity thing : things) {
            Holds.release(thing);
            thing.discard();
        }
        Holds.release(player);
        TestPlayers.remove(player);
        deck.remove(space);
    }

    /** Ticks the player each tick until the report comes, then checks it. */
    private static void untilReported(GameTestHelper helper, ServerPlayer player, List<Entity> things, List<List<String>> reports, int waited) {
        player.doTick();
        if (reports.isEmpty()) {
            if (waited > TICKS + 20) {
                done(player, things);
                helper.fail("no report after " + waited + " ticks");
                return;
            }
            helper.runAfterDelay(1, () -> untilReported(helper, player, things, reports, waited + 1));
            return;
        }
        List<String> lines = reports.get(0);
        String all = String.join("\n", lines);
        if (!lines.get(0).startsWith("Tick cost over " + TICKS + " ticks:")) {
            done(player, things);
            helper.fail("the report doesn't start with its ticks: " + all);
            return;
        }
        for (String name : TickCost.COVERED) {
            if (lines.stream().noneMatch(line -> line.startsWith("  " + name + ": "))) {
                done(player, things);
                helper.fail("the report has no line for " + name + ":\n" + all);
                return;
            }
        }
        long timed = TickCost.timed();
        helper.runAfterDelay(1, () -> afterReport(helper, player, things, reports, timed, 1));
    }

    /** With no measurement running, ticking the same handlers times nothing and no second report comes. */
    private static void afterReport(GameTestHelper helper, ServerPlayer player, List<Entity> things, List<List<String>> reports, long timed, int tick) {
        player.doTick();
        if (TickCost.timed() != timed || TickCost.running() || reports.size() != 1) {
            done(player, things);
            helper.fail("timing went on after the report: " + (TickCost.timed() - timed) + " more calls timed, " + reports.size() + " reports");
            return;
        }
        if (tick < AFTER) {
            helper.runAfterDelay(1, () -> afterReport(helper, player, things, reports, timed, tick + 1));
            return;
        }
        done(player, things);
        helper.succeed();
    }

    private static void done(ServerPlayer player, List<Entity> things) {
        ServerLevel space = player.serverLevel();
        for (Entity thing : things) {
            Holds.release(thing);
            thing.discard();
        }
        TestPlayers.remove(player);
        // Its top first, which a Helm grows over itself once a second.
        space.setBlock(HELM.above(), Blocks.AIR.defaultBlockState(), 3);
        space.setBlock(HELM, Blocks.AIR.defaultBlockState(), 3);
        space.setBlock(FLOOR, Blocks.AIR.defaultBlockState(), 3);
    }
}
