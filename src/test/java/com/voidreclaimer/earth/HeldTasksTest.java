package com.voidreclaimer.earth;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** {@code debug portal settlehold}'s queue: a held settle runs at its tick, counted, not when the server has spare time. */
class HeldTasksTest {

    @Test
    void aTaskRunsAtItsTickAndNotBefore() {
        HeldTasks tasks = new HeldTasks();
        List<String> ran = new ArrayList<>();
        tasks.add(105, () -> ran.add("settle"));
        assertEquals(0, tasks.runDue(104));
        assertEquals(List.of(), ran, "a settle held to tick 105 ran at 104");
        assertEquals(1, tasks.waiting());
        assertEquals(1, tasks.runDue(105));
        assertEquals(List.of("settle"), ran);
        assertEquals(0, tasks.waiting());
        assertEquals(0, tasks.runDue(200), "a task ran twice");
    }

    @Test
    void tasksDueTogetherRunInTheOrderAddedAndALateOneWaits() {
        HeldTasks tasks = new HeldTasks();
        List<String> ran = new ArrayList<>();
        tasks.add(10, () -> ran.add("first"));
        tasks.add(30, () -> ran.add("late"));
        tasks.add(8, () -> ran.add("second"));
        assertEquals(2, tasks.runDue(12));
        assertEquals(List.of("first", "second"), ran);
        assertEquals(1, tasks.waiting());
    }

    @Test
    void aTaskAddedWhileTasksRunWaitsForTheNextCall() {
        HeldTasks tasks = new HeldTasks();
        List<String> ran = new ArrayList<>();
        tasks.add(5, () -> {
            ran.add("outer");
            tasks.add(5, () -> ran.add("inner"));
        });
        assertEquals(1, tasks.runDue(5));
        assertEquals(List.of("outer"), ran);
        assertEquals(1, tasks.runDue(6));
        assertEquals(List.of("outer", "inner"), ran);
    }

    @Test
    void clearDropsWaitingTasksUnrun() {
        HeldTasks tasks = new HeldTasks();
        List<String> ran = new ArrayList<>();
        tasks.add(1, () -> ran.add("dropped"));
        tasks.clear();
        assertEquals(0, tasks.runDue(100));
        assertEquals(List.of(), ran);
    }

    @Test
    void aTaskThatThrowsIsDroppedAndTheOthersDueStillRun() {
        HeldTasks tasks = new HeldTasks();
        List<String> ran = new ArrayList<>();
        tasks.add(3, () -> {
            throw new IllegalStateException("a settle that fails");
        });
        tasks.add(3, () -> ran.add("after"));
        assertEquals(2, tasks.runDue(3));
        assertEquals(List.of("after"), ran, "a throwing task stopped the rest");
        assertEquals(0, tasks.waiting());
    }
}
