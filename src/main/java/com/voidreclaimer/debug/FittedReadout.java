package com.voidreclaimer.debug;

import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * {@code body fitted <player>} (n1223d-idea-body-fitted): what each socket of the body worn holds, and what is on each of its mounts, the empty
 * ones too, by the socket, kind and index that {@code body fit} and {@code body remove} take. It says what a look has fitted before a picture
 * is taken of it. Read-only.
 */
public final class FittedReadout {
    private FittedReadout() {}

    /** One line a socket with a section or a mount: {@code torso: void_reclaimer:diver_torso | core 0 void_reclaimer:core_mk1, storage 0 empty}. */
    public static List<String> lines(ServerPlayer player) {
        BodyData body = Bodies.data(player);
        List<BodyData.Mount> mounts = Bodies.view(player).mounts();
        List<String> lines = new ArrayList<>();
        for (var section : body.sections().entrySet()) {
            String on = mounts.stream().filter(mount -> mount.socket().equals(section.getKey()))
                    .map(mount -> mount.kind().getSerializedName() + " " + mount.index() + " " + name(body.module(mount))).collect(Collectors.joining(", "));
            lines.add(section.getKey() + ": " + name(section.getValue()) + (on.isEmpty() ? "" : " | " + on));
        }
        long fitted = mounts.stream().filter(mount -> !body.module(mount).isEmpty()).count();
        lines.add(fitted + " of " + mounts.size() + " mounts hold a module");
        return lines;
    }

    private static String name(ItemStack stack) {
        return stack.isEmpty() ? "empty" : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }
}
