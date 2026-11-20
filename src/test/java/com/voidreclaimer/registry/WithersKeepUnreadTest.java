package com.voidreclaimer.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.Cosmetics;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.ReplicatorData;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Whatever makes a body or a Replicator's data from another passes on the entries it keeps unread (saved by a mod that is gone, kept as
 * saved). Each such method builds a new object by hand, so a new one that forgets the unread lists would silently drop a player's
 * things. This finds the methods by reflection: every public method that returns its own type is called and must keep them.
 */
class WithersKeepUnreadTest {
    private static final Tag FIRST = StringTag.valueOf("first, as saved");
    private static final Tag SECOND = StringTag.valueOf("second, as saved");

    /** Methods whose job is to replace the unread entries. */
    private static final Set<String> SETS_UNREAD = Set.of("BodyData.withUnread");
    /** Methods whose job is to replace the docked body. */
    private static final Set<String> SETS_DOCKED = Set.of("BodyData.withDocked");
    /** Methods that hand out a body held inside, not a body made from this one. */
    private static final Set<String> HANDS_OUT = Set.of("BodyData.docked");

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static Object sample(Class<?> type) {
        if (type == int.class) {
            return 1;
        }
        if (type == String.class) {
            return "socket";
        }
        if (type == List.class) {
            return List.of();
        }
        if (type == ItemStack.class) {
            return ItemStack.EMPTY;
        }
        if (type == ResourceLocation.class) {
            return VoidReclaimer.id("sample");
        }
        if (type == ResourceKey.class) {
            return Milestones.FIRST_DUST;
        }
        if (type == BodyData.Mount.class) {
            return new BodyData.Mount("socket", ModuleKind.values()[0], 0);
        }
        if (type == Cosmetics.class) {
            return Cosmetics.DEFAULT;
        }
        if (type == BodyData.Unread.class) {
            return BodyData.Unread.NONE;
        }
        if (type == BodyData.class) {
            return BodyData.EMPTY;
        }
        return fail("teach WithersKeepUnreadTest.sample to make a " + type.getName());
    }

    /** Calls every public method of {@code start} that returns its type, and returns the names of those that lost an unread entry. */
    private static <T> List<String> losers(T start, Function<T, List<List<Tag>>> unread) throws ReflectiveOperationException {
        return losers(start, unread, SETS_UNREAD);
    }

    /** {@link #losers} leaving out the methods named in {@code sets}, whose job is to replace what {@code unread} reads. */
    private static <T> List<String> losers(T start, Function<T, List<List<Tag>>> unread, Set<String> sets) throws ReflectiveOperationException {
        Class<?> type = start.getClass();
        List<List<Tag>> before = unread.apply(start);
        List<String> lost = new ArrayList<>();
        int called = 0;
        for (Method method : type.getDeclaredMethods()) {
            String name = type.getSimpleName() + "." + method.getName();
            if (method.getReturnType() != type || !Modifier.isPublic(method.getModifiers()) || Modifier.isStatic(method.getModifiers())
                    || sets.contains(name) || HANDS_OUT.contains(name)) {
                continue;
            }
            Object[] args = new Object[method.getParameterCount()];
            for (int i = 0; i < args.length; i++) {
                args[i] = sample(method.getParameterTypes()[i]);
            }
            @SuppressWarnings("unchecked")
            T made = (T) method.invoke(start, args);
            called++;
            List<List<Tag>> after = unread.apply(made);
            for (int i = 0; i < before.size(); i++) {
                if (!after.get(i).containsAll(before.get(i))) {
                    lost.add(name);
                    break;
                }
            }
        }
        assertTrue(called >= 5, "only " + called + " methods of " + type.getSimpleName() + " were found: has it changed shape?");
        return lost;
    }

    @Test
    void everyMethodThatMakesABodyFromABodyKeepsItsUnreadEntries() throws ReflectiveOperationException {
        BodyData body = BodyData.EMPTY.withUnread(new BodyData.Unread(List.of(FIRST), List.of(FIRST, SECOND), List.of(SECOND)));
        assertEquals(List.of(), losers(body, made -> List.of(made.unread().sections(), made.unread().modules(), made.unread().pending())));
    }

    /** The same for a body docked in it (modular body PR 1b): a method that forgot it would lose the docked body and all it holds. */
    @Test
    void everyMethodThatMakesABodyFromABodyKeepsItsDockedBody() throws ReflectiveOperationException {
        BodyData body = BodyData.EMPTY.withDocked(BodyData.EMPTY.withCoreSocket("docked"));
        assertEquals(List.of(), losers(body, made -> List.of(made.docked() == null ? List.of() : List.of(StringTag.valueOf(made.docked().coreSocket()))),
                SETS_DOCKED));
    }

    @Test
    void everyMethodThatMakesReplicatorDataFromItKeepsItsUnreadEntries() throws ReflectiveOperationException {
        ReplicatorData data = new ReplicatorData(List.of(), List.of(), List.of(), 0, List.of(), List.of(), List.of(FIRST, SECOND), List.of(SECOND));
        assertEquals(List.of(), losers(data, made -> List.of(made.unreadJobs(), made.unreadItems())));
    }

    @Test
    void aMethodThatDropsThemIsNamed() throws ReflectiveOperationException {
        Dropper dropper = new Dropper(List.of(FIRST), 0);
        assertEquals(List.of("Dropper.withCountOnly"), losers(dropper, made -> List.of(made.unread())));
    }

    /** A stand-in whose one bad method forgets the unread list. */
    public record Dropper(List<Tag> unread, int count) {
        public Dropper withCount(int value) {
            return new Dropper(unread, value);
        }

        public Dropper withCountOnly(int value) {
            return new Dropper(List.of(), value);
        }

        public Dropper again() {
            return this;
        }

        public Dropper twice() {
            return this;
        }

        public Dropper thrice() {
            return this;
        }
    }
}
