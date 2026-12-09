package com.voidreclaimer.client.sound;

/**
 * Which ambience loops a body hears, from what it touches (the owner's answers n1207d-sound-contact and -sound-contexts: sound comes through
 * contact, and open space stays near silent). Pure, so it is tested without a game ({@code AmbienceContactTest}); {@link AmbienceSounds}
 * reads the body's state into it each tick. The loops layer: a body cutting rock aboard a ship hears both.
 *
 * @param aboardShip  the body is on a ship, held in its frame or seated at its Helm ({@code ship/Aboard})
 * @param onWreck     the body touches a block of {@code #void_reclaimer:wreck_electrics}: it stands on or is held to a wreck's hull
 * @param cuttingRock the body is breaking a block of {@code #void_reclaimer:asteroid_blocks}
 */
public record AmbienceContact(boolean aboardShip, boolean onWreck, boolean cuttingRock) {
    /** Touching nothing: open space, where nothing is heard. */
    public static final AmbienceContact NONE = new AmbienceContact(false, false, false);

    /**
     * What a body hears: {@code aboard} whether it is on a ship; {@code touched} the blocks its box touches; {@code cutting} the block it is
     * breaking, or null. Generic over the block, so a test can use plain names.
     */
    public static <B> AmbienceContact of(boolean aboard, Iterable<B> touched, java.util.function.Predicate<B> wreck, @javax.annotation.Nullable B cutting,
                                         java.util.function.Predicate<B> rock) {
        boolean onWreck = false;
        for (B block : touched) {
            if (wreck.test(block)) {
                onWreck = true;
                break;
            }
        }
        return new AmbienceContact(aboard, onWreck, cutting != null && rock.test(cutting));
    }

    /** A ship's hum and creaks, through its deck. */
    public boolean shipHum() {
        return aboardShip;
    }

    /** A wreck's failing electrics, through its hull. */
    public boolean wreckElectrics() {
        return onWreck;
    }

    /** The drill's or the cutter's vibration, through the rock. */
    public boolean cutting() {
        return cuttingRock;
    }

    /** Whether any loop plays. */
    public boolean heard() {
        return shipHum() || wreckElectrics() || cutting();
    }
}
