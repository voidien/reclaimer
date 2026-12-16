package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import dan200.computercraft.api.peripheral.IComputerAccess;
import dan200.computercraft.api.peripheral.IPeripheral;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.server.MinecraftServer;

/**
 * What sits on each side of a running computer, by the side's name as CC gives it to a program ({@code "top"}, {@code "left"}, ...): the
 * target of each peripheral CC attached there (a block entity for a generic peripheral such as the Holo Projector's). The {@code display}
 * global is a CC API, and CC hands an API no peripherals ({@code IComputerSystem.getAvailablePeripherals()} is empty for one), so the
 * computer is found in CC's own registry by its id and asked side by side, as {@link ComputerPlacers} finds a computer. CC's internal
 * classes are named here alone; a CC update that changes them leaves every computer with nothing on its sides, logged once. A peripheral
 * reached through a wired modem is not seen (the {@code display-holo} PR's known issue). Server thread.
 */
public final class ComputerSides {
    private static final String SHARED = "dan200.computercraft.shared.";
    private static volatile Optional<Internals> found;
    private static volatile boolean logged;

    private ComputerSides() {}

    /** The targets on each side of the computer {@code id}, by side name, in CC's side order; empty when it is not running. */
    public static Map<String, Object> of(MinecraftServer server, int id) {
        Internals cc = internals();
        Map<String, Object> sides = new LinkedHashMap<>();
        if (cc == null) {
            return sides;
        }
        try {
            Collection<?> computers = (Collection<?>) cc.computers.invoke(cc.registry.invoke(cc.context.invoke(server)));
            for (Object running : computers) {
                if ((int) cc.id.invoke(running) != id) {
                    continue;
                }
                for (Object side : cc.sides) {
                    IPeripheral peripheral = (IPeripheral) cc.peripheral.invoke(running, side);
                    Object target = peripheral == null ? null : peripheral.getTarget();
                    if (target != null) {
                        sides.putIfAbsent(((Enum<?>) side).name().toLowerCase(Locale.ROOT), target);
                    }
                }
            }
        } catch (Throwable e) {
            broken(e);
        }
        return sides;
    }

    private record Internals(MethodHandle context, MethodHandle registry, MethodHandle computers, MethodHandle id, MethodHandle peripheral,
            Object[] sides) {}

    private static @Nullable Internals internals() {
        Optional<Internals> known = found;
        if (known == null) {
            known = find();
            found = known;
        }
        return known.orElse(null);
    }

    private static Optional<Internals> find() {
        try {
            ClassLoader loader = IComputerAccess.class.getClassLoader();
            Class<?> context = Class.forName(SHARED + "computer.core.ServerContext", false, loader);
            Class<?> registry = Class.forName(SHARED + "computer.core.ServerComputerRegistry", false, loader);
            Class<?> computer = Class.forName(SHARED + "computer.core.ServerComputer", false, loader);
            Class<?> side = Class.forName("dan200.computercraft.core.computer.ComputerSide", false, loader);
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            return Optional.of(new Internals(
                    lookup.findStatic(context, "get", MethodType.methodType(context, MinecraftServer.class)),
                    lookup.findVirtual(context, "registry", MethodType.methodType(registry)),
                    lookup.findVirtual(registry, "getComputers", MethodType.methodType(Collection.class)),
                    lookup.findVirtual(computer, "getID", MethodType.methodType(int.class)),
                    lookup.findVirtual(computer, "getPeripheral", MethodType.methodType(IPeripheral.class, side)),
                    side.getEnumConstants()));
        } catch (ReflectiveOperationException | LinkageError e) {
            broken(e);
            return Optional.empty();
        }
    }

    private static void broken(Throwable e) {
        if (!logged) {
            logged = true;
            VoidReclaimer.LOGGER.error("CC: Tweaked's computer classes changed: no display finds a Holo Projector beside a computer", e);
        }
    }
}
