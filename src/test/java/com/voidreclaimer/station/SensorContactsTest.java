package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.network.SensorContactsPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** What of a Vessel Sensor's scan a HUD Link Mk II's wearer is sent ({@link SensorContacts#unheard}). */
class SensorContactsTest {
    private static final UUID ME = new UUID(1, 1);

    @Test
    void aWearerIsSentWhatTheirOwnClientDoesNotHearOfNearestFirst() {
        var far = reading(400, id -> false);
        var nearer = reading(330, id -> false);
        var heard = reading(100, ME::equals);
        assertEquals(List.of(nearer.far(), far.far()), SensorContacts.unheard(List.of(far, heard, nearer), ME, Vec3.ZERO));
        assertEquals(3, SensorContacts.unheard(List.of(far, heard, nearer), new UUID(2, 2), Vec3.ZERO).size(), "another wearer's client hears of none");
    }

    @Test
    void aVesselAboutToLeaveAClientIsSentBeforeItDoes() {
        var leaving = reading(300, ME::equals);
        var staying = reading(270, ME::equals);
        assertEquals(List.of(leaving.far()), SensorContacts.unheard(List.of(leaving, staying), ME, Vec3.ZERO));
    }

    @Test
    void aCrowdedSkySendsTheNearestOnly() {
        List<SensorContacts.Reading> crowd = new ArrayList<>();
        for (int i = 200; i > 0; i--) {
            crowd.add(reading(i, id -> false));
        }
        var sent = SensorContacts.unheard(crowd, ME, Vec3.ZERO);
        assertEquals(SensorContacts.MOST, sent.size());
        assertEquals(SensorContacts.MOST, sent.getLast().at().x, 1e-9);
    }

    @Test
    void theLoadedVesselsComeBeforeThoseLastSeen() {
        var stored = new SensorContacts.Reading(new SensorContactsPayload.Far(new UUID(8, 1), new Vec3(290, 0, 0), Vec3.ZERO, 5, false, true), id -> false);
        var loaded = reading(400, id -> false);
        assertEquals(List.of(loaded.far(), stored.far()), SensorContacts.unheard(List.of(stored, loaded), ME, Vec3.ZERO));
        List<SensorContacts.Reading> crowd = new ArrayList<>(List.of(stored));
        for (int i = 0; i < SensorContacts.MOST; i++) {
            crowd.add(reading(330 + i, id -> false));
        }
        assertEquals(0, SensorContacts.unheard(crowd, ME, Vec3.ZERO).stream().filter(SensorContactsPayload.Far::lastSeen).count(), "one put away took a loaded one's place");
    }

    private static SensorContacts.Reading reading(double x, java.util.function.Predicate<UUID> heardBy) {
        return new SensorContacts.Reading(new SensorContactsPayload.Far(new UUID(9, (long) x), new Vec3(x, 0, 0), Vec3.ZERO, 5, false, false), heardBy);
    }
}
