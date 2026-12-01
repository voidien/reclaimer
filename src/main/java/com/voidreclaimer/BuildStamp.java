package com.voidreclaimer;

import java.util.jar.Manifest;
import javax.annotation.Nullable;

/**
 * Which build of the mod is running. The shown version stays {@code mod_version} (0.1.0) for a long time, so the jar's manifest also
 * carries the git commit it was built from ({@code Implementation-Commit}, written by build.gradle: the short hash, with "-dirty"
 * when the tree had changes, or "unknown" when git could not be asked), and the startup log line names it. A dev run (the client
 * or the GameTest server from the classes folders) has no jar manifest and says "dev". Pure: no game classes, so a unit test reads it.
 */
public final class BuildStamp {
    /** The manifest attribute build.gradle writes. */
    public static final String ATTRIBUTE = "Implementation-Commit";
    /** What a run without a jar manifest (the dev runs) says. */
    public static final String DEV = "dev";

    private BuildStamp() {
    }

    /** The commit a jar's manifest names, or {@link #DEV} when there is no manifest or no stamp in it. */
    public static String commit(@Nullable Manifest manifest) {
        if (manifest == null) {
            return DEV;
        }
        String value = manifest.getMainAttributes().getValue(ATTRIBUTE);
        return value == null || value.isBlank() ? DEV : value.trim();
    }

    /** The startup log line, for example "Void Reclaimer 0.1.0 (commit 0e214ce62)". */
    public static String startupLine(String version, String commit) {
        return "Void Reclaimer " + version + " (commit " + commit + ")";
    }
}
