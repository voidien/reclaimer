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
 * is there, so those stay short too. A file over its size fails with its biggest sections, the ones to move. The two lists at the
 * top of {@code PROGRESS.md} have caps of their own.
 */
class ContextSizeTest {
    /** About 10.6k tokens at the 2.55 characters a token measured for {@code CLAUDE.md}: the rules, and the owner's standing rules. */
    static final int ROOT_MOST = 27_000;
    /** About 3.1k tokens: what is next, what waits on the owner, the pages and the last full CI. Finished work is in {@code PROGRESS.md}. */
    static final int HANDOFF_MOST = 8_000;
    /** About 1.2k tokens: an area's rules and pointers to its design doc. */
    static final int AREA_MOST = 3_000;
    /**
     * {@code PROGRESS.md}'s "Ideas for the owner": 120,703 characters after the prune of 2026-12-01, so room for about 70 more ideas
     * before the next prune (the owner, 2026-11-30, n1201a-n-progress-growth: a cap like {@code CLAUDE.md}'s).
     */
    static final int IDEAS_MOST = 140_000;
    /**
     * {@code PROGRESS.md}'s "Decisions pending (for the owner)": 20,110 characters after the move of 2026-12-01; about 41,000 after the
     * fold and move of 2026-12-03, the 12-03 stretch's open defaults on top of 22,000 of old bullets with no row id (n1203c-da-pending-cap:
     * it was 30,000). It shrinks as the Running page's rows are answered. 60,000 from 2026-12-18 (n1218b-da-pending-cap-60): 44,289 after
     * the fold of that day, 21,000 of it the old bullets with no row id that no fold can move, with a stretch's open defaults to come.
     * 75,000 from the 12-18 stretch's fold (n1218h-da-pending-cap-75): 62,022 after it, its 90 open rows' bullets on top; whether old
     * bullets leave by age, as old ideas do (--archive-ideas), is the owner's question n1218h-q-pending-archive.
     */
    static final int PENDING_MOST = 75_000;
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

    /** The text of {@code text}'s section under {@code heading}, from the heading to the next "## " heading or the end. */
    static String section(String text, String heading) {
        int start = text.indexOf(heading + "\n");
        assertTrue(start >= 0, "PROGRESS.md has no \"" + heading + "\" section");
        int end = text.indexOf("\n## ", start + heading.length());
        return text.substring(start, end < 0 ? text.length() : end + 1);
    }

    /**
     * The two lists at the top of {@code PROGRESS.md}, which a session reads when its task calls for them, stay short too: each
     * leaves its answered and built entries by the fold tool (n1201a-n-pending-move, n1201a-n-ideas-prune), and a list over its cap
     * says which to run. The rest of the file is grepped, and entries older than two weeks leave it at each fold.
     */
    @Test
    void theTwoListsAtTheTopOfProgressStayShort() throws IOException {
        String progress = Files.readString(ROOT.resolve("PROGRESS.md"));
        String ideas = section(progress, "## Ideas for the owner");
        assertTrue(ideas.length() <= IDEAS_MOST, "PROGRESS.md's \"Ideas for the owner\" is " + ideas.length() + " characters, over "
                + IDEAS_MOST + ": prune it with python3 tools/progress_fold.py --prune-ideas ANSWERS_DIR (the Running page's answers, saved"
                + " with export_answers), close built ideas with a Closes: line, or move the ideas older than three weeks with"
                + " --archive-ideas (docs/progress/README.md)");
        String pending = section(progress, "## Decisions pending (for the owner)");
        assertTrue(pending.length() <= PENDING_MOST, "PROGRESS.md's \"Decisions pending\" is " + pending.length() + " characters, over "
                + PENDING_MOST + ": move the answered rows' bullets with python3 tools/progress_fold.py --move-answered ANSWERS_DIR,"
                + " move the bullets older than three weeks with --archive-pending, and put a default taken alone on the Running page"
                + " as a row, its id in the bullet (docs/progress/README.md)");
    }

    @Test
    void sectionIsTheTextUnderItsHeadingToTheNext() {
        String text = "# P\n\n## Ideas for the owner\n- One.\n\n## Decisions pending (for the owner)\n- Two.\n";
        assertEquals("## Ideas for the owner\n- One.\n\n", section(text, "## Ideas for the owner"));
        assertEquals("## Decisions pending (for the owner)\n- Two.\n", section(text, "## Decisions pending (for the owner)"));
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
