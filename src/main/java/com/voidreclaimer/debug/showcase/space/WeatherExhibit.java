package com.voidreclaimer.debug.showcase.space;

import com.voidreclaimer.api.weather.SpaceWeather;
import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Labels;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Wing;
import com.voidreclaimer.display.HoloProjectorBlockEntity;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.weather.SpaceWeatherTicker;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/** Every kind of weather this world has, a screen each, saying from its file where and when it comes, what shelters you and what it does. */
public final class WeatherExhibit implements Exhibit {
    public static final WeatherExhibit INSTANCE = new WeatherExhibit();
    private static final Footprint BOUNDS = new Footprint(-28, -2, -16, 27, 12, 15);
    /** Screens a row, how far apart, and where the first row stands. */
    private static final int PER_ROW = 6;
    private static final int APART = 9;
    private static final int FIRST_Z = 0;

    private WeatherExhibit() {}

    @Override
    public String id() {
        return "weather";
    }

    @Override
    public Wing wing() {
        return Wing.SPACE;
    }

    @Override
    public int slot() {
        return 25;
    }

    @Override
    public Footprint bounds() {
        return BOUNDS;
    }

    @Override
    public List<String> label() {
        return List.of("Space weather: a storm every few hours",
                "Each screen here is one kind: where and when",
                "it comes, what shelters you, what it does",
                "Start one: /void_reclaimer weather start <id>",
                "and end it: /void_reclaimer weather stop",
                "A Storm Scanner warns earlier, shows strength",
                "and where a storm's rocks come from",
                "A Deflector stops rocks with energy (Mech up)");
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        return List.of(new ItemStack(ModItems.STORM_SCANNER.get()), new ItemStack(ModItems.DEFLECTOR.get()));
    }

    /** The kinds of this world, by id. */
    static List<Map.Entry<ResourceKey<SpaceWeather>, SpaceWeather>> kinds(ServerLevel level) {
        return SpaceWeatherTicker.registry(level).entrySet().stream().sorted(Comparator.comparing(entry -> entry.getKey().location())).toList();
    }

    /** Where the {@code n}th kind's screen stands. */
    static BlockPos screen(int n) {
        int across = n % PER_ROW;
        return new BlockPos(-(PER_ROW - 1) * APART / 2 + across * APART, 0, FIRST_Z + n / PER_ROW * APART);
    }

    @Override
    public void plan(Site site, Plan plan) {
        plan.floor(BOUNDS.maxX(), BOUNDS.maxZ());
        plan.then("put up a screen for each kind", at -> {
            List<Map.Entry<ResourceKey<SpaceWeather>, SpaceWeather>> kinds = kinds(at.level());
            for (int n = 0; n < kinds.size(); n++) {
                var kind = kinds.get(n);
                HoloProjectorBlockEntity holo = Labels.projector(at, at.at(screen(n)));
                holo.setLines(WeatherLines.describe(kind.getKey().location(), name(kind.getKey(), kind.getValue()), kind.getValue()));
                holo.setBillboard(true);
            }
        });
    }

    /** What the file calls it, if this server can read it, else a name made from its id. */
    private static String name(ResourceKey<SpaceWeather> key, SpaceWeather weather) {
        return weather.name().map(name -> {
            String text = name.getString();
            boolean unread = name.getContents() instanceof TranslatableContents translatable && text.equals(translatable.getKey());
            return unread || text.isBlank() ? null : text;
        }).orElseGet(() -> WeatherLines.nameOf(key.location()));
    }

    @Override
    public List<String> check(Site site) {
        List<String> problems = new ArrayList<>();
        var kinds = kinds(site.level());
        if (kinds.isEmpty()) {
            problems.add("this world has no weather to show");
        }
        if (kinds.size() > PER_ROW * 2) {
            problems.add(kinds.size() + " kinds of weather do not fit two rows of screens");
        }
        for (int n = 0; n < kinds.size(); n++) {
            String id = kinds.get(n).getKey().location().toString();
            if (!(site.level().getBlockEntity(site.at(screen(n))) instanceof HoloProjectorBlockEntity holo)
                    || holo.display().lines().stream().noneMatch(line -> line.text().equals(id))) {
                problems.add("no screen for " + id + " at " + site.at(screen(n)).toShortString());
            }
        }
        return problems;
    }
}
