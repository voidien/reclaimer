package com.voidreclaimer.marks.display;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.marks.ar.ArShape;
import java.util.List;
import org.junit.jupiter.api.Test;

/** {@link RayPick}: where a look ray first meets each kind of world display shape. */
class RayPickTest {
    private static final double CLOSE = 1e-6;

    /** A ray from {@code (0, 0, -10)} straight along +z. */
    private static double along(ArShape.Form form) {
        return RayPick.hit(form, 0, 0, -10, 0, 0, 1);
    }

    @Test
    void aBoxIsHitOnItsNearFaceAndMissedBesideIt() {
        assertEquals(9, along(new ArShape.Box(0, 0, 0, 2, 2, 2)), CLOSE);
        assertEquals(RayPick.MISS, along(new ArShape.Box(3, 0, 0, 2, 2, 2)));
        assertEquals(RayPick.MISS, RayPick.hit(new ArShape.Box(0, 0, 0, 2, 2, 2), 0, 0, -10, 0, 0, -1), "behind the ray");
        assertEquals(0, RayPick.hit(new ArShape.Box(0, 0, 0, 2, 2, 2), 0, 0, 0, 0, 0, 1), CLOSE, "from inside");
    }

    @Test
    void aSphereIsHitExactlyAndNotAtItsBoxCorner() {
        assertEquals(8, along(new ArShape.Sphere(0, 0, 0, 2)), CLOSE);
        // (1.8, 1.8) is inside the sphere's box but outside the sphere (its distance from the axis is about 2.55).
        assertEquals(RayPick.MISS, RayPick.hit(new ArShape.Sphere(0, 0, 0, 2), 1.8, 1.8, -10, 0, 0, 1));
    }

    @Test
    void aCylinderIsHitOnItsSideAndItsEnds() {
        ArShape.Cylinder cylinder = new ArShape.Cylinder(0, 0, 0, 1, 2);
        assertEquals(9, along(cylinder), CLOSE);
        assertEquals(RayPick.MISS, RayPick.hit(cylinder, 0, 1.5, -10, 0, 0, 1), "above its top");
        assertEquals(4, RayPick.hit(cylinder, 0, 5, 0, 0, -1, 0), CLOSE, "down onto its top");
    }

    @Test
    void aLineIsACapsuleOfItsWidthAndAHairlineStillHasTheThinnest() {
        ArShape.Line line = new ArShape.Line(-5, 0, 0, 5, 0, 0, 1, false);
        assertEquals(9.5, along(line), CLOSE);
        assertEquals(RayPick.MISS, RayPick.hit(line, 0, 0.6, -10, 0, 0, 1));
        ArShape.Line hair = new ArShape.Line(-5, 0, 0, 5, 0, 0, 0, false);
        assertEquals(10 - RayPick.THINNEST / 2, along(hair), CLOSE);
        assertEquals(RayPick.MISS, RayPick.hit(line, 6, 0, -10, 0, 0, 1), "past its end and its end's round cap");
    }

    @Test
    void aFeedIsAPanelOfItsWidthAndItsPicturesHeight() {
        ArShape.Feed feed = new ArShape.Feed(0, 0, 0, 1, 1.6);
        assertEquals(9.95, RayPick.hit(feed, 0, 0, -10, 0, 0, 1), CLOSE, "at its centre, on its thin box's near face");
        assertEquals(9.95, RayPick.hit(feed, 0.7, 0.4, -10, 0, 0, 1), CLOSE, "inside half its width and half its 0.9 height");
        assertEquals(RayPick.MISS, RayPick.hit(feed, 0, 0.6, -10, 0, 0, 1), "inside half its width but above half its height");
        assertEquals(RayPick.MISS, RayPick.hit(feed, 0.9, 0, -10, 0, 0, 1), "beside it");
        assertEquals(9.2, RayPick.hit(feed, -10, 0, 0, 1, 0, 0), CLOSE, "a look along its face finds its edge");
    }

    @Test
    void aMeshIsHitOnEitherFaceOfATriangle() {
        ArShape.Mesh mesh = new ArShape.Mesh(List.of(-1f, -1f, 0f, 1f, -1f, 0f, 0f, 1f, 0f));
        assertEquals(10, along(mesh), CLOSE);
        assertEquals(10, RayPick.hit(mesh, 0, 0, 10, 0, 0, -1), CLOSE);
        assertEquals(RayPick.MISS, RayPick.hit(mesh, 0.9, 0.9, -10, 0, 0, 1));
    }

    @Test
    void anUnnormalisedDirectionGivesTheSameTAsTheWorld() {
        // A layer scaled by 2: the world ray (0,0,-20)+t(0,0,1) is (0,0,-10)+t(0,0,0.5) in the layer.
        assertEquals(18, RayPick.hit(new ArShape.Box(0, 0, 0, 2, 2, 2), 0, 0, -10, 0, 0, 0.5), CLOSE);
    }

    @Test
    void textAndAnItemAreTheBoxOfTheirSize() {
        assertEquals(10 - 1.5 * RayPick.LETTER, along(new ArShape.Text(0, 0, 0, "abc", 1)), CLOSE);
        assertEquals(9.5, along(new ArShape.Item(0, 0, 0, net.minecraft.resources.ResourceLocation.parse("minecraft:stone"), 1)), CLOSE);
    }
}
