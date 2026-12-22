package com.voidreclaimer.body.runner;

import com.voidreclaimer.fabricator.StorageRefusal;
import java.util.Locale;

/** Why a Runner's bot is in its cradle, as its screen says it. Fixed by design: the rules a trip goes by. */
public enum RunnerStatus {
    /** Nothing to fetch and nothing to take home. */
    IDLE(false),
    /** Both filters are empty. */
    NO_FILTERS(false),
    NO_HOME(true),
    /** Its home is in another dimension. */
    OTHER_DIMENSION(true),
    HOME_FAR(true),
    HOME_NOT_LOADED(true),
    /** No Fabricator where its home was, or another ship in that ship's place. */
    HOME_GONE(true),
    /** Its home is on a ship faster than a Helper Drone follows. */
    HOME_TOO_FAST(true),
    /** The storage will not have what it would take there: no container, none for the item, or none with room, as {@link StorageRefusal} tells them. */
    NO_STORAGE_HOME(true),
    NO_PLACE_HOME(true),
    NO_ROOM_HOME(true),
    /** The inventory has no room for what it would fetch, or has fetched. */
    NO_ROOM_BODY(true),
    NO_POWER(true),
    /** It is on its way, or about to be. */
    READY(false);

    private final boolean blocked;

    RunnerStatus(boolean blocked) {
        this.blocked = blocked;
    }

    /** Whether it wants to work and can't: said once on the action bar, when it begins. */
    public boolean blocked() {
        return blocked;
    }

    /**
     * The reason the player has been told, after a look or a trip found this one, {@code told} the one before. A trip between keeps it: the
     * bot may do one half of its work for good while the other half can't be done, and would else say why after each trip. Once it has
     * nothing left to do, the reason is over, and is said again if it comes back.
     */
    RunnerStatus told(RunnerStatus told) {
        return this == READY ? told : blocked ? this : IDLE;
    }

    /** What keeps the bot from taking a stack to a storage that refuses it for {@code why}. */
    static RunnerStatus of(StorageRefusal why) {
        return switch (why) {
            case NO_STORAGE -> NO_STORAGE_HOME;
            case NO_PLACE -> NO_PLACE_HOME;
            case FULL, NONE -> NO_ROOM_HOME;
        };
    }

    public String key() {
        return "message.void_reclaimer.runner." + name().toLowerCase(Locale.ROOT);
    }

    /** By number, as a menu sends it; one it doesn't know reads as idle. */
    public static RunnerStatus of(int ordinal) {
        return ordinal >= 0 && ordinal < values().length ? values()[ordinal] : IDLE;
    }
}
