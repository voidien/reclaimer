package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.control.BlockNames;
import com.voidreclaimer.debug.LookWorld;
import com.voidreclaimer.debug.TestScenes;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.relic.Relics;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.GravityGeneratorBlockEntity;
import com.voidreclaimer.station.StationCoreBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The look world ({@code scene owed}, {@link LookWorld}): every stop it says it built stands where it says. Aeronautics suite, as its station
 * is assembled through Sable as the station scene's is.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class LookWorldGameTests {
    private LookWorldGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theLookWorldBuildsEveryWreckThePartsAStationAndFindsAGeode(GameTestHelper helper) {
        BlockPos origin = TestScenes.origin(TestScenes.Scene.OWED);
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        space.setChunkForced(origin.getX() >> 4, origin.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            // Built and read in one tick: the row's far chunks hold no ticket, and an unloaded chunk comes back as generated here.
            LookWorld.Built built = LookWorld.build(space, origin, null);
            List<Relics.Entry> designs = Relics.designs(space.registryAccess());
            helper.assertTrue(!designs.isEmpty(), "no wreck designs to build");
            List<String> heavy = new ArrayList<>();
            for (Relics.Entry entry : designs) {
                LookWorld.Stop stop = stop(built, LookWorld.wreckName(entry));
                helper.assertTrue(stop != null, "no stop for the wreck " + entry.id());
                assertKey(helper, space, stop);
                entry.design().heavyParts().forEach(part -> heavy.add(BuiltInRegistries.BLOCK.getKey(part.getBlock()).getPath()));
            }
            LookWorld.Stop props = built.stops().get(1);
            assertKey(helper, space, props);
            BuiltInRegistries.BLOCK.getTagOrEmpty(ModBlocks.RELIC_PROPS).forEach(holder -> assertNamed(helper, props,
                    BuiltInRegistries.BLOCK.getKey(holder.value()).getPath()));
            for (int kind = 0; kind < com.voidreclaimer.relic.WreckLights.KINDS; kind++) {
                assertNamed(helper, props, BuiltInRegistries.BLOCK.getKey(Relics.lightBlock(kind)).getPath());
            }
            LookWorld.Stop parts = built.stops().get(2);
            assertKey(helper, space, parts);
            heavy.forEach(part -> assertNamed(helper, parts, part));
            helper.assertTrue(aboard(space, StationCoreBlockEntity.class) != null, "no Station Core aboard the " + LookWorld.STATION_NAME);
            GravityGeneratorBlockEntity generator = aboard(space, GravityGeneratorBlockEntity.class);
            helper.assertTrue(generator != null, "no Gravity Generator aboard the " + LookWorld.STATION_NAME);
            String name = BlockNames.name(generator);
            helper.assertTrue(LookWorld.GENERATOR_NAME.equals(name), "the station's Gravity Generator is named " + name + ", not " + LookWorld.GENERATOR_NAME);
            helper.assertTrue(built.stops().stream().anyMatch(stop -> stop.name().startsWith("Geode")), "no geode stop");
            helper.assertTrue(built.lines().size() > built.stops().size(), "the reply does not list every stop: " + built.lines().size() + " lines");
            removeStation(space);
            helper.succeed();
        });
    }

    private static LookWorld.Stop stop(LookWorld.Built built, String name) {
        return built.stops().stream().filter(stop -> stop.name().equals(name)).findFirst().orElse(null);
    }

    private static void assertKey(GameTestHelper helper, ServerLevel space, LookWorld.Stop stop) {
        helper.assertTrue(stop.key() != null && stop.keyBlock() != null, stop.name() + " built nothing");
        helper.assertTrue(space.getBlockState(stop.key()).is(stop.keyBlock()), stop.name() + ": no " + stop.keyBlock() + " at " + stop.key().toShortString()
                + " but " + space.getBlockState(stop.key()));
    }

    private static void assertNamed(GameTestHelper helper, LookWorld.Stop stop, String block) {
        helper.assertTrue(stop.notes().stream().anyMatch(note -> note.startsWith(block + " at ")), stop.name() + " does not hold " + block);
    }

    /** Takes the look station away, so no later batch meets it. */
    private static void removeStation(ServerLevel space) {
        var container = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space);
        for (var ship : List.copyOf(container.getAllSubLevels())) {
            if (!ship.isRemoved() && LookWorld.STATION_NAME.equals(ship.getName())) {
                container.removeSubLevel(ship, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
            }
        }
    }

    /** The block entity of {@code type} aboard the look station. */
    private static <T> T aboard(ServerLevel space, Class<T> type) {
        for (var ship : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).getAllSubLevels()) {
            if (ship.isRemoved() || !LookWorld.STATION_NAME.equals(ship.getName())) {
                continue;
            }
            for (BlockPos pos : com.voidreclaimer.ship.Ships.blocksOf(space, ship)) {
                BlockEntity entity = space.getBlockEntity(pos);
                if (type.isInstance(entity)) {
                    return type.cast(entity);
                }
            }
        }
        return null;
    }
}
