package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.hull.HullLinkBlockEntity;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.lua.MethodResult;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Lua functions of the Hull Redstone Link: a script reads its signal, sends one of its own, and changes which way it goes and its frequency, as a hand does. */
public final class HullLinkPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("hull_link").toString();
    }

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

    /** Has it send at least {@code strength} (0 to 15), whatever the redstone beside it says; 0 leaves it to the redstone. An error on one that receives. */
    @LuaFunction(mainThread = true)
    public final void send(HullLinkBlockEntity link, int strength) throws LuaException {
        if (strength < 0 || strength > 15) {
            throw new LuaException("The strength goes from 0 to 15");
        }
        if (link.isReceiver()) {
            throw new LuaException("This link receives: setReceiver(false) first");
        }
        link.send(strength);
    }

    /** The ids of the two items of its frequency, nil for an empty slot; nil, nil and {@code unread} when one can't be read. */
    @LuaFunction(mainThread = true)
    public final MethodResult getFrequency(HullLinkBlockEntity link) {
        return link.frequencyUnread() ? MethodResult.of(null, null, "unread") : MethodResult.of(id(link.frequency(true)), id(link.frequency(false)));
    }

    /** Sets both items of its frequency by their ids, nil or nothing for an empty slot. */
    @LuaFunction(mainThread = true)
    public final void setFrequency(HullLinkBlockEntity link, Optional<String> first, Optional<String> second) throws LuaException {
        link.setFrequency(item(first), item(second));
    }

    @Nullable
    private static String id(ItemStack stack) {
        return stack.isEmpty() ? null : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    private static ItemStack item(Optional<String> name) throws LuaException {
        if (name.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ResourceLocation id = ResourceLocation.tryParse(name.get());
        ItemStack stack = id == null ? ItemStack.EMPTY : BuiltInRegistries.ITEM.getOptional(id).map(ItemStack::new).orElse(ItemStack.EMPTY);
        if (stack.isEmpty()) {
            throw new LuaException("Unknown item " + name.get());
        }
        return stack;
    }
}
