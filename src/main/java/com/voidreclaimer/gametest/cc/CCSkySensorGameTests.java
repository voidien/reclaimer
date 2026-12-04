package com.voidreclaimer.gametest.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.cc.CCEventBridge;
import com.voidreclaimer.compat.cc.SkySensorPeripheral;
import com.voidreclaimer.dust.DustCloud;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.dyson.Dyson;
import com.voidreclaimer.dyson.DysonSphereData;
import com.voidreclaimer.gametest.world.DustGameTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.weather.SpaceWeatherTicker;
import com.voidreclaimer.weather.WeatherState;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.PeripheralCapability;
import java.util.Arrays;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * CC track, item 7: the Sky Sensor, a plain block, is a peripheral CC finds through the block capability; it reads the dust cloud it sits
 * in, the dimension's weather and the Dyson Sphere, and a computer that listens is told when the weather warns, starts and ends.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CCSkySensorGameTests {
    private static final ResourceLocation STORM = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "test_storm");

    private CCSkySensorGameTests() {}

    private static SkySensorPeripheral sensorAt(GameTestHelper helper, ServerLevel level, BlockPos pos) {
        level.setBlock(pos, ModBlocks.SKY_SENSOR.get().defaultBlockState(), 3);
        var found = level.getCapability(PeripheralCapability.get(), pos, Direction.UP);
        helper.assertTrue(found instanceof SkySensorPeripheral && "void_reclaimer:sky_sensor".equals(found.getType()),
                "CC finds no Sky Sensor peripheral at " + pos + ": " + found);
        for (String name : new String[] {"getCloud", "getWeather", "getDyson", "listen", "stopListening"}) {
            helper.assertTrue(Arrays.stream(SkySensorPeripheral.class.getMethods()).anyMatch(m -> m.getName().equals(name) && m.isAnnotationPresent(LuaFunction.class)),
                    "the Sky Sensor's " + name + " is not a Lua function");
        }
        return (SkySensorPeripheral) found;
    }

    private static void seconds(ServerLevel level, int seconds) {
        for (int second = 0; second < seconds; second++) {
            SpaceWeatherTicker.second(level);
        }
    }

    /** A sensor inside a real cloud reads its kind and the density the field gives there; one in empty space reads none. */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "cc_sky_cloud")
    public static void aSkySensorReadsTheDustCloudItSitsIn(GameTestHelper helper) {
        DustField field = DustGameTests.field(helper);
        DustCloud cloud = DustGameTests.findCloud(field);
        BlockPos inside = BlockPos.containing(cloud.center());
        TestAreas.inLoadedArea(helper, inside, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            SkySensorPeripheral sensor = sensorAt(helper, level, inside);
            DustField.Sample expected = field.sample(Vec3.atCenterOf(inside));
            helper.assertTrue(expected.inCloud(), "the test's own cloud is not a cloud at its heart: " + expected);
            Map<String, Object> reading = sensor.getCloud();
            helper.assertTrue(Boolean.TRUE.equals(reading.get("inside")), "the sensor in a cloud does not say so: " + reading);
            helper.assertTrue(expected.cloud().kind().toString().equals(reading.get("kind")), "kind " + reading + ", the field says " + expected.cloud().kind());
            helper.assertTrue(reading.get("density") instanceof Double density && Math.abs(density - expected.density()) < 1e-9 && density > 0,
                    "density " + reading + ", the field says " + expected.density());

            BlockPos outside = emptySpace(field);
            TestAreas.inLoadedArea(helper, outside, 2, () -> {
                SkySensorPeripheral far = sensorAt(helper, level, outside);
                Map<String, Object> none = far.getCloud();
                helper.assertTrue(Boolean.FALSE.equals(none.get("inside")) && !none.containsKey("kind") && Double.valueOf(0.0).equals(none.get("density")),
                        "a sensor in empty space reads " + none);
                level.setBlock(outside, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(inside, Blocks.AIR.defaultBlockState(), 3);
                helper.succeed();
            });
        });
    }

    /** A spot far from every cloud. */
    private static BlockPos emptySpace(DustField field) {
        for (int i = 0; i < 1000; i++) {
            Vec3 pos = new Vec3(40_000 + i * 113.0, 80, i * 57.0);
            if (!field.sample(pos).inCloud() && field.nearest(pos, 40, false).isEmpty()) {
                return BlockPos.containing(pos);
            }
        }
        throw new IllegalStateException("no empty space found");
    }

    /**
     * The weather through its three moments, as the sensor reads it and as a listening computer is told, then the Dyson Sphere; a computer
     * that stopped listening, and a sensor that is gone, are told nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "cc_sky_weather")
    public static void aSkySensorReadsTheWeatherAndTheSphereAndTellsOfTheWeather(GameTestHelper helper) {
        BlockPos pos = new BlockPos(520_800, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            DysonSphereData savedSphere = DysonSphereData.of(level);
            level.setData(ModAttachments.WEATHER, WeatherState.NONE);
            try {
                SkySensorPeripheral sensor = sensorAt(helper, level, pos);
                CCPeripheralGameTests.TestComputer computer = new CCPeripheralGameTests.TestComputer("top");

                Map<String, Object> calm = sensor.getWeather();
                helper.assertTrue("calm".equals(calm.get("state")) && !calm.containsKey("id"), "a calm sky reads " + calm);
                helper.assertTrue(sensor.listen(computer) && !sensor.listen(computer), "listen answers true once, then false");

                helper.assertTrue(SpaceWeatherTicker.start(level, STORM), "no such weather");
                Map<String, Object> warning = sensor.getWeather();
                helper.assertTrue("warning".equals(warning.get("state")) && STORM.toString().equals(warning.get("id")) && Integer.valueOf(2).equals(warning.get("secondsLeft")),
                        "a warning reads " + warning);
                helper.assertTrue(told(computer, 0, CCEventBridge.WEATHER_WARNING), "the warning was not told, or told wrong: " + dump(computer));

                seconds(level, 2);
                Map<String, Object> active = sensor.getWeather();
                helper.assertTrue("active".equals(active.get("state")) && STORM.toString().equals(active.get("id")) && active.get("secondsLeft") instanceof Integer left
                        && left > 0 && left <= 3 && active.get("strength") instanceof Double strength && strength > 0, "an active storm reads " + active);
                helper.assertTrue(told(computer, 1, CCEventBridge.WEATHER_STARTED), "the start was not told, or told wrong: " + dump(computer));

                seconds(level, 3);
                helper.assertTrue("calm".equals(sensor.getWeather().get("state")), "the storm did not end: " + sensor.getWeather());
                helper.assertTrue(told(computer, 2, CCEventBridge.WEATHER_ENDED), "the end was not told, or told wrong: " + dump(computer));
                helper.assertTrue(computer.events.size() == 3, "more events than three: " + dump(computer));

                Dyson.set(level.getServer(), savedSphere.withSatellites(123).withTrusses(4));
                Map<String, Object> sphere = sensor.getDyson();
                helper.assertTrue(Long.valueOf(123).equals(sphere.get("satellites")) && Long.valueOf(4).equals(sphere.get("trusses"))
                        && Integer.valueOf(2).equals(sphere.get("tier")) && Long.valueOf(savedSphere.shellTotal()).equals(sphere.get("shellTotal")),
                        "the sphere reads " + sphere);

                helper.assertTrue(sensor.stopListening(computer) && !sensor.stopListening(computer), "stopListening answers true once, then false");
                helper.assertTrue(SpaceWeatherTicker.start(level, STORM), "no such weather");
                helper.assertTrue(computer.events.size() == 3, "a computer that stopped listening was told: " + dump(computer));
                SpaceWeatherTicker.stop(level);

                // A sensor that is gone is not told, though a computer still listens to its place.
                helper.assertTrue(sensor.listen(computer), "listening again");
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(SpaceWeatherTicker.start(level, STORM), "no such weather");
                helper.assertTrue(computer.events.size() == 3, "a broken sensor's place was told: " + dump(computer));
                sensor.stopListening(computer);
            } finally {
                Dyson.set(level.getServer(), savedSphere);
                level.setData(ModAttachments.WEATHER, WeatherState.NONE);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            }
            helper.succeed();
        });
    }

    /** The {@code index}th event of {@code computer} is {@code name}, from the side "top", and names the test storm. */
    private static boolean told(CCPeripheralGameTests.TestComputer computer, int index, String name) {
        if (computer.events.size() <= index) {
            return false;
        }
        Object[] event = computer.events.get(index);
        return event.length == 3 && name.equals(event[0]) && "top".equals(event[1]) && STORM.toString().equals(event[2]);
    }

    private static String dump(CCPeripheralGameTests.TestComputer computer) {
        return computer.events.stream().map(Arrays::toString).toList().toString();
    }
}
