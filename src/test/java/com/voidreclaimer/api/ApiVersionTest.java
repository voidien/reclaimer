package com.voidreclaimer.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Addon makers read the api's version in docs/design/extension-points.md ("The api jar"); this keeps that number equal to
 * {@link VoidReclaimerApi#API_VERSION}, so raising it means saying so there.
 */
class ApiVersionTest {
    private static final Pattern DOCUMENTED = Pattern.compile("`VoidReclaimerApi\\.API_VERSION` is the api's version, now `(\\d+)`");

    @Test
    void theDocNamesTheCurrentVersion() throws IOException {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        Matcher matcher = DOCUMENTED.matcher(Files.readString(path.resolve("docs/design/extension-points.md")));
        assertTrue(matcher.find(), "extension-points.md no longer says which api version it is");
        assertEquals(VoidReclaimerApi.API_VERSION, Integer.parseInt(matcher.group(1)),
                "extension-points.md names another api version than VoidReclaimerApi.API_VERSION");
        assertEquals(VoidReclaimerApi.API_VERSION, VoidReclaimerApi.apiVersion());
    }
}
