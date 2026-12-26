package com.voidreclaimer.datagen;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.voidreclaimer.VoidReclaimer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Names for every option and section of the mod's configs, for NeoForge's config screen (Mods, Void Reclaimer, Config), which shows
 * a raw key for an option without one (docs/design/ui.md, "Config"). The screen looks an option up by its own name under
 * {@code void_reclaimer.configuration.}, so two options of one name in different sections share a key: their name is made once from
 * the option's ("feBuffer" reads "FE buffer") unless {@link #NAMES} has a better one. A tooltip is the option's comment; for a shared
 * key there is none, and NeoForge shows each option's own comment instead.
 */
public final class ConfigNames {
    public static final String PREFIX = VoidReclaimer.MOD_ID + ".configuration.";
    /** Better names than the option's own: the client's options, the ones a player opens. */
    private static final Map<String, String> NAMES = Map.ofEntries(
            Map.entry("motion", "Motion"),
            Map.entry("cc", "CC: Tweaked programs"),
            Map.entry("hudLines", "HUD lines from programs"),
            Map.entry("hudGauges", "HUD gauges from programs"),
            Map.entry("hudRate", "HUD changes a second"),
            Map.entry("hudWaypoints", "Waypoints from programs"),
            Map.entry("arShapes", "AR shapes a computer"),
            Map.entry("arTriangles", "AR triangles a computer"),
            Map.entry("arGroups", "AR groups a computer"),
            Map.entry("arRate", "AR changes a second"),
            Map.entry("arDistance", "AR drawn within"),
            Map.entry("flightAids", "Flight aids"),
            Map.entry("speedLimitNearVessels", "Speed limit near vessels"),
            Map.entry("specks", "Space specks"),
            Map.entry("specksDensity", "Speck density"),
            Map.entry("cameraSway", "Camera sway"),
            Map.entry("cameraSwayStrength", "Camera sway strength"),
            Map.entry("crashShake", "Crash shake"),
            Map.entry("crashShakeStrength", "Crash shake strength"),
            Map.entry("sensor", "Sensors and views"),
            Map.entry("cockpitCamera", "Cockpit camera"),
            Map.entry("cloudScanner", "Cloud scanner view"),
            Map.entry("signalMap", "Signal map on the HUD"),
            Map.entry("helmLowSupply", "Helm: low supply at"),
            Map.entry("signalWarnBelow", "Link: warn of a weak signal under"),
            Map.entry("helmFarOutNote", "Helm: far out from"),
            Map.entry("helmFarOutWarning", "Helm: too far out from"),
            Map.entry("prospectorPing", "Prospector pings faster when close"),
            Map.entry("hud", "HUD"),
            Map.entry("pinnedObjective", "Pinned objective"),
            Map.entry("recipeToasts", "New Recipes toast"),
            Map.entry("reduceFlashing", "Reduce flashing"),
            Map.entry("hudScale", "HUD corner size"),
            Map.entry("clusterScales", "HUD cluster sizes"),
            Map.entry("plateOpacityPercent", "HUD plate opacity"),
            Map.entry("screenOpacityPercent", "Screen opacity"),
            Map.entry("hiddenLayers", "Hidden HUD layers"),
            Map.entry("gogglesAtHelm", "Goggles readout at the Helm"),
            Map.entry("kitVanillaScreens", "Kit look on vanilla screens"),
            Map.entry("camera", "Cameras"),
            Map.entry("shipViewRoll", "Roll the view with the vessel"),
            Map.entry("freeFlightTurn", "Free mouse turn in flight"),
            Map.entry("craftMouseTurn", "Mouse turns a big body itself"),
            Map.entry("orbitSensitivity", "Orbit camera sensitivity"),
            Map.entry("orbitInvertY", "Orbit camera: invert up and down"),
            Map.entry("body", "Body"),
            Map.entry("minLight", "Body's lowest light"),
            Map.entry("sound", "Sound"),
            Map.entry("thrusterVolume", "Thruster volume"),
            // Block ships read as vessels (docs/design/ui.md, "Names"); the option keys keep "ship".
            Map.entry("ship", "Helm"),
            Map.entry("ships", "Vessel physics"),
            Map.entry("shipBlocks", "Vessel blocks"),
            Map.entry("roomAir", "Room air"),
            Map.entry("shipBlockRecipes", "Vessel block recipes"),
            Map.entry("shipFrameRange", "Vessel frame range"),
            Map.entry("dampenerPickRange", "Dampener frame key range"),
            Map.entry("sweepFastShips", "Sweep fast vessels"),
            Map.entry("gforce", "G-force"),
            Map.entry("heldLimit", "G-force held limit"),
            Map.entry("instantLimit", "G-force limit at once"),
            Map.entry("wearsFirst", "Crashes wear the body first"));
    /** Words a made name writes another way than in lower case. */
    private static final Map<String, String> WORDS = Map.of("fe", "FE", "rpm", "RPM", "hud", "HUD", "rcs", "RCS", "x", "X", "y", "Y", "z", "Z");

    private ConfigNames() {}

    /** Every lang entry for {@code specs}: a name for each option and section, and a tooltip for each key only one of them uses. */
    public static Map<String, String> entries(List<ModConfigSpec> specs) {
        Map<String, Integer> uses = new HashMap<>();
        Map<String, String> comments = new HashMap<>();
        for (ModConfigSpec spec : specs) {
            walk(spec, spec.getSpec(), new ArrayList<>(), uses, comments);
        }
        Map<String, String> entries = new TreeMap<>();
        for (String key : uses.keySet()) {
            entries.put(PREFIX + key, NAMES.getOrDefault(key, name(key)));
            String comment = comments.get(key);
            if (uses.get(key) == 1 && comment != null && !comment.isBlank()) {
                entries.put(PREFIX + key + ".tooltip", tooltip(comment));
            }
        }
        return entries;
    }

    private static void walk(ModConfigSpec spec, UnmodifiableConfig level, List<String> path, Map<String, Integer> uses, Map<String, String> comments) {
        for (Map.Entry<String, Object> entry : level.valueMap().entrySet()) {
            String key = entry.getKey();
            List<String> at = new ArrayList<>(path);
            at.add(key);
            uses.merge(key, 1, Integer::sum);
            if (entry.getValue() instanceof UnmodifiableConfig section) {
                comments.put(key, spec.getLevelComment(at));
                walk(spec, section, at, uses, comments);
            } else if (entry.getValue() instanceof ModConfigSpec.ValueSpec value) {
                comments.put(key, value.getComment());
            }
        }
    }

    /**
     * A tooltip from an option's comment. NeoForge adds " Default:" and " Range:" lines to a ranged option's comment, and the screen
     * draws the range itself under a lang tooltip, so the range line goes. Lang text is a format string: a percent sign stays one.
     */
    static String tooltip(String comment) {
        return comment.lines().map(String::strip).filter(line -> !line.startsWith("Range: ")).collect(Collectors.joining("\n")).replace("%", "%%");
    }

    /** A name made from an option's: "padFePerTick" reads "Pad FE per tick", "dysonTier1Range" "Dyson tier 1 range", "shardsALog" "Shards a log". */
    public static String name(String key) {
        String[] words = key.split("(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])|(?<=[a-zA-Z])(?=[0-9])");
        StringBuilder name = new StringBuilder();
        for (String word : words) {
            String lower = word.toLowerCase(Locale.ROOT);
            String shown = WORDS.getOrDefault(lower, lower);
            if (name.isEmpty()) {
                shown = Character.toUpperCase(shown.charAt(0)) + shown.substring(1);
            } else {
                name.append(' ');
            }
            name.append(shown);
        }
        return name.toString();
    }
}
