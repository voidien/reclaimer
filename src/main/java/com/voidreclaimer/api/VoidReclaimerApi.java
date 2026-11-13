package com.voidreclaimer.api;

/**
 * What an addon can ask about the api package it was built against. The api jar is {@code com.voidreclaimer.api} alone
 * (docs/design/extension-points.md, "The api jar").
 */
public final class VoidReclaimerApi {
    /**
     * The api's version, raised by one whenever a change could break an addon built against the last one: a type, method, field or
     * event moved, renamed or removed, or a signature changed. Adding something new leaves it alone. An addon reads it at run time
     * (it is inlined at compile time, so compare a copy made then with {@link #apiVersion()}) to warn when the game's api is newer
     * than the one it knows.
     */
    public static final int API_VERSION = 3;

    private VoidReclaimerApi() {}

    /** {@link #API_VERSION} of the Void Reclaimer that is running, read at run time rather than inlined into the caller. */
    public static int apiVersion() {
        return API_VERSION;
    }
}
