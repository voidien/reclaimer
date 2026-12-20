package com.voidreclaimer.client.debug;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

/**
 * Which of our sound events still play a stand-in (`/vrclient sounds`, the owner's yes on n1219c-idea-sound-list): read from the
 * {@code sounds.json} the game loaded, so a resource pack that gives one its own audio shows here at once. Config-free and unit-tested
 * ({@code SoundStandInsTest}); {@link SoundsCheck} is the command.
 */
public final class SoundStandIns {
    private SoundStandIns() {}

    /** Where an event stands. */
    public enum State {
        /** At least one of its sounds is a file or event in our own namespace. */
        OWN,
        /** Every sound it plays is another namespace's (vanilla's): a stand-in until real audio comes. */
        STAND_IN,
        /** {@code sounds.json} has no entry for it, or one with no sounds: it plays nothing. */
        SILENT
    }

    /**
     * One event's row.
     *
     * @param id       the sound event
     * @param state    where it stands
     * @param plays    what it plays, as {@code sounds.json} names them (a bare name is vanilla's)
     * @param subtitle its subtitle's key, or empty when it has none
     */
    public record Row(ResourceLocation id, State state, List<String> plays, String subtitle) {
        public Row {
            plays = List.copyOf(plays);
        }
    }

    /**
     * The {@code sounds.json} the game hears, from every pack's copy, lowest pack first, by the game's rule: an entry adds its sounds to the
     * ones below it unless it says {@code "replace": true}, and a subtitle above wins.
     */
    public static JsonObject merged(List<JsonObject> stack) {
        JsonObject merged = new JsonObject();
        for (JsonObject pack : stack) {
            for (String key : pack.keySet()) {
                JsonElement element = pack.get(key);
                if (!element.isJsonObject()) {
                    continue;
                }
                JsonObject entry = element.getAsJsonObject();
                JsonObject into = merged.has(key) && !replaces(entry) ? merged.getAsJsonObject(key) : new JsonObject();
                JsonArray sounds = into.has("sounds") && into.get("sounds").isJsonArray() ? into.getAsJsonArray("sounds") : new JsonArray();
                if (entry.has("sounds") && entry.get("sounds").isJsonArray()) {
                    sounds.addAll(entry.getAsJsonArray("sounds"));
                }
                into.add("sounds", sounds);
                if (entry.has("subtitle")) {
                    into.add("subtitle", entry.get("subtitle"));
                }
                merged.add(key, into);
            }
        }
        return merged;
    }

    private static boolean replaces(JsonObject entry) {
        return entry.has("replace") && entry.get("replace").isJsonPrimitive() && entry.get("replace").getAsBoolean();
    }

    /** A row for each of {@code events}, in their order, from our {@code sounds.json} (its keys are the events' paths). */
    public static List<Row> rows(JsonObject soundsJson, Collection<ResourceLocation> events) {
        List<Row> rows = new ArrayList<>();
        for (ResourceLocation id : events) {
            JsonElement entry = soundsJson.get(id.getPath());
            List<String> plays = new ArrayList<>();
            String subtitle = "";
            if (entry != null && entry.isJsonObject()) {
                JsonObject object = entry.getAsJsonObject();
                if (object.has("sounds") && object.get("sounds").isJsonArray()) {
                    JsonArray sounds = object.getAsJsonArray("sounds");
                    for (JsonElement sound : sounds) {
                        if (sound.isJsonPrimitive()) {
                            plays.add(sound.getAsString());
                        } else if (sound.isJsonObject() && sound.getAsJsonObject().has("name")) {
                            plays.add(sound.getAsJsonObject().get("name").getAsString());
                        }
                    }
                }
                if (object.has("subtitle")) {
                    subtitle = object.get("subtitle").getAsString();
                }
            }
            rows.add(new Row(id, state(id.getNamespace(), plays), plays, subtitle));
        }
        return rows;
    }

    /** The command's lines: a count of each state, then one line per row, stand-ins and silent ones first. */
    public static List<String> lines(List<Row> rows) {
        long own = rows.stream().filter(r -> r.state() == State.OWN).count();
        long standIn = rows.stream().filter(r -> r.state() == State.STAND_IN).count();
        long silent = rows.stream().filter(r -> r.state() == State.SILENT).count();
        List<String> lines = new ArrayList<>();
        lines.add(rows.size() + " sound events: " + own + " own audio, " + standIn + " stand-in, " + silent + " silent");
        for (State state : new State[] {State.SILENT, State.STAND_IN, State.OWN}) {
            for (Row row : rows) {
                if (row.state() == state) {
                    lines.add(label(state) + " " + row.id().getPath() + (row.plays().isEmpty() ? "" : " -> " + String.join(", ", row.plays()))
                            + (row.subtitle().isEmpty() ? " (no subtitle)" : " [" + row.subtitle() + "]"));
                }
            }
        }
        return lines;
    }

    private static String label(State state) {
        return switch (state) {
            case OWN -> "own";
            case STAND_IN -> "stand-in";
            case SILENT -> "SILENT";
        };
    }

    /** {@link State#OWN} when any of {@code plays} is in {@code namespace}, a bare name being vanilla's. */
    static State state(String namespace, List<String> plays) {
        if (plays.isEmpty()) {
            return State.SILENT;
        }
        for (String name : plays) {
            int colon = name.indexOf(':');
            if (colon > 0 && name.substring(0, colon).equals(namespace)) {
                return State.OWN;
            }
        }
        return State.STAND_IN;
    }
}
