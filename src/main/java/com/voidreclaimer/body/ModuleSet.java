package com.voidreclaimer.body;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.ItemStack;

/**
 * Every module a body wears as one set, and the change of one set for another in a single step (the Suit Rack, the owner's answer of
 * 2026-12-25). The core module and a flown drone's own parts stay on, as they do by hand ({@link BodyRules#canRemoveModule}).
 */
public final class ModuleSet {
    private ModuleSet() {}

    /** One module and the mount it was worn on. */
    public record Piece(BodyData.Mount mount, ItemStack item) {}

    /**
     * What a change of sets does.
     *
     * @param body the body afterwards
     * @param away what came off it, to be kept with the set
     * @param left what of the held set it can't wear, which stays where it was
     * @param on   how many modules it put on
     */
    public record Change(BodyData body, List<Piece> away, List<Piece> left, int on) {}

    /** The modules a body can take off, each with its mount. */
    static List<Piece> worn(BodyView view) {
        List<Piece> worn = new ArrayList<>();
        for (BodyData.Mount mount : view.mounts()) {
            if (BodyRules.canRemoveModule(view, mount) == BodyRules.Check.OK) {
                worn.add(new Piece(mount, view.data().module(mount)));
            }
        }
        return worn;
    }

    /**
     * The body of {@code view} with its own set off and as much of {@code held} on as it can wear: each module goes back on the mount it came
     * from, or else on the first free one of its kind.
     *
     * @param mayWear whether the one who wears the body may put a stack in it at all ({@link IssuedParts#fits})
     */
    static Change change(BodyView view, List<Piece> held, Predicate<ItemStack> mayWear, RegistryAccess access) {
        List<Piece> away = worn(view);
        BodyData bare = view.data();
        for (Piece piece : away) {
            bare = bare.withModule(piece.mount(), ItemStack.EMPTY);
        }
        BodyView now = Bodies.preview(bare, access);
        // Those whose own mount is free first, so that none of them finds a module from another body there.
        List<Piece> rest = new ArrayList<>(), left = new ArrayList<>();
        int on = 0;
        for (Piece piece : held) {
            if (mayWear.test(piece.item()) && free(now, piece.mount(), piece.item())) {
                now = Bodies.withModule(now, piece.mount(), piece.item(), access);
                on++;
            } else {
                rest.add(piece);
            }
        }
        for (Piece piece : rest) {
            BodyData.Mount mount = mayWear.test(piece.item()) ? firstFree(now, piece.item()) : null;
            if (mount == null) {
                left.add(piece);
            } else {
                now = Bodies.withModule(now, mount, piece.item(), access);
                on++;
            }
        }
        return new Change(now.data(), away, left, on);
    }

    private static BodyData.Mount firstFree(BodyView view, ItemStack item) {
        for (BodyData.Mount mount : view.mounts()) {
            if (free(view, mount, item)) {
                return mount;
            }
        }
        return null;
    }

    private static boolean free(BodyView view, BodyData.Mount mount, ItemStack item) {
        return view.data().module(mount).isEmpty() && BodyRules.canInstallModule(view, mount, item) == BodyRules.Check.OK;
    }
}
