package com.animationlib.impl;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The key presses registered through {@code Trigger.KeyPress}, by id. The client watches the keys. */
public final class KeyPresses {
    public record Entry(String id, int key, Runnable code) {
    }

    // Guarded by this: the client thread reads it while any thread may register.
    private static final Map<String, Entry> ENTRIES = new LinkedHashMap<>();

    private KeyPresses() {
    }

    public static synchronized void init(String id, int key, Runnable code) {
        for (Entry other : ENTRIES.values()) {
            if (other.key() == key && !other.id().equals(id)) {
                throw new IllegalArgumentException("Key " + key + " is already used by key press " + other.id());
            }
        }
        ENTRIES.put(id, new Entry(id, key, code));
    }

    public static synchronized boolean remove(String id) {
        return ENTRIES.remove(id) != null;
    }

    /** The id using this key, or {@code null}. */
    public static synchronized String key(int key) {
        for (Entry entry : ENTRIES.values()) {
            if (entry.key() == key) {
                return entry.id();
            }
        }
        return null;
    }

    /** The key this id uses, or -1. */
    public static synchronized int id(String id) {
        Entry entry = ENTRIES.get(id);
        return entry != null ? entry.key() : -1;
    }

    /** A copy, so code that registers or removes entries while it runs can't break the loop. */
    public static synchronized List<Entry> all() {
        return new ArrayList<>(ENTRIES.values());
    }
}
