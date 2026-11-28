package com.voidreclaimer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Keeps a session's start light (the owner's rule of 2026-11-06, {@code CLAUDE.md} "Where text goes"). Every session loads
 * {@code CLAUDE.md} whole and reads {@code HANDOFF.md}, so both stay short: the rules, the owner's standing rules and the map in the
 * first, the current state alone in the second (the owner, 2026-11-28; until then each had 17,000 and the standing rules were in
 * {@code HANDOFF.md}, so the two caps together are about what they were). Reference
 * goes to {@code docs/}, how-to into skills, and an area's invariants into that area's own {@code CLAUDE.md}, which loads only when work
 * is there, so those stay short too. A file over its size fails with its biggest sections, the ones to move.
 */
class ContextSizeTest {
    /** About 10.6k tokens at the 2.55 characters a token measured for {@code CLAUDE.md}: the rules, and the owner's standing rules. */
    static final int ROOT_MOST = 27_000;
    /** About 3.1k tokens: what is next, what waits on the owner, the pages and the last full CI. Finished work is in {@code PROGRESS.md}. */
    static final int HANDOFF_MOST = 8_000;
    /** About 1.2k tokens: an area's rules and pointers to its design doc. */
    static final int AREA_MOST = 3_000;
    private static final Path ROOT = root();

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    /** {@code text}'s sections, biggest first, as "size heading" lines. */
    private static List<String> biggest(String text) {
        List<String> found = new ArrayList<>();
        Matcher heading = Pattern.compile("(?m)^#{1,3} .*$").matcher(text);
        List<int[]> starts = new ArrayList<>();
        List<String> names = new ArrayList<>();
        while (heading.find()) {
            starts.add(new int[] {heading.start()});
            names.add(heading.group());
        }
        for (int i = 0; i < starts.size(); i++) {
            int end = i + 1 < starts.size() ? starts.get(i + 1)[0] : text.length();
            found.add(String.format(Locale.ROOT, "%6d %s", end - starts.get(i)[0], names.get(i)));
        }
        found.sort((a, b) -> Integer.compare(Integer.parseInt(b.substring(0, 6).trim()), Integer.parseInt(a.substring(0, 6).trim())));
        return found.subList(0, Math.min(5, found.size()));
    }

    private static void within(Path file, int most) throws IOException {
        String text = Files.readString(file);
        assertTrue(text.length() <= most, ROOT.relativize(file) + " is " + text.length() + " characters, over " + most
                + ": move reference to docs/, how-to to a skill, or an area's rules to its own CLAUDE.md (CLAUDE.md, \"Where text goes\"). Biggest sections:\n"
                + String.join("\n", biggest(text)));
    }

    @Test
    void theFilesEverySessionReadsStayShort() throws IOException {
        within(ROOT.resolve("CLAUDE.md"), ROOT_MOST);
        within(ROOT.resolve("HANDOFF.md"), HANDOFF_MOST);
    }

    @Test
    void everyAreasOwnClaudeMdStaysShort() throws IOException {
        List<Path> areas;
        try (Stream<Path> files = Files.walk(ROOT.resolve("src"))) {
            areas = files.filter(path -> path.getFileName().toString().equals("CLAUDE.md")).toList();
        }
        assertTrue(areas.size() >= 4, "found only " + areas + ": the scan has stopped working, or the area files moved");
        for (Path area : areas) {
            within(area, AREA_MOST);
        }
    }

    /** A skill loads only when its description matches the task, so each has one that says what it does and when to use it. */
    @Test
    void everySkillSaysWhenToUseIt() throws IOException {
        List<Path> skills;
        try (Stream<Path> dirs = Files.list(ROOT.resolve(".claude/skills"))) {
            skills = dirs.filter(Files::isDirectory).toList();
        }
        assertTrue(skills.size() >= 5, "found only " + skills);
        for (Path skill : skills) {
            Path file = skill.resolve("SKILL.md");
            assertTrue(Files.exists(file), skill + " has no SKILL.md");
            String text = Files.readString(file);
            Matcher name = Pattern.compile("(?m)^name: (.+)$").matcher(text);
            Matcher description = Pattern.compile("(?m)^description: (.+)$").matcher(text);
            assertTrue(text.startsWith("---\n") && name.find() && description.find(), file + " has no front matter with a name and a description");
            assertEquals(skill.getFileName().toString(), name.group(1).trim(), file + "'s name isn't its folder's");
            assertTrue(description.group(1).length() >= 60 && description.group(1).contains("Use "),
                    file + "'s description should say what it does and when to use it (\"Use ...\"), like verify's and new-block's");
        }
    }
}
