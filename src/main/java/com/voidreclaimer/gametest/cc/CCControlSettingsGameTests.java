package com.voidreclaimer.gametest.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.cc.ControlSettingsPeripheral;
import com.voidreclaimer.control.ControlSettings;
import com.voidreclaimer.gametest.GameTestPack;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.GravityMode;
import com.voidreclaimer.station.GravityGeneratorBlockEntity;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.ObjectArguments;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * A computer's {@code getSettings} and {@code setSetting} ({@link ControlSettingsPeripheral}, control-cc-settings): CC offers them on a block
 * with a registered setting, ours or an addon's, and on no other; a block keeps its own peripheral's type; and a write goes through
 * {@code Controls.apply}, with its refusals and {@code ControlSettingEvent}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CCControlSettingsGameTests {
    private static final BlockPos LISTED = new BlockPos(914_000, 80, 0);
    private static final BlockPos WRITTEN = new BlockPos(915_000, 80, 0);
    private static final BlockPos ADDON = new BlockPos(916_000, 80, 0);
    private static final String FLAG = GameTestPack.BARREL_FLAG.location().toString();
    private static final String MODE = GameTestPack.BARREL_MODE.location().toString();
    private static final String LEVEL = GameTestPack.BARREL_LEVEL.location().toString();

    private CCControlSettingsGameTests() {}

    private static BlockEntity place(ServerLevel level, BlockPos pos, Block block) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, block.defaultBlockState(), 3);
        return level.getBlockEntity(pos);
    }

    private static ControlSettingsPeripheral.SettingsBlock of(BlockEntity blockEntity) {
        return new ControlSettingsPeripheral.SettingsBlock(blockEntity);
    }

    /** What {@code setSetting(id, value)} gives back, as a list ({@code [true, value]} or {@code [false, reason]}). */
    private static List<Object> set(ControlSettingsPeripheral lua, BlockEntity blockEntity, String id, Object value) {
        try {
            return Arrays.asList(lua.setSetting(of(blockEntity), new ObjectArguments(id, value)).getResult());
        } catch (LuaException e) {
            return List.of("error", e.getMessage());
        }
    }

    private static List<String> ids(List<Map<String, Object>> settings) {
        return settings.stream().map(table -> (String) table.get("id")).toList();
    }

    private static Map<String, Object> named(List<Map<String, Object>> settings, String id) {
        return settings.stream().filter(table -> id.equals(table.get("id"))).findFirst().orElse(Map.of());
    }

    /**
     * CC offers {@code getSettings} and {@code setSetting} on the Gravity Generator and on the test pack's barrel, which an addon's settings are
     * on, and not on a chest, which has none; the generator keeps its own type. {@code getSettings} lists the generator's settings a row shows,
     * in the row's order, each with its kind, value, words and whether it is active: a sphere's box sides left out, its shape greyed in point
     * mode.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aComputerListsTheSettingsOfABlockThatHasThem(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, LISTED, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos generatorPos = LISTED.offset(2, 0, 0);
            BlockPos barrelPos = LISTED.offset(4, 0, 0);
            BlockPos chestPos = LISTED.offset(6, 0, 0);
            try {
                var generator = (GravityGeneratorBlockEntity) place(level, generatorPos, ModBlocks.GRAVITY_GENERATOR.get());
                place(level, barrelPos, Blocks.BARREL);
                place(level, chestPos, Blocks.CHEST);
                var generatorLookup = CCPeripheralGameTests.Lookup.whole(level, generatorPos);
                helper.assertTrue("void_reclaimer:gravity_generator".equals(generatorLookup.type), "the generator's peripheral is typed " + generatorLookup.type);
                helper.assertTrue(generatorLookup.methods.containsAll(List.of("getSettings", "setSetting", "setRadius")),
                        "the generator's peripheral lacks the settings functions: " + generatorLookup.methods);
                var barrelLookup = CCPeripheralGameTests.Lookup.whole(level, barrelPos);
                helper.assertTrue(barrelLookup.methods.containsAll(List.of("getSettings", "setSetting")), "the barrel's peripheral lacks them: " + barrelLookup.methods);
                var chestLookup = CCPeripheralGameTests.Lookup.whole(level, chestPos);
                helper.assertTrue(!chestLookup.methods.contains("getSettings") && !chestLookup.methods.contains("setSetting"),
                        "a chest, which has no settings, offers them: " + chestLookup.methods);

                var lua = new ControlSettingsPeripheral();
                List<Map<String, Object>> settings = lua.getSettings(of(generator));
                List<String> wanted = List.of("void_reclaimer:gravity_generator/on", "void_reclaimer:gravity_generator/mode",
                        "void_reclaimer:gravity_generator/shape", "void_reclaimer:gravity_generator/radius", "void_reclaimer:gravity_generator/strength");
                helper.assertTrue(ids(settings).equals(wanted), "a sphere generator's settings read " + ids(settings));
                Map<String, Object> on = named(settings, wanted.get(0));
                helper.assertTrue("toggle".equals(on.get("kind")) && Boolean.TRUE.equals(on.get("value")) && Boolean.TRUE.equals(on.get("active")),
                        "the switch reads " + on);
                Map<String, Object> mode = named(settings, wanted.get(1));
                helper.assertTrue("choice".equals(mode.get("kind")) && "plane".equals(mode.get("value")) && List.of("point", "plane").equals(mode.get("options")),
                        "the mode reads " + mode);
                Map<String, Object> radius = named(settings, wanted.get(3));
                helper.assertTrue("slider".equals(radius.get("kind")) && Double.valueOf(generator.radius()).equals(radius.get("value"))
                                && Double.valueOf(1).equals(radius.get("min")) && Double.valueOf(GravityGeneratorBlockEntity.maxRadius()).equals(radius.get("max"))
                                && Double.valueOf(1).equals(radius.get("step")) && String.valueOf(radius.get("display")).contains(String.valueOf(generator.radius())),
                        "the radius reads " + radius);

                generator.setMode(GravityMode.POINT);
                Map<String, Object> shape = named(lua.getSettings(of(generator)), wanted.get(2));
                helper.assertTrue(Boolean.FALSE.equals(shape.get("active")), "in point mode the shape reads " + shape);
                generator.setMode(GravityMode.PLANE);
                generator.setBoxShape(true);
                List<String> box = ids(lua.getSettings(of(generator)));
                helper.assertTrue(box.containsAll(List.of("void_reclaimer:gravity_generator/width", "void_reclaimer:gravity_generator/height",
                        "void_reclaimer:gravity_generator/depth")), "a box generator's settings read " + box);
                helper.succeed();
            } finally {
                for (BlockPos pos : List.of(generatorPos, barrelPos, chestPos)) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                }
            }
        });
    }

    /**
     * {@code setSetting} writes the generator through {@code Controls.apply}: a number snapped and kept in range, a bare id taken as ours, and
     * each refusal a script can meet given back as {@code false} and its reason, with nothing written.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aComputerWritesASettingWithTheChecksOfARow(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, WRITTEN, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos generatorPos = WRITTEN.offset(2, 0, 0);
            try {
                var generator = (GravityGeneratorBlockEntity) place(level, generatorPos, ModBlocks.GRAVITY_GENERATOR.get());
                var lua = new ControlSettingsPeripheral();
                List<String> problems = new ArrayList<>();
                List<Object> radius = set(lua, generator, "void_reclaimer:gravity_generator/radius", 30.4);
                if (!radius.equals(List.of(true, 30.0)) || generator.radius() != 30) {
                    problems.add("radius 30.4 gave " + radius + ", the generator " + generator.radius());
                }
                List<Object> far = set(lua, generator, "gravity_generator/radius", 1e9);
                if (!far.equals(List.of(true, (double) GravityGeneratorBlockEntity.maxRadius())) || generator.radius() != GravityGeneratorBlockEntity.maxRadius()) {
                    problems.add("a bare id's radius past the largest gave " + far + ", the generator " + generator.radius());
                }
                List<Object> strength = set(lua, generator, "void_reclaimer:gravity_generator/strength", 0.33);
                if (!strength.equals(List.of(true, 0.3)) || generator.strength() != 0.3) {
                    problems.add("strength 0.33 gave " + strength + ", the generator " + generator.strength());
                }
                List<Object> mode = set(lua, generator, "void_reclaimer:gravity_generator/mode", "point");
                if (!mode.equals(List.of(true, "point")) || generator.mode() != GravityMode.POINT) {
                    problems.add("mode point gave " + mode + ", the generator " + generator.mode());
                }
                int radiusNow = generator.radius();
                Map<String, List<Object>> refused = new java.util.LinkedHashMap<>();
                refused.put("unknown", set(lua, generator, "void_reclaimer:gravity_generator/colour", true));
                refused.put("unknown ", set(lua, generator, "Not An Id!", true));
                refused.put("wrong_block", set(lua, generator, FLAG, true));
                refused.put("hidden", set(lua, generator, "void_reclaimer:gravity_generator/width", 4));
                refused.put("inactive", set(lua, generator, "void_reclaimer:gravity_generator/shape", "box"));
                refused.put("wrong_kind", set(lua, generator, "void_reclaimer:gravity_generator/radius", "ten"));
                refused.put("wrong_kind ", set(lua, generator, "void_reclaimer:gravity_generator/on", null));
                refused.put("not_finite", set(lua, generator, "void_reclaimer:gravity_generator/radius", Double.NaN));
                refused.put("not_offered", set(lua, generator, "void_reclaimer:gravity_generator/mode", "sideways"));
                refused.forEach((reason, got) -> {
                    if (!got.equals(List.of(false, reason.strip()))) {
                        problems.add("a write that is " + reason.strip() + " gave " + got);
                    }
                });
                if (generator.radius() != radiusNow || generator.mode() != GravityMode.POINT || generator.boxShape() || !generator.isOn()) {
                    problems.add("a refused write changed the generator: radius " + generator.radius() + ", mode " + generator.mode() + ", box " + generator.boxShape());
                }
                helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
                helper.succeed();
            } finally {
                level.setBlock(generatorPos, Blocks.AIR.defaultBlockState(), 3);
            }
        });
    }

    /**
     * An addon's settings are scriptable: the test pack's barrel lists its three, and a write goes through to the barrel and fires the
     * setting's {@code ControlSettingEvent}, whose Post sees what was set (the stand-in's slider keeps whole numbers only).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anAddonsSettingIsScriptable(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, ADDON, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos barrelPos = ADDON.offset(2, 0, 0);
            forget(barrelPos);
            try {
                BlockEntity barrel = place(level, barrelPos, Blocks.BARREL);
                var lua = new ControlSettingsPeripheral();
                List<String> listed = ids(lua.getSettings(of(barrel))).stream().filter(id -> id.startsWith(GameTestPack.NAMESPACE + ":")).toList();
                helper.assertTrue(listed.equals(List.of(FLAG, MODE, LEVEL)), "the barrel lists " + listed);
                List<Object> flag = set(lua, barrel, FLAG, true);
                helper.assertTrue(flag.equals(List.of(true, true)) && Boolean.TRUE.equals(GameTestPack.BARREL_FLAGS.get(barrelPos)),
                        "the flag's write gave " + flag + ", the barrel " + GameTestPack.BARREL_FLAGS.get(barrelPos));
                List<Object> levelSet = set(lua, barrel, LEVEL, 3.6);
                helper.assertTrue(levelSet.equals(List.of(true, 3.0)) && Double.valueOf(3.0).equals(GameTestPack.BARREL_LEVELS.get(barrelPos)),
                        "the level's write of 3.6 gave " + levelSet + ", the barrel " + GameTestPack.BARREL_LEVELS.get(barrelPos));
                List<Object> posted = List.copyOf(TestEventListeners.SETTINGS_POSTED.getOrDefault(barrelPos, List.of()));
                helper.assertTrue(posted.equals(List.of(true, 3.0)), "Post saw " + posted);
                helper.succeed();
            } finally {
                level.setBlock(barrelPos, Blocks.AIR.defaultBlockState(), 3);
                forget(barrelPos);
            }
        });
    }

    private static void forget(BlockPos pos) {
        GameTestPack.BARREL_FLAGS.remove(pos);
        GameTestPack.BARREL_MODES.remove(pos);
        GameTestPack.BARREL_LEVELS.remove(pos);
        TestEventListeners.SETTINGS_POSTED.remove(pos);
    }

    private static final BlockPos LINGERING_SPOT = new BlockPos(871_008, 80, 0);

    /**
     * A computer's {@code setSetting} on a Gravity Generator aboard a ship writes; the moment the ship is removed its plot lingers, and the
     * same write gives {@code false, "gone"} and leaves the radius as it was (the owner, n1209n-q-cc-settings-lingering), as the Control
     * Panel's write from afar is refused there.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "cc_settings_lingering")
    public static void aComputersWriteIsRefusedInARemovedShipsLingeringPlot(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, LINGERING_SPOT, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, LINGERING_SPOT, 1, new Quaterniond(),
                    (level, top) -> level.setBlock(top, ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState(), 3));
            boolean removed = false;
            try {
                GravityGeneratorBlockEntity generator = null;
                for (BlockEntity entity : Ships.entitiesOf(space, deck.ship())) {
                    if (entity instanceof GravityGeneratorBlockEntity found) {
                        generator = found;
                    }
                }
                helper.assertTrue(generator != null, "the deck carries no gravity generator");
                var lua = new ControlSettingsPeripheral();
                String radius = ControlSettings.GRAVITY_GENERATOR_RADIUS.getId().toString();
                List<Object> aboard = set(lua, generator, radius, 9.0);
                helper.assertTrue(Boolean.TRUE.equals(aboard.get(0)) && generator.radius() == 9, "aboard a ship the write gave " + aboard);
                BlockPos place = generator.getBlockPos();
                deck.remove(space);
                removed = true;
                // In the same tick: another test's new ship could take the freed plot a few ticks later.
                helper.assertTrue(Ships.lingering(space, place), "the removed deck's plot is not lingering at " + place);
                List<Object> lingering = set(lua, generator, radius, 12.0);
                helper.assertTrue(List.of(false, "gone").equals(lingering), "a write in a lingering plot gave " + lingering);
                helper.assertTrue(generator.radius() == 9, "a write in a lingering plot changed the radius to " + generator.radius());
                helper.succeed();
            } finally {
                if (!removed) {
                    deck.remove(space);
                }
            }
        });
    }
}
