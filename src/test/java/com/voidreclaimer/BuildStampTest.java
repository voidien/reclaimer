package com.voidreclaimer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.jar.Attributes;
import java.util.jar.Manifest;
import org.junit.jupiter.api.Test;

/** The build stamp: a jar's manifest names its commit, and a run with no stamp says "dev" (BuildStamp, build.gradle). */
class BuildStampTest {
    private static Manifest manifest(String commit) {
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        if (commit != null) {
            manifest.getMainAttributes().put(new Attributes.Name(BuildStamp.ATTRIBUTE), commit);
        }
        return manifest;
    }

    @Test
    void aStampedJarNamesItsCommit() {
        assertEquals("0e214ce62", BuildStamp.commit(manifest("0e214ce62")));
        assertEquals("0e214ce62-dirty", BuildStamp.commit(manifest(" 0e214ce62-dirty ")));
        assertEquals("unknown", BuildStamp.commit(manifest("unknown")));
    }

    @Test
    void aRunWithNoStampSaysDev() {
        assertEquals(BuildStamp.DEV, BuildStamp.commit(null));
        assertEquals(BuildStamp.DEV, BuildStamp.commit(manifest(null)));
        assertEquals(BuildStamp.DEV, BuildStamp.commit(manifest("  ")));
        assertEquals(BuildStamp.DEV, BuildStamp.commit(new Manifest()));
    }

    @Test
    void theStartupLineNamesVersionAndCommit() {
        assertEquals("Void Reclaimer 0.1.0 (commit 0e214ce62)", BuildStamp.startupLine("0.1.0", "0e214ce62"));
    }

    @Test
    void theCrashReportsLineNamesVersionAndCommit() {
        assertEquals("Void Reclaimer build", BuildStamp.CRASH_LABEL);
        assertEquals("0.1.0 (commit 0e214ce62-dirty)", BuildStamp.crashLine("0.1.0", "0e214ce62-dirty"));
        assertEquals("0.1.0 (commit dev)", BuildStamp.crashLine("0.1.0", BuildStamp.DEV));
    }
}
