package com.voidreclaimer.debug;

import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.api.body.SizeClass;
import com.voidreclaimer.body.BuiltinBodies;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.resources.ResourceKey;

/**
 * The bodies a debug command can name ({@code body preset}, {@code link spawn}, {@code showcase kit}): every built-in chassis but a body's
 * half, by its id's path, the smallest class first. Read from {@link BuiltinBodies#CHASSIS}, so a body that comes or goes needs no
 * list of its own here.
 */
public final class BodyNames {
    private static final Map<String, ResourceKey<Chassis>> ALL = named();

    private BodyNames() {}

    public static Map<String, ResourceKey<Chassis>> all() {
        return ALL;
    }

    private static Map<String, ResourceKey<Chassis>> named() {
        Map<String, ResourceKey<Chassis>> names = new LinkedHashMap<>();
        BuiltinBodies.CHASSIS.entrySet().stream()
                .filter(entry -> entry.getValue().halfOf().isEmpty())
                .sorted(Comparator.comparing(entry -> BuiltinBodies.SIZE_CLASSES.get(entry.getValue().sizeClass()),
                        Comparator.comparingInt(SizeClass::rank).thenComparingDouble(SizeClass::scale)))
                .forEach(entry -> names.put(entry.getKey().location().getPath(), entry.getKey()));
        return Collections.unmodifiableMap(names);
    }
}
