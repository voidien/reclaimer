package com.voidreclaimer.link;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.voidreclaimer.Config;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import org.junit.jupiter.api.Test;

/**
 * A bigger body comes only as its Remote Shell (shell-only-frames), and a job's dust is paid in full when it starts, so at every setting of
 * {@code link.shellPrices} each shell's dearest dust has to fit a smaller body's store. The GameTest {@code everyBodyCanBeBoughtInASmallerOne}
 * reads real bodies at the one setting its server has.
 */
class ShellPricesInReachTest {
    /** What a Storage Mk I holds, from First Dust, and the one storage mount a Drone's hull has. */
    private static final double DRONE_PODS = 100.0;
    /** Two Storage Mk II, from Expansion, on the two storage mounts of a Mech's torso. */
    private static final double MECH_PODS = 2 * 300.0;

    @Test
    void aDroneHoldsADiversShellWithOnePodAMechsAndAMechWithTwoAColossuss() throws IOException {
        double store = Config.DUST_CAPACITY.getDefault();
        for (ShellPrices prices : ShellPrices.values()) {
            String setting = prices.name().toLowerCase(Locale.ROOT);
            fits("drone_shell_" + setting, store);
            fits("diver_shell_" + setting, store);
            fits("mech_shell_" + setting, store + DRONE_PODS);
            fits("colossus_shell_" + setting, store + MECH_PODS);
        }
    }

    private static void fits(String recipe, double room) throws IOException {
        Path file = root().resolve("src/generated/resources/data/void_reclaimer/recipe/replicator/" + recipe + ".json");
        double most = JsonParser.parseString(Files.readString(file)).getAsJsonObject().getAsJsonObject("cost").asMap().values().stream()
                .mapToDouble(price -> price.getAsDouble()).max().orElseThrow();
        assertTrue(most <= room, recipe + " costs " + most + " of one dust, and the body before it holds " + room);
    }

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }
}
