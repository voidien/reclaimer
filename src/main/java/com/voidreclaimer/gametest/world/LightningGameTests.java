package com.voidreclaimer.gametest.world;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.api.event.LightningStrikeEvent;
import com.voidreclaimer.api.event.LightningStrikeEvent.Target;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.Wear;
import com.voidreclaimer.earth.Lightning;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.earth.SpireGameTests;
import com.voidreclaimer.monolith.MonolithList;
import com.voidreclaimer.monolith.Monoliths;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.weather.WeatherState;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Lightning in a Thunderstorm on ruined Earth (lightning PR 2, {@code earth/Lightning}; the Lightning Calls page, 2026-11-19): what a strike
 * hits, what takes it instead, the wear it gives, and the storm striking by itself. The strike tests call {@link Lightning#strike} from a
 * chosen spot, 30 blocks over the ground, so the random spot and the planet's ruin play no part in them.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LightningGameTests {
    private static final int CLEAR = 20;
    private static final BlockState HULL = ModBlocks.GONDOLA_HULL.get().defaultBlockState();

    private LightningGameTests() {}

    private interface Test {
        void run(ServerLevel earth, ServerPlayer player, BlockPos pos);
    }

    /**
     * {@code test} on Earth round {@code pos}, cleared, with a test player there; the player is gone after. It counts as standing, so a
     * strike passes it over for what is under it; a test of a body struck sets it off the ground.
     */
    private static void at(GameTestHelper helper, BlockPos pos, Test test) {
        ServerLevel earth = SpireGameTests.earth(helper);
        SpireGameTests.forceChunks(earth, pos, CLEAR + 16, true);
        helper.runAfterDelay(5, () -> {
            BlockPos.betweenClosed(pos.offset(-CLEAR, -CLEAR, -CLEAR), pos.offset(CLEAR, CLEAR, CLEAR)).forEach(at -> earth.setBlock(at, Blocks.AIR.defaultBlockState(), 2));
            ServerPlayer player = TestPlayers.survivalOnRuinedEarth(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            player.setOnGround(true);
            try {
                test.run(earth, player, pos);
            } finally {
                TestPlayers.remove(player);
                BlockPos.betweenClosed(pos.offset(-CLEAR, -CLEAR, -CLEAR), pos.offset(CLEAR, CLEAR, CLEAR)).forEach(at -> earth.setBlock(at, Blocks.AIR.defaultBlockState(), 2));
                SpireGameTests.forceChunks(earth, pos, CLEAR + 16, false);
            }
        });
    }

    private static void column(ServerLevel earth, BlockPos base, int height) {
        for (int y = 0; y < height; y++) {
            earth.setBlock(base.above(y), HULL, 3);
        }
    }

    private static int stage(ServerLevel level, BlockPos pos) {
        return Math.max(0, BlockWearStage.of(level.getBlockState(pos)));
    }

    private static Lightning.Settings settings() {
        return new Lightning.Settings(16.0, 32.0, 48.0, 2, 1);
    }

    /**
     * A strike hits the highest block within 16 of its spot: two stages of wear on it, one on each block touching it, none on a lower
     * column. An addon that cancels it stops all that, and is told what it would have hit.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aStrikeHitsTheHighestBlockNearItsSpotAndWearsItAndWhatTouchesIt(GameTestHelper helper) {
        at(helper, new BlockPos(300, 260, -300), (earth, player, pos) -> {
            BlockPos tall = pos.offset(6, -10, 0);
            BlockPos low = pos.offset(-6, -10, 0);
            column(earth, tall, 5);
            column(earth, low, 2);
            BlockPos top = tall.above(4);
            player.addTag(TestEventListeners.NO_LIGHTNING);
            TestEventListeners.LIGHTNING_STRIKES.removeIf(event -> event.getNear() == player);
            Optional<Lightning.Strike> stopped = Lightning.strike(earth, player, Vec3.atCenterOf(pos), settings());
            List<LightningStrikeEvent> told = TestEventListeners.LIGHTNING_STRIKES.stream().filter(event -> event.getNear() == player).toList();
            helper.assertTrue(stopped.isEmpty() && stage(earth, top) == 0, "a strike an addon cancelled still landed");
            helper.assertTrue(told.size() == 1 && told.get(0).getTarget() == Target.BLOCK && told.get(0).getBlock().equals(top)
                    && told.get(0).getWearStruck() == 2 && told.get(0).getWearTouching() == 1, "the addon was told " + told.stream()
                    .map(event -> event.getTarget() + " " + event.getBlock() + " " + event.getWearStruck() + "/" + event.getWearTouching()).toList());
            player.removeTag(TestEventListeners.NO_LIGHTNING);

            Optional<Lightning.Strike> strike = Lightning.strike(earth, player, Vec3.atCenterOf(pos), settings());
            helper.assertTrue(strike.isPresent() && strike.get().target() == Target.BLOCK && strike.get().block().equals(top) && strike.get().ship() == null,
                    "a strike hit " + strike.map(found -> found.target() + " " + found.block()).orElse("nothing") + ", not the top of the tall column " + top);
            helper.assertTrue(stage(earth, top) == 2, "the block struck is at wear stage " + stage(earth, top) + ", not 2");
            helper.assertTrue(stage(earth, top.below()) == 1, "the block under it is at wear stage " + stage(earth, top.below()) + ", not 1");
            helper.assertTrue(stage(earth, low.above(1)) == 0, "the low column wore");
            helper.succeed();
        });
    }

    /**
     * A lightning rod within 32 of what a strike would hit takes it harmlessly, with vanilla's pulse; a raised Monolith within 48 takes it
     * before a rod.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aRodOrARaisedMonolithTakesTheStrikeHarmlessly(GameTestHelper helper) {
        at(helper, new BlockPos(360, 260, -300), (earth, player, pos) -> {
            BlockPos tall = pos.offset(6, -10, 0);
            column(earth, tall, 5);
            BlockPos top = tall.above(4);
            BlockPos rod = pos.offset(-10, -10, 0);
            earth.setBlock(rod.below(), HULL, 3);
            earth.setBlock(rod, Blocks.LIGHTNING_ROD.defaultBlockState(), 3);

            Optional<Lightning.Strike> toRod = Lightning.strike(earth, player, Vec3.atCenterOf(pos), settings());
            boolean pulsed = earth.getBlockState(rod).getValue(LightningRodBlock.POWERED);
            helper.assertTrue(toRod.isPresent() && toRod.get().target() == Target.ROD && toRod.get().block().equals(rod) && toRod.get().ship() == null,
                    "a strike near a rod went to " + toRod.map(found -> found.target() + " " + found.block()).orElse("nothing"));
            helper.assertTrue(pulsed, "the rod gave no pulse");
            helper.assertTrue(stage(earth, top) == 0 && stage(earth, rod.below()) == 0, "a strike a rod took wore the column or the rod's block");

            BlockPos monolith = pos.offset(30, -40, 0);
            MonolithList before = Monoliths.of(earth);
            earth.setData(ModAttachments.MONOLITHS, before.with(new MonolithList.Entry(monolith, false, true)));
            Optional<Lightning.Strike> toMonolith;
            try {
                toMonolith = Lightning.strike(earth, player, Vec3.atCenterOf(pos), settings());
            } finally {
                earth.setData(ModAttachments.MONOLITHS, Monoliths.of(earth).without(monolith));
            }
            int height = Monoliths.shape(earth).height();
            helper.assertTrue(toMonolith.isPresent() && toMonolith.get().target() == Target.MONOLITH
                            && toMonolith.get().block().equals(monolith.above(height - 1)),
                    "a strike near a raised Monolith went to " + toMonolith.map(found -> found.target() + " " + found.block()).orElse("nothing"));
            helper.assertTrue(stage(earth, top) == 0, "a strike a Monolith took wore the column");
            helper.succeed();
        });
    }

    /**
     * A strike finds a ship's top block, by where it is in the world, over a taller-looking ground column that is lower in fact; with a rod
     * put aboard, the rod takes the next one. The strikes come three ticks after the ship is made: Sable finds a ship by where it is only
     * once it has ticked (a strike in the tick of its assembly hit the ground column).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aStrikeHitsAShipsTopBlockAndARodAboardTakesTheNext(GameTestHelper helper) {
        BlockPos pos = new BlockPos(420, 260, -300);
        ServerLevel earth = SpireGameTests.earth(helper);
        SpireGameTests.forceChunks(earth, pos, CLEAR + 16, true);
        helper.runAfterDelay(5, () -> {
            BlockPos.betweenClosed(pos.offset(-CLEAR, -CLEAR, -CLEAR), pos.offset(CLEAR, CLEAR, CLEAR)).forEach(at -> earth.setBlock(at, Blocks.AIR.defaultBlockState(), 2));
            ServerPlayer player = TestPlayers.survivalOnRuinedEarth(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            // Standing, so that its body is no target of its own (a body in flight is, lightning PR 3).
            player.setOnGround(true);
            BlockPos ground = pos.offset(8, -10, 0);
            column(earth, ground, 4);
            List<BlockPos> blocks = new ArrayList<>();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    blocks.add(pos.offset(dx, 0, dz));
                }
            }
            blocks.add(pos.above());
            blocks.forEach(at -> earth.setBlock(at, HULL, 3));
            ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(earth, pos, blocks, new BoundingBox3i(pos.offset(-1, 0, -1), pos.offset(1, 1, 1)));
            Runnable tidy = () -> {
                if (ship != null && !ship.isRemoved()) {
                    SubLevelContainer.getContainer(earth).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                }
                TestPlayers.remove(player);
                BlockPos.betweenClosed(pos.offset(-CLEAR, -CLEAR, -CLEAR), pos.offset(CLEAR, CLEAR, CLEAR)).forEach(at -> earth.setBlock(at, Blocks.AIR.defaultBlockState(), 2));
                SpireGameTests.forceChunks(earth, pos, CLEAR + 16, false);
            };
            if (ship == null) {
                tidy.run();
                helper.fail("Sable made no ship of the test deck");
                return;
            }
            helper.runAfterDelay(3, () -> {
                try {
                    Optional<Lightning.Strike> strike = Lightning.strike(earth, player, Vec3.atCenterOf(pos), settings());
                    helper.assertTrue(strike.isPresent() && strike.get().target() == Target.BLOCK && strike.get().ship() == ship,
                            "a strike over a ship hit " + strike.map(found -> found.target() + " " + found.block() + " on " + found.ship()).orElse("nothing"));
                    BlockPos struck = strike.get().block();
                    helper.assertTrue(stage(earth, struck) == 2, "the ship's block struck is at wear stage " + stage(earth, struck));
                    helper.assertTrue(strike.get().at().y > pos.getY() + 1.5, "the strike landed at " + strike.get().at() + ", below the ship's top");
                    helper.assertTrue(stage(earth, ground.above(3)) == 0, "the ground column wore");

                    BlockPos corner = struck.offset(1, -1, 1);
                    earth.setBlock(corner.above(), Blocks.LIGHTNING_ROD.defaultBlockState(), 3);
                    Optional<Lightning.Strike> toRod = Lightning.strike(earth, player, Vec3.atCenterOf(pos), settings());
                    helper.assertTrue(toRod.isPresent() && toRod.get().target() == Target.ROD && toRod.get().ship() == ship,
                            "with a rod aboard, a strike went to " + toRod.map(found -> found.target() + " " + found.block() + " on " + found.ship()).orElse("nothing"));
                    helper.assertTrue(stage(earth, struck) == 2, "a strike the rod aboard took wore the ship's top again");
                } finally {
                    tidy.run();
                }
                helper.succeed();
            });
        });
    }

    private static Map<String, Float> conditions(ServerPlayer player) {
        Map<String, Float> out = new HashMap<>();
        Bodies.data(player).sections().forEach((socket, section) -> out.put(socket, Wear.condition(section)));
        return out;
    }

    private static void allSectionsAt(ServerPlayer player, float condition) {
        for (String socket : List.copyOf(Bodies.data(player).sections().keySet())) {
            Bodies.store(player, Bodies.data(player).withSection(socket, Wear.withCondition(Bodies.data(player).section(socket), condition)));
        }
    }

    private static void energyAt(ServerPlayer player, float share) {
        EnergyData energy = player.getData(ModAttachments.ENERGY);
        Energy.update(player, new EnergyData(share * energy.capacity(), energy.capacity(), false), true);
    }

    private static float energyShare(ServerPlayer player) {
        EnergyData energy = player.getData(ModAttachments.ENERGY);
        return energy.energy() / energy.capacity();
    }

    /**
     * A body in flight over everything near is what a strike hits: one section loses up to a tenth and the body a quarter of its energy,
     * but neither goes below the last tenth, and its health is untouched. Standing on the ground, it is passed over for what is under it.
     * An addon that cancels the strike is told of the body and its losses, and nothing happens.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBodyInFlightIsStruckOnASectionAndLosesEnergyButNeverTheLastTenth(GameTestHelper helper) {
        at(helper, new BlockPos(480, 260, -300), (earth, player, pos) -> {
            BlockPos tall = pos.offset(4, -10, 0);
            column(earth, tall, 3);
            helper.assertTrue(!Bodies.data(player).sections().isEmpty(), "the test body has no sections");

            player.setOnGround(false);
            energyAt(player, 1f);
            allSectionsAt(player, 1f);
            player.addTag(TestEventListeners.NO_LIGHTNING);
            TestEventListeners.LIGHTNING_STRIKES.removeIf(event -> event.getNear() == player);
            Optional<Lightning.Strike> stopped = Lightning.strike(earth, player, Vec3.atCenterOf(pos), settings());
            List<LightningStrikeEvent> told = TestEventListeners.LIGHTNING_STRIKES.stream().filter(event -> event.getNear() == player).toList();
            player.removeTag(TestEventListeners.NO_LIGHTNING);
            helper.assertTrue(stopped.isEmpty() && energyShare(player) == 1f && conditions(player).values().stream().allMatch(c -> c == 1f),
                    "a strike an addon cancelled still harmed the body");
            helper.assertTrue(told.size() == 1 && told.get(0).getTarget() == Target.BODY && told.get(0).getBody() == player
                    && told.get(0).getSection() != null && Math.abs(told.get(0).getSectionLoss() - 0.1f) < 1e-6
                    && Math.abs(told.get(0).getEnergyLoss() - 0.25f) < 1e-6 && told.get(0).getWearStruck() == 0, "the addon was told " + told.stream()
                    .map(event -> event.getTarget() + " " + event.getSection() + " " + event.getSectionLoss() + "/" + event.getEnergyLoss()).toList());

            Optional<Lightning.Strike> strike = Lightning.strike(earth, player, Vec3.atCenterOf(pos), settings());
            helper.assertTrue(strike.isPresent() && strike.get().target() == Target.BODY && strike.get().body() == player && strike.get().section() != null,
                    "a strike over a body in flight hit " + strike.map(found -> found.target() + " " + found.block()).orElse("nothing"));
            String hit = strike.get().section();
            Map<String, Float> after = conditions(player);
            helper.assertTrue(Math.abs(energyShare(player) - 0.75f) < 1e-4, "a body struck at full energy has " + energyShare(player) + " of it, not 0.75");
            helper.assertTrue(after.get(hit) < 1f && after.get(hit) >= 0.9f - 1e-4, "the section hit, " + hit + ", is at " + after.get(hit));
            after.forEach((socket, condition) -> helper.assertTrue(socket.equals(hit) || condition == 1f, "a section not hit, " + socket + ", wore to " + condition));
            helper.assertTrue(stage(earth, tall.above(2)) == 0, "a strike on a body wore the column below");

            allSectionsAt(player, 0.12f);
            energyAt(player, 0.2f);
            float health = player.getHealth();
            for (int i = 0; i < 4; i++) {
                Lightning.strike(earth, player, Vec3.atCenterOf(pos), settings());
            }
            helper.assertTrue(Math.abs(energyShare(player) - Lightning.LAST_TENTH) < 1e-4, "four strikes from a fifth of the energy left " + energyShare(player));
            conditions(player).forEach((socket, condition) -> helper.assertTrue(condition >= Lightning.LAST_TENTH - 1e-4,
                    "strikes wore section " + socket + " to " + condition + ", below the last tenth"));
            helper.assertTrue(player.isAlive() && player.getHealth() >= Math.min(health, player.getMaxHealth()) - 1e-4f,
                    "a strike harmed the body's health: " + player.getHealth() + " of " + health);

            player.setOnGround(true);
            energyAt(player, 1f);
            Optional<Lightning.Strike> standing = Lightning.strike(earth, player, Vec3.atCenterOf(pos), settings());
            helper.assertTrue(standing.isPresent() && standing.get().target() == Target.BLOCK && standing.get().body() == null && energyShare(player) == 1f,
                    "a strike near a standing body hit " + standing.map(found -> found.target() + " " + found.block()).orElse("nothing"));
            helper.succeed();
        });
    }

    /**
     * The Thunderstorm strikes by itself: with it active on Earth, every sector untouched and a strike due every second
     * ({@code earth.lightningEvery} 1), strikes come round a player within a few seconds, each from a spot within {@code lightningReach}
     * of it (8 here, so few chunks need loading). Every one is cancelled, so the ground keeps its blocks. Alone in its batch: it sets
     * config, Earth's weather and its sectors.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "lightning_storm")
    public static void aThunderstormStrikesRoundAPlayerByItself(GameTestHelper helper) {
        ServerLevel earth = SpireGameTests.earth(helper);
        BlockPos pos = new BlockPos(300, 200, -380);
        WeatherState before = earth.getData(ModAttachments.WEATHER);
        com.voidreclaimer.earth.SectorMap sectors = com.voidreclaimer.earth.SectorMap.of(earth);
        int every = Config.LIGHTNING_EVERY.get();
        int reach = Config.LIGHTNING_REACH.get();
        SpireGameTests.forceChunks(earth, pos, 24, true);
        ServerPlayer player = TestPlayers.survivalOnRuinedEarth(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        player.setOnGround(true);
        player.addTag(TestEventListeners.NO_LIGHTNING);
        TestEventListeners.LIGHTNING_STRIKES.removeIf(event -> event.getNear() == player);
        Config.LIGHTNING_EVERY.set(1);
        Config.LIGHTNING_REACH.set(8);
        earth.setData(ModAttachments.EARTH_SECTORS, com.voidreclaimer.earth.SectorMap.NONE);
        earth.setData(ModAttachments.WEATHER, new WeatherState(Optional.of(VoidReclaimer.id("thunderstorm")), 0, 200, 1f, -1));
        helper.runAfterDelay(120, () -> {
            List<LightningStrikeEvent> told = TestEventListeners.LIGHTNING_STRIKES.stream().filter(event -> event.getNear() == player).toList();
            Vec3 at = player.position();
            Config.LIGHTNING_EVERY.set(every);
            Config.LIGHTNING_REACH.set(reach);
            earth.setData(ModAttachments.WEATHER, before);
            earth.setData(ModAttachments.EARTH_SECTORS, sectors);
            TestPlayers.remove(player);
            SpireGameTests.forceChunks(earth, pos, 24, false);
            helper.assertTrue(told.size() >= 2, "a Thunderstorm with a strike due each second struck " + told.size() + " times in 6 seconds");
            for (LightningStrikeEvent event : told) {
                double across = Math.hypot(event.getSpot().x - at.x, event.getSpot().z - at.z);
                helper.assertTrue(across <= 8.5, "a strike's spot was " + across + " from the player across, past the reach of 8");
            }
            helper.succeed();
        });
    }
}
