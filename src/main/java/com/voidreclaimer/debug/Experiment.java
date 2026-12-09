package com.voidreclaimer.debug;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.world.phys.Vec3;

/**
 * A named hypothesis for {@code debug experiment NAME} (plan n1207a-physics-tools, {@code experiment}): a saved snapshot to start from, the
 * pushes given once it is back, how long to watch, and what is expected of what moved. Read from {@code void_reclaimer/experiments/NAME.json}
 * in the world's folder; pure, so a file's mistakes are unit-tested ({@link #parse}). {@link ExperimentRun} runs it.
 *
 * <pre>{
 *   "snapshot": "drift",
 *   "ticks": 100, "every": 20,
 *   "push": [{"vessel": "probe_a", "speed": [0, 2, 0], "spin": [0, 0, 30]}],
 *   "expect": [{"vessel": "probe_a", "moved": [9, 11]}, {"player": "Dev", "top": [0, 0.1]}]
 * }</pre>
 */
public record Experiment(String snapshot, int ticks, int every, List<Push> pushes, List<Expect> expects) {
    /** The longest watch, five minutes. */
    public static final int MOST_TICKS = 6_000;
    public static final int DEFAULT_TICKS = 100;
    public static final int DEFAULT_EVERY = 20;

    /** A vessel set moving, by its name: {@code speed} in blocks a second, {@code spin} in degrees a second about x, y and z (null: unchanged). */
    public record Push(String vessel, Vec3 speed, @Nullable Vec3 spin) {}

    /** What can be measured of a subject: how far it is from where the watch began at its end, its speed at the end, its top speed. */
    public static final List<String> MEASURES = List.of("moved", "speed", "top");

    /** One expectation: {@code subject} ("vessel NAME" or "player NAME")'s {@code measure} lies from {@code min} to {@code max}. */
    public record Expect(String subject, String measure, double min, double max) {
        public boolean holds(double value) {
            return value >= min && value <= max;
        }
    }

    /** Reads a file's object; throws {@link IllegalArgumentException} saying what is wrong, in words for the command's line. */
    public static Experiment parse(JsonObject json) {
        String snapshot = string(json, "snapshot", "the snapshot to start from");
        int ticks = json.has("ticks") ? integer(json.get("ticks"), "ticks") : DEFAULT_TICKS;
        if (ticks < 1 || ticks > MOST_TICKS) {
            throw new IllegalArgumentException("ticks must be from 1 to " + MOST_TICKS + ", not " + ticks);
        }
        int every = json.has("every") ? integer(json.get("every"), "every") : DEFAULT_EVERY;
        if (every < 1) {
            throw new IllegalArgumentException("every must be 1 or more, not " + every);
        }
        List<Push> pushes = new ArrayList<>();
        for (JsonObject push : objects(json, "push")) {
            String vessel = string(push, "vessel", "a push's vessel name");
            Vec3 speed = push.has("speed") ? vector(push.get("speed"), "speed") : Vec3.ZERO;
            Vec3 spin = push.has("spin") ? vector(push.get("spin"), "spin") : null;
            pushes.add(new Push(vessel, speed, spin));
        }
        List<Expect> expects = new ArrayList<>();
        for (JsonObject expect : objects(json, "expect")) {
            String subject = expect.has("vessel") ? "vessel " + string(expect, "vessel", "")
                    : expect.has("player") ? "player " + string(expect, "player", "") : null;
            if (subject == null) {
                throw new IllegalArgumentException("an expectation names no vessel or player");
            }
            int found = 0;
            for (String measure : MEASURES) {
                if (expect.has(measure)) {
                    double[] range = range(expect.get(measure), measure);
                    expects.add(new Expect(subject, measure, range[0], range[1]));
                    found++;
                }
            }
            if (found == 0) {
                throw new IllegalArgumentException("the expectation of " + subject + " has none of moved, speed or top");
            }
        }
        return new Experiment(snapshot, ticks, every, List.copyOf(pushes), List.copyOf(expects));
    }

    private static String string(JsonObject json, String key, String what) {
        JsonElement value = json.get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString() || value.getAsString().isBlank()) {
            throw new IllegalArgumentException("\"" + key + "\" (" + (what.isEmpty() ? "a name" : what) + ") is missing or not a word");
        }
        return value.getAsString();
    }

    private static int integer(JsonElement value, String key) {
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber() || value.getAsDouble() != Math.floor(value.getAsDouble())) {
            throw new IllegalArgumentException("\"" + key + "\" must be a whole number");
        }
        return value.getAsInt();
    }

    private static List<JsonObject> objects(JsonObject json, String key) {
        List<JsonObject> out = new ArrayList<>();
        if (!json.has(key)) {
            return out;
        }
        if (!json.get(key).isJsonArray()) {
            throw new IllegalArgumentException("\"" + key + "\" must be a list");
        }
        for (JsonElement element : json.getAsJsonArray(key)) {
            if (!element.isJsonObject()) {
                throw new IllegalArgumentException("each of \"" + key + "\" must be an object");
            }
            out.add(element.getAsJsonObject());
        }
        return out;
    }

    private static double[] numbers(JsonElement value, String key, int count) {
        if (!value.isJsonArray() || value.getAsJsonArray().size() != count) {
            throw new IllegalArgumentException("\"" + key + "\" must be a list of " + count + " numbers");
        }
        JsonArray array = value.getAsJsonArray();
        double[] out = new double[count];
        for (int i = 0; i < count; i++) {
            JsonElement one = array.get(i);
            if (!one.isJsonPrimitive() || !one.getAsJsonPrimitive().isNumber()) {
                throw new IllegalArgumentException("\"" + key + "\" must be a list of " + count + " numbers");
            }
            out[i] = one.getAsDouble();
        }
        return out;
    }

    private static Vec3 vector(JsonElement value, String key) {
        double[] xyz = numbers(value, key, 3);
        return new Vec3(xyz[0], xyz[1], xyz[2]);
    }

    private static double[] range(JsonElement value, String key) {
        double[] range = numbers(value, key, 2);
        if (range[0] > range[1]) {
            throw new IllegalArgumentException("\"" + key + "\" goes from " + range[0] + " down to " + range[1] + ": give the smaller first");
        }
        return range;
    }
}
