package com.voidreclaimer.compat.functions;

import com.voidreclaimer.hull.HullLinkBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;

/** Lua functions of the Hull Redstone Link: a script reads its signal, sends one of its own, and changes which way it goes and its frequency, as a hand does. */
public class HullLinkFunctions {
    /** Whether it receives; else it sends. */
    @LuaFunction(mainThread = true)
    public final boolean isReceiver(HullLinkBlockEntity link) {
        return link.isReceiver();
    }

    /** Has it receive, or send. What a script had it send is forgotten when it switches. */
    @LuaFunction(mainThread = true)
    public final void setReceiver(HullLinkBlockEntity link, boolean receiver) {
        link.setReceiver(receiver);
    }

    /** Whether it talks only to the Hull Redstone Links of its own vessel that are set so too. */
    @LuaFunction(mainThread = true)
    public final boolean isOwnVessel(HullLinkBlockEntity link) {
        return link.ownVessel();
    }

    /** Keeps it to its own vessel, or lets it talk to every link in reach. */
    @LuaFunction(mainThread = true)
    public final void setOwnVessel(HullLinkBlockEntity link, boolean own) {
        link.setOwnVessel(own);
    }

    /** The strength it sends or receives now, 0 to 15. */
    @LuaFunction(mainThread = true)
    public final int getSignal(HullLinkBlockEntity link) {
        return link.strength();
    }
}
