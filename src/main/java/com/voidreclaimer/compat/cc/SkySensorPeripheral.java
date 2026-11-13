package com.voidreclaimer.compat.cc;

import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.dyson.DysonSphereData;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.weather.SpaceWeatherTicker;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IComputerAccess;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Sky Sensor (CC: Tweaked): a plain block with no block entity and no power, so it is attached through CC's block capability like the
 * Tether Anchor. Read-only: the dust cloud it sits in, its dimension's weather, and the Dyson Sphere's tier ({@link SkyReadings}), and the
 * weather's events ({@link CCEventBridge#WEATHER_WARNING}, {@code WEATHER_STARTED} and {@code WEATHER_ENDED}) to a computer that listens.
 */
public final class SkySensorPeripheral extends SpawnTravelPeripherals.AtBlock {
    public SkySensorPeripheral(Level level, BlockPos pos) {
        super(level, pos, "sky_sensor");
    }

    /** True where the block at {@code pos} is a Sky Sensor: which sensors the weather's events go to. */
    static boolean isSensor(Level level, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockState(pos).is(ModBlocks.SKY_SENSOR.get());
    }

    /**
     * The dust cloud here: {@code inside} (true or false), and {@code kind} (the dust's id) and {@code density} (0 to 1) inside one; outside
     * every cloud, and anywhere but deep space, {@code density} is 0. On a vessel it is the cloud at the vessel's place in the world.
     */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getCloud() {
        Vec3 at = Ships.worldCentre(level, pos);
        DustField field = at == null ? null : DustField.of(level);
        return SkyReadings.cloud(field == null ? DustField.Sample.NONE : field.sample(at));
    }

    /**
     * The weather of this block's dimension: {@code state} (`"calm"`, `"warning"` or `"active"`), and with any: {@code id}, {@code strength}
     * (0 to 1) and {@code secondsLeft} (until it starts while it warns, until it ends once it is here).
     */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getWeather() {
        return SkyReadings.weather(level instanceof ServerLevel server ? SpaceWeatherTicker.of(server) : com.voidreclaimer.weather.WeatherState.NONE);
    }

    /** The Dyson Sphere: {@code satellites}, {@code trusses}, {@code shellTotal}, {@code tier}, {@code shellProgress} and {@code sunlight}. */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getDyson() {
        return SkyReadings.dyson(DysonSphereData.of(level));
    }

    /**
     * Asks for this sensor's events on the calling computer: {@code vr_weather_warning}, {@code vr_weather_started} and
     * {@code vr_weather_ended} ({@link CCEventBridge}). False if it was listening already. Not kept over a restart.
     */
    @LuaFunction
    public final boolean listen(IComputerAccess computer) {
        return ListeningComputers.listen(level, pos, computer);
    }

    /** Ends {@link #listen} for the calling computer; false if it was not listening. */
    @LuaFunction
    public final boolean stopListening(IComputerAccess computer) {
        return ListeningComputers.stop(level, pos, computer);
    }
}
