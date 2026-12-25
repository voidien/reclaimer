package com.voidreclaimer.shipcam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import org.junit.jupiter.api.Test;

class WallPictureTest {
    /** Whatever the joined screen's shape, the part of the picture it shows has that shape, and fills it one way. */
    @Test
    void thePictureIsCutAndNotStretched() {
        for (int wide = 1; wide <= 8; wide++) {
            for (int high = 1; high <= 6; high++) {
                float[] seen = WallPicture.seen(wide, high);
                assertEquals((double) wide / high, seen[0] * 96 / (seen[1] * 64), 1e-4, wide + " by " + high);
                assertEquals(1f, Math.max(seen[0], seen[1]), wide + " by " + high);
            }
        }
    }

    @Test
    void anEmptyHandReachesEveryPictureAndComesRound() {
        EnumSet<WallPicture> met = EnumSet.noneOf(WallPicture.class);
        WallPicture at = WallPicture.ORBITS;
        while (met.add(at)) {
            at = at.next();
        }
        assertEquals(EnumSet.allOf(WallPicture.class), met);
        assertSame(WallPicture.ORBITS, at);
    }

    @Test
    void everyPictureHasItsNameAndItsTexture() {
        for (WallPicture picture : WallPicture.values()) {
            assertSame(picture, WallPicture.of(picture.id()));
            assertTrue(picture == WallPicture.OFF || Files.exists(Path.of("src/main/resources/assets/void_reclaimer/textures/screen/" + picture.id() + ".png")), picture.id());
        }
        assertNull(WallPicture.of("ORBITS"));
    }
}
