package com.voidreclaimer.fabricator;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;

/** The order a stack is offered to a storage's containers in: step by step, nearest first within a step, each container once. */
class StorageOrderTest {
    /** A container with room for {@code room} more, named by the steps it meets. */
    private static final class Box {
        final String meets;
        int room;
        int got;

        Box(String meets, int room) {
            this.meets = meets;
            this.room = room;
        }
    }

    private static final List<Predicate<Box>> STEPS = List.of(box -> box.meets.contains("label"), box -> box.meets.contains("holds"), box -> box.meets.contains("overflow"));

    /** What is left of {@code count} after the boxes were offered it by {@link #STEPS}. */
    private static int place(int count, Box... boxes) {
        return StorageOrder.place(List.of(boxes), STEPS, count, (step, box, left) -> {
            int in = Math.min(left, box.room);
            box.room -= in;
            box.got += in;
            return left - in;
        }, left -> left == 0);
    }

    @Test
    void anEarlierStepGoesBeforeANearerContainer() {
        Box overflow = new Box("overflow", 64);
        Box holds = new Box("holds", 64);
        Box label = new Box("label", 64);
        assertEquals(0, place(10, overflow, holds, label));
        assertEquals(List.of(0, 0, 10), List.of(overflow.got, holds.got, label.got));
        assertEquals(0, place(10, overflow, holds));
        assertEquals(List.of(0, 10), List.of(overflow.got, holds.got));
    }

    @Test
    void aFullContainerFallsThroughToTheNextOfItsStepAndThenToTheNextStep() {
        Box overflow = new Box("overflow", 64);
        Box near = new Box("holds", 4);
        Box far = new Box("holds", 5);
        assertEquals(0, place(20, overflow, near, far));
        assertEquals(List.of(11, 4, 5), List.of(overflow.got, near.got, far.got));
    }

    @Test
    void anInsertIsToldTheStepItsContainerMet() {
        List<String> told = new ArrayList<>();
        StorageOrder.place(List.of(new Box("overflow", 1), new Box("label", 1), new Box("holds", 1)), STEPS, 3, (step, box, left) -> {
            told.add(step + " " + box.meets);
            return left - 1;
        }, left -> left == 0);
        assertEquals(List.of("0 label", "1 holds", "2 overflow"), told);
    }

    @Test
    void theNearestOfAStepIsFirst() {
        Box near = new Box("holds", 64);
        Box far = new Box("holds", 64);
        assertEquals(0, place(10, near, far));
        assertEquals(List.of(10, 0), List.of(near.got, far.got));
    }

    @Test
    void aContainerThatMeetsNoStepIsNeverOfferedAndTheRestIsGivenBack() {
        Box none = new Box("", 64);
        Box holds = new Box("holds", 3);
        assertEquals(7, place(10, none, holds));
        assertEquals(List.of(0, 3), List.of(none.got, holds.got));
    }

    @Test
    void eachContainerIsOfferedOnceAndNoneIsAskedAboutOnceNothingIsLeft() {
        List<String> asked = new ArrayList<>();
        List<Predicate<String>> steps = List.of(name -> {
            asked.add(name);
            return true;
        }, name -> true);
        List<String> offered = new ArrayList<>();
        assertEquals(1, StorageOrder.place(List.of("a", "b"), steps, 3, (step, name, left) -> {
            offered.add(name);
            return left - 1;
        }, left -> left == 0));
        assertEquals(List.of("a", "b"), offered);
        asked.clear();
        assertEquals(0, StorageOrder.place(List.of("a", "b"), steps, 1, (step, name, left) -> left - 1, left -> left == 0));
        assertEquals(List.of("a"), asked);
    }
}
