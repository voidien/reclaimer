package com.voidreclaimer.display;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * A readout kind is {@code titled} exactly when its formatter's first line is a title in capitals (the owner's Build it,
 * n1205d-idea-titled-kind-check): a Control Panel row leaves a titled kind's first line out, so a titled kind with no title would lose a
 * line of state, and an untitled kind with one would show it twice. {@code BlockReadoutGameTests.ourKindsWithATitleSayTheyHaveOne}
 * checks the flag against a list of names; this checks it against what each formatter prints. The registered kinds cannot be reached
 * here ({@code DeferredRegister}), so each kind's formatter and flag are read from {@code ReadoutKinds.java}'s source, and the formatter
 * is called with a state of zeros, empty text and first constants.
 */
class TitledKindsTest {
    /** At least this many kinds read from the source (21 on 2026-12-06), so a change in how they are written fails here, not silently. */
    private static final int FLOOR_KINDS = 21;

    private static final Pattern KIND = Pattern.compile("KINDS\\.register\\(\"(\\w+)\"");
    private static final Pattern FORMATTER = Pattern.compile("Readouts::(\\w+)(\\s*,\\s*true)?\\s*\\)\\s*\\)");

    /** Each kind's formatter and its flag, as written: {@code new HoloReadout<>(source, Readouts::name, true)} is titled. */
    record Kind(String id, String formatter, boolean titled) {}

    static List<Kind> kinds(String source) {
        List<Kind> kinds = new ArrayList<>();
        Matcher kind = KIND.matcher(source);
        List<int[]> starts = new ArrayList<>();
        List<String> ids = new ArrayList<>();
        while (kind.find()) {
            starts.add(new int[] {kind.start(), kind.end()});
            ids.add(kind.group(1));
        }
        for (int i = 0; i < ids.size(); i++) {
            int end = i + 1 < starts.size() ? starts.get(i + 1)[0] : source.length();
            Matcher formatter = FORMATTER.matcher(source).region(starts.get(i)[1], end);
            if (!formatter.find()) {
                throw new AssertionError("the kind " + ids.get(i) + " names no Readouts:: formatter that this test can read");
            }
            kinds.add(new Kind(ids.get(i), formatter.group(1), formatter.group(2) != null));
        }
        return kinds;
    }

    /** A first line that is a title: it starts with a letter, and every letter is a capital ("100000 FE" is a number, no title). */
    static boolean isTitle(String line) {
        return !line.isEmpty() && Character.isLetter(line.charAt(0)) && line.equals(line.toUpperCase(Locale.ROOT));
    }

    @Test
    void theSourceReaderFindsEachKindsFormatterAndFlag() {
        String source = """
                public static final Supplier<HoloReadout<Readouts.Clock>> CLOCK = KINDS.register("clock",
                        () -> new HoloReadout<>((level, pos) -> new Readouts.Clock(level.getGameTime()), Readouts::clock, true));
                public static final Supplier<HoloReadout<Readouts.Body>> PLAYER = KINDS.register("player",
                        () -> new HoloReadout<>((level, pos) -> {
                            return null;
                        }, Readouts::body));
                """;
        assertEquals(List.of(new Kind("clock", "clock", true), new Kind("player", "body", false)), kinds(source));
        assertTrue(isTitle("STATION ANCHOR") && isTitle("PROBE LAUNCHER 2") && !isTitle("Station: Waystone") && !isTitle("Reserve 0%") && !isTitle("100000 FE"));
    }

    @Test
    void aKindIsTitledExactlyWhenItsFormatterStartsWithATitle() throws Exception {
        List<Kind> kinds = kinds(Files.readString(root().resolve("src/main/java/com/voidreclaimer/display/ReadoutKinds.java")));
        assertTrue(kinds.size() >= FLOOR_KINDS, "only " + kinds.size() + " kinds read from ReadoutKinds.java");
        Map<String, String> wrong = new LinkedHashMap<>();
        for (Kind kind : kinds) {
            Method formatter = formatter(kind.formatter());
            @SuppressWarnings("unchecked")
            List<String> lines = (List<String>) formatter.invoke(null, zero(formatter.getParameterTypes()[0]));
            String first = lines.isEmpty() ? "" : lines.get(0);
            if (isTitle(first) != kind.titled()) {
                wrong.put(kind.id(), (kind.titled() ? "is titled, but its first line is not a title: " : "is not titled, but its first line is: ")
                        + "\"" + first + "\"");
            }
        }
        assertTrue(wrong.isEmpty(), "make a kind titled (HoloReadout's last argument) exactly when its formatter starts with a title: " + wrong);
    }

    private static Method formatter(String name) {
        for (Method method : Readouts.class.getMethods()) {
            if (method.getName().equals(name) && method.getParameterCount() == 1 && method.getReturnType() == List.class) {
                return method;
            }
        }
        throw new AssertionError("no Readouts." + name + "(state) returning a list of lines");
    }

    /** A value of {@code type} made of zeros, empty text, empty lists and each enum's first constant. */
    static Object zero(Class<?> type) throws Exception {
        if (type == boolean.class || type == Boolean.class) {
            return false;
        }
        if (type == int.class || type == Integer.class) {
            return 0;
        }
        if (type == long.class || type == Long.class) {
            return 0L;
        }
        if (type == double.class || type == Double.class) {
            return 0.0;
        }
        if (type == float.class || type == Float.class) {
            return 0f;
        }
        if (type == short.class || type == byte.class || type == char.class) {
            return type == short.class ? (short) 0 : type == byte.class ? (byte) 0 : (char) 0;
        }
        if (type == String.class) {
            return "";
        }
        if (List.class.isAssignableFrom(type)) {
            return List.of();
        }
        if (type == Optional.class) {
            return Optional.empty();
        }
        if (type.isEnum()) {
            return type.getEnumConstants()[0];
        }
        if (type.isRecord()) {
            RecordComponent[] components = type.getRecordComponents();
            Class<?>[] types = new Class<?>[components.length];
            Object[] values = new Object[components.length];
            for (int i = 0; i < components.length; i++) {
                types[i] = components[i].getType();
                values[i] = zero(types[i]);
            }
            var constructor = type.getDeclaredConstructor(types);
            constructor.setAccessible(true);
            return constructor.newInstance(values);
        }
        return null;
    }

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
            if (path == null) {
                throw new IllegalStateException("no CLAUDE.md above " + Path.of("").toAbsolutePath());
            }
        }
        return path;
    }
}
