package com.animationlib.client;

import com.animationlib.impl.KeyPresses;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashSet;
import java.util.Set;

/** Runs the code of a {@code Trigger.KeyPress} on the tick its key goes down. */
final class KeyPressWatcher {
    private static final Logger LOGGER = LoggerFactory.getLogger("animationlib");

    // Ids whose key was down last tick, so holding a key runs its code once, not every tick.
    private static final Set<String> HELD = new HashSet<>();

    private KeyPressWatcher() {
    }

    static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(KeyPressWatcher::tick);
    }

    private static void tick(Minecraft client) {
        // Typing in chat or a menu doesn't count. Keys still count as held while one is open, so
        // closing it with a key still down doesn't run that key's code.
        boolean free = client.gui.screen() == null && client.isWindowActive();
        Set<String> down = new HashSet<>();
        for (KeyPresses.Entry entry : KeyPresses.all()) {
            if (!InputConstants.isKeyDown(entry.key())) {
                continue;
            }
            down.add(entry.id());
            if (free && !HELD.contains(entry.id())) {
                try {
                    entry.code().run();
                } catch (RuntimeException e) {
                    LOGGER.warn("Key press {} threw", entry.id(), e);
                }
            }
        }
        HELD.clear();
        HELD.addAll(down);
    }
}
