package com.voidreclaimer.client.sound;

/**
 * Which ambience loops a body hears, from what it touches (the owner's answers n1207d-sound-contact and -sound-contexts: sound comes through
 * contact, and open space stays near silent). Pure, so it is tested without a game ({@code AmbienceContactTest}); {@link AmbienceSounds}
 * reads the body's state into it each tick. The loops layer: a body cutting rock aboard a ship hears both.
 *
 * @param aboardShip  the body is on a ship, held in its frame or seated at its Helm ({@code ship/Aboard})
 * @param onWreck     the body touches a block of {@code #void_reclaimer:wreck_electrics}: it stands on or is held to a wreck's hull
 * @param cuttingRock the body is breaking a block of {@code #void_reclaimer:asteroid_blocks}
 * @param rumble      how hard the launch pad the body touches rumbles, 0 to 1 ({@link LaunchRumble}); 0 off a pad or on a still one
 */
public record AmbienceContact(boolean aboardShip, boolean onWreck, boolean cuttingRock, float rumble) {
    /** Touching nothing: open space, where nothing is heard. */
    public static final AmbienceContact NONE = new AmbienceContact(false, false, false, 0f);

    /**
     * What a body hears: {@code aboard} whether it is on a ship; {@code touched} the blocks its box touches; {@code cutting} the block it is
     * breaking, or null; {@code rumbleThrough} how hard a touched block rumbles (0 for all but a winding or just-fired launch pad), the
     * strongest heard. Generic over the block, so a test can use plain names.
     */
    public static <B> AmbienceContact of(boolean aboard, Iterable<B> touched, java.util.function.Predicate<B> wreck, @javax.annotation.Nullable B cutting,
                                         java.util.function.Predicate<B> rock, java.util.function.ToDoubleFunction<B> rumbleThrough) {
        boolean onWreck = false;
        float rumble = 0f;
        for (B block : touched) {
            onWreck |= wreck.test(block);
            rumble = Math.max(rumble, (float) rumbleThrough.applyAsDouble(block));
        }
        return new AmbienceContact(aboard, onWreck, cutting != null && rock.test(cutting), rumble);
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

    /** A launch's rumble, through the pad. */
    public boolean launchRumble() {
        return rumble > 0f;
    }

    /** Whether any loop plays. */
    public boolean heard() {
        return shipHum() || wreckElectrics() || cutting() || launchRumble();
    }
}
