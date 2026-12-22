package com.voidreclaimer.fabricator;

import java.util.List;
import java.util.function.Predicate;

/**
 * The order a stack is offered to the containers of a storage in: step by step (such as those that hold the item already, then any), and
 * nearest first within a step. Pure, over whatever stands for a container and a stack, so it is tested without a world; what the steps are is
 * {@link StoragePut}'s to say.
 */
final class StorageOrder {
    private StorageOrder() {}

    /** Puts what it can of {@code stack} into {@code container}, which met the step of that number, and gives back what is left. */
    @FunctionalInterface
    interface Insert<C, S> {
        S insert(int step, C container, S stack);
    }

    /**
     * Offers {@code stack} to {@code containers} until nothing is left of it. For each step in turn, every container that meets it is
     * offered what is left, in the order given; each container is offered it once, at the first step it meets, and one that meets no step
     * never is. A step is asked about a container only when it is that container's turn, so a costly step (a look through every slot) is not
     * asked about the containers after the one that took the last of the stack.
     *
     * @param none   whether nothing is left of a stack
     * @return what no container took
     */
    static <C, S> S place(List<C> containers, List<Predicate<C>> steps, S stack, Insert<C, S> insert, Predicate<S> none) {
        boolean[] offered = new boolean[containers.size()];
        S left = stack;
        for (int step = 0; step < steps.size(); step++) {
            for (int i = 0; i < offered.length; i++) {
                if (none.test(left)) {
                    return left;
                }
                if (!offered[i] && steps.get(step).test(containers.get(i))) {
                    offered[i] = true;
                    left = insert.insert(step, containers.get(i), left);
                }
            }
        }
        return left;
    }
}
