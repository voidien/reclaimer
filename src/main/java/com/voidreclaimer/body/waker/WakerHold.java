package com.voidreclaimer.body.waker;

import com.voidreclaimer.relic.RelicField;
import com.voidreclaimer.relic.Relics;
import javax.annotation.Nullable;

/**
 * A press of the use key a Waker has, as the server keeps it (never saved).
 *
 * @param held  whether the client says the key is down
 * @param spent whether this press has had its answer, a refusal or a charge that ended: nothing more until the next one
 * @param done  how many ticks of the charge are paid
 * @param spot  the wreck it charges, or null
 * @param wreck what lies there, or null
 */
public record WakerHold(boolean held, boolean spent, int done, @Nullable RelicField.Spot spot, @Nullable Relics.Entry wreck) {
    public static final WakerHold NONE = new WakerHold(false, false, 0, null, null);
    static final WakerHold PRESSED = new WakerHold(true, false, 0, null, null);
    static final WakerHold SPENT = new WakerHold(true, true, 0, null, null);

    static WakerHold charging(int done, RelicField.Spot spot, Relics.Entry wreck) {
        return new WakerHold(true, false, done, spot, wreck);
    }

    boolean charging() {
        return spot != null && wreck != null;
    }
}
