package com.animationlib.api;

import com.animationlib.impl.KeyPresses;

import java.util.Objects;

import com.animationlib.impl.BlockLeftClicks;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import com.animationlib.impl.BlockRightClicks;
/** Things that run your code when something happens. Only {@link KeyPress} so far. */
public final class Trigger {
    private Trigger() {
    }

    /**
     * Runs code when a keyboard key is pressed. Keys are GLFW key codes, such as
     * {@code InputConstants.KEY_G}. Each id has one key and each key one id.
     *
     * <pre>{@code
     * Trigger.KeyPress.init("dance", InputConstants.KEY_G, () -> sendDanceRequest());
     * Trigger.KeyPress.remove("dance");
     * }</pre>
     *
     * <p>The code runs on the client, on the game thread, once each time the key goes down (not
     * while it's held), and only while no screen such as chat or the inventory is open and the game
     * window has focus. Register from your client initializer: on a dedicated server nothing
     * watches the keys. Key presses aren't saved and apply to every world until removed.
     */
    public static final class KeyPress {
        private KeyPress() {
        }

        /**
         * Runs {@code code} whenever {@code key} is pressed. Using an id that already exists
         * replaces it.
         *
         * @throws IllegalArgumentException if the id is empty, or the key is already used by a
         *                                  different id
         */
        public static void init(String id, int key, Runnable code) {
            if (id == null || id.isEmpty()) {
                throw new IllegalArgumentException("id must not be empty");
            }
            KeyPresses.init(id, key, Objects.requireNonNull(code, "code"));
        }

        /** Stops {@code id} running its code. Returns whether it existed. */
        public static boolean remove(String id) {
            return KeyPresses.remove(id);
        }

        /** The id that uses this key, or {@code null} if none does. */
        public static String key(int key) {
            return KeyPresses.key(key);
        }

        /** The key this id uses, or -1 if there's no such id. */
        public static int id(String id) {
            return KeyPresses.id(id);
        }
    }
    
    public static final class BlockLeftClick {
    private BlockLeftClick() {
    }

    public static void init(String id, BlockPos pos, Runnable code) {
        BlockLeftClicks.init(id, pos, code);
    }
    public static void init(String id, Block block, Runnable code) {
    BlockLeftClicks.init(id, block, code);
}
public static void init(String id, Runnable code) {
    BlockLeftClicks.init(id, code);
}
    public static boolean remove(String id) {
        return BlockLeftClicks.remove(id);
    }
    
}
    public static final class BlockRightClick {
    private BlockRightClick() {
    }

    public static void init(String id, BlockPos pos, Runnable code) {
        BlockRightClicks.init(id, pos, code);
    }

    public static void init(String id, Block block, Runnable code) {
        BlockRightClicks.init(id, block, code);
    }

    public static void init(String id, TagKey<Block> tag, Runnable code) {
        BlockRightClicks.init(id, tag, code);
    }
    public static void init(String id, Runnable code) {
    BlockRightClicks.init(id, code);
    }
    public static boolean remove(String id) {
        return BlockRightClicks.remove(id);
    }
}
}

