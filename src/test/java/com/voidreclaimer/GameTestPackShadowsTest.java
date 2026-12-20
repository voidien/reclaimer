package com.voidreclaimer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Every built-in entry the GameTest pack ({@code resources/gametest_pack}) replaces is listed below, with why it differs and a
 * fingerprint of the real entry it replaces. The pack loads after ours on the GameTest server, so its copy wins there: a change to the real
 * entry would never reach the tests and a stale copy would hide it. When the real entry changes, its fingerprint here fails, so the copy
 * is looked at again; an entry the pack newly replaces, or one it no longer does, fails too.
 *
 * <p>A file replaces ours when it has the same path as one in {@code src/main/resources/data} or {@code src/generated/resources/data},
 * except a tag or data map without {@code "replace": true}, which adds to ours rather than replacing it. The fingerprint is the first 12 hex
 * digits of the SHA-256 of the real entry's JSON, read and written back compact, so a change of spacing alone does not count.
 */
class GameTestPackShadowsTest {
    private static final Path ROOT = root();
    private static final Path PACK = ROOT.resolve("src/main/resources/gametest_pack/data");
    private static final List<Path> REAL = List.of(ROOT.resolve("src/main/resources/data"), ROOT.resolve("src/generated/resources/data"));

    /** The real entry's fingerprint when its copy was last looked at, and why the copy differs. */
    private record Shadow(String fingerprint, String why) {}

    private static final Map<String, Shadow> LISTED = Map.of(
            "void_reclaimer/void_reclaimer/discovery/comet.json", new Shadow("90915748a530",
                    "every_seconds 0, so a comet comes on the GameTest server only by a test (CometHeadTest holds the rest the same)"),
            "void_reclaimer/void_reclaimer/discovery/rock_shower.json", new Shadow("fded2b8ba22e",
                    "every_seconds 0, so a rock shower comes on the GameTest server only by a test (RockShowerTest holds the rest the same)"),
            "void_reclaimer/void_reclaimer/monolith_shape/monolith.json", new Shadow("bab84d3e5c26",
                    "two one-block layers so a GameTest structure holds a whole Monolith"),
            "void_reclaimer/void_reclaimer/monolith_shape/pylon.json", new Shadow("c8f050b978a9",
                    "two one-block layers so a GameTest structure holds a whole pylon"),
            "void_reclaimer/void_reclaimer/terraform_profile/restored.json", new Shadow("22a049026b6c",
                    "the built-in swaps plus one of its own (dried kelp to moss), replaced as a datapack would, for SpireGameTests"),
            "void_reclaimer/void_reclaimer/discovery/cloud_bloom.json", new Shadow("9133edd24c83",
                    "every_seconds 0, so a cloud bloom comes on the GameTest server only by a test"),
            "void_reclaimer/void_reclaimer/discovery/wreck_surfacing.json", new Shadow("3d09393446da",
                    "every_seconds 0, so a wreck surfacing comes on the GameTest server only by a test"),
            "void_reclaimer/void_reclaimer/discovery/rogue_wreck.json", new Shadow("178a393902f0",
                    "every_seconds 0, so a rogue wreck comes on the GameTest server only by a test"));

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    @Test
    void everyReplacedEntryIsListedWithTheRealOnesFingerprint() throws IOException {
        List<Path> files;
        try (Stream<Path> walk = Files.walk(PACK)) {
            files = walk.filter(Files::isRegularFile).sorted().toList();
        }
        Map<String, String> found = new TreeMap<>();
        for (Path file : files) {
            String path = PACK.relativize(file).toString().replace('\\', '/');
            boolean adds = path.contains("/tags/") || path.contains("/data_maps/");
            if (adds && !replaces(file)) {
                continue;
            }
            for (Path real : REAL) {
                if (Files.exists(real.resolve(path))) {
                    found.put(path, fingerprint(real.resolve(path)));
                }
            }
        }
        Map<String, String> listed = new TreeMap<>();
        LISTED.forEach((path, shadow) -> listed.put(path, shadow.fingerprint()));
        assertEquals(listed, found, "the GameTest pack's copies of built-in entries: a new one needs a line here with why; a changed"
                + " fingerprint means the real entry changed, so check the pack's copy still tests what it should, then update it");
    }

    private static boolean replaces(Path file) throws IOException {
        JsonElement json = JsonParser.parseString(Files.readString(file));
        return json.isJsonObject() && json.getAsJsonObject().has("replace") && json.getAsJsonObject().get("replace").getAsBoolean();
    }

    private static String fingerprint(Path file) throws IOException {
        String compact = JsonParser.parseString(Files.readString(file)).toString();
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(compact.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash).substring(0, 12);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
