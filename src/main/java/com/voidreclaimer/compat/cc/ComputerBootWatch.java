package com.voidreclaimer.compat.cc;

import dan200.computercraft.api.lua.IComputerSystem;
import dan200.computercraft.api.lua.ILuaAPI;
import dan200.computercraft.api.lua.ILuaAPIFactory;
import dan200.computercraft.api.lua.LuaFunction;

/**
 * The per-computer API that counts a computer's starts and stops into {@link ComputerBoots}: CC calls its {@code startup} and
 * {@code shutdown} on the computer's own thread each time the computer turns on, off or reboots. It has no names, so Lua never sees it.
 */
final class ComputerBootWatch implements ILuaAPI {
    private final IComputerSystem system;

    private ComputerBootWatch(IComputerSystem system) {
        this.system = system;
    }

    /** The factory {@code CCCompat} registers with CC: one watch per computer. */
    static ILuaAPIFactory factory() {
        return ComputerBootWatch::new;
    }

    @Override
    public String[] getNames() {
        return new String[0];
    }

    @Override
    public void startup() {
        ComputerBoots.bump(system.getID());
    }

    @Override
    public void shutdown() {
        ComputerBoots.bump(system.getID());
    }

    /** The count, for no one: CC warns of an API with no functions, and this one has no names to be called by. */
    @LuaFunction
    public final long boots() {
        return ComputerBoots.of(system.getID());
    }
}
