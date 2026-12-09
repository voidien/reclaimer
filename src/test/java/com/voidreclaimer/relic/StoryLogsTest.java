package com.voidreclaimer.relic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * The five wreck stories' logs (relic-story-logs), read from the generated data and lang as the game reads them: each is the one log of its
 * story's own kind, placed after the Watch and before the last log, its words are the drafts the owner kept (docs/design/lore-drafts.md,
 * rows n1208k-lore-*), and its core's tooltip says what its ship or mind kind says, so no core names its story.
 */
class StoryLogsTest {
    private record Story(String kind, String log, String title, String parent) {}

    private static final List<Story> STORIES = List.of(
            new Story("survey_ship", "crossed_out", "Crossed Out", "ship"),
            new Story("ore_freighter", "half_a_hold", "Half a Hold", "ship"),
            new Story("lots_ship", "forty_seats", "Forty Seats", "ship"),
            new Story("watch_post", "bearing_held", "Bearing Held", "mind"),
            new Story("unfinished_order", "standing_order", "Standing Order", "mind"));

    @Test
    void eachStoryIsTheOneLogOfItsOwnKind() throws Exception {
        int watch = milestone("relic_log_the_watch").get("order").getAsInt();
        int last = milestone("relic_log_still_calling").get("order").getAsInt();
        for (Story story : STORIES) {
            JsonObject log = milestone("relic_log_" + story.log());
            JsonObject criterion = log.getAsJsonObject("criterion");
            assertEquals("void_reclaimer:log_decoded", criterion.get("type").getAsString(), story.log());
            assertEquals("void_reclaimer:" + story.kind(), criterion.get("kind").getAsString(), story.log() + "'s kind");
            assertEquals(1, criterion.get("order").getAsInt(), story.log() + " is its kind's first log");
            int order = log.get("order").getAsInt();
            assertTrue(order > watch && order < last, story.log() + " comes at " + order + ", not between the Watch and the last log");
        }
    }

    @Test
    void theWordsAreTheDraftsTheOwnerKept() throws Exception {
        JsonObject lang = lang();
        String drafts = Files.readString(root().resolve("docs/design/lore-drafts.md"));
        for (Story story : STORIES) {
            Matcher draft = Pattern.compile("^\\*\\*" + Pattern.quote(story.title()) + "\\*\\* \\*\\([^)]*\\)\\.\\* (.+)$", Pattern.MULTILINE).matcher(drafts);
            assertTrue(draft.find(), "no draft of " + story.title());
            assertEquals(draft.group(1).strip(), lang.get("log.void_reclaimer.relic_log_" + story.log() + ".text").getAsString(), story.title());
            assertEquals("Log: " + story.title(), lang.get("log.void_reclaimer.relic_log_" + story.log() + ".title").getAsString());
            assertEquals(story.title(), lang.get("milestone.void_reclaimer.relic_log_" + story.log()).getAsString());
        }
    }

    @Test
    void aStorysCoreSaysOnlyWhatItsShipOrMindKindSays() throws Exception {
        JsonObject lang = lang();
        for (Story story : STORIES) {
            assertNotNull(lang.get("tooltip.void_reclaimer.relic_kind.void_reclaimer." + story.kind()), story.kind() + " has no tooltip words");
            assertEquals(lang.get("tooltip.void_reclaimer.relic_kind.void_reclaimer." + story.parent()).getAsString(),
                    lang.get("tooltip.void_reclaimer.relic_kind.void_reclaimer." + story.kind()).getAsString(), story.kind());
        }
    }

    /** The checkout's top, found by its CLAUDE.md: the unit tests run from another folder than fastTest does. */
    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
            assertNotNull(path, "no CLAUDE.md above the working folder");
        }
        return path;
    }

    private static JsonObject milestone(String name) throws Exception {
        return read("/data/void_reclaimer/void_reclaimer/milestone/" + name + ".json");
    }

    private static JsonObject lang() throws Exception {
        return read("/assets/void_reclaimer/lang/en_us.json");
    }

    private static JsonObject read(String path) throws Exception {
        InputStream in = StoryLogsTest.class.getResourceAsStream(path);
        assertNotNull(in, "no " + path);
        try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
