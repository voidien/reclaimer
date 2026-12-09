package com.voidreclaimer.client.debug;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/** The gravity overlay's graph buffer ({@link GravityGraph}). */
class GravityGraphTest {
    @Test
    void keepsWhatItWasGivenOldestFirst() {
        GravityGraph graph = new GravityGraph(4);
        graph.add(0.1);
        graph.add(0.2);
        assertEquals(2, graph.size());
        assertEquals(0.1, graph.get(0));
        assertEquals(0.2, graph.get(1));
    }

    @Test
    void keepsOnlyTheLastWhenFull() {
        GravityGraph graph = new GravityGraph(3);
        for (int i = 1; i <= 5; i++) {
            graph.add(i);
        }
        assertEquals(3, graph.size());
        assertEquals(3.0, graph.get(0));
        assertEquals(4.0, graph.get(1));
        assertEquals(5.0, graph.get(2));
        assertThrows(IndexOutOfBoundsException.class, () -> graph.get(3));
    }

    @Test
    void theTopIsTheHighestKeptAndNeverUnderTheFloor() {
        GravityGraph graph = new GravityGraph(3);
        assertEquals(0.5, graph.top(0.5));
        graph.add(0.2);
        assertEquals(0.5, graph.top(0.5));
        graph.add(1.4);
        graph.add(0.3);
        assertEquals(1.4, graph.top(0.5));
        // The 1.4 goes out of the window.
        graph.add(0.1);
        graph.add(0.1);
        assertEquals(0.5, graph.top(0.5));
    }

    @Test
    void clearForgetsAll() {
        GravityGraph graph = new GravityGraph(3);
        graph.add(1.0);
        graph.clear();
        assertEquals(0, graph.size());
        assertEquals(0.5, graph.top(0.5));
    }

    @Test
    void tenSecondsByDefault() {
        GravityGraph graph = new GravityGraph();
        for (int i = 0; i < 250; i++) {
            graph.add(i);
        }
        assertEquals(GravityGraph.TICKS, graph.size());
        assertEquals(50.0, graph.get(0));
    }

    @Test
    void theDialSaysWhereAPullPointsAsTheCameraSeesIt() {
        // A camera looking south (+z), its up the world's, so its left is east (+x).
        org.joml.Vector3f left = new org.joml.Vector3f(1f, 0f, 0f);
        org.joml.Vector3f up = new org.joml.Vector3f(0f, 1f, 0f);
        org.joml.Vector3f look = new org.joml.Vector3f(0f, 0f, 1f);
        assertArrayEquals(new double[] {0.0, 1.0, 0.0}, GravityGraph.onScreen(new net.minecraft.world.phys.Vec3(0, -1, 0), left, up, look), 1.0E-9,
                "a pull straight down points down the screen");
        assertArrayEquals(new double[] {-1.0, 0.0, 0.0}, GravityGraph.onScreen(new net.minecraft.world.phys.Vec3(1, 0, 0), left, up, look), 1.0E-9,
                "a pull east points left");
        assertArrayEquals(new double[] {0.0, 0.0, 1.0}, GravityGraph.onScreen(new net.minecraft.world.phys.Vec3(0, 0, 1), left, up, look), 1.0E-9,
                "a pull along the view points away");
    }
}
