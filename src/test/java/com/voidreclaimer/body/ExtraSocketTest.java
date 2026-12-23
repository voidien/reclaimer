package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.voidreclaimer.api.body.HitBox;
import com.voidreclaimer.api.body.Socket;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** A socket a body is whole without ({@code "extra": true}), as the Diver's back is, for a pack. */
class ExtraSocketTest {
    private static Socket parse(String json) {
        return Socket.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }

    @Test
    void onlyTheDiversBackIsExtraAndItTakesPacksAlone() {
        BuiltinBodies.CHASSIS.forEach((key, chassis) -> assertEquals(key.equals(BuiltinBodies.DIVER) ? List.of("pack") : List.of(),
                chassis.sockets().stream().filter(Socket::extra).map(Socket::id).toList(), key.location().toString()));
        assertEquals(List.of(BuiltinBodies.PACK), BuiltinBodies.CHASSIS.get(BuiltinBodies.DIVER).socket("pack").accepts());
    }

    @Test
    void aFileWithoutTheKeyIsAsBeforeAndACopyKeepsIt() {
        assertFalse(parse("{\"id\": \"leg\", \"accepts\": [\"rotor_arm\"]}").extra(), "a socket of an older chassis file");
        Socket back = parse("{\"id\": \"back\", \"accepts\": [\"pack\"], \"extra\": true}");
        assertTrue(back.extra());
        assertTrue(back.mirrored().extra() && back.withBoxes(new HitBox(Vec3.ZERO, new Vec3(1, 1, 1))).extra(), "lost in a copy");
        assertFalse(Socket.CODEC.encodeStart(JsonOps.INSTANCE, parse("{\"id\": \"leg\", \"accepts\": []}")).getOrThrow().getAsJsonObject().has("extra"));
        assertTrue(Socket.CODEC.encodeStart(JsonOps.INSTANCE, back).getOrThrow().getAsJsonObject().get("extra").getAsBoolean());
    }
}
