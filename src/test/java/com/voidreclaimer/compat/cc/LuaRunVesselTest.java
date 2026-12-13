package com.voidreclaimer.compat.cc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** {@link LuaRun#VESSEL}, the fake vessel CC demo programs are tested on (n1213a-idea-lua-fake-vessel). */
class LuaRunVesselTest {
    @Test
    void theFakeVesselFliesKeepsFilesAndRunsItsEventsToTheEnd() {
        LuaRun.Result result = LuaRun.run(LuaRun.VESSEL + """
                __scans = { { { name = "rock" } } }
                fake.events = { function() return "timer", 1 end }
                """, "program", """
                local helm = peripheral.find("void_reclaimer:helm")
                helm.holdPosition(1, 2.5, -3)
                local at = helm.getPosition()
                print(at.x, at.y, at.z)
                local sensor = peripheral.find("void_reclaimer:vessel_sensor")
                print(#sensor.scan(), #sensor.scan(), sensor.range == nil)
                local f = fs.open("log", "w") f.writeLine("one") f.close()
                f = fs.open("log", "a") f.write("two") f.close()
                print(fs.open("log", "r").readAll(), fs.exists("log"), fs.exists("none"), fs.open("none", "r") == nil)
                print(peripheral.getName(helm), os.startTimer(), os.startTimer(), os.pullEvent())
                os.pullEventRaw()
                """);
        assertEquals(List.of("fly 1 2.5 -3", "1\t2.5\t-3", "1\t0\ttrue", "one\ntwo\ttrue\tfalse\ttrue", "top\t1\t2\ttimer\t1"), result.out());
        assertTrue(result.error() != null && result.error().contains("no more events"), "past its events it ends: " + result.error());
    }
}
