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

    /** Where {@code patrol} keeps home, written at each undock: the Helm's place docked, the station's name and, once a scan finds it, its middle. */
    public static final String HOME = "patrol.home";

    /**
     * {@code patrol}'s route math, pure Lua with no peripheral (a unit test runs it on CC's VM): points are {@code {x, y, z}} tables in
     * world blocks, a box is {@code {min = point, max = point, name = text}}. {@code route.plan(from, to, boxes, clearance)} gives the
     * waypoints to {@code to}: just {@code to} when the straight way keeps {@code clearance} blocks from every box, else two detour points
     * over, under or round the first box in the way (whichever leaves every segment clear) and then {@code to}, with that box's name; nil
     * when no detour is clear. A segment that starts inside a grown box may leave it: a vessel already near a box flies out of it.
     * {@code route.obstacle(hit, length, boxes, half)} turns a Vessel Sensor rangefinder hit on a way into a box round the hit point, or nil
     * when it is past the way's end or in a box already known; such a box's {@code keep} caps how far {@code route.plan} grows it, so the
     * vessel that saw it is not inside its grown box.
     */
    public static final String ROUTE = """
            local route = {}
            function route.at(home, leg)
              return { x = home.x + leg[1], y = home.y + leg[2], z = home.z + leg[3] }
            end
            function route.grow(box, by)
              return { name = box.name, min = { x = box.min.x - by, y = box.min.y - by, z = box.min.z - by },
                       max = { x = box.max.x + by, y = box.max.y + by, z = box.max.z + by } }
            end
            function route.inside(p, box)
              return p.x >= box.min.x and p.x <= box.max.x and p.y >= box.min.y and p.y <= box.max.y and p.z >= box.min.z and p.z <= box.max.z
            end
            -- Whether the segment p to q passes through the box (the slab test); never for a segment that starts inside it.
            function route.hits(p, q, box)
              if route.inside(p, box) then return false end
              local t0, t1 = 0, 1
              for _, k in ipairs({ "x", "y", "z" }) do
                local d = q[k] - p[k]
                if math.abs(d) < 1e-9 then
                  if p[k] < box.min[k] or p[k] > box.max[k] then return false end
                else
                  local a, b = (box.min[k] - p[k]) / d, (box.max[k] - p[k]) / d
                  if a > b then a, b = b, a end
                  if a > t0 then t0 = a end
                  if b < t1 then t1 = b end
                  if t0 > t1 then return false end
                end
              end
              return true
            end
            function route.clear(points, boxes)
              for i = 1, #points - 1 do
                for _, box in ipairs(boxes) do
                  if route.hits(points[i], points[i + 1], box) then return false, box end
                end
              end
              return true
            end
            function route.plan(from, to, boxes, clearance)
              local grown = {}
              for i, box in ipairs(boxes) do grown[i] = route.grow(box, box.keep and math.min(box.keep, clearance) or clearance) end
              local ok, box = route.clear({ from, to }, grown)
              if ok then return { to } end
              local function level(y) return { x = from.x, y = y, z = from.z }, { x = to.x, y = y, z = to.z } end
              local function side(z) return { x = from.x, y = from.y, z = z }, { x = to.x, y = to.y, z = z } end
              local ways = { { level(box.max.y + 1) }, { level(box.min.y - 1) }, { side(box.min.z - 1) }, { side(box.max.z + 1) } }
              for _, way in ipairs(ways) do
                if route.clear({ from, way[1], way[2], to }, grown) then return { way[1], way[2], to }, box.name end
              end
              return nil, box.name
            end
            -- The way from p to q as a direction and a length, for the rangefinder.
            function route.ray(p, q)
              local dx, dy, dz = q.x - p.x, q.y - p.y, q.z - p.z
              return dx, dy, dz, math.sqrt(dx * dx + dy * dy + dz * dz)
            end
            -- A rangefinder hit on a way `length` blocks long as a box `half` blocks each way round the hit point, named for what it hit;
            -- nil when it saw nothing, when the hit is at or past the way's end, or when the point lies in a box already known (within half a
            -- block: a scan's box ends at the vessel's skin, where the ray stops). Its keep, the most route.plan grows it by, leaves the ray's
            -- start a block and a half outside, else a near hit's grown box would hold the vessel and the way out of it would count as clear.
            function route.obstacle(hit, length, boxes, half)
              if type(hit) ~= "table" or type(hit.distance) ~= "number" or hit.distance >= length then return nil end
              local at = { x = hit.x, y = hit.y, z = hit.z }
              for _, box in ipairs(boxes) do
                if route.inside(at, route.grow(box, 0.5)) then return nil end
              end
              local what = hit.vessel == "void_reclaimer:drifting_rock" and "a drifting rock" or tostring(hit.vessel or hit.block or "something")
              return { name = string.format("%s at %.0f %.0f %.0f", what, at.x, at.y, at.z),
                       min = { x = at.x - half, y = at.y - half, z = at.z - half }, max = { x = at.x + half, y = at.y + half, z = at.z + half },
                       keep = math.max(1, hit.distance - half - 1.5) }
            end
            """;

    /**
     * The demo: undock, a loop round the station by waypoints from home, each leg routed round what a scan finds, and back in by the
     * ROM's {@code dock}. Before each way it flies, a sensor with a rangefinder ({@code sensor.range}) casts one ray along it, and
     * a hit the scan missed (a loose rock, a block) is routed round too; without a rangefinder, or once it errs, the scan alone. It begins
     * with {@link #ROUTE}.
     */
    public static final String PATROL = ROUTE + """
            -- patrol: the base scene's demo flight. Docked, it saves home and lets the clamp go; the computer starts again aboard and flies a
            -- loop round the station with the Helm's holdPosition, then docks again with the ROM's dock program. Hold Ctrl+T to stop.
            -- To ride along, sit in the passenger seat, not the Helm: a pilot at the Helm takes over from this computer.
            -- Each line also goes to patrol.log, to read after a flight (edit patrol.log, or more patrol.log).
            local CLEARANCE = 9 -- 4 blocks to spare, and 5 for this vessel's own reach round its Helm
            -- Without a scan: a box round the station, from home (the Helm's place docked) or from its middle once a scan found it.
            local KEEP_OUT = { min = { -17, -2, -6 }, max = { -2, 8, 4 } }
            local STATION_HALF = { 8, 6, 6 }
            -- The rangefinder (the Vessel Sensor's range): one ray along each way before it is flown, reaching CLEARANCE past its end; a
            -- hit the scan did not list becomes a box ROCK_HALF blocks each way round the hit point, and the leg is planned again, at most
            -- RANGE_REPLANS times a leg.
            local ROCK_HALF = 2
            local RANGE_REPLANS = 3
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
            local sensor = peripheral.find("void_reclaimer:vessel_sensor")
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
            local function saveHome(home)
              local file = fs.open("patrol.home", "w")
              file.write(textutils.serialize(home))
              file.close()
            end
            if helm.isDocked() then
              if not master then
                say("No dockmaster answers: the station's computer beside the clamp is off or gone.", true)
                return
              end
              local p = helm.getPosition()
              saveHome({ x = p.x, y = p.y, z = p.z, station = helm.getDockedTo() })
              say(string.format("Home saved: %.1f %.1f %.1f, beside %s.", p.x, p.y, p.z, tostring(helm.getDockedTo())))
              local note = fs.open("patrol.go", "w")
              note.write("go")
              note.close()
              say("Letting go of " .. (helm.getDockedTo() or "the station") .. ". The computer starts again aboard and flies the loop. Ride along in the passenger seat, not the Helm.")
              ask("release")
              return
            end
            local pilot = helm.getPilot()
            if pilot then
              say(pilot .. " sits at the Helm: a pilot flies, not this computer. To ride along, sit in the passenger seat, not the Helm.", true)
              return
            end
            if not fs.exists("patrol.home") then
              say("No home saved: start patrol with the vessel docked at the station, so it knows where home is.", true)
              return
            end
            local file = fs.open("patrol.home", "r")
            local home = textutils.unserialize(file.readAll())
            file.close()
            local start = helm.getPosition()
            if not start then
              say("The Helm is on no vessel.", true)
              return
            end
            -- What is in the way: every vessel a scan finds (the station too, once undocked), else the keep-out box.
            local function boxes(here)
              if sensor then
                local ok, found = pcall(sensor.scan)
                if ok then
                  local list = {}
                  for _, c in ipairs(found) do
                    local mid = { x = here.x + c.x, y = here.y + c.y, z = here.z + c.z }
                    list[#list + 1] = { name = c.name ~= "" and c.name or c.id,
                      min = { x = mid.x - c.sizeX / 2, y = mid.y - c.sizeY / 2, z = mid.z - c.sizeZ / 2 },
                      max = { x = mid.x + c.sizeX / 2, y = mid.y + c.sizeY / 2, z = mid.z + c.sizeZ / 2 } }
                    if c.name == home.station and not home.middle then
                      home.middle = mid
                      saveHome(home)
                      say(string.format("The scan finds %s, its middle at %.1f %.1f %.1f.", c.name, mid.x, mid.y, mid.z))
                    end
                  end
                  return list
                end
                say("The Vessel Sensor would not scan (" .. tostring(found) .. "): keeping out of a box round the station.", true)
              end
              if home.middle then
                local m, h = home.middle, STATION_HALF
                return { { name = "the station (kept out)", min = { x = m.x - h[1], y = m.y - h[2], z = m.z - h[3] }, max = { x = m.x + h[1], y = m.y + h[2], z = m.z + h[3] } } }
              end
              return { { name = "the station (kept out)", min = route.at(home, KEEP_OUT.min), max = route.at(home, KEEP_OUT.max) } }
            end
            -- Whether to cast rays: only on a sensor with a rangefinder, and never again once it errs (no FE, say).
            local ranging = sensor ~= nil and type(sensor.range) == "function"
            if sensor and not ranging then
              say("The Vessel Sensor has no rangefinder: routing round what its scan finds alone.")
            end
            -- What the rangefinder sees on the way p to q that the boxes do not hold, as a box, or nil.
            local function look(p, q, list)
              if not ranging then return nil end
              local dx, dy, dz, length = route.ray(p, q)
              if length < 1 then return nil end
              local ok, hit = pcall(sensor.range, dx, dy, dz, length + CLEARANCE)
              if not ok then
                ranging = false
                say("The rangefinder would not look (" .. tostring(hit) .. "): routing round what the scan finds alone.", true)
                return nil
              end
              return route.obstacle(hit, length, list, ROCK_HALF)
            end
            local function fly(x, y, z)
              local tick = 0
              while true do
                if not helm.holdPosition(x, y, z) then
                  say("The Helm would not take the command (docked " .. tostring(helm.isDocked()) .. ", control " .. tostring(helm.hasControl()) .. ").", true)
                  return false
                end
                local p = helm.getPosition()
                if not p then
                  return false
                end
                local dx, dy, dz = p.x - x, p.y - y, p.z - z
                local left = math.sqrt(dx * dx + dy * dy + dz * dz)
                if left < 1.5 then
                  return true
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
            local away = math.sqrt((start.x - home.x) ^ 2 + (start.y - home.y) ^ 2 + (start.z - home.z) ^ 2)
            if away > 3 then
              say(string.format("Started %.0f blocks from home: flying out to the hold point east of the station first.", away))
            end
            -- Out east, north, west past the station, south above it, back east, home: every leg from home, never from here.
            local legs = { {14, 0, 0}, {14, 0, -18}, {-30, 4, -18}, {-30, 4, 18}, {14, 0, 18}, {14, 0, 0} }
            for i, leg in ipairs(legs) do
              say(string.format("Leg %d of %d", i, #legs))
              local here = helm.getPosition()
              if not here then return end
              local target = route.at(home, leg)
              local list = boxes(here)
              local points, around = route.plan(here, target, list, CLEARANCE)
              local replans = 0
              while true do
                if not points then
                  say("No clear way round " .. tostring(around) .. ": stopping here.", true)
                  helm.clearAutopilot()
                  return
                end
                if around then
                  say("  Detour round " .. around .. ": " .. (#points - 1) .. " extra waypoints.")
                end
                -- Each way is looked along from where the vessel is, just before it is flown; a new find plans the rest of the leg again.
                local found
                for _, point in ipairs(points) do
                  if replans < RANGE_REPLANS then
                    found = look(here, point, list)
                    if found then break end
                  end
                  if not fly(point.x, point.y, point.z) then return end
                  here = helm.getPosition()
                  if not here then return end
                end
                if not found then break end
                replans = replans + 1
                list[#list + 1] = found
                say("  The rangefinder sees " .. found.name .. ", which the scan does not list: planning the leg again.")
                if replans == RANGE_REPLANS then
                  say("  " .. RANGE_REPLANS .. " finds this leg: the rest of it is flown without looking again.", true)
                end
                points, around = route.plan(here, target, list, CLEARANCE)
              end
            end
            helm.clearAutopilot()
            say("Loop done. The dockmaster powers the clamp: " .. tostring(ask("dock")))
            -- Once docked, the clamp moves this computer into the station, which starts it again: dock's last word is the end.
            shell.run("dock")
            """;

    /** The vessel's {@code release}: asks the dockmaster to let the vessel go; the cockpit's release button runs it ({@code release watch}). */
    public static final String RELEASE = """
            -- release: asks the station's dockmaster to let this vessel go. The release button beside this computer runs it too.
            local helm = peripheral.find("void_reclaimer:helm")
            local args = { ... }
            if args[1] == "watch" then
              while true do
                local event = os.pullEventRaw()
                if event == "redstone" then
                  for _, side in ipairs(redstone.getSides()) do
                    if redstone.getInput(side) then
                      shell.run("release")
                      break
                    end
                  end
                end
              end
            end
            if helm and not helm.isDocked() then
              print("Not docked: nothing to let go of.")
              return
            end
            local modem = peripheral.find("modem", function(_, m) return m.isWireless() end)
            if not modem then
              printError("No ender modem on this computer: use the release button in the station's dock room.")
              return
            end
            rednet.open(peripheral.getName(modem))
            local master = rednet.lookup("base_dock", "dockmaster")
            if not master then
              printError("No dockmaster answers: the station's computer beside the clamp is off or gone.")
              return
            end
            print("Asking the dockmaster to let go. Then sit at the Helm to fly.")
            rednet.send(master, "release", "base_dock")
            local _, answer = rednet.receive("base_dock", 5)
            print("The dockmaster: " .. tostring(answer))
            """;

    /** Runs at each start: flies on after a {@code patrol} let the clamp go, else answers the release button beside a free shell. */
    public static final String STARTUP = """
            if fs.exists("patrol.go") then
              fs.delete("patrol.go")
              shell.run("patrol", "fly")
            else
              print("Base Vessel. Press the release button to undock, then fly it from the Helm; or type patrol to undock, fly a loop round the station and dock again. To ride along, sit in the passenger seat, not the Helm.")
              parallel.waitForAny(function() shell.run("release", "watch") end, function() shell.run("shell") end)
            end
            """;

    /**
     * The station's dockmaster, on the computer beside the clamp: it hosts {@code base_dock} on its ender modem and powers the clamp on
     * the clamp's side only. {@code release}, or a press of the dock room's release button (a redstone input on any other side), cuts the
     * clamp's power and lets the vessel go; once its Vessel Sensor shows the vessel gone or 4 blocks further off (or after 30 seconds
     * without a scan) it powers the clamp again, so the vessel docks when it comes back, as a powered clamp takes what touches it.
     * {@code dock} powers it at once.
     */
    public static final String DOCKMASTER = """
            -- dockmaster: keeps the Docking Clamp beside it. The release button lets the docked vessel go; the clamp is powered again once
            -- the vessel is away, so it docks when it comes back. Hold Ctrl+T to stop.
            local clamp = peripheral.find("void_reclaimer:docking_clamp")
            local modem = peripheral.find("modem", function(_, m) return m.isWireless() end)
            local sensor = peripheral.find("void_reclaimer:vessel_sensor")
            if not clamp or not modem then
              printError("The dockmaster needs the clamp beside it and an ender modem.")
              return
            end
            local clampSide = peripheral.getName(clamp)
            rednet.open(peripheral.getName(modem))
            rednet.host("base_dock", "dockmaster")
            local function power(on)
              for _, side in ipairs(redstone.getSides()) do redstone.setOutput(side, on and side == clampSide) end
            end
            local leaving, timer
            local function release()
              power(false)
              local name = clamp.getDockedName()
              local status = clamp.release()
              print("Let " .. tostring(name) .. " go: " .. status)
              leaving = { name = name, tries = 0 }
              -- Kept on the computer's disk, so a dockmaster restarted before the vessel is away (a server restart, a chunk reload) watches it
              -- leave instead of powering the clamp at once, which would dock it again at the face.
              local f = fs.open("dock.leaving", "w")
              f.write(tostring(name))
              f.close()
              timer = os.startTimer(1)
              return status
            end
            -- Whether the vessel let go is away: gone from a scan or 4 blocks further off than at first; after 30 tries without, yes.
            local function away()
              leaving.tries = leaving.tries + 1
              if sensor then
                local ok, found = pcall(sensor.scan)
                if ok then
                  for _, c in ipairs(found) do
                    if c.name == leaving.name then
                      leaving.first = leaving.first or c.distance
                      return c.distance > leaving.first + 4
                    end
                  end
                  return true
                end
              end
              return leaving.tries >= 30
            end
            local function pressed()
              for _, side in ipairs(redstone.getSides()) do
                if side ~= clampSide and redstone.getInput(side) then return true end
              end
              return false
            end
            if not clamp.isDocked() and fs.exists("dock.leaving") then
              local f = fs.open("dock.leaving", "r")
              leaving = { name = f.readAll(), tries = 0 }
              f.close()
              timer = os.startTimer(1)
              print("Dockmaster: " .. leaving.name .. " was let go; the clamp is powered again once it is away.")
            else
              fs.delete("dock.leaving")
              power(true)
              print("Dockmaster: the clamp holds " .. tostring(clamp.getDockedName()) .. ". Press the release button to undock it.")
            end
            local held = false
            while true do
              local event, a, b, c = os.pullEvent()
              if event == "rednet_message" and c == "base_dock" then
                if b == "release" then
                  rednet.send(a, release(), "base_dock")
                elseif b == "dock" then
                  leaving = nil
                  fs.delete("dock.leaving")
                  power(true)
                  print("Clamp powered for docking.")
                  rednet.send(a, "powered", "base_dock")
                end
              elseif event == "redstone" then
                local now = pressed()
                if now and not held then
                  if clamp.isDocked() then release() else print("Nothing docked to let go of.") end
                end
                held = now
              elseif event == "timer" and a == timer and leaving then
                if away() then
                  leaving = nil
                  fs.delete("dock.leaving")
                  power(true)
                  print("The vessel is away: the clamp is powered for its return.")
                else
                  timer = os.startTimer(1)
                end
              end
            end
            """;

    /** The station door's program, {@code door.lua}: {@code door open} holds the iris open, {@code door close} shuts it, {@code door watch} answers the buttons. */
    public static final String DOOR_PROGRAM = "door";
    /** The note {@code door open} leaves, so a button's timer leaves the iris open. */
    public static final String DOOR_HOLD = "door.hold";

    /**
     * The station's door, on the computer beside its iris: a press on either button (a redstone input on any side) opens the iris for
     * {@code BaseScene.DOOR_SECONDS}, then shuts it unless {@code door open} holds it.
     */
    public static final String DOOR = """
            -- door: the station's iris beside this computer. Press a button by the door, inside or out, and it opens for a few seconds;
            -- door open holds it open, door close shuts it.
            local iris = peripheral.find("void_reclaimer:iris_hatch")
            if not iris then
              printError("No Iris Hatch beside this computer.")
              return
            end
            local seconds = 5
            local args = { ... }
            if args[1] == "open" then
              local hold = fs.open("door.hold", "w")
              hold.write("open")
              hold.close()
              iris.open()
              print("Door open; it stays open until door close.")
            elseif args[1] == "close" then
              fs.delete("door.hold")
              iris.close()
              print("Door shut.")
            elseif args[1] == "watch" then
              local timer
              while true do
                local event, id = os.pullEventRaw()
                if event == "redstone" then
                  for _, side in ipairs(redstone.getSides()) do
                    if redstone.getInput(side) then
                      iris.open()
                      timer = os.startTimer(seconds)
                      break
                    end
                  end
                elseif event == "timer" and id == timer then
                  timer = nil
                  if not fs.exists("door.hold") then
                    iris.close()
                  end
                end
              end
            else
              print("Usage: door open, door close. A button by the door opens it for " .. seconds .. " seconds.")
            end
            """;

    /** Runs at each start: answers the buttons in the background and leaves the shell free for {@code door open} and {@code door close}. */
    public static final String DOOR_STARTUP = """
            print("Station door. Press a button by the iris, or type door open or door close.")
            parallel.waitForAny(function() shell.run("door", "watch") end, function() shell.run("shell") end)
            """;

    private BaseSceneComputer() {}

    /** The station door's computer, its screen looking {@code facing}: {@code door.lua}, its watch started at each start. Its id, or -1. */
    public static int placeDoor(ServerLevel level, BlockPos at, Direction facing) {
        int id = placeComputer(level, at, DOOR_PROGRAM + ".lua", DOOR, DOOR_STARTUP);
        BlockState state = level.getBlockState(at);
        if (id >= 0 && state.getBlock().getStateDefinition().getProperty("facing") instanceof DirectionProperty face && face.getPossibleValues().contains(facing)) {
            level.setBlock(at, state.setValue(face, facing), Block.UPDATE_ALL);
        }
        return id;
    }

    /** The vessel's computer: {@code patrol.lua}, {@code release.lua} and a startup that flies on after a release or answers the release button. Its id, or -1 (see {@link #placeComputer}). */
    public static int place(ServerLevel level, BlockPos at) {
        return placeComputer(level, at, PROGRAM_NAME + ".lua", PATROL, STARTUP, "release.lua", RELEASE);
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
    private static int placeComputer(ServerLevel level, BlockPos at, String programFile, String program, String startup, String... more) {
        Block computer = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(CCCompat.MOD_ID, "computer_normal"));
        if (computer == Blocks.AIR) {
            return -1;
        }
        int id = ComputerCraftAPI.createUniqueNumberedSaveDir(level.getServer(), "computer");
        try {
            WritableMount folder = ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + id, 1_000_000L);
            write(folder, programFile, program);
            write(folder, "startup.lua", startup);
            for (int i = 0; i + 1 < more.length; i += 2) {
                write(folder, more[i], more[i + 1]);
            }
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
