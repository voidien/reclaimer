package com.voidreclaimer.compat.cc;

import com.voidreclaimer.display.Readouts;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.dyson.DysonSphereData;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.weather.SpaceWeatherTicker;
import com.voidreclaimer.weather.WeatherState;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * What the Sky Sensor tells a computer, as the plain tables Lua gets. No CC class here, so the numbers and the names can be unit tested.
 * Nothing the player could not learn from the sky itself: the cloud they are in, the weather now or on its way (its warning counts
 * down), and the Dyson Sphere's tier. When the next weather will be picked is left out.
 */
public final class SkyReadings {
    /** No weather and none on its way. */
    static final String CALM = "calm";
    /** Weather is on its way and the warning counts down. */
    static final String WARNING = "warning";
    /** Weather is here. */
    static final String ACTIVE = "active";

    private SkyReadings() {}

    /**
     * The dust cloud around the block at {@code pos}: on a vessel the cloud at the vessel's place in the world, and nothing anywhere but
     * deep space or in a plot with no vessel. Shared by the Sky Sensor's peripheral and its Display Link source, so they agree.
     */
    public static DustField.Sample sampleAt(Level level, BlockPos pos) {
        Vec3 at = Ships.worldCentre(level, pos);
        DustField field = at == null ? null : DustField.of(level);
        return field == null ? DustField.Sample.NONE : field.sample(at);
    }

    /** The weather of {@code level}'s dimension; calm on a client, which does not run it. */
    public static WeatherState weatherOf(Level level) {
        return level instanceof ServerLevel server ? SpaceWeatherTicker.of(server) : WeatherState.NONE;
    }

    /**
     * What a Display Link shows for a Sky Sensor, one short line each: the cloud (its kind and density, or clear space), the weather (calm,
     * or its name and the seconds until it starts or ends), the Dyson Sphere's tier and how much of its shell is built (the owner's answer
     * of 2026-11-14, worded as the Holo Projector's Dyson page words it). The same facts as the three tables above.
     */
    public static List<String> lines(DustField.Sample sample, WeatherState weather, DysonSphereData dyson) {
        List<String> out = new ArrayList<>(4);
        out.add((Boolean) cloud(sample).get("inside")
                ? "Cloud " + sample.cloud().kind().getPath() + " " + Readouts.percent(sample.density())
                : "Clear space");
        Map<String, Object> sky = weather(weather);
        String id = weather.weather().map(ResourceLocation::getPath).orElse("");
        out.add(switch ((String) sky.get("state")) {
            case WARNING -> "Weather " + id + " in " + sky.get("secondsLeft") + " s";
            case ACTIVE -> "Weather " + id + " " + sky.get("secondsLeft") + " s left";
            default -> "Weather calm";
        });
        out.add("Dyson tier " + dyson.tier());
        out.add("Dyson shell " + Readouts.percent(dyson.shellProgress()));
        return out;
    }

    /**
     * The dust cloud the sensor sits in: {@code inside}, then {@code kind} (an id) and {@code density} (0 to 1) when it is inside one,
     * else only {@code density = 0}. A sensor outside deep space, or in a vessel's plot with no vessel, is outside every cloud.
     */
    static Map<String, Object> cloud(DustField.Sample sample) {
        Map<String, Object> out = new LinkedHashMap<>();
        boolean inside = sample.inCloud();
        out.put("inside", inside);
        if (inside) {
            out.put("kind", sample.cloud().kind().toString());
        }
        out.put("density", inside ? sample.density() : 0.0);
        return out;
    }

    /**
     * The dimension's weather: {@code state} ({@link #CALM}, {@link #WARNING} or {@link #ACTIVE}); when there is some, its {@code id},
     * its {@code strength} (0 to 1) and {@code secondsLeft}, which is the seconds until it starts while it warns and the seconds until it
     * ends once it is here. A calm sky has {@code strength = 0} and {@code secondsLeft = 0}.
     */
    static Map<String, Object> weather(WeatherState state) {
        Map<String, Object> out = new LinkedHashMap<>();
        String name = state.active() ? ACTIVE : state.warning() ? WARNING : CALM;
        out.put("state", name);
        if (name.equals(CALM)) {
            out.put("strength", 0.0);
            out.put("secondsLeft", 0);
            return out;
        }
        out.put("id", state.weather().get().toString());
        out.put("strength", (double) state.strength());
        out.put("secondsLeft", name.equals(WARNING) ? state.warningLeft() : state.activeLeft());
        return out;
    }

    /**
     * The Dyson Sphere: the launch counters, the sky tier, the shell's progress and the sunlight that is left. {@code satellites} is the
     * live count (it was every launch until satellites wore out), {@code satellitesLaunched} every satellite ever launched and
     * {@code satellitesWorn} those that wore out; added after the others, so a script reading them by name keeps working.
     */
    static Map<String, Object> dyson(DysonSphereData data) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("satellites", data.satellites());
        out.put("trusses", data.trusses());
        out.put("shellTotal", data.shellTotal());
        out.put("tier", data.tier());
        out.put("shellProgress", (double) data.shellProgress());
        out.put("sunlight", (double) data.sunlight());
        out.put("satellitesLaunched", data.launched());
        out.put("satellitesWorn", data.worn());
        return out;
    }
}
