package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.functions.JumpDriveFunctions;
import com.voidreclaimer.ship.jump.JumpDriveBlockEntity;
import com.voidreclaimer.ship.jump.JumpList;
import com.voidreclaimer.ship.jump.JumpRefusal;
import com.voidreclaimer.ship.jump.Jumps;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.lua.MethodResult;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.IComputerAccess;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;

/** The Jump Drive on a CC: Tweaked computer: {@link JumpDriveFunctions}, and the functions that need CC itself. */
public final class JumpDrivePeripheral extends JumpDriveFunctions implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("jump_drive").toString();
    }

    /**
     * Starts this computer's jump events from the drive: {@code vr_jump_spooling}, {@code vr_jump_stopped} and {@code vr_jumped}, for its
     * vessel's jumps. They come while the drive's chunk is loaded and the server runs; true when it was not listening already.
     */
    @LuaFunction
    public final boolean listen(JumpDriveBlockEntity drive, IComputerAccess computer) {
        return ListeningComputers.listen(drive, computer);
    }

    /** Ends {@link #listen} for the calling computer; false if it was not listening. */
    @LuaFunction
    public final boolean stopListening(JumpDriveBlockEntity drive, IComputerAccess computer) {
        return ListeningComputers.stop(drive, computer);
    }

    /**
     * Whether this drive's vessel could start a jump to the owner's place {@code name} now: {@code true}, or {@code false} and why, such as
     * {@code "not_charged"}, {@code "too_far"} or {@code "unknown_place"} (the reasons are listed in {@code docs/CC_PERIPHERALS.md}).
     * {@code options} as {@link #jump} reads them.
     */
    @LuaFunction(mainThread = true)
    public final MethodResult canJump(JumpDriveBlockEntity drive, String name, Optional<Map<?, ?>> options) throws LuaException {
        Jumps.Say say = say(options);
        if (!(drive.getLevel() instanceof ServerLevel level)) {
            return MethodResult.of(false, JumpRefusal.NO_VESSEL.key());
        }
        Optional<JumpList.Place> target = JumpList.named(Jumps.placesOf(level.getServer(), drive), name);
        JumpRefusal refusal = target.isEmpty() ? JumpRefusal.UNKNOWN_PLACE : Jumps.lookFrom(level, drive).refusal(target.get().dimension(), target.get().at(), say);
        return answer(refusal);
    }

    /**
     * Starts this drive's vessel spooling for a jump to the owner's place {@code name}: {@code true}, or {@code false} and why. It jumps
     * once the spool is done, and {@code vr_jumped} or {@code vr_jump_stopped} says how it went. A jump that would take a station along is
     * refused ({@code "station"}) unless {@code options.station} is true, and one of a vessel tied to something fixed ({@code "tied"}) unless
     * {@code options.force} is, which breaks the joint as the vessel jumps.
     */
    @LuaFunction(mainThread = true)
    public final MethodResult jump(JumpDriveBlockEntity drive, String name, Optional<Map<?, ?>> options) throws LuaException {
        Jumps.Say say = say(options);
        if (!(drive.getLevel() instanceof ServerLevel level)) {
            return MethodResult.of(false, JumpRefusal.NO_VESSEL.key());
        }
        return answer(Jumps.startByComputer(level, drive, name, say));
    }

    /** What {@code options} lets a jump do: {@code station} and {@code force}, each false when it is missing; anything but a boolean is an error. */
    private static Jumps.Say say(Optional<Map<?, ?>> options) throws LuaException {
        return options.isEmpty() ? Jumps.Say.NOTHING : new Jumps.Say(yes(options.get(), "station"), yes(options.get(), "force"));
    }

    private static boolean yes(Map<?, ?> options, String key) throws LuaException {
        Object value = options.get(key);
        if (value != null && !(value instanceof Boolean)) {
            throw new LuaException("bad option " + key + " (a boolean expected)");
        }
        return Boolean.TRUE.equals(value);
    }

    private static MethodResult answer(@Nullable JumpRefusal refusal) {
        return refusal == null ? MethodResult.of(true) : MethodResult.of(false, refusal.key());
    }
}
