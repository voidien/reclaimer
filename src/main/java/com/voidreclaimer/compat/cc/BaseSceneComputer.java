package com.voidreclaimer.compat.cc;

import dan200.computercraft.api.ComputerCraftAPI;
import dan200.computercraft.api.filesystem.WritableMount;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.StandardOpenOption;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

/**
 * The computer at the bow of {@code scene base}'s vessel ({@code debug/BaseScene}): a CC Computer touching both the Helm and, while the
 * vessel is docked, the station's Docking Clamp, with a demo program {@value #PROGRAM_NAME} a player starts by typing its name. Docked,
 * {@code patrol} leaves a note and asks the station's dockmaster ({@value #DOCKMASTER_NOTE}) to let the clamp go; letting go moves the computer back into the vessel, which starts it again, and its
 * startup finds the note and flies a loop round the station with the Helm's {@code holdPosition}, asks the dockmaster to power the clamp and docks
 * again with the ROM's {@code dock}. Only {@code debug/BaseScene} names this class, and only when CC is loaded ({@link CCCompat#isLoaded}).
 */
public final class BaseSceneComputer {
    public static final String PROGRAM_NAME = "patrol";
    /** The note {@code patrol} leaves before it lets the clamp go, so the computer started again aboard flies on. */
    public static final String NOTE = "patrol.go";
    /** Where the dockmaster stands. */
    public static final String DOCKMASTER_NOTE = "a computer beside the clamp, both on ender modems, as an unpowered clamp lets a vessel go and a powered one takes it";

    /** The demo: undock, a loop round the station by waypoints relative to where it let go, and back in by the ROM's {@code dock}. */
    public static final String PATROL = """
            -- patrol: the base scene's demo flight. Docked, it lets the clamp go; the computer starts again aboard and flies a loop
            -- round the station with the Helm's holdPosition, then docks again with the ROM's dock program. Hold Ctrl+T to stop.
            -- Each line also goes to patrol.log, to read after a flight (edit patrol.log, or more patrol.log).
            local function say(text, bad)
              if bad then printError(text) else print(text) end
              local log = fs.open("patrol.log", "a")
              log.writeLine(text)
              log.close()
            end
            local helm = peripheral.find("void_reclaimer:helm")
            if not helm then
              say("No Helm beside this computer.", true)
              return
            end
            -- Just let go, the computer starts again before the Helm has heard: give it a few seconds.
            local args = { ... }
            if args[1] == "fly" then
              for _ = 1, 20 do
                if not helm.isDocked() and helm.isOnShip() then break end
                sleep(0.25)
              end
            end
            say(string.format("%s: docked %s, at %s", helm.getVesselName() or "no vessel", tostring(helm.isDocked()), tostring(helm.getDockedTo())))
            -- The station's dockmaster, over the ender modems: it cuts the clamp's redstone before a release and gives it back to dock.
            local modem = peripheral.find("modem", function(_, m) return m.isWireless() end)
            local master
            if modem then
              rednet.open(peripheral.getName(modem))
              master = rednet.lookup("base_dock", "dockmaster")
            end
            local function ask(what)
              if not master then return nil end
              rednet.send(master, what, "base_dock")
              local _, answer = rednet.receive("base_dock", 5)
              return answer
            end
            if helm.isDocked() then
              if not master then
                say("No dockmaster answers: the station's computer beside the clamp is off or gone.", true)
                return
              end
              local note = fs.open("patrol.go", "w")
              note.write("go")
              note.close()
              say("Letting go of " .. (helm.getDockedTo() or "the station") .. ". The computer starts again aboard and flies the loop.")
              ask("release")
              return
            end
            local pilot = helm.getPilot()
            if pilot then
              say(pilot .. " sits at the Helm: a pilot flies, not this computer.", true)
              return
            end
            local start = helm.getPosition()
            if not start then
              say("The Helm is on no vessel.", true)
              return
            end
            -- Out east, north, west past the station, south above it, back east, home: the station stays well inside the loop.
            local legs = { {14, 0, 0}, {14, 0, -18}, {-26, 4, -18}, {-26, 4, 18}, {14, 0, 18}, {14, 0, 0} }
            for i, leg in ipairs(legs) do
              local x, y, z = start.x + leg[1], start.y + leg[2], start.z + leg[3]
              say(string.format("Leg %d of %d", i, #legs))
              local tick = 0
              while true do
                if not helm.holdPosition(x, y, z) then
                  say("The Helm would not take the command (docked " .. tostring(helm.isDocked()) .. ", control " .. tostring(helm.hasControl()) .. ").", true)
                  return
                end
                local p = helm.getPosition()
                if not p then
                  return
                end
                local dx, dy, dz = p.x - x, p.y - y, p.z - z
                local left = math.sqrt(dx * dx + dy * dy + dz * dz)
                if left < 1.5 then
                  break
                end
                tick = tick + 1
                if tick % 10 == 0 then
                  local supplies = helm.getSupplies()
                  say(string.format("  %.1f blocks to go, at %.1f %.1f %.1f; charge %d of %d FE, fuel %d; in control %s",
                      left, p.x, p.y, p.z, supplies.energy, supplies.energyCapacity, supplies.fuel, tostring(helm.hasControl())))
                end
                sleep(0.5)
              end
            end
            helm.clearAutopilot()
            say("Loop done. The dockmaster powers the clamp: " .. tostring(ask("dock")))
            -- Once docked, the clamp moves this computer into the station, which starts it again: dock's last word is the end.
            shell.run("dock")
            """;

    /** Runs at each start: flies on after a {@code patrol} let the clamp go, else says how to start it. */
    public static final String STARTUP = """
            if fs.exists("patrol.go") then
              fs.delete("patrol.go")
              shell.run("patrol", "fly")
            else
              print("Base Vessel. Type patrol to undock, fly a loop round the station and dock again.")
            end
            """;

    /**
     * The station's dockmaster, on the computer beside the clamp: it hosts {@code base_dock} on its ender modem; {@code release} cuts the
     * clamp's redstone and lets the vessel go, {@code dock} powers the clamp so it takes the vessel that touches it. Its redstone follows
     * the clamp at each start, so a server start never lets a vessel go.
     */
    public static final String DOCKMASTER = """
            -- dockmaster: keeps the Docking Clamp beside it for the vessel's patrol. Hold Ctrl+T to stop.
            local clamp = peripheral.find("void_reclaimer:docking_clamp")
            local modem = peripheral.find("modem", function(_, m) return m.isWireless() end)
            if not clamp or not modem then
              printError("The dockmaster needs the clamp beside it and an ender modem.")
              return
            end
            rednet.open(peripheral.getName(modem))
            rednet.host("base_dock", "dockmaster")
            local function power(on)
              for _, side in ipairs(redstone.getSides()) do redstone.setOutput(side, on) end
            end
            power(clamp.isDocked())
            print("Dockmaster: the clamp holds " .. tostring(clamp.getDockedName()) .. ". Waiting for the vessel's patrol.")
            while true do
              local from, what = rednet.receive("base_dock")
              if what == "release" then
                power(false)
                local status = clamp.release()
                print("Let the vessel go: " .. status)
                rednet.send(from, status, "base_dock")
              elseif what == "dock" then
                power(true)
                print("Clamp powered for docking.")
                rednet.send(from, "powered", "base_dock")
              end
            end
            """;

    private BaseSceneComputer() {}

    /** The vessel's computer: {@code patrol.lua} and a startup that flies on after a release. Its id, or -1 (see {@link #placeComputer}). */
    public static int place(ServerLevel level, BlockPos at) {
        return placeComputer(level, at, PROGRAM_NAME + ".lua", PATROL, STARTUP);
    }

    /** The station's dockmaster beside the clamp: {@code dockmaster.lua}, run at each start. Its id, or -1. */
    public static int placeDockmaster(ServerLevel level, BlockPos at) {
        return placeComputer(level, at, "dockmaster.lua", DOCKMASTER, "shell.run(\"dockmaster\")\n");
    }

    /** An ender modem on the block {@code below}'s top, as a player sets one; false when CC's is missing. */
    public static boolean placeEnderModem(ServerLevel level, BlockPos at) {
        Block modem = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(CCCompat.MOD_ID, "wireless_modem_advanced"));
        if (modem == Blocks.AIR) {
            return false;
        }
        BlockState state = modem.defaultBlockState();
        if (state.getBlock().getStateDefinition().getProperty("facing") instanceof DirectionProperty facing) {
            state = state.setValue(facing, Direction.DOWN);
        }
        level.setBlock(at, state, Block.UPDATE_ALL);
        return true;
    }

    /**
     * Sets a switched-on Computer at {@code at} with {@code program} and {@code startup.lua} in a folder of its own, a new id CC hands out
     * (so a vessel of an earlier build keeps its own computer), and returns that id. -1, with nothing set, when CC's Computer is missing
     * or its folder can't be written.
     */
    private static int placeComputer(ServerLevel level, BlockPos at, String programFile, String program, String startup) {
        Block computer = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(CCCompat.MOD_ID, "computer_normal"));
        if (computer == Blocks.AIR) {
            return -1;
        }
        int id = ComputerCraftAPI.createUniqueNumberedSaveDir(level.getServer(), "computer");
        try {
            WritableMount folder = ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + id, 1_000_000L);
            write(folder, programFile, program);
            write(folder, "startup.lua", startup);
        } catch (IOException e) {
            return -1;
        }
        level.setBlock(at, computer.defaultBlockState(), Block.UPDATE_ALL);
        BlockEntity entity = level.getBlockEntity(at);
        if (entity == null) {
            return -1;
        }
        CompoundTag saved = new CompoundTag();
        saved.putInt("ComputerId", id);
        saved.putBoolean("On", true);
        entity.loadWithComponents(saved, level.registryAccess());
        entity.setChanged();
        return id;
    }

    private static void write(WritableMount folder, String name, String text) throws IOException {
        try (SeekableByteChannel out = folder.openFile(name, Set.of(StandardOpenOption.WRITE, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING))) {
            out.write(ByteBuffer.wrap(text.getBytes(StandardCharsets.UTF_8)));
        }
    }
}
