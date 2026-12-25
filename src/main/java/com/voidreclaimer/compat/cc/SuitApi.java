package com.voidreclaimer.compat.cc;

import com.mojang.authlib.GameProfile;
import com.voidreclaimer.hull.SuitRackBlock;
import dan200.computercraft.api.component.ComputerComponents;
import dan200.computercraft.api.lua.ILuaAPI;
import dan200.computercraft.api.lua.ILuaAPIFactory;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.lua.MethodResult;
import dan200.computercraft.api.turtle.ITurtleAccess;
import dan200.computercraft.api.turtle.TurtleCommandResult;
import java.util.function.Function;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

/**
 * The global {@code suit} on a turtle (docs/CC_PERIPHERALS.md, "The suit API"), and on no other computer: a turtle beside a Suit Rack changes the set on it for
 * the one worn by a player who stands still before the rack (the owner's answer n1225q-rack-hands, 2026-12-25), as that player's own empty hand would. Only for the
 * player who placed the turtle: nobody else's modules come off by a program.
 * Each function takes the turtle's turn, and gives {@code true}, or {@code false} and why.
 */
public final class SuitApi implements ILuaAPI {
    private final ITurtleAccess turtle;

    private SuitApi(ITurtleAccess turtle) {
        this.turtle = turtle;
    }

    /** The factory {@code CCCompat} registers with CC: null, so no API, for a computer that is no turtle. */
    static ILuaAPIFactory factory() {
        return system -> {
            ITurtleAccess turtle = system.getComponent(ComputerComponents.TURTLE);
            return turtle == null ? null : new SuitApi(turtle);
        };
    }

    @Override
    public String[] getNames() {
        return new String[] {"suit"};
    }

    /** On the rack right in front of the turtle, either half. */
    @LuaFunction
    public final MethodResult swap() {
        return swap(ITurtleAccess::getDirection);
    }

    /** On the rack above it. */
    @LuaFunction
    public final MethodResult swapUp() {
        return swap(turtle -> Direction.UP);
    }

    /** On the rack below it. */
    @LuaFunction
    public final MethodResult swapDown() {
        return swap(turtle -> Direction.DOWN);
    }

    private MethodResult swap(Function<ITurtleAccess, Direction> way) {
        return turtle.executeCommand(turtle -> {
            if (!(turtle.getLevel() instanceof ServerLevel level)) {
                return TurtleCommandResult.failure();
            }
            GameProfile owner = turtle.getOwningPlayer();
            String refused = SuitRackBlock.swapForOneBefore(level, turtle.getPosition().relative(way.apply(turtle)), owner == null ? null : owner.getId());
            return refused == null ? TurtleCommandResult.success() : TurtleCommandResult.failure(refused);
        });
    }
}
