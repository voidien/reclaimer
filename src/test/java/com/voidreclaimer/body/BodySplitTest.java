package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.body.ModuleKind;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * A join ({@link BodySplit#canJoin}, {@link BodySplit#join}) never mixes two bodies' parts, nor a docked body's into its frame (the owner,
 * 2026-11-19, n1119k-join-mix-test): it guards both a Titan's half coming back and a body docking. {@code canJoin} checks only that the
 * two have no socket in common and not both a docked body, so this tries random pairs whose docked bodies use the frame's own socket
 * names. Vanilla items stand in for parts, one item per body, so a part's owner can be told from the part: the body's data doesn't check
 * them (BodyRules does).
 */
class BodySplitTest {
    private static final List<String> SOCKETS = List.of("core", "torso", "head", "arm_left", "arm_right", "leg_left", "leg_right", "back");

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    /** A body of {@code item} on {@code sockets}, a thruster on each, and one thing waiting to be handed out. */
    private static BodyData body(Item item, List<String> sockets, BodyData docked) {
        Map<String, ItemStack> sections = new LinkedHashMap<>();
        Map<BodyData.Mount, ItemStack> modules = new LinkedHashMap<>();
        for (int i = 0; i < sockets.size(); i++) {
            sections.put(sockets.get(i), new ItemStack(item, i + 1));
            modules.put(new BodyData.Mount(sockets.get(i), ModuleKind.THRUSTER, 0), new ItemStack(item, 10 + i));
        }
        return new BodyData(sockets.isEmpty() ? "core" : sockets.get(0), sections, modules, 0, Cosmetics.DEFAULT,
                List.of(new ItemStack(item, 30)), BodyData.Unread.NONE, docked);
    }

    private static List<String> someSockets(Random random) {
        List<String> picked = new ArrayList<>();
        for (String socket : SOCKETS) {
            if (random.nextInt(3) == 0) {
                picked.add(socket);
            }
        }
        return picked;
    }

    /** {@code joined}'s parts are {@code rest}'s and {@code half}'s, each as its owner had it, and nothing of the docked body's. */
    private static void assertNotMixed(BodyData rest, BodyData half, BodyData joined, String say) {
        assertEquals(rest.sections().size() + half.sections().size(), joined.sections().size(), say + ": a section was lost under another, or one mixed in");
        assertEquals(rest.modules().size() + half.modules().size(), joined.modules().size(), say + ": a module was lost under another, or one mixed in");
        joined.sections().forEach((socket, stack) -> {
            ItemStack own = rest.sections().containsKey(socket) ? rest.sections().get(socket) : half.sections().get(socket);
            assertNotNull(own, say + ": the section on " + socket + " is neither body's");
            assertTrue(ItemStack.matches(own, stack), say + ": the section on " + socket + " is " + stack + ", not its owner's " + own);
        });
        joined.modules().forEach((mount, stack) -> {
            ItemStack own = rest.modules().containsKey(mount) ? rest.modules().get(mount) : half.modules().get(mount);
            assertNotNull(own, say + ": the module on " + mount + " is neither body's");
            assertTrue(ItemStack.matches(own, stack), say + ": the module on " + mount + " is " + stack + ", not its owner's " + own);
        });
        assertEquals(rest.pending().size() + half.pending().size(), joined.pending().size(), say + ": something waiting was lost");
        BodyData docked = rest.docked() != null ? rest.docked() : half.docked();
        assertSame(docked, joined.docked(), say + ": the docked body is not the one that was docked");
        if (docked != null) {
            for (ItemStack stack : joined.sections().values()) {
                assertFalse(stack.is(Items.DIAMOND), say + ": a part of the docked body is in the frame's sections");
            }
            for (ItemStack stack : joined.modules().values()) {
                assertFalse(stack.is(Items.DIAMOND), say + ": a module of the docked body is in the frame's modules");
            }
        }
    }

    @Test
    void aTitansHalfComesBackBesideItsDockedMechWithNothingMixed() {
        BodyData mech = body(Items.DIAMOND, List.of("core", "arm_left", "leg_left"), null);
        BodyData rest = body(Items.IRON_INGOT, List.of("core", "torso"), mech);
        BodyData half = body(Items.GOLD_INGOT, List.of("arm_left", "leg_left", "head"), null);
        assertTrue(BodySplit.canJoin(rest, half), "a half whose sockets the frame hasn't got can't go back");
        BodyData joined = BodySplit.join(rest, half);
        assertNotMixed(rest, half, joined, "a Titan's half back on its frame");
        assertEquals(mech, joined.docked(), "the Mech docked in the frame changed in the join");
        assertTrue(BodySplit.join(half, rest).docked() == mech, "the docked Mech didn't come over from the half's side");
    }

    @Test
    void aJoinIsRefusedWhereAPartOrADockedBodyWouldBeLost() {
        BodyData drone = body(Items.DIAMOND, List.of("core"), null);
        BodyData rest = body(Items.IRON_INGOT, List.of("core", "torso"), null);
        assertFalse(BodySplit.canJoin(rest, body(Items.GOLD_INGOT, List.of("head", "torso"), null)),
                "a half with a part where the frame has one was let back, and one would be lost under the other");
        assertFalse(BodySplit.canJoin(rest.withDocked(drone), body(Items.GOLD_INGOT, List.of("head"), drone)),
                "two bodies each with a docked body were let join, and a frame holds one");
        assertTrue(BodySplit.canJoin(rest, body(Items.GOLD_INGOT, List.of("head"), drone)), "a half with a docked body can't come back");
    }

    @Test
    void randomJoinsNeverMixParts() {
        Random random = new Random(1119);
        int joined = 0;
        for (int round = 0; round < 2000; round++) {
            BodyData restDocked = random.nextInt(3) == 0 ? body(Items.DIAMOND, someSockets(random), null) : null;
            BodyData halfDocked = random.nextInt(3) == 0 ? body(Items.DIAMOND, someSockets(random), null) : null;
            BodyData rest = body(Items.IRON_INGOT, someSockets(random), restDocked);
            BodyData half = body(Items.GOLD_INGOT, someSockets(random), halfDocked);
            String say = "round " + round + " (" + rest.sections().keySet() + " docked " + (restDocked != null) + ", " + half.sections().keySet()
                    + " docked " + (halfDocked != null) + ")";
            boolean apart = half.sections().keySet().stream().noneMatch(rest.sections()::containsKey);
            assertEquals(apart && (restDocked == null || halfDocked == null), BodySplit.canJoin(rest, half), say + ": canJoin");
            if (BodySplit.canJoin(rest, half)) {
                assertNotMixed(rest, half, BodySplit.join(rest, half), say);
                joined++;
            }
        }
        assertTrue(joined > 200, "too few random pairs could join to say much: " + joined);
    }
}
