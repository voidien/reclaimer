package com.voidreclaimer.compat.jade;

import javax.annotation.Nullable;

/** When Jade shows a block's given name ({@code BlockNames}) on a line of its own: pure, so a unit test reads it without Jade. */
public final class BlockNameLine {
    private BlockNameLine() {}

    /**
     * True when the block has a name and Jade's title ({@code title}, its text; empty when the title is off) does not already say it:
     * a named chest's title is its name, a named bell's or Gravity Generator's is still "Bell" or "Gravity Generator".
     */
    public static boolean shows(@Nullable String name, @Nullable String title) {
        if (name == null || name.isBlank()) {
            return false;
        }
        return title == null || !title.strip().equals(name.strip());
    }
}
