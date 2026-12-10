package com.voidreclaimer.marks;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.network.PinPlacesPayload;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class PinPlacesTest {
    private static PinPlacesPayload.Place place(int x, double worldX) {
        return new PinPlacesPayload.Place(GlobalPos.of(Level.OVERWORLD, new BlockPos(x, 64, 0)), new Vec3(worldX, 64.5, 0.5));
    }

    @Test
    void onlyAMovedPointOrChangedPinsAreSentAgain() {
        List<PinPlacesPayload.Place> last = List.of(place(1, 1.5), place(2, 2.5));
        assertTrue(PinPlaces.same(last, List.of(place(1, 1.5), place(2, 2.5))), "unmoved pins send nothing");
        assertTrue(PinPlaces.same(last, List.of(place(1, 1.7), place(2, 2.5))), "a point moved less than MOVED sends nothing");
        assertFalse(PinPlaces.same(last, List.of(place(1, 1.5 + PinPlaces.MOVED), place(2, 2.5))), "a point moved MOVED is sent");
        assertFalse(PinPlaces.same(last, List.of(place(1, 1.5))), "a pin gone is sent");
        assertFalse(PinPlaces.same(last, List.of(place(2, 2.5), place(1, 1.5))), "pins in another order are sent");
        assertFalse(PinPlaces.same(last, List.of(place(1, 1.5), place(3, 2.5))), "a pin at another place is sent");
    }
}
