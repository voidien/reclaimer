package com.voidreclaimer.display;

import com.voidreclaimer.api.holo.HoloReadout;
import com.voidreclaimer.station.AnchorRules;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/**
 * The formatters of the built-in readouts: snapshots to lines, nothing else, so every number and every cap is tested
 * without a world. The samplers that fill the snapshots are in {@link ReadoutKinds}.
 */
public final class Readouts {
    /** Ticks in a Minecraft day. */
    private static final long DAY = 24_000;

    private Readouts() {}

    /** What a kind shows now; an unknown kind shows nothing. */
    public static List<String> lines(@Nullable HoloReadout<?> kind, Level level, BlockPos pos) {
        return kind == null ? List.of() : kind.lines(level, pos);
    }

    /** The source after {@code current} in id order, wrapping round; an unknown current starts from the first. */
    public static ResourceLocation next(List<ResourceLocation> ids, ResourceLocation current) {
        List<ResourceLocation> sorted = ids.stream().sorted(Comparator.comparing(ResourceLocation::toString)).toList();
        int index = sorted.indexOf(current);
        return sorted.get((index + 1) % sorted.size());
    }

    /** A number with one decimal, the same in every locale. */
    public static String number(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    /** A share from 0 to 1 as a whole percentage. */
    public static String percent(double share) {
        return Math.round(Math.max(0, Math.min(1, share)) * 100) + "%";
    }

    /** Game time as the clock readout shows it. */
    public record Clock(long gameTime) {}

    public static List<String> clock(Clock clock) {
        long day = clock.gameTime / DAY;
        long ofDay = clock.gameTime % DAY;
        long hours = ofDay / 1000;
        long minutes = ofDay % 1000 * 60 / 1000;
        return List.of("MISSION CLOCK", String.format(Locale.ROOT, "Day %d  %02d:%02d", day, hours, minutes));
    }

    /** What the nearest Helm reads. */
    public record Helm(boolean onShip, int thrusters, double speed, double heading, double pitch, double roll,
                       double fuel, double fuelCapacity, int energy, int energyCapacity) {}

    public static List<String> helm(Helm helm) {
        if (!helm.onShip) {
            return List.of("HELM", "Not aboard a ship");
        }
        return List.of("HELM",
                "Speed " + number(helm.speed) + " b/s",
                "Heading " + Math.round(helm.heading) + "  Pitch " + Math.round(helm.pitch) + "  Roll " + Math.round(helm.roll),
                "Thrusters " + helm.thrusters,
                "Fuel " + Math.round(helm.fuel) + " / " + Math.round(helm.fuelCapacity) + " mB",
                "Energy " + helm.energy + " / " + helm.energyCapacity + " FE");
    }

    /** What the nearest thruster reads; {@code supply} is its fuel or energy, ready to show. */
    public record Thruster(double throttle, double force, String supply) {}

    public static List<String> thruster(Thruster thruster) {
        return List.of("THRUSTER",
                "Throttle " + percent(thruster.throttle),
                "Force " + number(thruster.force),
                thruster.supply);
    }

    /**
     * What the nearest Cloud Siphon reads. {@code state} is one of {@code CloudSiphonMath}'s words and {@code making} the name of what the
     * cloud it stands in condenses to (empty outside a cloud).
     */
    public record Siphon(double density, double power, double speed, int items, String state, String making) {}

    public static List<String> siphon(Siphon siphon) {
        return List.of("CLOUD SIPHON",
                siphonWork(siphon),
                "Density " + percent(siphon.density),
                "Power " + percent(siphon.power),
                "Speed " + number(Math.abs(siphon.speed)) + " RPM",
                "Holding " + siphon.items + " items");
    }

    /** What a siphon is doing, in a line: what it makes, or why it makes nothing (the words of the goggles' siphon lines, shortened). */
    private static String siphonWork(Siphon siphon) {
        return switch (siphon.state) {
            case "making" -> siphon.making.isEmpty() ? "Making" : "Making " + siphon.making;
            case "no_cloud" -> "Idle: no cloud";
            case "thin" -> "Idle: dust too thin";
            case "no_power" -> "Idle: no power";
            case "full" -> "Waiting: output full";
            default -> "Idle";
        };
    }

    /** What the nearest Electrolyzer reads, tanks in mB. */
    public record Electrolyzer(double progress, double speed, int water, int oxygen, int hydrogen, int capacity) {}

    public static List<String> electrolyzer(Electrolyzer electrolyzer) {
        return List.of("ELECTROLYZER",
                "Cycle " + percent(electrolyzer.progress),
                "Speed " + number(Math.abs(electrolyzer.speed)) + " RPM",
                "Water " + electrolyzer.water + " / " + electrolyzer.capacity + " mB",
                "Oxygen " + electrolyzer.oxygen + " / " + electrolyzer.capacity + " mB",
                "Hydrogen " + electrolyzer.hydrogen + " / " + electrolyzer.capacity + " mB");
    }

    /** What the nearest Spinner reads. */
    public record Spinner(double progress, double speed, int input, int output) {}

    public static List<String> spinner(Spinner spinner) {
        return List.of("SPINNER",
                "Cycle " + percent(spinner.progress),
                "Speed " + number(Math.abs(spinner.speed)) + " RPM",
                "In " + spinner.input + "  Out " + spinner.output);
    }

    /** What the nearest Launch Controller reads. */
    public record Launch(boolean assembled, double progress, int launches, double speed, boolean payload) {}

    public static List<String> launch(Launch launch) {
        if (!launch.assembled) {
            return List.of("LAUNCH COMPLEX", "Not assembled");
        }
        return List.of("LAUNCH COMPLEX",
                launch.payload ? "Wind-up " + percent(launch.progress) : "No payload",
                "Speed " + number(Math.abs(launch.speed)) + " RPM",
                "Launches " + launch.launches);
    }

    /** The sphere's counters; needs no block near the projector. */
    public record Dyson(long satellites, long trusses, long shellTotal, int tier, double shellProgress) {}

    public static List<String> dyson(Dyson dyson) {
        return List.of("DYSON SPHERE",
                "Tier " + dyson.tier,
                "Satellites " + dyson.satellites,
                "Trusses " + dyson.trusses + " / " + dyson.shellTotal,
                "Shell " + percent(dyson.shellProgress));
    }

    /** What the nearest Terraforming Spire reads. */
    public record Spire(boolean running, double progress, int pulses, int radius) {}

    public static List<String> spire(Spire spire) {
        return List.of("TERRAFORMING SPIRE",
                spire.running ? "Pulse " + percent(spire.progress) : "Idle",
                "Pulses " + spire.pulses,
                "Radius " + spire.radius);
    }

    /**
     * What the nearest Gravity Generator reads. {@code state} is its goggles' state word ({@code on}, {@code switched_off} for a redstone
     * signal, {@code switched_off_by_switch}, {@code dark}); {@code mode} its mode's id; a negative width means a sphere of {@code radius}.
     */
    public record Gravity(String state, String mode, int radius, int width, int height, int depth, double strength,
                          int energy, int capacity, int use) {}

    public static List<String> gravity(Gravity gravity) {
        String size = gravity.width < 0 ? "radius " + gravity.radius : gravity.width + " x " + gravity.height + " x " + gravity.depth + " box";
        boolean on = gravity.state.equals("on");
        return List.of("GRAVITY GENERATOR",
                gravityState(gravity.state),
                named(gravity.mode) + " field, " + size,
                "Strength " + Math.round(gravity.strength * 100) + "%" + (gravity.strength < 0 ? ", pushing" : ""),
                "Energy " + gravity.energy + " / " + gravity.capacity + " FE",
                (on ? "Uses " : "Needs ") + gravity.use + " FE/t");
    }

    /** On, or dark and why, in the goggles' words: redstone is named when a signal and the switch both hold, as there. */
    private static String gravityState(String state) {
        return switch (state) {
            case "on" -> "On";
            case "switched_off" -> "Switched off by redstone";
            case "switched_off_by_switch" -> "Switched off";
            default -> "Dark: needs FE";
        };
    }

    /**
     * What the nearest Artificial Mass reads. {@code state} is its goggles' word ({@code on}, {@code switched_off} by redstone,
     * {@code dark}); {@code mass} 0 to 1; {@code gravity} the gravity where it stands in percent; {@code toward} the face it pulls toward, or empty.
     */
    public record Mass(String state, double mass, int gravity, String toward, int energy, int capacity, int use) {}

    public static List<String> mass(Mass mass) {
        return List.of("ARTIFICIAL MASS",
                gravityState(mass.state),
                "Mass " + Math.round(mass.mass * 100) + "%",
                "Gravity here " + mass.gravity + "%" + (mass.toward.isEmpty() ? "" : ", pulling " + mass.toward),
                "Energy " + mass.energy + " / " + mass.capacity + " FE",
                (mass.state.equals("on") ? "Uses " : "Needs ") + mass.use + " FE/t");
    }

    /**
     * What the nearest Station Anchor reads. {@code state} is {@link AnchorRules#state}'s; {@code blocks} its station's count (0 in the
     * world); {@code holdCost} what holding costs beyond the upkeep, as its screen shows it.
     */
    public record Anchor(String name, int state, boolean hold, int reserve, int blocks, int max, int energy, int capacity, int use,
                         int holdCost, boolean losing) {}

    /** The longest station name a line shows after "Station: ". */
    static final int STATION_NAME = 39;

    public static List<String> anchor(Anchor anchor) {
        List<String> lines = new ArrayList<>();
        lines.add("STATION ANCHOR");
        lines.add("Station: " + (anchor.name.length() > STATION_NAME ? anchor.name.substring(0, STATION_NAME - 1) + "~" : anchor.name));
        lines.add(switch (anchor.state) {
            case AnchorRules.HOLDING -> "Holding, reserve " + anchor.reserve + "%";
            case AnchorRules.SWITCHED_OFF -> "Hold off, reserve " + anchor.reserve + "%";
            case AnchorRules.EMPTY -> "Drifting: reserve empty";
            case AnchorRules.NOT_ITS_STATION -> "Can't hold: not its station, reserve " + anchor.reserve + "%";
            default -> "Reserve " + anchor.reserve + "%";
        });
        lines.add("Hold switch " + (anchor.hold ? "on" : "off"));
        lines.add(switch (anchor.state) {
            case AnchorRules.NOT_A_STATION -> "Not assembled: up to " + anchor.max + " blocks";
            case AnchorRules.NOT_ITS_STATION -> "Not its station: " + anchor.blocks + " blocks";
            default -> "Assembled: " + anchor.blocks + " of " + anchor.max + " blocks";
        });
        lines.add("Energy " + anchor.energy + " / " + anchor.capacity + " FE");
        lines.add((anchor.state == AnchorRules.HOLDING ? "Uses " : "Needs ") + anchor.use + " FE/t");
        // One line left: losing to a black hole matters more than what holding costs.
        if (anchor.losing) {
            lines.add("Losing to a black hole's pull: drifting in");
        } else if (anchor.holdCost > 0) {
            lines.add("Holding against a pull: " + anchor.holdCost + " FE/t more");
        }
        return lines;
    }

    /**
     * What the nearest Station Core reads. {@code assembled}: built into a vessel; {@code itsStation}: that vessel is a station;
     * {@code blocks} its count (0 in the world); {@code filled} and {@code open} its chest's slots; {@code speed} and {@code range} the
     * Replicator's boost near it.
     */
    public record StationCore(String name, boolean assembled, boolean itsStation, int blocks, int max, int filled, int open, double speed,
                              double range) {}

    public static List<String> stationCore(StationCore core) {
        List<String> lines = new ArrayList<>();
        lines.add("STATION CORE");
        lines.add("Station: " + (core.name.length() > STATION_NAME ? core.name.substring(0, STATION_NAME - 1) + "~" : core.name));
        lines.add(!core.assembled ? "Not assembled: up to " + core.max + " blocks"
                : core.itsStation ? "Assembled: " + core.blocks + " of " + core.max + " blocks"
                : "Not its station: " + core.blocks + " blocks");
        lines.add("Chest: " + core.open + " slots open, " + core.filled + " filled");
        if (core.speed > 1.0) {
            lines.add("Replicator " + times(core.speed) + "x within " + times(core.range) + " blocks");
        }
        return lines;
    }

    /**
     * What the nearest Fabricator reads, as its goggles show it. {@code making} the front job's result, empty when idle; {@code share} its
     * progress, 0 to 1; {@code waiting} that it is done and finds no room; {@code powered} that it works on Forge Energy, {@code speed}
     * times as fast; {@code jobs} and {@code queue} the queue and its size; {@code toTake} the items in its output; {@code orders} its
     * standing orders.
     */
    public record Fabricator(String making, double share, boolean waiting, boolean powered, double speed, int jobs, int queue, int toTake,
                             int orders, int energy, int capacity) {}

    public static List<String> fabricator(Fabricator fabricator) {
        List<String> lines = new ArrayList<>();
        lines.add("FABRICATOR");
        if (fabricator.making.isEmpty()) {
            lines.add("Idle");
        } else if (fabricator.waiting) {
            lines.add(cut(fabricator.making, FABRICATOR_WAITING) + " is done: no room to put it");
        } else {
            lines.add("Making " + cut(fabricator.making, FABRICATOR_MAKING) + ", " + percent(fabricator.share));
            if (fabricator.powered) {
                lines.add("On Forge Energy: " + times(fabricator.speed) + "x as fast");
            }
        }
        lines.add("Queue: " + fabricator.jobs + " of " + fabricator.queue);
        if (fabricator.toTake > 0) {
            lines.add(fabricator.toTake == 1 ? "1 item to take" : fabricator.toTake + " items to take");
        }
        if (fabricator.orders > 0) {
            lines.add("Standing orders: " + fabricator.orders);
        }
        lines.add("Energy " + fabricator.energy + " / " + fabricator.capacity + " FE");
        return lines;
    }

    /** The longest item name the Fabricator's lines show while making it, and while it waits for room. */
    static final int FABRICATOR_MAKING = 35;
    static final int FABRICATOR_WAITING = 21;

    /**
     * What the nearest Probe Launcher reads, as its goggles show it, in their order. {@code missing} what it lacks to fire, one of its
     * {@code WHY_NOT} words, empty when ready; {@code payload} the loaded payload's name, empty when none; {@code casings} the casings
     * stacked; {@code range} in blocks with {@code coils} fitted; {@code blind} that it fires the way it faces; {@code target} where it is
     * aimed, "x y z", empty when nowhere.
     */
    public record ProbeLauncher(String missing, String payload, int casings, int energy, int capacity, long range, int coils, boolean blind,
                                String target) {}

    public static List<String> probeLauncher(ProbeLauncher launcher) {
        List<String> lines = new ArrayList<>();
        lines.add("PROBE LAUNCHER");
        lines.add(probeState(launcher.missing));
        if (!launcher.payload.isEmpty()) {
            lines.add("Payload: " + cut(launcher.payload, PROBE_PAYLOAD));
        }
        lines.add(launcher.casings == 1 ? "1 casing" : launcher.casings + " casings");
        lines.add("Energy " + launcher.energy + " / " + launcher.capacity + " FE");
        lines.add("Range: " + launcher.range + " blocks, with " + (launcher.coils == 1 ? "1 coil" : launcher.coils + " coils"));
        if (launcher.blind) {
            lines.add("Fires blind, the way it faces");
        } else if (!launcher.target.isEmpty()) {
            lines.add("Aimed at " + launcher.target);
        }
        return lines;
    }

    /** Ready, or what it lacks, in its screen's words. */
    private static String probeState(String missing) {
        return switch (missing) {
            case "" -> "Ready to fire";
            case "no_payload" -> "Needs a payload";
            case "no_casing" -> "Needs a casing";
            case "no_target" -> "Type where to aim";
            case "out_of_range" -> "Out of range";
            case "no_rotation" -> "The shaft is too slow";
            case "no_energy" -> "Not enough power";
            default -> "Can't fire: " + named(missing);
        };
    }

    /** The longest payload name the Probe Launcher's lines show. */
    static final int PROBE_PAYLOAD = 39;

    /**
     * What the nearest Data Monolith reads, as its right-click and its screen show it. Not {@code raised}: {@code left} of its {@code cells}
     * still to fill. Raised: {@code lit} or dark, its energy, {@code perTick} it uses, {@code trust} out of 100, its {@code houses} of those
     * allowed, its {@code villagers}, and its archive: {@code archive} one of {@code Archives.State}'s names in lower case, with its decoding
     * {@code percent}, the {@code shards} in its slot of the {@code shardsNeeded} a log, and the logs read of all.
     */
    public record Monolith(boolean raised, int left, int cells, boolean lit, int energy, int capacity, int perTick, int trust, int houses,
                           int housesAllowed, int villagers, String archive, int percent, int shards, int shardsNeeded, int logsRead, int logsAll) {}

    public static List<String> monolith(Monolith monolith) {
        List<String> lines = new ArrayList<>();
        lines.add("DATA MONOLITH");
        if (!monolith.raised) {
            lines.add(monolith.left + " of " + monolith.cells + " blocks left to fill");
            lines.add("with the Nanite Swarm");
            return lines;
        }
        lines.add(monolith.lit ? "Online, using " + monolith.perTick + " FE/t" : "Dark: no power, needs " + monolith.perTick + " FE/t");
        lines.add("Energy " + monolith.energy + " / " + monolith.capacity + " FE");
        lines.add("Trust: " + monolith.trust + " of " + com.voidreclaimer.monolith.Trust.MOST + ", " + TRUST_WORDS.get(com.voidreclaimer.monolith.Trust.word(monolith.trust)));
        lines.add("Houses: " + monolith.houses + " of " + monolith.housesAllowed);
        lines.add(monolith.villagers == 1 ? "1 villager" : monolith.villagers + " villagers");
        lines.add("Archive: " + switch (monolith.archive) {
            case "idle" -> monolith.logsRead + " of " + monolith.logsAll + " logs";
            case "decoding" -> "decoding " + monolith.percent + "%";
            case "dark" -> "needs power";
            case "needs_shards" -> monolith.shards + " of " + monolith.shardsNeeded + " shards";
            case "nothing_new" -> "nothing new in this";
            default -> cut(named(monolith.archive), MONOLITH_WORD);
        });
        return lines;
    }

    /** The longest archive word the Data Monolith's lines show, so "Archive: " and it fit in 48 characters. */
    static final int MONOLITH_WORD = 39;

    /** Its screen's words for how far the villagers trust you, by {@code Trust.word}. */
    private static final List<String> TRUST_WORDS = List.of("wary", "watchful", "warming", "grateful");

    /** {@code text} cut to {@code most} characters, its last one a ~ when cut. */
    static String cut(String text, int most) {
        return text.length() > most ? text.substring(0, most - 1) + "~" : text;
    }

    /** A number as the goggles print it: whole numbers bare, others to one decimal. */
    static String times(double value) {
        double tenths = Math.round(value * 10.0) / 10.0;
        return tenths == Math.rint(tenths) ? Long.toString((long) tenths) : Double.toString(tenths);
    }

    /** What the nearest Backup Core reads. */
    public record Core(String name, int charges, int maxCharges, double sun) {}

    public static List<String> core(Core core) {
        return List.of("BACKUP CORE",
                core.name,
                "Charges " + core.charges + " / " + core.maxCharges,
                "Sunlight " + percent(core.sun));
    }

    /** What the nearest body reads. */
    public record Body(String name, double health, double maxHealth, double energy, double energyCapacity, boolean lowPower) {}

    public static List<String> body(Body body) {
        return List.of(body.name,
                "Health " + number(body.health) + " / " + number(body.maxHealth),
                "Energy " + number(body.energy) + " / " + number(body.energyCapacity),
                body.lowPower ? "LOW POWER" : "Nominal");
    }

    /** The dust cloud at the projector; {@code kind} is empty outside any cloud. */
    public record Cloud(String kind, double density) {}

    public static List<String> cloud(Cloud cloud) {
        if (cloud.kind.isEmpty()) {
            return List.of("DUST CLOUD", "Clear space");
        }
        return List.of("DUST CLOUD", "Kind " + cloud.kind, "Density " + percent(cloud.density));
    }

    /** A block with stored energy or a tank next to the projector: any mod's. A negative capacity means it has none. */
    public record Device(String name, int energy, int energyCapacity, String fluid, int amount, int fluidCapacity) {}

    public static List<String> device(Device device) {
        List<String> lines = new ArrayList<>();
        lines.add(device.name);
        if (device.energyCapacity >= 0) {
            lines.add("Energy " + device.energy + " / " + device.energyCapacity + " FE");
        }
        if (device.fluidCapacity >= 0) {
            lines.add(device.fluid + " " + device.amount + " / " + device.fluidCapacity + " mB");
        }
        return lines;
    }

    /** One kind of block missing from a vessel: its id's path ({@code hull_plating}) and how many. */
    public record Missing(String name, int count) {}

    /**
     * The condition of the vessel the projector stands on (block wear PR 8b): its blocks that wear by stage and its ghosts by block.
     * {@code aboard} is false off any vessel.
     */
    public record Wear(boolean aboard, int whole, int worn, int damaged, int failing, List<Missing> missing) {}

    /** The most kinds of missing block a wear readout names. */
    static final int MISSING_KINDS = 3;

    public static List<String> wear(Wear wear) {
        if (!wear.aboard) {
            return List.of("CONDITION", "Not aboard a vessel");
        }
        List<String> lines = new ArrayList<>();
        lines.add("CONDITION");
        int wearing = wear.whole + wear.worn + wear.damaged + wear.failing;
        if (wearing == 0) {
            lines.add("No blocks that wear");
        } else {
            // Each block counts by the stages left in it: whole 3, worn 2, damaged 1, failing none.
            double left = (3.0 * wear.whole + 2.0 * wear.worn + wear.damaged) / (3.0 * wearing);
            lines.add("Condition " + percent(left));
            lines.add("Whole " + wear.whole + "  Worn " + wear.worn);
            lines.add("Damaged " + wear.damaged + "  Failing " + wear.failing);
        }
        int ghosts = wear.missing.stream().mapToInt(Missing::count).sum();
        if (ghosts > 0) {
            lines.add("Missing " + ghosts + (ghosts == 1 ? " block" : " blocks"));
            wear.missing.stream()
                    .sorted(Comparator.comparingInt(Missing::count).reversed().thenComparing(Missing::name))
                    .limit(MISSING_KINDS)
                    .forEach(kind -> lines.add("  " + named(kind.name) + " x" + kind.count));
        }
        return lines;
    }

    /** A block's name as a line shows it, cut to fit: its English name as given, or an id's path ({@code hull_plating} reads "Hull plating"). */
    static String named(String path) {
        String words = path.replace('_', ' ').trim();
        if (words.isEmpty()) {
            return "?";
        }
        words = Character.toUpperCase(words.charAt(0)) + words.substring(1);
        return words.length() > 36 ? words.substring(0, 35) + "~" : words;
    }
}
