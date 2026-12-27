package com.voidreclaimer.compat.functions;

import com.voidreclaimer.hull.AlarmPanelBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import javax.annotation.Nullable;

/** Lua functions of the Alarm Panel: a script reads the vessel's alarm, sounds it and silences it, as a hand on the panel does. */
public class AlarmPanelFunctions {
    /** Whether the alarm sounds. */
    @LuaFunction(mainThread = true)
    public final boolean isSounding(AlarmPanelBlockEntity panel) {
        return panel.isSounding();
    }

    /** Why it sounds: {@code "called"} (a panel or a script) or {@code "damage"}; nil while it is quiet. */
    @Nullable
    @LuaFunction(mainThread = true)
    public final String getReason(AlarmPanelBlockEntity panel) {
        return panel.reason();
    }

    /** Sounds the alarm aboard until it is silenced. */
    @LuaFunction(mainThread = true)
    public final void sound(AlarmPanelBlockEntity panel) {
        panel.sound(true);
    }

    /** Silences the alarm, whatever set it off. The next damage sounds it again. */
    @LuaFunction(mainThread = true)
    public final void silence(AlarmPanelBlockEntity panel) {
        panel.sound(false);
    }
}
